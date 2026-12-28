package com.ppsstream.tv

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ppsstream.tv.data.AppRepository
import com.ppsstream.tv.model.Channel
import com.ppsstream.tv.model.SourceEntry
import com.ppsstream.tv.model.TvSourceConfig
import com.ppsstream.tv.ui.components.*
import com.ppsstream.tv.ui.components.PpsStreamDarkColorScheme
import com.ppsstream.tv.ui.screens.FullScreenRemoteController
import com.ppsstream.tv.ui.screens.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var fullScreenController: FullScreenRemoteController? = null
    private var onAppBackground: (() -> Unit)? = null

    fun registerFullScreenController(controller: FullScreenRemoteController?) {
        fullScreenController = controller
    }

    fun registerBackgroundPause(callback: (() -> Unit)?) {
        onAppBackground = callback
    }

    override fun onStop() {
        super.onStop()
        onAppBackground?.invoke()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val ctrl = fullScreenController
        if (ctrl != null && ctrl.isFullScreen) {
            val isRepeat = (event?.repeatCount ?: 0) > 0
            when (keyCode) {
                KeyEvent.KEYCODE_BACK -> {
                    if (!isRepeat) {
                        ctrl.onBackPressed()
                    }
                    return true
                }
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                    if (!ctrl.isOverlayVisible) {
                        if (!isRepeat) ctrl.showOverlay()
                        return true
                    }
                }
                KeyEvent.KEYCODE_DPAD_UP -> {
                    if (!ctrl.isOverlayVisible) {
                        ctrl.nextChannel()
                        return true
                    }
                }
                KeyEvent.KEYCODE_DPAD_DOWN -> {
                    if (!ctrl.isOverlayVisible) {
                        ctrl.prevChannel()
                        return true
                    }
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        val ctrl = fullScreenController
        if (ctrl != null && ctrl.isFullScreen) {
            when (keyCode) {
                KeyEvent.KEYCODE_BACK,
                KeyEvent.KEYCODE_DPAD_UP,
                KeyEvent.KEYCODE_DPAD_DOWN -> return true
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                    if (!ctrl.isOverlayVisible) return true
                }
            }
        }
        return super.onKeyUp(keyCode, event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val crashFile = java.io.File(filesDir, "last_crash.txt")
                crashFile.writeText(android.util.Log.getStackTraceString(throwable))
            }
            defaultHandler?.uncaughtException(thread, throwable)
        }
        setContent {
            MaterialTheme(colorScheme = PpsStreamDarkColorScheme) {
                PpsStreamApp(onRegisterController = { registerFullScreenController(it) }, onRegisterBackgroundPause = { registerBackgroundPause(it) })
            }
        }
    }
}



