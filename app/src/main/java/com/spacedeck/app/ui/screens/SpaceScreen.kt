package com.spacedeck.app.ui.screens

import android.view.ViewGroup
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import com.spacedeck.app.session.DeckWebSettings
import com.spacedeck.app.session.UserAgents
import com.spacedeck.app.session.WebViewRegistry
import com.spacedeck.app.ui.browser.BrowserUiState
import com.spacedeck.app.ui.browser.BrowserViewModel
import com.spacedeck.app.ui.browser.DevToolsSheet
import com.spacedeck.app.ui.browser.TabSwitcherSheet
import com.spacedeck.app.ui.spaces.MultiProfileWarning

/**
 * Space screen: top tab strip + address bar + WebView + bottom action bar.
 * WebView creation goes through SessionManager so profiles are isolated per Space.
 */
@Composable
fun SpaceScreen(
    spaceId: Long,
    onExit: () -> Unit,
    viewModel: BrowserViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()

    // FLAG_SECURE per Space: block screenshots when the Space asks for it.
    val activity = androidx.compose.ui.platform.LocalContext.current as? androidx.fragment.app.FragmentActivity
    LaunchedEffect(state.space?.blockScreenshots) {
        activity?.window?.let { w ->
            if (state.space?.blockScreenshots == true) {
                w.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
            } else {
                w.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    BackHandler(enabled = state.showTabSwitcher || state.showDevTools) {
        viewModel.toggleSwitcher(false)
        viewModel.toggleDevTools(false)
    }
    BackHandler(enabled = !state.showTabSwitcher && !state.showDevTools) {
        if (!viewModel.goBack()) onExit()
    }

    Column(Modifier.fillMaxSize()) {
        if (!state.multiProfileSupported) MultiProfileWarning()
        TabStrip(
            tabs = state.tabs,
            activeTabId = state.activeTabId,
            onSelect = { viewModel.setActiveTab(it) },
            onClose = { viewModel.closeTab(it) },
            onNew = { viewModel.newTab() }
        )
        AddressBar(
            text = state.addressText,
            isSecure = state.isSecure,
            progress = state.progress,
            onNavigate = { viewModel.navigate(it) },
            onRefresh = { viewModel.reload() },
            onBack = { viewModel.goBack() },
            onForward = { viewModel.goForward() }
        )
        Box(Modifier.weight(1f)) {
            if (state.tabs.isEmpty()) {
                EmptyTabsHint(onNew = { viewModel.newTab() })
            } else {
                state.tabs.forEach { tab ->
                    key(tab.tabId) {
                        val active = tab.tabId == state.activeTabId
                        if (active) {
                            ActiveWebView(
                                viewModel = viewModel,
                                spaceId = spaceId,
                                tabId = tab.tabId,
                                url = tab.url,
                                ua = if (tab.desktopMode) UserAgents.DESKTOP else null,
                                stateBlob = tab.stateBlob
                            )
                        }
                    }
                }
            }
        }
        BottomBar(
            onHome = onExit,
            onSwitcher = { viewModel.toggleSwitcher(true) },
            onBookmarks = { viewModel.addBookmark() },
            onDevTools = { viewModel.toggleDevTools(true) },
            onDesktopToggle = { viewModel.toggleDesktopMode() },
            desktopMode = state.desktopMode
        )
    }

    if (state.showTabSwitcher) {
        TabSwitcherSheet(
            state = state,
            onSelect = { viewModel.setActiveTab(it); viewModel.toggleSwitcher(false) },
            onClose = { viewModel.closeTab(it) },
            onNew = { viewModel.newTab(); viewModel.toggleSwitcher(false) },
            onMove = { f, t -> viewModel.moveTab(f, t) },
            onDismiss = { viewModel.toggleSwitcher(false) }
        )
    }

    if (state.showDevTools) {
        DevToolsSheet(
            viewModel = viewModel,
            onDismiss = { viewModel.toggleDevTools(false) }
        )
    }
}

@Composable
private fun TabStrip(
    tabs: List<com.spacedeck.app.data.db.TabEntity>,
    activeTabId: Long,
    onSelect: (Long) -> Unit,
    onClose: (Long) -> Unit,
    onNew: () -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
    ) {
        items(tabs, key = { it.tabId }) { tab ->
            FilterChip(
                selected = tab.tabId == activeTabId,
                onClick = { onSelect(tab.tabId) },
                label = {
                    Text(
                        tab.title.ifBlank { tab.url.removePrefix("https://").take(18) },
                        maxLines = 1,
                        modifier = Modifier.widthIn(max = 110.dp)
                    )
                },
                trailingIcon = {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Close tab",
                        Modifier
                            .size(14.dp)
                            .clickable { onClose(tab.tabId) }
                    )
                }
            )
        }
        item {
            IconButton(onClick = onNew, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Filled.Add, contentDescription = "New tab", Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun AddressBar(
    text: String,
    isSecure: Boolean,
    progress: Int,
    onNavigate: (String) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit
) {
    var editable by remember(text) { mutableStateOf(text) }
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
        ) {
            Icon(
                if (isSecure) Icons.Filled.Lock else Icons.Filled.WarningAmber,
                contentDescription = if (isSecure) "Secure" else "Not secure",
                tint = if (isSecure) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            OutlinedTextField(
                value = editable,
                onValueChange = { editable = it },
                singleLine = true,
                modifier = Modifier.weight(1f),
                placeholder = { Text("Search or type URL") },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    imeAction = androidx.compose.ui.text.input.ImeAction.Go
                ),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                    onGo = {
                        onNavigate(editable)
                        editable = ""
                    }
                )
            )
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
            IconButton(onClick = onForward) { Icon(Icons.Filled.ArrowForward, contentDescription = "Forward") }
            IconButton(onClick = onRefresh) { Icon(Icons.Filled.Refresh, contentDescription = "Reload") }
        }
        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
            )
        }
    }
}

