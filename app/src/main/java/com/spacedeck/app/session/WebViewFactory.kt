package com.spacedeck.app.session

import android.content.Context
import android.os.Bundle
import android.webkit.WebView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.spacedeck.app.data.db.TabEntity
import com.spacedeck.app.ui.browser.BrowserViewModel

/**
 * Creates and configures a WebView for a tab: profile wiring happens HERE, before the
 * first loadUrl, as required by the androidx.webkit Profile API.
 */
object WebViewFactory {

    fun create(
        context: Context,
        viewModel: BrowserViewModel,
        spaceId: Long,
        tabId: Long,
        url: String,
        ua: String?,
        stateBlob: ByteArray?
    ): WebView {
        val webView = WebView(context)
        webView.layoutParams = android.view.ViewGroup.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            android.view.ViewGroup.LayoutParams.MATCH_PARENT
        )
        // Profile isolation: must run BEFORE the first loadUrl of this WebView.
        val api = viewModel.profileApiPublic
        if (api.multiProfileSupported() &&
            WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)
        ) {
            val profileName = api.ensureProfile(spaceId)
            WebViewCompat.setProfile(webView, profileName)
        }
        DeckWebSettings.applyTo(webView.settings)
        DeckWebSettings.applyUserAgent(webView.settings, ua)

        webView.webViewClient = viewModel.makeWebViewClient()
        webView.webChromeClient = viewModel.makeChromeClient()
        viewModel.attachDownloads(webView)

        WebViewRegistry.put(spaceId, tabId, webView)

        // Restore saved state or load the URL.
        if (stateBlob != null && stateBlob.isNotEmpty()) {
            runCatching { webView.restoreState(fromBlob(stateBlob)) }
            if (webView.url.isNullOrBlank() && url.isNotBlank()) webView.loadUrl(url)
        } else {
            webView.loadUrl(url)
        }
        return webView
    }

    private fun fromBlob(bytes: ByteArray): Bundle {
        val parcel = android.os.Parcel.obtain()
        parcel.unmarshall(bytes, 0, bytes.size)
        parcel.setDataPosition(0)
        val bundle = Bundle.CREATOR.createFromParcel(parcel)
        parcel.recycle()
        return bundle
    }
}
