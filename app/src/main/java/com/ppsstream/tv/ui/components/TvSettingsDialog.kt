package com.ppsstream.tv.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ppsstream.tv.model.TvSourceConfig
import kotlinx.serialization.json.Json

@Composable
fun TvSettingsDialog(
    currentConfig: TvSourceConfig,
    onDismiss: () -> Unit,
    onPickLocalFile: () -> Unit,
    onSaveAndSync: (url: String, defaultCategory: String) -> Unit
) {
    var url by remember(currentConfig.playlistUrl) { mutableStateOf(currentConfig.playlistUrl) }
    var category by remember(currentConfig.defaultCategory) { mutableStateOf(currentConfig.defaultCategory) }
    var qrPayloadInput by remember { mutableStateOf("") }
    val categories = listOf("All", "Telugu", "Hindi", "English", "Cartoon")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("TV Settings & Source Setup") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Playlist URL (.m3u / .m3u8)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = qrPayloadInput,
                    onValueChange = { raw ->
                        qrPayloadInput = raw
                        val trimmed = raw.trim()
                        if (trimmed.startsWith("http")) {
                            url = trimmed
                        } else {
                            runCatching {
                                val decoded = Json { ignoreUnknownKeys = true }
                                    .decodeFromString<TvSourceConfig>(trimmed)
                                if (decoded.playlistUrl.isNotBlank()) {
                                    url = decoded.playlistUrl
                                    category = decoded.defaultCategory
                                }
                            }
                        }
                    },
                    label = { Text("Paste Scanned QR Link / JSON") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.take(3).forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                TextButton(onClick = onPickLocalFile) {
                    Text("Pick Local .m3u File")
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSaveAndSync(url.trim(), category) }, enabled = url.isNotBlank()) {
                Text("Save & Sync")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
