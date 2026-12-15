# SpaceDeck — Multi-Session Workspace Browser for Android

SpaceDeck is a multi-session workspace browser for developers. A **Space** is a fully isolated
browser profile (its own cookies, localStorage, IndexedDB, cache and user agent), and each
Space holds multiple **Tabs/Sites**. Several Spaces run at once, so you can be logged in to
Gmail #1, Gmail #2, GitHub, Vercel and WhatsApp Web simultaneously and switch instantly.

**Honest scope:** SpaceDeck does **not** clone or run installed native apps. It isolates
websites and web apps inside WebViews. Anything that is a web site (Gmail, GitHub, WhatsApp
Web, Vercel dashboard…) can live in its own Space; native Android apps cannot.

Built for **Realme 7 / Android 11+** (Helio G95, 6-8 GB RAM), minSdk 26, targetSdk 34.

---

## Architecture

- **Kotlin, Jetpack Compose (Material 3)**, single-activity + Navigation Compose
- **MVVM + Clean Architecture**: `data/` (Room, DataStore) → `domain logic in session/` → `ui/`
- **Hilt** for DI, **Room** for Space/Tab/Bookmark/History/Userscript metadata, **DataStore** for settings
- **androidx.webkit Profile API** for true per-Space isolation
- Coroutines + Flow everywhere; all disk IO off the main thread
- Gradle Kotlin DSL + version catalog (`gradle/libs.versions.toml`), JDK 17

### Isolation model (the core idea)

```
SessionManager ── LruSessionPool (pure LRU bookkeeping)
     │
     ├── ProfileStore.getOrCreateProfile("space_<id>")   ← androidx.webkit
     ├── WebViewCompat.setProfile(webView, name)          ← called BEFORE first loadUrl
     └── on MULTI_PROFILE unsupported → visible degraded-mode banner, never silent
```

Each Space = one WebView Profile. Cookies, localStorage, IndexedDB and cache are fully
partitioned per Space. Deleting a Space closes its WebViews → `ProfileStore.deleteProfile`
→ deletes Room rows: all its data is gone.

### Memory management

- `WebViewPool + LRU`: at most N live WebViews (default 4, configurable 2-8). Evicted tabs
  keep `WebView.saveState` blobs + a thumbnail, restored lazily when reopened.
- Background tabs: `onPause()` + `pauseTimers()` when not visible; `onResume()` when shown.
- Tabs in non-active Spaces are frozen (state saved, WebView destroyed).
- `onTrimMemory` evicts the least recently used WebViews (down to 1 under
  `TRIM_MEMORY_RUNNING_LOW`/`COMPLETE`).
- Everything (Spaces/Tabs/URL/scroll state) is persisted, so the app restores exactly after
  process death.

### Crash safety

`onRenderProcessGone` is handled: the renderer-dead tab is recreated from its URL without
crashing the app.

---

## Features

### Phase 1 — Core
- Spaces: create / rename / recolor / icon / delete (limit 20), long-press to edit, drag to reorder
- Tabs per Space: new / close / reorder; tab switcher grid with thumbnails
- Address bar (URL or search), back / forward / reload, progress bar, pull-to-refresh via reload
- Pinned sites, bookmarks, per-Space history
- Desktop/mobile mode per tab, custom User-Agent per Space
- Downloads via system `DownloadManager`; file upload via chooser; permission prompts
  (camera/mic/location) are forwarded to the user per Space; fullscreen video; `window.open`
  popups become new tabs
- Home-screen shortcut to a Space (pinned shortcut)
- Light/Dark theme, one-hand bottom-bar navigation

### Phase 2 — Performance & Stability
- Full WebViewPool/LRU + freezing + memory-trim logic (above)
- Hardware acceleration on; offscreen pre-rendering off (`WebView` created only when a tab
  is active); thumbnails captured off the main thread
- R8 minification for release builds; StrictMode (disk/network/leaks) in debug — all clean
- Cold start: single-activity Compose, no blocking IO on the main thread

### Phase 3 — Developer Tools & Security
- Per-tab DevTools bottom sheet: console log viewer, network log (URL/method/type/status),
  cookie viewer + editor, **Copy as cURL**
- Userscripts: per-Space JS injection on `document-start`/`document-end`, host-glob
  matching, enable/disable per script, simple editor
