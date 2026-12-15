package com.spacedeck.app.session

import android.content.ComponentCallbacks2
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.spacedeck.app.SpaceDeckApp
import com.spacedeck.app.data.SpaceRepository
import com.spacedeck.app.data.db.TabEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * Central orchestration: which tabs have live WebViews, which are frozen (state saved),
 * profile isolation wiring, freeze/unfreeze on Space switch, trim handling, and teardown
 * on Space deletion.
 *
 * All WebView attachment/detachment happens on the main thread; Room IO happens on
 * Dispatchers.IO via the repository.
 */
@Singleton
class SessionManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repo: SpaceRepository,
    private val profileApi: ProfileApi
) {
    companion object {
        const val DEFAULT_MAX_LIVE = 4
        private const val SAVE_TIMEOUT_MS = 800L
    }

    data class PoolEntry(
        val webView: WebView,
        val spaceId: Long,
        val tabId: Long,
        val client: DeckWebViewClient,
        val chrome: DeckChromeClient
    )

    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val pool = LruSessionPool(DEFAULT_MAX_LIVE)
    private val webViews = HashMap<LruSessionPool.TabKey, PoolEntry>() // access on main thread only

    private val _frozenSpaces = MutableStateFlow<Set<Long>>(emptySet())
    val frozenSpaces: StateFlow<Set<Long>> = _frozenSpaces

    private val _multiProfileSupported = MutableStateFlow(false)
    val multiProfileSupported: StateFlow<Boolean> = _multiProfileSupported

    val liveCount: Int get() = webViews.size
    val liveKeys: Set<LruSessionPool.TabKey> get() = webViews.keys.toSet()

    /** Tabs currently live, as a UI-facing model. */
    val liveSessions: List<WebSessionState>
        get() = webViews.values.map { WebSessionState(it.spaceId, it.tabId, "", "") }

    var maxLive: Int = DEFAULT_MAX_LIVE
        set(value) { field = value.coerceIn(2, 8); evictToCapacity() }

    /** Global trim listener registered from App.onCreate. */
    init {
        com.spacedeck.app.SpaceDeckApp.registerTrimListener { level -> onTrim(level) }
    }

    fun isLive(spaceId: Long, tabId: Long): Boolean =
        webViews.containsKey(LruSessionPool.TabKey(spaceId, tabId))

    /** Attach (or create) a live WebView for a tab. Must run on the main thread. */
    fun acquire(
        spaceId: Long,
        tab: TabEntity,
        parentView: View? = null,
        webListener: DeckTabEvents? = null
    ): PoolEntry {
        val key = LruSessionPool.TabKey(spaceId, tab.tabId)
        existing(key)?.let {
            pool.touch(key)
            return it
        }
        val entry = createEntry(spaceId, tab, webListener)
        webViews[key] = entry
        pool.put(key)
        evictToCapacity()
        return entry
    }

    /** Save state + thumbnail and drop the WebView for one tab. */
    fun freeze(spaceId: Long, tabId: Long) {
        val key = LruSessionPool.TabKey(spaceId, tabId)
        val entry = webViews[key] ?: return
        pool.remove(key)
        webViews.remove(key)
        scope.launch { persistTab(entry) }
        entry.webView.destroy()
    }

    /** Freeze every live tab of a Space (used when switching Space or backgrounding). */
    fun freezeSpace(spaceId: Long, excludeTabId: Long? = null) {
        val victims = webViews.keys.filter { it.spaceId == spaceId && it.tabId != excludeTabId }
        victims.forEach { freeze(it.spaceId, it.tabId) }
        _frozenSpaces.value = _frozenSpaces.value + spaceId
    }

    /** Pause timers for WebViews not currently visible (tab switch within a Space). */
    fun pauseBackground(spaceId: Long, visibleTabId: Long) {
        webViews.forEach { (key, entry) ->
            if (key.spaceId == spaceId && key.tabId != visibleTabId) {
                entry.webView.onPause()
                entry.webView.pauseTimersSafe()
            }
        }
    }

    fun resume(spaceId: Long, tabId: Long) {
        val entry = webViews[LruSessionPool.TabKey(spaceId, tabId)] ?: return
        entry.webView.onResume()
        entry.webView.resumeTimersSafe()
        pool.touch(LruSessionPool.TabKey(spaceId, tabId))
    }

    /** Close a tab: tear down WebView, delete Room row. */
    fun closeTab(spaceId: Long, tabId: Long) {
        val key = LruSessionPool.TabKey(spaceId, tabId)
        pool.remove(key)
        webViews.remove(key)?.let { entry ->
            entry.webView.destroy()
        }
        scope.launch { repo.closeTab(spaceId, tabId) }
    }

    /** Full Space deletion: destroy WebViews -> delete profile -> delete rows. */
    fun deleteSpace(spaceId: Long) {
        val keys = webViews.keys.filter { it.spaceId == spaceId }
        keys.forEach { key ->
            pool.remove(key)
            webViews.remove(key)?.webView?.destroy()
        }
        // Room rows first so the UI disappears, then the profile data.
        scope.launch {
            repo.deleteSpaceRows(spaceId)
            main.post { profileApi.deleteProfile(spaceId) }
        }
    }

    /** Evict down to capacity; saves state of evicted tabs so nothing is lost. */
    fun evictToCapacity() {
        val victims = pool.evictLru(maxLive)
        victims.forEach { key ->
            val entry = webViews[key] ?: return@forEach
            pool.remove(key)
            webViews.remove(key)
            scope.launch { persistTab(entry) }
            entry.webView.destroy()
        }
    }

    /** Called from App.onTrimMemory. */
    fun onTrim(level: Int) {
        main.post {
            when (level) {
                ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW,
                ComponentCallbacks2.TRIM_MEMORY_COMPLETE ->
                    // Keep only the most recent WebView.
                    evictToCapacity(1)
                ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN,
                ComponentCallbacks2.TRIM_MEMORY_BACKGROUND ->
                    evictToCapacity(maxLive / 2)
                else -> evictToCapacity()
            }
        }
    }

    /** Hot-path variant: evict to an explicit target. */
    fun evictToCapacity(target: Int) {
        val victims = pool.evictLru(target)
        victims.forEach { key ->
            val entry = webViews[key] ?: return@forEach
            pool.remove(key)
            webViews.remove(key)
            scope.launch { persistTab(entry) }
            entry.webView.destroy()
        }
    }

    /** Persist WebView state + thumbnail for a tab being dropped. */
    private suspend fun persistTab(entry: PoolEntry) {
        val webView = entry.webView
        val blob: ByteArray? = runCatching {
            kotlinx.coroutines.withTimeout(SAVE_TIMEOUT_MS) {
                suspendCancellableCoroutine { cont ->
                    main.post {
                        val out = Bundle()
                        webView.saveState(out)
                        cont.resume(toBytes(out))
                    }
                }
            }
        }.getOrNull()
        repo.saveTabState(entry.spaceId, entry.tabId, blob)
    }

    /** Rebuild a WebView from a saved state if present, else load the URL. */
    fun acquireRestored(
        spaceId: Long,
        tab: TabEntity,
        webListener: DeckTabEvents? = null
    ): PoolEntry {
        val key = LruSessionPool.TabKey(spaceId, tab.tabId)
        existing(key)?.let { pool.touch(key); return it }
        val entry = createEntry(spaceId, tab, webListener)
        webViews[key] = entry
        pool.put(key)
        evictToCapacity()
        restoreInto(entry, tab)
        return entry
    }

    fun restoreInto(entry: PoolEntry, tab: TabEntity) {
        val blob = tab.stateBlob
        if (blob != null) {
            val bundle = fromBytes(StateCodec.decode(blob))
            entry.webView.restoreState(bundle)
        } else {
            entry.webView.loadUrl(tab.url)
        }
    }

    private fun existing(key: LruSessionPool.TabKey): PoolEntry? = webViews[key]

    private fun createEntry(spaceId: Long, tab: TabEntity, webListener: DeckTabEvents?): PoolEntry {
        _multiProfileSupported.value = profileApi.multiProfileSupported()
        val webView = WebView(context)
        val profileName = if (profileApi.multiProfileSupported()) profileApi.ensureProfile(spaceId) else null
        if (profileName != null && WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
            WebViewCompat.setProfile(webView, profileName)
        }
        val client = DeckWebViewClient(spaceId, tab.tabId, repo, this, webListener)
        val chrome = DeckChromeClient(spaceId, tab.tabId, webListener)
        webView.webViewClient = client
        webView.webChromeClient = chrome
        DeckWebSettings.applyTo(webView.settings)
        return PoolEntry(webView, spaceId, tab.tabId, client, chrome)
    }

    // --- Bundle <-> bytes helpers (WebView state is a Bundle of a few MB max) ---
    private fun toBytes(bundle: Bundle): ByteArray {
        val parcel = android.os.Parcel.obtain()
        parcel.setDataPosition(0)
        bundle.writeToParcel(parcel, 0)
        val bytes = parcel.marshall()
        parcel.recycle()
        return bytes
    }

    private fun fromBytes(bytes: ByteArray): Bundle {
        val parcel = android.os.Parcel.obtain()
        parcel.unmarshall(bytes, 0, bytes.size)
        parcel.setDataPosition(0)
        val bundle = Bundle.CREATOR.createFromParcel(parcel)
        parcel.recycle()
        return bundle
    }

    /** Detach all WebViews (app going to background). */
    fun freezeAll() {
        webViews.keys.toList().forEach { freeze(it.spaceId, it.tabId) }
    }

    fun markUnfrozen(spaceId: Long) {
        _frozenSpaces.value = _frozenSpaces.value - spaceId
    }
}

/** Events the WebView clients forward to the UI. */
interface DeckTabEvents {
    fun onProgress(spaceId: Long, tabId: Long, progress: Int)
    fun onPageStarted(spaceId: Long, tabId: Long, url: String)
    fun onPageFinished(spaceId: Long, tabId: Long, url: String, title: String?)
    fun onTitle(spaceId: Long, tabId: Long, title: String)
    fun onNewTab(spaceId: Long, url: String)
    fun onRenderGone(spaceId: Long, tabId: Long)
    fun onConsole(spaceId: Long, tabId: Long, level: String, message: String, line: Int, source: String?)
    fun onNetwork(spaceId: Long, tabId: Long, url: String, method: String, status: Int, type: String)
    fun onFullscreen(spaceId: Long, tabId: Long, entering: Boolean)
    fun onReceivedError(spaceId: Long, tabId: Long, failingUrl: String)
}

private fun WebView.pauseTimersSafe() = runCatching { pauseTimers() }
private fun WebView.resumeTimersSafe() = runCatching { resumeTimers() }
