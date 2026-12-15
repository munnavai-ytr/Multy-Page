package com.spacedeck.app.ui.browser

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.spacedeck.app.session.ProxyHandler
import com.spacedeck.app.session.SpaceCookieStore

/**
 * Per-tab DevTools panel: Console / Network / Cookies / Userscripts tabs,
 * "Copy as cURL" on network lines, cookie viewer + editor.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevToolsSheet(
    viewModel: BrowserViewModel,
    onDismiss: () -> Unit
) {
    val console by viewModel.console.collectAsState()
    val network by viewModel.network.collectAsState()
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Console", "Network", "Cookies", "Scripts")
    val clipboard = LocalClipboardManager.current
    val uiState by viewModel.uiState.collectAsState()
    val activeUrl = uiState.tabs
        .firstOrNull { it.tabId == uiState.activeTabId }?.url.orEmpty()

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(12.dp)) {
            TabRow(selectedTabIndex = tab) {
                tabs.forEachIndexed { i, label ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(label) })
                }
            }
            Spacer(Modifier.height(8.dp))
            when (tab) {
                0 -> ConsoleTab(console, onClear = { viewModel.clearConsole() })
                1 -> NetworkTab(network, onCopyCurl = { url, method ->
                    clipboard.setText(AnnotatedString(ProxyHandler.toCurl(url, method)))
                }, onClear = { viewModel.clearNetwork() })
                2 -> CookiesTab(
                    url = activeUrl,
                    store = remember { SpaceCookieStore() }
                )
                3 -> UserscriptsTab(viewModel)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ConsoleTab(console: List<LogLine>, onClear: () -> Unit) {
    Column {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("${console.size} messages", style = MaterialTheme.typography.labelSmall)
            TextButton(onClick = onClear) { Text("Clear") }
        }
        LazyColumn(Modifier.heightIn(max = 300.dp)) {
            items(console) { line ->
                Text(
                    "[${line.level}] ${line.message}" +
                        (if (line.source != null) " (${line.source}:${line.line})" else ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = when (line.level) {
                        "ERROR" -> MaterialTheme.colorScheme.error
                        "WARNING" -> androidx.compose.ui.graphics.Color(0xFFB8860B)
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )
            }
        }
    }
}

@Composable
private fun NetworkTab(
    network: List<NetLine>,
    onCopyCurl: (String, String) -> Unit,
    onClear: () -> Unit
) {
    Column {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("${network.size} requests", style = MaterialTheme.typography.labelSmall)
            TextButton(onClick = onClear) { Text("Clear") }
        }
        LazyColumn(Modifier.heightIn(max = 300.dp)) {
            items(network) { line ->
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${line.method} ${line.url}",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1
                        )
                        Text(
                            "${line.type} · ${if (line.status == 0) "…" else line.status}",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    TextButton(onClick = { onCopyCurl(line.url, line.method) }) { Text("cURL") }
                }
            }
        }
    }
}

@Composable
private fun CookiesTab(url: String, store: SpaceCookieStore) {
    val cookies by remember(url) { mutableStateOf(store.cookiesFor(url.ifBlank { "https://example.com" })) }
    var editing by remember { mutableStateOf<Pair<String, String>?>(null) }
    Column {
        Text("Cookies for ${UrlParser_host(url)}", style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(4.dp))
        LazyColumn(Modifier.heightIn(max = 260.dp)) {
            items(cookies) { (name, value) ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(name, style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { editing = name to value }) { Text(value.take(20)) }
                }
            }
        }
        editing?.let { (name, value) ->
            var newValue by remember(name) { mutableStateOf(value) }
            Row {
                OutlinedTextField(
                    value = newValue, onValueChange = { newValue = it },
                    label = { Text(name) }, modifier = Modifier.weight(1f)
                )
                Button(onClick = {
                    store.setCookie(url, name, newValue)
                    editing = null
                }) { Text("Set") }
            }
        }
    }
}

private fun UrlParser_host(url: String): String =
    com.spacedeck.app.session.UrlParser.hostOf(url) ?: url

@Composable
private fun UserscriptsTab(viewModel: BrowserViewModel) {
    val state by viewModel.uiState.collectAsState()
    Column {
        Text("Userscripts for this Space", style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(4.dp))
        LazyColumn(Modifier.heightIn(max = 260.dp)) {
            items(state.userscripts) { script ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(script.name, style = MaterialTheme.typography.bodySmall)
                        Text(
                            "${script.matchHost} @ ${script.runAt}",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    Switch(
                        checked = script.enabled,
                        onCheckedChange = { checked ->
                            viewModel.updateUserscript(script.copy(enabled = checked))
                        }
                    )
                }
            }
        }
    }
}
