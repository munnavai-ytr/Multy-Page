package com.spacedeck.app.session

import com.spacedeck.app.data.db.SpaceEntity
import com.spacedeck.app.data.db.TabEntity

/** One WebView's web-context data (title, URL, thumbnail, cookie isolation test hook). */
data class WebSessionState(
    val spaceId: Long,
    val tabId: Long,
    val title: String,
    val url: String
)

/** Parse a URL or search string typed into the address bar — pure, unit-testable. */
object UrlParser {
    private val URL_RE =
        Regex("""^(?i)(https?|file|about|data|blob|ws|wss)://\S+$|^(?i)about:blank$""")
    private val HOST_RE = Regex("""^[\w-]+(\.[\w-]+)+(:\d+)?(/.*)?$""")
    private val IP_RE = Regex("""^\d{1,3}(\.\d{1,3}){3}(:\d+)?(/.*)?$""")

    /** Returns an http(s) URL, or a search-engine URL if input isn't a URL. */
    fun normalize(input: String, searchUrl: (String) -> String = { q ->
        "https://duckduckgo.com/?q=" + java.net.URLEncoder.encode(q, "UTF-8")
    }): String {
        val raw = input.trim()
        if (raw.isEmpty()) return "about:blank"
        if (raw.startsWith("spacedeck://")) return raw

        // Already a scheme'd URL
        if (URL_RE.matches(raw)) return raw

        // Hostname without scheme
        if (HOST_RE.matches(raw) || IP_RE.matches(raw)) return "https://$raw"

        // Looks like "localhost:3000" or a bare domain with spaces -> search
        if (raw.contains(' ')) return searchUrl(raw)
        if (raw.contains('.') && !raw.contains(' ')) {
            return if (raw.startsWith("http://")) raw else "https://$raw"
        }
        // A single word like "github" — Chromium treats dots only; otherwise search
        if (raw.startsWith("localhost")) return "http://$raw"
        return searchUrl(raw)
    }

    /** True when the string should be treated as a URL (vs. a search query). */
    fun isUrlLike(input: String): Boolean {
        val raw = input.trim()
        return URL_RE.matches(raw) || HOST_RE.matches(raw) || IP_RE.matches(raw) ||
            (raw.startsWith("localhost")) || raw.startsWith("spacedeck://")
    }

    /** Extract a host from a URL string (for favicon + match rules). */
    fun hostOf(url: String): String? = runCatching {
        java.net.URI(url.replaceFirst("spacedeck:", "https:")).host
    }.getOrNull()

    /** Security indicator: HTTPS = secure; http = insecure; non-web = neutral. */
    enum class SecurityLevel { SECURE, INSECURE, NEUTRAL }

    fun securityLevel(url: String): SecurityLevel = when {
        url.startsWith("https://", ignoreCase = true) -> SecurityLevel.SECURE
        url.startsWith("http://", ignoreCase = true) -> SecurityLevel.INSECURE
        else -> SecurityLevel.NEUTRAL
    }
}

/** Default user agents used for desktop/mobile toggles. */
object UserAgents {
    const val DESKTOP =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/124.0.0.0 Safari/537.36"
    const val DEFAULT_ANDROID =
        "Mozilla/5.0 (Linux; Android 11; Realme 7) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/124.0.0.0 Mobile Safari/537.36"

    /** Resolve UA for a tab given Space default + tab override. */
    fun resolve(space: SpaceEntity, tab: TabEntity): String? = when {
        tab.desktopMode -> DESKTOP
        !space.userAgent.isNullOrBlank() -> space.userAgent
        else -> null // system default
    }
}
