package com.ppsstream.tv.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ppsstream.tv.model.CustomWatchlist
import com.ppsstream.tv.model.SourceEntry

@Composable
fun TvSettingsManagerDialog(
    sources: List<SourceEntry>,
    customWatchlists: List<CustomWatchlist> = emptyList(),
    onDismiss: () -> Unit,
    onAddSource: (name: String, url: String, targetLanguage: String, userAgent: String?) -> Unit,
    onEditSource: (entry: SourceEntry) -> Unit,
    onDeleteSource: (sourceId: String) -> Unit,
    onPickLocalFile: (name: String, targetLanguage: String, userAgent: String?) -> Unit,
    onSyncAll: () -> Unit
) {
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<SourceEntry?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0F172A),
        titleContentColor = Color(0xFFF8FAFC),
        textContentColor = Color(0xFFE2E8F0),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("TV Settings", maxLines = 1, softWrap = false)
                TextButton(onClick = onSyncAll) {
                    Icon(Icons.Default.Refresh, contentDescription = "Sync All", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Sync All", maxLines = 1, softWrap = false)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Configured Sources (${sources.size})",
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1
                    )
                    FilledTonalButton(onClick = { editing = null; showForm = true }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Source", maxLines = 1, softWrap = false)
                    }
                }

                if (sources.isEmpty()) {
                    Text(
                        text = "No playlist sources added yet. Tap Add Source to configure a master or language-specific .m3u link.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(sources, key = { it.id }) { src ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B), contentColor = Color(0xFFF8FAFC)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = src.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "List: ${src.targetLanguage}${if (src.isLocal) " • Local file" else ""}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1
                                        )
                                    }
                                    IconButton(onClick = { editing = src; showForm = true }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit Source")
                                    }
                                    IconButton(onClick = { onDeleteSource(src.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete Source")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done", maxLines = 1) }
        }
    )

    if (showForm) {
        SourceFormDialog(
            existing = editing,
            onDismiss = { showForm = false; editing = null },
            onSave = { name, url, lang, ua ->
                if (editing != null) {
                    onEditSource(editing!!.copy(name = name, url = url, targetLanguage = lang, userAgent = ua))
                } else {
                    onAddSource(name, url, lang, ua)
                }
                showForm = false
                editing = null
            },
            customWatchlists = customWatchlists,
            onPickLocal = { name, lang, ua ->
                onPickLocalFile(name, lang, ua)
                showForm = false
                editing = null
            }
        )
    }
}

@Composable
private fun SourceFormDialog(
    existing: SourceEntry?,
    customWatchlists: List<CustomWatchlist> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (name: String, url: String, targetLanguage: String, userAgent: String?) -> Unit,
    onPickLocal: (name: String, targetLanguage: String, userAgent: String?) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var url by remember(existing) { mutableStateOf(if (existing?.isLocal == true) "" else existing?.url.orEmpty()) }
    var language by remember(existing) { mutableStateOf(existing?.targetLanguage ?: "All") }
    var userAgent by remember(existing) { mutableStateOf(existing?.userAgent.orEmpty()) }
    val focusManager = LocalFocusManager.current
    val languages = (listOf("Auto", "Telugu", "Hindi", "English", "Kids", "Sports", "News", "Movies", "Infotainment", "Documentary", "All") + customWatchlists.map { it.name.trim() }.filter { it.isNotBlank() }).distinct()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0F172A),
        titleContentColor = Color(0xFFF8FAFC),
        textContentColor = Color(0xFFE2E8F0),
        containerColor = Color(0xFF0F172A),
        titleContentColor = Color(0xFFF8FAFC),
        textContentColor = Color(0xFFE2E8F0),
        title = { Text(if (existing == null) "Add Source Link" else "Edit Source Link", color = Color(0xFFF8FAFC)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Source Name *") },
                    placeholder = { Text("e.g., India Master or Telugu FTA") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) },
                        onDone = { focusManager.moveFocus(FocusDirection.Down) }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Playlist URL (.m3u / .m3u8)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) },
                        onDone = { focusManager.moveFocus(FocusDirection.Down) }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = userAgent,
                    onValueChange = { userAgent = it },
                    label = { Text("User-Agent Header (Optional)") },
                    placeholder = { Text("e.g., VLC/3.0.20 or Mozilla/5.0") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.clearFocus() },
                        onDone = { focusManager.clearFocus() }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Assign to List:", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(languages) { lang ->
                        FilterChip(
                            selected = language == lang,
                            onClick = { language = lang },
                            label = { Text(lang, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                if (existing == null) {
                    TextButton(
                        onClick = {
                            onPickLocal(
                                name.ifBlank { "$language Local" },
                                language,
                                userAgent.trim().ifBlank { null }
                            )
                        }
                    ) {
                        Text("Pick Local .m3u File Instead", maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name.trim().ifBlank { "$language Source" },
                        url.trim(),
                        language,
                        userAgent.trim().ifBlank { null }
                    )
                },
                enabled = (url.trim().startsWith("http://", true) || url.trim().startsWith("https://", true)) || existing?.isLocal == true
            ) {
                Text("Save", maxLines = 1)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", maxLines = 1) }
        }
    )
}
