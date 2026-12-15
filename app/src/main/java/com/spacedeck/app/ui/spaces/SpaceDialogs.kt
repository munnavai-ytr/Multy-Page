package com.spacedeck.app.ui.spaces

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.spacedeck.app.data.db.SpaceEntity
import com.spacedeck.app.ui.theme.SpacePalette
import com.spacedeck.app.ui.theme.SpaceIcons

/** Create-Space dialog: name, color, icon. */
@Composable
fun SpaceCreateDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, colorArgb: Long, icon: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var colorIdx by remember { mutableIntStateOf(0) }
    var iconIdx by remember { mutableIntStateOf(0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Space") },
        text = {
            Column {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("Name") }, singleLine = true
                )
                Spacer(Modifier.height(12.dp))
                Text("Color")
                LazyVerticalGrid(columns = GridCells.Fixed(6), modifier = Modifier.height(80.dp)) {
                    items(SpacePalette.size) { i ->
                        val c = SpacePalette[i]
                        Box(
                            Modifier
                                .padding(4.dp)
                                .size(32.dp)
                                .background(if (i == colorIdx) MaterialTheme.colorScheme.primary else Color(c.toArgb().toInt()), CircleShape)
                                .clickable { colorIdx = i }
                        )
                    }
                }
                Text("Icon")
                LazyVerticalGrid(columns = GridCells.Fixed(6), modifier = Modifier.height(80.dp)) {
                    items(SpaceIcons.size) { i ->
                        Text(
                            SpaceIcons[i],
                            modifier = Modifier
                                .padding(4.dp)
                                .clickable { iconIdx = i },
                            fontSize = androidx.compose.ui.unit.TextUnit(24f, androidx.compose.ui.unit.TextUnitType.Sp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onCreate(name.trim(), SpacePalette[colorIdx].toArgb().toLong(), SpaceIcons[iconIdx]) },
                enabled = name.isNotBlank()
            ) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** Long-press sheet: rename, recolor, delete, pin shortcut. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpaceEditSheet(
    space: SpaceEntity,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit,
    onRecolor: (Long) -> Unit,
    onDelete: () -> Unit,
    onPinShortcut: () -> Unit
) {
    var renameValue by remember { mutableStateOf(space.name) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(16.dp)) {
            Text("Edit Space", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = renameValue, onValueChange = { renameValue = it },
                label = { Text("Name") }, singleLine = true
            )
            Spacer(Modifier.height(12.dp))
            Text("Color")
            LazyVerticalGrid(columns = GridCells.Fixed(6), modifier = Modifier.height(60.dp)) {
                items(SpacePalette.size) { i ->
                    val c = SpacePalette[i]
                    Box(
                        Modifier
                            .padding(4.dp)
                            .size(28.dp)
                            .background(
                                if (space.colorArgb.toInt() == c.toArgb()) MaterialTheme.colorScheme.primary
                                else Color(c.toArgb()),
                                CircleShape
                            )
                            .clickable { onRecolor(c.toArgb().toLong()) }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onRename(renameValue) }, enabled = renameValue.isNotBlank()) {
                    Text("Save")
                }
                OutlinedButton(onClick = onPinShortcut) { Text("Pin shortcut") }
                TextButton(onClick = onDelete, colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )) { Text("Delete") }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