@Composable
private fun ActiveWebView(
    viewModel: BrowserViewModel,
    spaceId: Long,
    tabId: Long,
    url: String,
    ua: String?,
    stateBlob: ByteArray?
) {
    AndroidView(
        factory = { ctx ->
            val parent = FrameLayout(ctx)
            val webView = com.spacedeck.app.session.WebViewFactory.create(
                ctx, viewModel, spaceId, tabId, url, ua, stateBlob
            )
            parent.addView(
                webView, FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            parent
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun EmptyTabsHint(onNew: () -> Unit) {
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("No tabs in this Space yet", style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(8.dp))
        Button(onClick = onNew) { Text("Open first tab") }
    }
}

@Composable
private fun BottomBar(
    onHome: () -> Unit,
    onSwitcher: () -> Unit,
    onBookmarks: () -> Unit,
    onDevTools: () -> Unit,
    onDesktopToggle: () -> Unit,
    desktopMode: Boolean
) {
    NavigationBar {
        NavigationBarItem(
            selected = false,
            icon = { Icon(Icons.Filled.Home, contentDescription = "Spaces") },
            label = { Text("Spaces") },
            onClick = onHome
        )
        NavigationBarItem(
            selected = false,
            icon = { Icon(Icons.Filled.Tab, contentDescription = "Tabs") },
            label = { Text("Tabs") },
            onClick = onSwitcher
        )
        NavigationBarItem(
            selected = false,
            icon = { Icon(Icons.Filled.Bookmark, contentDescription = "Bookmark") },
            label = { Text("Save") },
            onClick = onBookmarks
        )
        NavigationBarItem(
            selected = desktopMode,
            icon = {
                Icon(
                    if (desktopMode) Icons.Filled.DesktopWindows else Icons.Filled.Smartphone,
                    contentDescription = "Desktop mode"
                )
            },
            label = { Text(if (desktopMode) "Desktop" else "Mobile") },
            onClick = onDesktopToggle
        )
        NavigationBarItem(
            selected = false,
            icon = { Icon(Icons.Filled.BugReport, contentDescription = "DevTools") },
            label = { Text("DevTools") },
            onClick = onDevTools
        )
    }
}