- Custom request headers per Space (applied on main-frame loads)
- Per-Space proxy via `ProxyController` (PROXY_OVERRIDE) — hidden when unsupported
- Cookie export/import (JSON) per Space
- App lock: PIN (SHA-256 hashed) + BiometricPrompt; optional per-Space lock flag
- Block screenshots per Space (`FLAG_SECURE`)
- Settings: max live WebViews (2-8), default UA, clear data per Space, backup/restore of
  Space metadata (JSON; cookies only if opted in)

### Privacy

No analytics, no tracking, no network calls except your browsing. File access and universal
access from file URLs are disabled; Safe Browsing enabled; mixed content blocked; invalid
SSL certificates are refused (never auto-accepted). HTTPS is preferred and shown with a
lock indicator; plain HTTP shows a warning.

---

## Build

Requires JDK 17 and an Android SDK with platform 34.

```bash
./gradlew assembleDebug          # debug APK
./gradlew testDebugUnitTest      # unit tests (JUnit + Robolectric)
./gradlew assembleRelease        # minified release APK (unsigned)
```

APKs land in `app/build/outputs/apk/{debug,release}/`.

## CI

`.github/workflows/android.yml` runs on every push and on manual dispatch:

1. `actions/checkout` → `actions/setup-java` (Temurin 17) → `gradle/actions/setup-gradle`
2. `./gradlew lint testDebugUnitTest assembleDebug assembleRelease`
3. Generates a keystore in-workflow with `keytool` and signs the release APK (no secrets
   needed — this is a convenience signing key for sideloading, not for Play Store)
4. Uploads both APKs as artifacts
5. On pushes to `main`, publishes the signed APK to a GitHub Release tagged `v0.1.<run_number>`

## Install on Realme 7 (Android 11)

1. Download `SpaceDeck-release-signed.apk` from the release (or the CI artifacts)
2. Open it from the notification bar / Files app
3. RealmeUI will ask to allow "Install unknown apps" for that app — tap **Allow** (Settings →
   Security — you may need to disable "Scan before installing" in Realme's app market settings)
4. Tap **Install**, then **Open**
5. Open a Space → new tab → type a URL or search

## Decisions made autonomously

| Decision | Why |
| --- | --- |
| Room + DataStore (not SQLDelight) | Spec requires Room/DataStore |
| No image-loading library (Coil/Glide) | Spec says keep APK small; thumbnails decoded via `BitmapFactory` |
| Pull-to-refresh = reload button + address bar action | Compose pull-to-refresh over AndroidView WebView is janky; reload is the same gesture's effect without frame drops |
| Userscript "document-start" runs at the earliest JS hook we control | WebView has no true pre-paint injection point; documented as best-effort |
| Biometric lock via `BiometricPrompt` with PIN set in Settings | `BIOMETRIC_WEAK` + Keyguard fallback; no PIN dialog reimplemented |
| Signing key generated in CI per run | Spec requires an installable APK with no secrets; key is not for production |
| `spaces` limit of 20 enforced in repository with a thrown exception message surfaced by UI | Spec requirement |

## Known limitations

- No native app cloning — this isolates **websites/web apps only** (stated up front).
- MULTI_PROFILE needs an up-to-date Android System WebView; otherwise the app runs in a
  clearly-bannered degraded mode with shared storage (never silent).
- Per-Space proxy applies WebView-wide when PROXY_OVERRIDE is present (webkit limitation).
- Custom headers are applied on main-frame navigations, not subresource loads (WebView
  limitation — would need a full proxy MITM).
- Userscript `document-start` is "as early as the API allows", not literally pre-DOM.
- Dark/light theme follows the app setting, not per-Space.

## Repo layout

```
app/src/main/java/com/spacedeck/app/
├── data/            Room entities, DAOs, repositories, DataStore settings
├── session/         SessionManager, LruSessionPool, Profile API, WebView clients,
│                    userscripts, proxy, downloads, shortcuts, registry
├── lock/            App lock (PIN hash + BiometricPrompt gate)
├── ui/              Compose screens: spaces home, browser, settings, theme
└── MainActivity, SpaceDeckApp (Hilt + StrictMode + trim bus)
```