@Composable
private fun PpsStreamApp(
    onRegisterController: (FullScreenRemoteController?) -> Unit = {},
    onRegisterBackgroundPause: ((() -> Unit)?) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { AppRepository(context.applicationContext) }

    val sourceConfig by repo.sourceConfigFlow.collectAsState(initial = TvSourceConfig())
    val recentApps by repo.recentStreamingAppsFlow.collectAsState(initial = emptyList())
    val allApps by repo.allStreamingAppsFlow.collectAsState(initial = emptyList())

    var selectedNav by remember { mutableStateOf(NavDestination.HOME) }
    var selectedCategory by remember { mutableStateOf("All") }
    var lastPlayingStreamUrl by remember { mutableStateOf<String?>(null) }

    var channels by remember { mutableStateOf<List<Channel>>(emptyList()) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isInitializing by remember { mutableStateOf(true) }
    var isSyncingSources by remember { mutableStateOf(false) }
    var hasAppliedStartupPrefs by remember { mutableStateOf(false) }
    var isFullScreen by remember { mutableStateOf(false) }

    var showTvSettings by remember { mutableStateOf(false) }
    var showAddApp by remember { mutableStateOf(false) }
    var remoteController by remember { mutableStateOf<FullScreenRemoteController?>(null) }
    var pauseSignal by remember { mutableIntStateOf(0) }
    var isScanningStreams by remember { mutableStateOf(false) }
    var pendingLocalName by remember { mutableStateOf("Local Playlist") }
    var pendingLocalLang by remember { mutableStateOf("All") }
    var pendingLocalUa by remember { mutableStateOf<String?>(null) }

    DisposableEffect(remoteController) {
        onRegisterController(remoteController)
        onDispose { onRegisterController(null) }
    }

    DisposableEffect(Unit) {
        onRegisterBackgroundPause { pauseSignal++ }
        onDispose { onRegisterBackgroundPause(null) }
    }

    BackHandler(enabled = selectedNav == NavDestination.LIVE_TV && isFullScreen) {
        remoteController?.onBackPressed() ?: run { isFullScreen = false }
    }

    LaunchedEffect(Unit) {
        isInitializing = true
        val persisted = repo.sourceConfigFlow.first()
        selectedCategory = persisted.defaultCategory.ifBlank { "All" }
        when (persisted.defaultLaunchPage) {
            "LIVE_TV" -> {
                selectedNav = NavDestination.LIVE_TV
                isFullScreen = false
            }
            "LIVE_TV_FULLSCREEN" -> {
                selectedNav = NavDestination.LIVE_TV
                isFullScreen = true
            }
            "APPS" -> selectedNav = NavDestination.APPS
            "SEARCH" -> selectedNav = NavDestination.SEARCH
            "SETTINGS" -> selectedNav = NavDestination.SETTINGS
            else -> selectedNav = NavDestination.HOME
        }
        if (persisted.sources.isNotEmpty()) {
            channels = repo.loadCachedMergedChannels(persisted.sources, persisted.deadStreamUrls.toSet())
        }
        hasAppliedStartupPrefs = true
        isInitializing = false
        if (persisted.sources.isNotEmpty() && (channels.isEmpty() || repo.hasMissingCache(persisted.sources))) {
            isSyncingSources = true
            statusMessage = "Syncing default playlist channels..."
            val (merged, ok) = repo.syncAllSources(persisted.sources)
            repo.markSourceSyncedOnce(persisted.sources)
            channels = merged
            isSyncingSources = false
            statusMessage = "Synced $ok/${persisted.sources.size} sources (${merged.size} channels)"
        }
    }

    LaunchedEffect(sourceConfig.sources, hasAppliedStartupPrefs) {
        if (!hasAppliedStartupPrefs) return@LaunchedEffect
        if (sourceConfig.sources.isNotEmpty()) {
            channels = repo.loadCachedMergedChannels(sourceConfig.sources, sourceConfig.deadStreamUrls.toSet())
        } else {
            channels = emptyList()
        }
    }

    val localFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (text.isNotBlank()) {
                    repo.saveLocalSourceContent(pendingLocalName, pendingLocalLang, text).let { saved ->
                        if (pendingLocalUa != null) repo.upsertSource(saved.copy(userAgent = pendingLocalUa))
                    }
                    statusMessage = "Saved local source"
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
                    if (sourceConfig.sources.isNotEmpty() || channels.isNotEmpty()) selectedNav = NavDestination.LIVE_TV
                    else showTvSettings = true
                },
                onOpenTvSettings = { showTvSettings = true },
                onOpenAddApp = { showAddApp = true },
                onLaunchApp = { app ->
                    scope.launch { repo.markAppOpened(app.id) }
                    pauseSignal++; launchStreamingApp(context, app)
                }
            )

            NavDestination.SEARCH -> SearchScreen(
                channels = channels,
                apps = allApps,
                onSelectChannel = { ch ->
                    lastPlayingStreamUrl = ch.streamUrl
                    selectedNav = NavDestination.LIVE_TV
                },
                onLaunchApp = { app ->
                    scope.launch { repo.markAppOpened(app.id) }
                    pauseSignal++; launchStreamingApp(context, app)
                }
            )

            NavDestination.LIVE_TV -> LiveTvPanel(
                channels = channels,
                favouriteUrls = sourceConfig.favouriteUrls,
                deadStreamUrls = sourceConfig.deadStreamUrls,
                customWatchlists = sourceConfig.customWatchlists,
                onCreateWatchlist = { name -> scope.launch { repo.createWatchlist(name) } },
                watchlistOrder = sourceConfig.watchlistOrder,
                onSaveWatchlistOrder = { order -> scope.launch { repo.saveWatchlistOrder(order) } },
                onToggleChannelInWatchlist = { id, url -> scope.launch { repo.toggleChannelInWatchlist(id, url) } },
                onRemoveChannelFromWatchlist = { id, url -> scope.launch { repo.removeChannelFromWatchlist(id, url) } },
                onReorderChannelInWatchlist = { id, url, delta -> scope.launch { repo.reorderChannelInWatchlist(id, url, delta) } },
                onAddManualChannelToWatchlist = { name, url, wlId, ua ->
                    scope.launch {
                        repo.addManualChannelToWatchlist(name, url, wlId, ua)
                        channels = repo.loadCachedMergedChannels(sourceConfig.sources, sourceConfig.deadStreamUrls.toSet())
                        statusMessage = "Added $name to watchlist"
                    }
                },
                selectedCategory = selectedCategory,
                onSelectCategory = { selectedCategory = it },
                lastPlayingStreamUrl = lastPlayingStreamUrl,
                onChannelPlaying = { lastPlayingStreamUrl = it },
                onToggleFavourite = { url -> scope.launch { repo.toggleFavourite(url) } },
                onMarkStreamOffline = { url -> scope.launch { repo.markStreamOffline(url) } },
                onScanStreams = {
                    scope.launch {
                        isScanningStreams = true
                        channels = repo.checkStreamHealth(channels, sourceConfig.deadStreamUrls.toSet())
                        isScanningStreams = false
                        statusMessage = "Stream check completed"
                    }
                },
                isScanningStreams = isScanningStreams,
                isFullScreen = isFullScreen,
                onToggleFullScreen = { isFullScreen = it },
                onOpenTvSettings = { showTvSettings = true },
                isActiveTab = selectedNav == NavDestination.LIVE_TV,
                externalPauseSignal = pauseSignal,
                onRemoteControllerChanged = { remoteController = it },
                statusMessage = statusMessage
            )

            NavDestination.APPS -> AppsGridScreen(
                apps = allApps,
                onOpenAddApp = { showAddApp = true },
                onLaunchApp = { app ->
                    scope.launch { repo.markAppOpened(app.id) }
                    pauseSignal++; launchStreamingApp(context, app)
                }
            )

            NavDestination.SETTINGS -> {
                val launchOptions = listOf(
                    "HOME" to "Home",
                    "LIVE_TV" to "Live TV (Short View)",
                    "LIVE_TV_FULLSCREEN" to "Live TV (Full Screen)",
                    "APPS" to "Apps",
                    "SEARCH" to "Search",
                    "SETTINGS" to "Settings"
                )
                val availableWatchlists = remember(channels, sourceConfig.customWatchlists, sourceConfig.watchlistOrder) {
                    com.ppsstream.tv.parser.M3uParser.buildDynamicCategories(
                        channels,
                        sourceConfig.customWatchlists,
                        sourceConfig.watchlistOrder
                    )
                }
                Column(
                    modifier = Modifier.fillMaxSize().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("TV Settings", style = MaterialTheme.typography.headlineSmall, color = Color(0xFFF8FAFC))
                    Text("Configured Sources: ${sourceConfig.sources.size} • Merged Channels: ${channels.size}", color = Color(0xFFCBD5E1))
                    Button(
                        onClick = { showTvSettings = true },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7), contentColor = Color.White)
                    ) {
                        Text("Manage Sources", maxLines = 1, softWrap = false)
                    }

                    HorizontalDivider()
                    Text("Default Launch Page", style = MaterialTheme.typography.titleMedium, color = Color(0xFFF8FAFC))
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(launchOptions.size) { idx ->
                            val (key, label) = launchOptions[idx]
                            var chipFocused by remember { mutableStateOf(false) }
                            val isSelected = sourceConfig.defaultLaunchPage == key
                            FilterChip(
                                selected = isSelected,
                                onClick = { scope.launch { repo.saveDefaultLaunchPage(key) } },
                                label = {
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        softWrap = false,
                                        color = if (chipFocused) Color.Black else if (isSelected) Color.White else Color(0xFFE2E8F0)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = if (chipFocused) Color(0xFF38BDF8) else Color(0xFF1E293B),
                                    selectedContainerColor = if (chipFocused) Color(0xFF38BDF8) else Color(0xFF0284C7),
                                    labelColor = Color(0xFFE2E8F0),
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier
                                    .onFocusChanged { chipFocused = it.isFocused }
                                    .border(
                                        width = if (chipFocused) 2.5.dp else 1.dp,
                                        color = if (chipFocused) Color(0xFFFDE047) else if (isSelected) Color(0xFF38BDF8) else Color(0xFF334155),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                            )
                        }
                    }

                    Text("Default Watchlist", style = MaterialTheme.typography.titleMedium, color = Color(0xFFF8FAFC))
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(availableWatchlists.size) { idx ->
                            val cat = availableWatchlists[idx]
                            var chipFocused by remember { mutableStateOf(false) }
                            val isSelected = sourceConfig.defaultCategory == cat
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedCategory = cat
                                    lastPlayingStreamUrl = null
                                    scope.launch { repo.saveDefaultCategory(cat) }
                                },
                                label = {
                                    Text(
                                        text = cat,
                                        maxLines = 1,
                                        softWrap = false,
                                        color = if (chipFocused) Color.Black else if (isSelected) Color.White else Color(0xFFE2E8F0)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = if (chipFocused) Color(0xFF38BDF8) else Color(0xFF1E293B),
                                    selectedContainerColor = if (chipFocused) Color(0xFF38BDF8) else Color(0xFF0284C7),
                                    labelColor = Color(0xFFE2E8F0),
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier
                                    .onFocusChanged { chipFocused = it.isFocused }
                                    .border(
                                        width = if (chipFocused) 2.5.dp else 1.dp,
                                        color = if (chipFocused) Color(0xFFFDE047) else if (isSelected) Color(0xFF38BDF8) else Color(0xFF334155),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                            )
                        }
                    }
                }
            }
                NavDestination.ABOUT -> AboutScreen()
        }
    }


    if ((isInitializing && !hasAppliedStartupPrefs) || isSyncingSources) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = androidx.compose.ui.Alignment.Center
        ) {
            Surface(
                color = Color(0xCC0F172A),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = Color(0xFF38BDF8))
                    Text(
                        text = if (isSyncingSources) "Syncing channels & pages..." else "Loading PpsStream TV...",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFF8FAFC)
                    )
                    Text(
                        text = "Please wait, this may take a moment on first load.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD5E1)
                    )
                }
            }
        }
    }

    if (showTvSettings) {
        TvSettingsManagerDialog(
            sources = sourceConfig.sources,
            customWatchlists = sourceConfig.customWatchlists,
            onDismiss = { showTvSettings = false },
            onAddSource = { name, url, lang, ua ->
                scope.launch {
                    val saved = repo.upsertSource(SourceEntry(id = "", name = name, url = url, targetLanguage = lang, userAgent = ua))
                    repo.fetchSource(saved)
                    val updated = (sourceConfig.sources.filterNot { it.id == saved.id } + saved)
                    val (merged, _) = repo.syncAllSources(updated)
                    channels = merged
                }
            },
            onEditSource = { entry ->
                scope.launch {
                    repo.upsertSource(entry)
                    if (!entry.isLocal) repo.fetchSource(entry)
                    val updated = sourceConfig.sources.map { if (it.id == entry.id) entry else it }
                    channels = repo.loadCachedMergedChannels(updated)
                }
            },
            onDeleteSource = { id ->
                scope.launch {
                    repo.deleteSource(id)
                }
            },
            onPickLocalFile = { name, lang, ua ->
                pendingLocalName = name
                pendingLocalLang = lang
                pendingLocalUa = ua
                localFilePicker.launch("*/*")
            },
            onSyncAll = {
                scope.launch {
                    val (merged, ok) = repo.syncAllSources(sourceConfig.sources)
                    channels = merged
                    statusMessage = "Synced $ok/${sourceConfig.sources.size} sources (${merged.size} channels)"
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
