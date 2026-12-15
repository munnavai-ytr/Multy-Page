package com.spacedeck.app.session

import android.webkit.WebView
import com.spacedeck.app.data.db.UserscriptEntity
import com.spacedeck.app.data.db.SpaceEntity

/**
 * Static registry so the ViewModel (no Activity/View references) can command WebViews
 * owned by the AndroidView hosts in Compose. Single source of truth for live WebViews.
 */
object WebViewRegistry {
    private val map = HashMap<Pair<Long, Long>, WebView>() // (spaceId, tabId) -> WebView

    @Synchronized
    fun put(spaceId: Long, tabId: Long, webView: WebView) {
        map[spaceId to tabId] = webView
    }

    @Synchronized
    fun remove(spaceId: Long, tabId: Long) {
        map.remove(spaceId to tabId)
    }

    @Synchronized
    fun get(spaceId: Long, tabId: Long): WebView? = map[spaceId to tabId]

    @Synchronized
    fun back(spaceId: Long, tabId: Long): Boolean =
        get(spaceId, tabId)?.let { if (it.canGoBack()) { it.goBack(); true } else false } ?: false

    @Synchronized
    fun forward(spaceId: Long, tabId: Long): Boolean =
        get(spaceId, tabId)?.let { if (it.canGoForward()) { it.goForward(); true } else false } ?: false

    @Synchronized
    fun reload(spaceId: Long, tabId: Long) {
        get(spaceId, tabId)?.reload()
    }

    @Synchronized
    fun applyUa(spaceId: Long, tabId: Long, ua: String?, reloadAfter: Boolean) {
        val wv = get(spaceId, tabId) ?: return
        wv.settings.userAgentString = ua
        if (reloadAfter) wv.reload()
    }

    @Synchronized
    fun runEndScripts(spaceId: Long, tabId: Long, scripts: List<UserscriptEntity>, url: String) {
        val wv = get(spaceId, tabId) ?: return
        UserscriptRunner.runEnd(wv, scripts, url)
    }
}
