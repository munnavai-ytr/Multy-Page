package com.spacedeck.app.session

import android.webkit.WebSettings
import android.webkit.WebView

/** Hardened WebSettings applied to every WebView we create. */
object DeckWebSettings {

    fun applyTo(settings: WebSettings) {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true          // localStorage/IndexedDB per profile
        settings.databaseEnabled = true
        settings.allowFileAccess = false
        settings.allowContentAccess = true
        settings.allowFileAccessFromFileURLs = false
        settings.allowUniversalAccessFromFileURLs = false
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true
        settings.setSupportZoom(true)
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        settings.mediaPlaybackRequiresUserGesture = true
        settings.cacheMode = WebSettings.LOAD_DEFAULT
        settings.javaScriptCanOpenWindowsAutomatically = false
        settings.setSupportMultipleWindows(true)   // popups -> onCreateWindow -> new tab
        settings.setGeolocationEnabled(true)
        settings.safeBrowsingEnabled = true
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
    }

    fun applyUserAgent(settings: WebSettings, ua: String?) {
        if (ua.isNullOrBlank()) settings.userAgentString = null
        else settings.userAgentString = ua
    }
}
