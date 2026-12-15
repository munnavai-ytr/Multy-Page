package com.spacedeck.app.session

import android.webkit.WebView
import com.spacedeck.app.data.db.UserscriptEntity

/**
 * Userscript injection: document-start scripts run before first paint (best effort),
 * document-end scripts run on onPageFinished. Host matching supports "*" glob.
 */
object UserscriptRunner {

    fun hostMatches(pattern: String, host: String?): Boolean {
        if (pattern == "*") return true
        if (host == null) return false
        if (pattern == host) return true
        if (pattern.startsWith("*.")) {
            val suffix = pattern.removePrefix("*.")
            return host == suffix || host.endsWith(".$suffix")
        }
        return false
    }

    /** JS text for a script, wrapped so errors never break the page. */
    fun wrapScript(script: UserscriptEntity): String =
        "(function(){ try{ ${script.code} }catch(e){ console.error('userscript ${escape(script.name)}:', e);} })();"

    private fun escape(s: String) = s.replace("\\", "\\\\").replace("'", "\\'")

    /** Run start scripts before the page loads (inject as early as we can). */
    fun runStart(webView: WebView, scripts: List<UserscriptEntity>, url: String) {
        val host = UrlParser.hostOf(url) ?: return
        scripts.filter { it.enabled && it.runAt == "document-start" && hostMatches(it.matchHost, host) }
            .forEach { webView.evaluateJavascript(wrapScript(it), null) }
    }

    /** Run end scripts when the page finished loading. */
    fun runEnd(webView: WebView, scripts: List<UserscriptEntity>, url: String) {
        val host = UrlParser.hostOf(url) ?: return
        scripts.filter { it.enabled && it.runAt == "document-end" && hostMatches(it.matchHost, host) }
            .forEach { webView.evaluateJavascript(wrapScript(it), null) }
    }
}
