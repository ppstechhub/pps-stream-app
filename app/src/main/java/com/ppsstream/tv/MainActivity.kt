package com.ppsstream.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ppsstream.tv.data.AppRepository
import com.ppsstream.tv.model.Channel
import com.ppsstream.tv.model.TvSourceConfig
import com.ppsstream.tv.ui.components.*
import com.ppsstream.tv.ui.screens.*
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                PpsStreamApp()
            }
        }
    }
}

@Composable
private fun PpsStreamApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { AppRepository(context.applicationContext) }

    val sourceConfig by repo.sourceConfigFlow.collectAsState(initial = TvSourceConfig())
    val recentApps by repo.recentStreamingAppsFlow.collectAsState(initial = emptyList())
    val allApps by repo.allStreamingAppsFlow.collectAsState(initial = emptyList())

    var selectedNav by remember { mutableStateOf(NavDestination.HOME) }
    var channels by remember { mutableStateOf<List<Channel>>(emptyList()) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isFullScreen by remember { mutableStateOf(false) }

    var showTvSettings by remember { mutableStateOf(false) }
    var showAddApp by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        channels = repo.loadCachedChannels()
    }

    val localFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (text.isNotBlank()) {
                    channels = repo.saveLocalPlaylist(text, sourceConfig.defaultCategory)
                    statusMessage = "Loaded ${channels.size} channels from local file"
                    showTvSettings = false
                    selectedNav = NavDestination.LIVE_TV
                }
            }
        }
    }

    TvAppShell(
        selected = selectedNav,
        onSelect = { selectedNav = it },
        isFullScreen = isFullScreen
    ) {
        when (selectedNav) {
            NavDestination.HOME -> HomeScreen(
                sourceConfig = sourceConfig,
                channelCount = channels.size,
                recentApps = recentApps,
                allApps = allApps,
                onOpenLiveTv = {
                    if (sourceConfig.isConfigured || channels.isNotEmpty()) selectedNav = NavDestination.LIVE_TV
                    else showTvSettings = true
                },
                onOpenTvSettings = { showTvSettings = true },
                onOpenAddApp = { showAddApp = true },
                onLaunchApp = { app ->
                    scope.launch { repo.markAppOpened(app.id) }
                    launchStreamingApp(context, app)
                }
            )

            NavDestination.SEARCH -> SearchScreen(
                channels = channels,
                apps = allApps,
                onSelectChannel = { selectedNav = NavDestination.LIVE_TV },
                onLaunchApp = { app ->
                    scope.launch { repo.markAppOpened(app.id) }
                    launchStreamingApp(context, app)
                }
            )

            NavDestination.LIVE_TV -> LiveTvPanel(
                channels = channels,
                initialCategory = sourceConfig.defaultCategory,
                isFullScreen = isFullScreen,
                onToggleFullScreen = { isFullScreen = it },
                onOpenTvSettings = { showTvSettings = true },
                statusMessage = statusMessage
            )

            NavDestination.APPS -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("All Streaming Apps", style = MaterialTheme.typography.titleLarge)
                        Button(onClick = { showAddApp = true }) { Text("Add App") }
                    }
                }
                items(allApps) { app ->
                    ListItem(
                        headlineContent = { Text(app.name) },
                        supportingContent = { Text(app.packageName ?: app.launchUrl.orEmpty()) },
                        modifier = Modifier.clickable {
                            scope.launch { repo.markAppOpened(app.id) }
                            launchStreamingApp(context, app)
                        }
                    )
                }
            }

            NavDestination.SETTINGS -> Column(modifier = Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("TV Settings", style = MaterialTheme.typography.headlineSmall)
                Text("Configured: ${sourceConfig.isConfigured} • Cached Channels: ${channels.size}")
                Button(onClick = { showTvSettings = true }) { Text("Configure Playlist / QR Link") }
            }
        }
    }

    if (showTvSettings) {
        TvSettingsDialog(
            currentConfig = sourceConfig,
            onDismiss = { showTvSettings = false },
            onPickLocalFile = { localFilePicker.launch("*/*") },
            onSaveAndSync = { url, cat ->
                scope.launch {
                    repo.saveSourceConfig(url, cat)
                    repo.fetchAndCachePlaylist(url).onSuccess { parsed ->
                        channels = parsed
                        statusMessage = "Synced ${parsed.size} channels"
                    }.onFailure {
                        statusMessage = "Sync failed; using cached list"
                    }
                    showTvSettings = false
                    selectedNav = NavDestination.LIVE_TV
                }
            }
        )
    }

    if (showAddApp) {
        AddStreamingAppDialog(
            onDismiss = { showAddApp = false },
            onSave = { name, pkg, url ->
                scope.launch {
                    repo.addStreamingApp(name, pkg, url)
                    showAddApp = false
                }
            }
        )
    }
}
