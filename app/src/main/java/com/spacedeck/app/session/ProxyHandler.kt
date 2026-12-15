package com.spacedeck.app.session

import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature

data class SpaceProxy(val scheme: String, val host: String, val port: Int)

/** Per-Space proxy via androidx.webkit ProxyController, when PROXY_OVERRIDE is supported. */
object ProxyHandler {
    val supported: Boolean by lazy {
        runCatching {
            WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)
        }.getOrDefault(false)
    }

    fun apply(proxy: SpaceProxy?) {
        if (!supported) return
        runCatching {
            val controller = ProxyController.getInstance()
            if (proxy == null) {
                controller.clearProxyOverride(Runnable::run) { }
            } else {
                val config = ProxyConfig.Builder()
                    .addProxyRule("${proxy.host}:${proxy.port}")
                    .build()
                controller.setProxyOverride(config, Runnable::run) { }
            }
        }
    }

    /** "Copy as cURL" for a request as seen by the app. */
    fun toCurl(url: String, method: String, headers: Map<String, String> = emptyMap()): String {
        val parts = mutableListOf("curl -X $method '$url'")
        headers.forEach { (k, v) -> parts += "-H '$k: $v'" }
        return parts.joinToString(" \\\n  ")
    }
}
