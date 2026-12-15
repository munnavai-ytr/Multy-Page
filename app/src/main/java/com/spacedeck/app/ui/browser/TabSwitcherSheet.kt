package com.spacedeck.app.ui.browser

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp

/**
 * Tab switcher: grid with thumbnails (Room-stored PNG paths via SessionManager thumbs).
 * Thumbnail images are loaded with a tiny built-in File bitmap loader — no external
 * image-loading library, keeping the APK small (coil removed).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabSwitcherSheet(
    state: BrowserUiState,
    onSelect: (Long) -> Unit,
    onClose: (Long) -> Unit,
    onNew: () -> Unit,
    onMove: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Tabs", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onNew) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("New tab")
                }
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
            ) {
                items(state.tabs, key = { it.tabId }) { tab ->
                    Card(
                        onClick = { onSelect(tab.tabId) },
                        modifier = Modifier.aspectRatio(0.75f)
                    ) {
                        Column {
                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                val thumb = remember(tab.thumbnailPath) {
                                    tab.thumbnailPath?.let { path ->
                                        runCatching {
                                            val opts = android.graphics.BitmapFactory.Options()
                                            opts.inSampleSize = 2
                                            android.graphics.BitmapFactory.decodeFile(path, opts)
                                        }.getOrNull()
                                    }
                                }
                                if (thumb != null) {
                                    androidx.compose.foundation.Image(
                                        bitmap = thumb.asImageBitmap(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.fillMaxSize()
                                    ) {}
                                }
                                IconButton(
                                    onClick = { onClose(tab.tabId) },
                                    modifier = Modifier.align(Alignment.TopEnd).size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Close tab",
                                        Modifier.size(14.dp)
                                    )
                                }
                            }
                            Text(
                                tab.title.ifBlank { tab.url.take(30) },
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                modifier = Modifier.padding(6.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
