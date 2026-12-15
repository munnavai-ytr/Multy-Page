package com.spacedeck.app.session

import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Message
import android.view.View
import android.webkit.*
import androidx.webkit.WebViewClientCompat
import com.spacedeck.app.data.SpaceRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Main WebView client: isolation, history, render-crash safety, network log. */
open class DeckWebViewClient(
    private val spaceId: Long,
    private val tabId: Long,
    private val repo: SpaceRepository,
    private val sessions: SessionManager,
    private val events: DeckTabEvents?
) : WebViewClientCompat() {

    private val ioScope = CoroutineScope(Dispatchers.IO)

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val url = request.url
        if (url.scheme == "spacedeck") return true // internal scheme handled elsewhere
        return false
    }

    override fun shouldInterceptRequest(
        view: WebView,
        request: WebResourceRequest
    ): WebResourceResponse? {
        // Network log (metadata only) — record then continue normally.
        events?.onNetwork(
            spaceId, tabId,
            request.url.toString(),
            request.method ?: "GET",
            0,
            "resource"
        )
        return null
    }

    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        events?.onPageStarted(spaceId, tabId, url)
    }

    override fun onPageFinished(view: WebView, url: String) {
        super.onPageFinished(view, url)
        val title = view.title ?: url
        events?.onPageFinished(spaceId, tabId, url, title)
        ioScope.launch {
            repo.updatePage(spaceId, tabId, title, url)
            repo.addHistory(spaceId, title, url)
        }
    }

    @Deprecated("pre-M")
    @Suppress("DEPRECATION")
    override fun onReceivedError(
        view: WebView, errorCode: Int, description: String?, failingUrl: String?
    ) {
        super.onReceivedError(view, errorCode, description, failingUrl)
        failingUrl?.let { events?.onReceivedError(spaceId, tabId, it) }
    }

    override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
        // Security policy: never auto-accept invalid certs.
        events?.onReceivedError(spaceId, tabId, error.url)
        handler.cancel()
    }

    /** Renderer crash: recreate the tab instead of crashing the app. */
    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
        events?.onRenderGone(spaceId, tabId)
        return true // handled; do not kill the app process
    }

    override fun onFormResubmission(view: WebView, dontResend: Message, resend: Message) {
        dontResend.sendToTarget()
    }
}

/** Chrome client: console log, popups as new tabs, permissions (denied by default), fullscreen video. */
class DeckChromeClient(
    private val spaceId: Long,
    private val tabId: Long,
    private val events: DeckTabEvents?
) : WebChromeClient() {

    /** window.open / popups become new tabs in the same Space. */
    override fun onCreateWindow(
        view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message?
    ): Boolean {
        if (resultMsg == null) return false
        val temp = WebView(view.context)
        temp.webViewClient = object : WebViewClient() {
            override fun onPageStarted(v: WebView, url: String, favicon: Bitmap?) {
                events?.onNewTab(spaceId, url)
                temp.stopLoading()
                temp.destroy()
            }
        }
        temp.setDownloadListener { url, _, _, _, _ -> events?.onNewTab(spaceId, url) }
        val transport = resultMsg.obj as? WebView.WebViewTransport
        transport?.webView = temp
        resultMsg.sendToTarget()
        return true
    }

    override fun onConsoleMessage(msg: ConsoleMessage): Boolean {
        events?.onConsole(
            spaceId, tabId,
            msg.messageLevel().name,
            msg.message(),
            msg.lineNumber(),
            msg.sourceId()
        )
        return true
    }
    override fun onPermissionRequest(request: PermissionRequest) {
        // UI-driven approval; default deny keeps users safe.
        runCatching { request.deny() }
    }

    override fun onPermissionRequestCanceled(request: PermissionRequest) = Unit

    private var customView: View? = null

    override fun onShowCustomView(view: View, callback: CustomViewCallback) {
        customView = view
        events?.onFullscreen(spaceId, tabId, true)
    }

    override fun onHideCustomView() {
        customView = null
        events?.onFullscreen(spaceId, tabId, false)
    }

    fun currentCustomView(): View? = customView
}
