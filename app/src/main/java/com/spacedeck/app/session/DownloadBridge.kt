package com.spacedeck.app.session

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.WebView
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Downloads via system DownloadManager, cookies forwarded. */
@Singleton
class DownloadBridge @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun attach(webView: WebView) {
        webView.setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
            enqueue(url, userAgent, contentDisposition, mimetype)
        }
    }

    fun enqueue(url: String, userAgent: String?, contentDisposition: String?, mimetype: String?) {
        val request = DownloadManager.Request(Uri.parse(url))
        request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        CookieManager.getInstance().getCookie(url)?.let { request.addRequestHeader("Cookie", it) }
        userAgent?.let { request.addRequestHeader("User-Agent", it) }
        request.setMimeType(mimetype ?: "application/octet-stream")
        val name = guessFileName(url, contentDisposition, mimetype)
        request.setDestinationInExternalPublicDir(
            Environment.DIRECTORY_DOWNLOADS, "/SpaceDeck/$name"
        )
        runCatching {
            (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
        }
    }

    companion object {
        fun guessFileName(url: String, contentDisposition: String?, mimetype: String?): String {
            // Filename from Content-Disposition, else last path segment, else "download".
            val cd = contentDisposition ?: ""
            val m = Regex("""filename\s*=\s*"?([^";]+)"?""").find(cd)
            if (m != null) return m.groupValues[1].replace(Regex("""[\\/:*?"<>|]"""), "_")
            val path = Uri.parse(url).lastPathSegment
            if (!path.isNullOrBlank() && path.contains('.')) return path
            return "download_${System.currentTimeMillis()}" +
                (mimetype?.let { ".${it.substringAfter('/')}" } ?: "")
        }
    }
}
