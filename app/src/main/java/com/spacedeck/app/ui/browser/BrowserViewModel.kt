package com.spacedeck.app.ui.browser

import android.app.Application
import android.content.Intent
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spacedeck.app.data.SpaceRepository
import com.spacedeck.app.data.db.SpaceEntity
import com.spacedeck.app.data.db.TabEntity
import com.spacedeck.app.data.settings.AppSettings
import com.spacedeck.app.data.settings.SettingsRepository
import com.spacedeck.app.session.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BrowserUiState(
    val space: SpaceEntity? = null,
    val tabs: List<TabEntity> = emptyList(),
    val bookmarks: List<com.spacedeck.app.data.db.BookmarkEntity> = emptyList(),
    val history: List<com.spacedeck.app.data.db.HistoryEntity> = emptyList(),
    val activeTabId: Long = -1,
    val addressText: String = "",
    val progress: Int = 0,
    val isSecure: Boolean = false,
    val desktopMode: Boolean = false,
    val showTabSwitcher: Boolean = false,
    val showDevTools: Boolean = false,
    val multiProfileSupported: Boolean = true,
    val console: List<LogLine> = emptyList(),
    val network: List<NetLine> = emptyList(),
    val userscripts: List<com.spacedeck.app.data.db.UserscriptEntity> = emptyList()
)

