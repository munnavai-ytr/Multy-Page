package com.spacedeck.app.ui.spaces

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Icecream
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spacedeck.app.R
import com.spacedeck.app.data.SpaceRepository
import com.spacedeck.app.data.db.SpaceEntity
import com.spacedeck.app.ui.theme.SpacePalette
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.runtime.collectAsState

/**
 * Home screen: grid of Spaces with color + icon + tab count + running/frozen indicator.
 * Long-press opens the per-Space sheet (rename/recolor/icon/delete/pin-shortcut).
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SpacesHomeScreen(
    viewModel: SpacesViewModel = hiltViewModel(),
    onOpenSpace: (Long) -> Unit,
    onOpenSettings: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    var editTarget by remember { mutableStateOf<SpaceEntity?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var moveTarget by remember { mutableStateOf<SpaceRepository.SpaceWithCount?>(null) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreate = true }) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.new_space))
            }
        },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings))
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding)) {
            if (!state.multiProfileSupported) {
                MultiProfileWarning()
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 150.dp),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(state.spaces, key = { it.space.id }) { item ->
                    SpaceTile(
                        item = item,
                        running = item.space.id in state.runningSpaceIds,
                        onClick = { onOpenSpace(item.space.id) },
                        onLongClick = { editTarget = item.space },
                        onMoveRequest = { moveTarget = item }
                    )
                }
            }
        }
    }

    if (showCreate) {
        SpaceCreateDialog(
            onDismiss = { showCreate = false },
            onCreate = { name, color, icon ->
                viewModel.createSpace(name, color, icon) { ok -> }
                showCreate = false
            }
        )
    }

    editTarget?.let { space ->
        SpaceEditSheet(
            space = space,
            onDismiss = { editTarget = null },
            onRename = { viewModel.renameSpace(space.id, it); editTarget = null },
            onRecolor = { viewModel.recolorSpace(space.id, it) },
            onDelete = {
                viewModel.deleteSpace(space.id)
                editTarget = null
            },
            onPinShortcut = { viewModel.pinShortcut(space); editTarget = null }
        )
    }
}

@Composable
fun MultiProfileWarning() {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Warning, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.multi_profile_unsupported), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SpaceTile(
    item: SpaceRepository.SpaceWithCount,
    running: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMoveRequest: () -> Unit
) {
    Card(
        modifier = Modifier
            .aspectRatio(1f)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        colors = CardDefaults.cardColors(
            containerColor = Color(item.space.colorArgb.toInt())
        )
    ) {
        Box(Modifier.fillMaxSize().padding(12.dp)) {
            Text(
                item.space.iconEmoji,
                fontSize = 28.sp,
                modifier = Modifier.align(Alignment.TopStart)
            )
            if (running) {
                Icon(
                    Icons.Filled.Autorenew,
                    contentDescription = stringResource(R.string.space_running),
                    modifier = Modifier.align(Alignment.TopEnd).size(18.dp),
                    tint = Color.White.copy(alpha = 0.85f)
                )
            } else {
                Icon(
                    Icons.Filled.Icecream,
                    contentDescription = stringResource(R.string.space_frozen),
                    modifier = Modifier.align(Alignment.TopEnd).size(18.dp),
                    tint = Color.White.copy(alpha = 0.85f)
                )
            }
            Column(Modifier.align(Alignment.BottomStart)) {
                Text(
                    item.space.name,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1
                )
                Text(
                    stringResource(R.string.tab_count, item.tabCount),
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
