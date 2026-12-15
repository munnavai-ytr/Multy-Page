package com.spacedeck.app.session

import android.content.Context
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.WebStorage
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewFeature
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Thin wrapper around androidx.webkit ProfileStore so it can be faked in unit tests
 * and so the "profile name" scheme lives in exactly one place.
 */
interface ProfileApi {
    fun multiProfileSupported(): Boolean
    fun ensureProfile(spaceId: Long): String
    fun deleteProfile(spaceId: Long)
    fun profileNameFor(spaceId: Long): String
}

@Singleton
class WebkitProfileApi @Inject constructor(
    @ApplicationContext private val context: Context
) : ProfileApi {

    private val store: ProfileStore? by lazy {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
            ProfileStore.getInstance()
        } else null
    }

    override fun multiProfileSupported(): Boolean =
        WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)

    override fun profileNameFor(spaceId: Long): String = "space_$spaceId"

    override fun ensureProfile(spaceId: Long): String {
        val name = profileNameFor(spaceId)
        val s = store ?: return name
        s.getOrCreateProfile(name)
        return name
    }

    override fun deleteProfile(spaceId: Long) {
        val s = store ?: return
        try {
            s.deleteProfile(profileNameFor(spaceId))
        } catch (_: Throwable) {
            // Profile may already be gone — deleting must be idempotent.
        }
    }
}

/** Cookie helpers scoped to a Space's profile (used by DevTools + settings). */
@Singleton
class SpaceCookieStore @Inject constructor() {
    fun manager(): CookieManager? = runCatching { CookieManager.getInstance() }.getOrNull()

    fun cookiesFor(url: String): List<Pair<String, String>> {
        val cm = manager() ?: return emptyList()
        val raw = runCatching { cm.getCookie(url) }.getOrNull() ?: return emptyList()
        return raw.split(";").mapNotNull {
            val idx = it.indexOf('=')
            if (idx <= 0) null else it.substring(0, idx).trim() to it.substring(idx + 1).trim()
        }
    }

    fun setCookie(url: String, name: String, value: String) {
        val cm = manager() ?: return
        runCatching { cm.setCookie(url, "$name=$value") }
    }

    fun removeCookie(url: String, name: String) {
        val cm = manager() ?: return
        runCatching { cm.setCookie(url, "$name=; Max-Age=0") }
    }

    fun exportFor(spaceUrls: List<String>): String {
        // JSON export of visible cookies for the given URLs.
        val sb = StringBuilder("[")
        spaceUrls.forEach { url ->
            cookiesFor(url).forEach { (n, v) ->
                if (sb.length > 1) sb.append(",")
                sb.append("""{"url":"""" + url.escapeJson() + """","name":"""" + n.escapeJson() +
                    """","value":"""" + v.escapeJson() + "\"}")
            }
        }
        return sb.append("]").toString()
    }

    private fun String.escapeJson(): String =
        replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")

    fun importJson(json: String): Int {
        // Minimal JSON parse for {"url":..,"name":..,"value":..} records (no library allowed).
        var count = 0
        val regex = Regex("""\{\s*"url"\s*:\s*"((?:[^"\\]|\\.)*)"\s*,\s*"name"\s*:\s*"((?:[^"\\]|\\.)*)"\s*,\s*"value"\s*:\s*"((?:[^"\\]|\\.)*)"\s*}""")
        for (m in regex.findAll(json)) {
            val url = m.groupValues[1].unescapeJson()
            val name = m.groupValues[2].unescapeJson()
            val value = m.groupValues[3].unescapeJson()
            if (url.startsWith("http")) {
                setCookie(url, name, value)
                count++
            }
        }
        return count
    }

    private fun String.unescapeJson(): String =
        replace("\\\"", "\"").replace("\\n", "\n").replace("\\\\", "\\")
}

/** Encode/decode WebView state bytes for Room storage (Base64 to keep the blob printable-safe). */
object StateCodec {
    fun encode(bytes: ByteArray): ByteArray = Base64.encode(bytes, Base64.NO_WRAP)
    fun decode(bytes: ByteArray): ByteArray = Base64.decode(bytes, Base64.NO_WRAP)
}
