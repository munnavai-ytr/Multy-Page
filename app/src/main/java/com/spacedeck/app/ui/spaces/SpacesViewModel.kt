package com.spacedeck.app.ui.spaces

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spacedeck.app.data.SpaceRepository
import com.spacedeck.app.data.db.SpaceEntity
import com.spacedeck.app.session.SessionManager
import com.spacedeck.app.session.ShortcutBridge
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val spaces: List<SpaceRepository.SpaceWithCount> = emptyList(),
    val runningSpaceIds: Set<Long> = emptySet(),
    val multiProfileSupported: Boolean = true
)

@HiltViewModel
class SpacesViewModel @Inject constructor(
    private val repo: SpaceRepository,
    private val sessions: SessionManager,
    private val shortcuts: ShortcutBridge
) : ViewModel() {

    private val running = MutableStateFlow<Set<Long>>(emptySet())

    val uiState: StateFlow<HomeUiState> = combine(
        repo.observeSpacesWithCounts(), running, sessions.multiProfileSupported
    ) { spaces, run, supported ->
        HomeUiState(spaces, run, supported)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    init {
        // Mark Spaces with any live WebView as "running"; frozen Spaces show a snowflake.
        running.value = sessions.liveKeys.map { it.spaceId }.toSet()
    }

    fun createSpace(name: String, colorArgb: Long, iconEmoji: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = runCatching { repo.createSpace(name, colorArgb, iconEmoji) }.isSuccess
            onDone(ok)
        }
    }

    fun deleteSpace(id: Long) {
        sessions.deleteSpace(id)
    }

    fun renameSpace(id: Long, name: String) = viewModelScope.launch { repo.renameSpace(id, name) }

    fun recolorSpace(id: Long, color: Long) = viewModelScope.launch { repo.recolorSpace(id, color) }

    fun moveSpace(id: Long, from: Int, to: Int) =
        viewModelScope.launch { repo.moveSpace(id, from, to) }

    fun pinShortcut(space: SpaceEntity) = shortcuts.pinSpace(space)
}