@HiltViewModel
class BrowserViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repo: SpaceRepository,
    private val sessions: SessionManager,
    private val settingsRepo: SettingsRepository,
    private val downloads: DownloadBridge,
    private val profileApi: ProfileApi,
    val profileApiPublic: ProfileApi = profileApi,
    application: Application
) : ViewModel() {

    val spaceId: Long = savedStateHandle.get<String>("spaceId")?.toLongOrNull() ?: 0L

    private val activeTabId = MutableStateFlow(-1L)
    private val address = MutableStateFlow("")
    private val progress = MutableStateFlow(0)
    private val desktopMode = MutableStateFlow(false)
    private val showSwitcher = MutableStateFlow(false)
    private val showDevTools = MutableStateFlow(false)
    val console = MutableStateFlow<List<LogLine>>(emptyList())
    val network = MutableStateFlow<List<NetLine>>(emptyList())

    val settings: StateFlow<AppSettings> = settingsRepo.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val uiState: StateFlow<BrowserUiState> = combine(
        repo.observeSpaces(), repo.observeTabs(spaceId),
        repo.observeBookmarks(spaceId), repo.observeHistory(spaceId),
        repo.observeUserscripts(spaceId)
    ) { spaces, tabs, bookmarks, history, scripts ->
        combineParts(spaces.firstOrNull { it.id == spaceId }, tabs, bookmarks, history, scripts)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BrowserUiState())

    private fun combineParts(
        space: SpaceEntity?, tabs: List<TabEntity>,
        bookmarks: List<com.spacedeck.app.data.db.BookmarkEntity>,
        history: List<com.spacedeck.app.data.db.HistoryEntity>,
        scripts: List<com.spacedeck.app.data.db.UserscriptEntity>
    ): BrowserUiState {
        val active = tabs.firstOrNull { it.tabId == activeTabId.value } ?: tabs.firstOrNull()
        if (active != null && activeTabId.value != active.tabId) activeTabId.value = active.tabId
        return BrowserUiState(
            space = space,
            tabs = tabs,
            bookmarks = bookmarks,
            history = history,
            activeTabId = active?.tabId ?: -1,
            addressText = address.value.ifBlank { active?.url ?: "" },
            progress = progress.value,
            isSecure = active?.url?.let { UrlParser.securityLevel(it) == UrlParser.SecurityLevel.SECURE } ?: false,
            desktopMode = active?.desktopMode ?: false,
            showTabSwitcher = showSwitcher.value,
            showDevTools = showDevTools.value,
            multiProfileSupported = sessions.multiProfileSupported.value,
            console = console.value,
            network = network.value,
            userscripts = scripts
        )
    }    /** The events bridge used by the WebView host composable. */
    val events = object : DeckTabEvents {
        override fun onProgress(spaceId: Long, tabId: Long, p: Int) {
            if (tabId == activeTabId.value) progress.value = p
        }
        override fun onPageStarted(spaceId: Long, tabId: Long, url: String) {
            if (tabId == activeTabId.value) address.value = url
        }
        override fun onPageFinished(spaceId: Long, tabId: Long, url: String, title: String?) {
            if (tabId == activeTabId.value) {
                address.value = url
                progress.value = 100
            }
            runUserscriptsAtEnd(tabId, url)
        }
        override fun onTitle(spaceId: Long, tabId: Long, title: String) {}
        override fun onNewTab(spaceId: Long, url: String) {
            viewModelScope.launch { newTab(url) }
        }
        override fun onRenderGone(spaceId: Long, tabId: Long) {
            // Recreate the tab without crashing the app.
            viewModelScope.launch {
                val tab = repo.getTab(spaceId, tabId) ?: return@launch
                sessions.freeze(spaceId, tabId)
                val fresh = tab.copy(stateBlob = null)
                repo.upsertTab(fresh)
                activeTabId.value = tabId
            }
        }
        override fun onConsole(spaceId: Long, tabId: Long, level: String, message: String, line: Int, source: String?) {
            console.value = (console.value + LogLine(level, message, line, source)).takeLast(300)
        }
        override fun onNetwork(spaceId: Long, tabId: Long, url: String, method: String, status: Int, type: String) {
            network.value = (network.value + NetLine(url, method, status, type)).takeLast(200)
        }
        override fun onFullscreen(spaceId: Long, tabId: Long, entering: Boolean) {}
        override fun onReceivedError(spaceId: Long, tabId: Long, failingUrl: String) {
            console.value = (console.value + LogLine("ERROR", "Failed to load $failingUrl", 0, failingUrl)).takeLast(300)
        }
    }

    fun newTab(url: String = "about:blank") {
        viewModelScope.launch {
            val settingsNow = settings.value
            val tab = repo.newTab(spaceId, if (url == "about:blank") settingsNow.homeUrl else url)
            activeTabId.value = tab.tabId
        }
    }

    fun closeTab(tabId: Long) {
        sessions.closeTab(spaceId, tabId)
        viewModelScope.launch {
            val remaining = repo.getTabs(spaceId)
            if (activeTabId.value == tabId) {
                activeTabId.value = remaining.lastOrNull()?.tabId ?: -1
            }
        }
    }

    fun setActiveTab(tabId: Long) {
        activeTabId.value = tabId
        sessions.resume(spaceId, tabId)
        viewModelScope.launch {
            repo.getTab(spaceId, tabId)?.let { address.value = it.url }
        }
    }

    fun toggleSwitcher(show: Boolean) { showSwitcher.value = show }
    fun toggleDevTools(show: Boolean) { showDevTools.value = show }

    fun moveTab(from: Int, to: Int) = viewModelScope.launch { repo.moveTab(spaceId, from, to) }

    fun navigate(input: String) {
        val url = UrlParser.normalize(input)
        val active = activeTabId.value
        viewModelScope.launch {
            val tab = repo.getTab(spaceId, active) ?: newTabSilent(url).also { return@launch }
            repo.updatePage(spaceId, tab.tabId, tab.title, url)
        }
        pendingLoad.value = url to active
    }

    private val pendingLoad = MutableStateFlow<Pair<String, Long>?>(null)
    fun consumePendingLoad(): Pair<String, Long>? = pendingLoad.value.also { pendingLoad.value = null }

    private suspend fun newTabSilent(url: String): TabEntity = repo.newTab(spaceId, url)

    fun goBack(): Boolean = WebViewRegistry.back(spaceId, activeTabId.value)
    fun goForward(): Boolean = WebViewRegistry.forward(spaceId, activeTabId.value)
    fun reload() = WebViewRegistry.reload(spaceId, activeTabId.value)

    fun toggleDesktopMode() {
        viewModelScope.launch {
            val tab = repo.getTab(spaceId, activeTabId.value) ?: return@launch
            val newValue = !tab.desktopMode
            repo.setDesktopMode(spaceId, tab.tabId, newValue)
            val ua = if (newValue) UserAgents.DESKTOP else null
            WebViewRegistry.applyUa(spaceId, tab.tabId, ua, reloadAfter = true)
        }
    }

    fun addBookmark() {
        viewModelScope.launch {
            val tab = repo.getTab(spaceId, activeTabId.value) ?: return@launch
            repo.addBookmark(spaceId, tab.title.ifBlank { tab.url }, tab.url)
        }
    }

    fun pinActiveTab() {
        viewModelScope.launch {
            val tab = repo.getTab(spaceId, activeTabId.value) ?: return@launch
            repo.setPinned(spaceId, tab.tabId, !tab.isPinned)
        }
    }

    fun clearConsole() { console.value = emptyList() }
    fun clearNetwork() { network.value = emptyList() }

    fun updateUserscript(script: com.spacedeck.app.data.db.UserscriptEntity) {
        viewModelScope.launch { repo.upsertUserscript(script) }
    }

    fun runUserscriptsAtEnd(tabId: Long, url: String) {
        viewModelScope.launch {
            val scripts = repo.getEnabledUserscripts(spaceId)
            WebViewRegistry.runEndScripts(spaceId, tabId, scripts, url)
        }
    }

    fun attachDownloads(webView: android.webkit.WebView) = downloads.attach(webView)

    /** Client factory for WebViewFactory (profile wiring happens there). */
    fun makeWebViewClient(): android.webkit.WebViewClient =
        DeckWebViewClient(spaceId, activeTabId.value, repo, sessions, events)

    fun makeChromeClient(): android.webkit.WebChromeClient =
        DeckChromeClient(spaceId, activeTabId.value, events)
}
