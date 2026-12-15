package com.spacedeck.app.ui.browser

data class LogLine(val level: String, val message: String, val line: Int, val source: String?)
data class NetLine(val url: String, val method: String, val status: Int, val type: String)

object DevToolsModels
