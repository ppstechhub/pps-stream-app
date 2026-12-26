package com.ppsstream.tv.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.border
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import com.ppsstream.tv.model.CustomWatchlist
import com.ppsstream.tv.model.StreamHealth
import com.ppsstream.tv.parser.M3uParser
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import android.media.audiofx.LoudnessEnhancer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.ppsstream.tv.model.Channel
import com.ppsstream.tv.model.StreamingApp
import com.ppsstream.tv.model.TvSourceConfig
import com.ppsstream.tv.ui.components.StreamingBrandBadge
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    sourceConfig: TvSourceConfig,
    channelCount: Int,
    recentApps: List<StreamingApp>,
    allApps: List<StreamingApp>,
    onOpenLiveTv: () -> Unit,
    onOpenTvSettings: () -> Unit,
    onOpenAddApp: () -> Unit,
    onLaunchApp: (StreamingApp) -> Unit
) {
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val gridCols = if (isLandscape) 4 else 3

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Card(
                    modifier = Modifier.weight(2.2f).clickable(onClick = onOpenLiveTv),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LiveTv, contentDescription = null, modifier = Modifier.size(34.dp))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Live TV", style = MaterialTheme.typography.titleLarge, maxLines = 1, softWrap = false)
                            Text(
                                text = if (sourceConfig.sources.isNotEmpty()) "$channelCount channels ready" else "Tap to add sources",
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Card(
                    modifier = Modifier.weight(1f).clickable(onClick = onOpenTvSettings),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.SettingsInputComponent, contentDescription = null)
                        Text("TV Settings", style = MaterialTheme.typography.titleSmall, maxLines = 1, softWrap = false)
                        Text("${sourceConfig.sources.size} sources", style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    }
                }
            }
        }

        if (recentApps.isNotEmpty()) {
            item {
                Text("Recently Watched Streaming", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(recentApps.take(5), key = { it.id }) { app ->
                        StreamingAppGridCard(app = app, modifier = Modifier.width(126.dp), onClick = { onLaunchApp(app) })
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("All Streaming Apps", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                TextButton(onClick = onOpenAddApp) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Add App", maxLines = 1, softWrap = false)
                }
            }
        }
        items(allApps.chunked(gridCols)) { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { app ->
                    StreamingAppGridCard(app = app, modifier = Modifier.weight(1f), onClick = { onLaunchApp(app) })
                }
                repeat(gridCols - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun AppsGridScreen(
    apps: List<StreamingApp>,
    onOpenAddApp: () -> Unit,
    onLaunchApp: (StreamingApp) -> Unit
) {
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val columns = if (isLandscape) 4 else 3

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("All Streaming Apps", style = MaterialTheme.typography.titleLarge, maxLines = 1)
            Button(onClick = onOpenAddApp) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add App", maxLines = 1, softWrap = false)
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(apps, key = { it.id }) { app ->
                StreamingAppGridCard(app = app, modifier = Modifier.fillMaxWidth(), onClick = { onLaunchApp(app) })
            }
        }
    }
}

@Composable
private fun StreamingAppGridCard(app: StreamingApp, modifier: Modifier, onClick: () -> Unit) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StreamingBrandBadge(name = app.name, packageName = app.packageName, size = 50.dp)
            Text(
                text = app.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
fun SearchScreen(
    channels: List<Channel>,
    apps: List<StreamingApp>,
    onSelectChannel: (Channel) -> Unit,
    onLaunchApp: (StreamingApp) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val matchingChannels = channels.filter { it.name.contains(query, true) || it.group.contains(query, true) }
    val matchingApps = apps.filter { it.name.contains(query, true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search Live TV or Streaming Apps") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        items(matchingChannels.take(25)) { ch ->
            ListItem(
                headlineContent = { Text("${ch.number}. ${ch.name}") },
                supportingContent = { Text(ch.group) },
                modifier = Modifier.clickable { onSelectChannel(ch) }
            )
        }
        items(matchingApps) { app ->
            ListItem(
                leadingContent = { StreamingBrandBadge(name = app.name, packageName = app.packageName, size = 36.dp) },
                headlineContent = { Text(app.name) },
                modifier = Modifier.clickable { onLaunchApp(app) }
            )
        }
    }
}

@Composable
fun LiveTvPanel(
    channels: List<Channel>,
    favouriteUrls: List<String>,
    deadStreamUrls: List<String>,
    customWatchlists: List<CustomWatchlist>,
    onCreateWatchlist: (String) -> Unit,
    onToggleChannelInWatchlist: (watchlistId: String, streamUrl: String) -> Unit,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    lastPlayingStreamUrl: String?,
    onChannelPlaying: (String) -> Unit,
    onToggleFavourite: (String) -> Unit,
    onMarkStreamOffline: (String) -> Unit,
    onScanStreams: () -> Unit,
    isScanningStreams: Boolean,
    isFullScreen: Boolean,
    onToggleFullScreen: (Boolean) -> Unit,
    onOpenTvSettings: () -> Unit,
    onRemoteControllerChanged: (FullScreenRemoteController?) -> Unit = {},
    statusMessage: String?
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val categories = remember(channels, customWatchlists) {
        M3uParser.buildDynamicCategories(channels, customWatchlists)
    }
    var listSearchQuery by remember(selectedCategory) { mutableStateOf("") }
    var hideOffline by remember { mutableStateOf(true) } // Default to hiding dead streams
    var onlyOffline by remember { mutableStateOf(false) }
    var showNewWatchlistDialog by remember { mutableStateOf(false) }
    var channelForWatchlist by remember { mutableStateOf<Channel?>(null) }

    val filtered = remember(channels, selectedCategory, favouriteUrls, deadStreamUrls, customWatchlists, listSearchQuery, hideOffline, onlyOffline) {
        val matchedWatchlist = customWatchlists.firstOrNull { it.name.equals(selectedCategory, ignoreCase = true) }
        val base = when {
            selectedCategory == "All" -> channels
            selectedCategory == "Favourite" -> channels.filter { it.streamUrl in favouriteUrls }
            matchedWatchlist != null -> channels.filter { it.streamUrl in matchedWatchlist.channelUrls }
            else -> channels.filter {
                it.language.equals(selectedCategory, ignoreCase = true) ||
                it.group.equals(selectedCategory, ignoreCase = true)
            }
        }
        val healthFiltered = when {
            onlyOffline -> base.filter { it.health == StreamHealth.OFFLINE || it.streamUrl in deadStreamUrls }
            hideOffline -> base.filter { it.health != StreamHealth.OFFLINE && it.streamUrl !in deadStreamUrls }
            else -> base
        }
        if (listSearchQuery.isBlank()) healthFiltered
        else healthFiltered.filter { it.name.contains(listSearchQuery, ignoreCase = true) }
    }

    var currentChannelUrl by remember { mutableStateOf(lastPlayingStreamUrl) }
    val activeChannel = remember(channels, filtered, currentChannelUrl) {
        channels.firstOrNull { it.streamUrl == currentChannelUrl } ?: filtered.firstOrNull()
    }

    var numberBuffer by remember { mutableStateOf("") }
    var showOverlayControls by remember { mutableStateOf(!isFullScreen) }
    var isPlaying by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var playerVolume by remember { mutableFloatStateOf(1.0f) }
    var isMuted by remember { mutableStateOf(false) }
    var boostEnabled by remember { mutableStateOf(true) }

    val activeUserAgent = activeChannel?.userAgent?.takeIf { it.isNotBlank() }
    val exoPlayer = remember(activeUserAgent) {
        val httpFactory = DefaultHttpDataSource.Factory().apply {
            if (activeUserAgent != null) {
                setUserAgent(activeUserAgent)
            }
            setAllowCrossProtocolRedirects(true)
        }
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
            .build()
            .apply {
                playWhenReady = true
            }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                if (audioSessionId > 0) {
                    runCatching {
                        LoudnessEnhancer(audioSessionId).apply {
                            setTargetGain(if (boostEnabled) 600 else 0)
                            enabled = boostEnabled
                        }
                    }
                }
            }
            override fun onPlayerError(error: PlaybackException) {
                activeChannel?.streamUrl?.let { onMarkStreamOffline(it) }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(activeChannel?.streamUrl) {
        val target = activeChannel?.streamUrl ?: return@LaunchedEffect
        if (exoPlayer.currentMediaItem?.localConfiguration?.uri?.toString() != target) {
            exoPlayer.setMediaItem(MediaItem.fromUri(target))
            exoPlayer.prepare()
            exoPlayer.volume = if (isMuted) 0f else playerVolume
            exoPlayer.play()
        }
        currentChannelUrl = target
        onChannelPlaying(target)
    }

    LaunchedEffect(exoPlayer) {
        while (true) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            delay(500)
        }
    }

    fun nextChannel() {
        if (filtered.isEmpty()) return
        val idx = filtered.indexOfFirst { it.streamUrl == activeChannel?.streamUrl }
        val next = filtered[(idx + 1).mod(filtered.size)]
        currentChannelUrl = next.streamUrl
    }

    fun prevChannel() {
        if (filtered.isEmpty()) return
        val idx = filtered.indexOfFirst { it.streamUrl == activeChannel?.streamUrl }
        val prev = filtered[if (idx <= 0) filtered.lastIndex else idx - 1]
        currentChannelUrl = prev.streamUrl
    }

    LaunchedEffect(numberBuffer) {
        if (numberBuffer.isNotEmpty()) {
            delay(1200)
            val target = numberBuffer.toIntOrNull()
            if (target != null) {
                channels.firstOrNull { it.number == target }?.let {
                    currentChannelUrl = it.streamUrl
                }
            }
            numberBuffer = ""
        }
    }

    val playPauseFocus = remember { FocusRequester() }
    val shortViewFocus = remember { FocusRequester() }
    val channelListFocus = remember { FocusRequester() }

    LaunchedEffect(isFullScreen, showOverlayControls, activeChannel?.streamUrl) {
        if (selectedNavSafeEffect(isFullScreen, showOverlayControls)) {
            onRemoteControllerChanged(
                FullScreenRemoteController(
                    isFullScreen = isFullScreen,
                    isOverlayVisible = showOverlayControls,
                    showOverlay = { showOverlayControls = true },
                    nextChannel = { nextChannel() },
                    prevChannel = { prevChannel() },
                    onBackPressed = {
                        if (showOverlayControls) {
                            showOverlayControls = false
                        } else {
                            onToggleFullScreen(false)
                        }
                    }
                )
            )
        } else {
            onRemoteControllerChanged(null)
        }
    }

    DisposableEffect(Unit) {
        onDispose { onRemoteControllerChanged(null) }
    }

    LaunchedEffect(isFullScreen, showOverlayControls) {
        if (isFullScreen && showOverlayControls) {
            runCatching { playPauseFocus.requestFocus() }
            delay(5000)
            showOverlayControls = false
        }
    }

    DisposableEffect(isFullScreen) {
        val window = activity?.window
        if (isFullScreen) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            window?.let {
                WindowCompat.getInsetsController(it, it.decorView).hide(WindowInsetsCompat.Type.systemBars())
            }
            showOverlayControls = false
        } else {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            window?.let {
                WindowCompat.getInsetsController(it, it.decorView).show(WindowInsetsCompat.Type.systemBars())
            }
            showOverlayControls = true
        }
        onDispose {}
    }

    @Composable
    fun PlayerSurfaceBox(modifier: Modifier) {
        Box(
            modifier = modifier
                .background(Color.Black)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { showOverlayControls = !showOverlayControls }
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = false
                        keepScreenOn = true
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Top badge for active channel
            if (showOverlayControls || !isFullScreen) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = activeChannel?.let { "CH ${it.number} • ${it.name}" } ?: (statusMessage ?: "No channel"),
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Bottom progress track + play/pause + prev/next + fullscreen icon ONLY
            AnimatedVisibility(
                visible = showOverlayControls || !isFullScreen,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.68f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    val isSeekable = durationMs > 0L
                    Slider(
                        value = if (isSeekable) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 1f,
                        onValueChange = { frac ->
                            if (isSeekable) {
                                exoPlayer.seekTo((frac * durationMs).toLong())
                            }
                        },
                        enabled = isSeekable,
                        modifier = Modifier.fillMaxWidth().height(20.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { prevChannel() }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = Color.White)
                            }
                            IconButton(
                                onClick = {
                                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.volume = if (isMuted) 0f else playerVolume
            exoPlayer.play()
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = Color.White
                                )
                            }
                            IconButton(onClick = { nextChannel() }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = Color.White)
                            }
                            if (!isSeekable) {
                                Text("LIVE", color = Color(0xFFEF4444), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 4.dp))
                            }
                            IconButton(
                                onClick = {
                                    isMuted = !isMuted
                                    exoPlayer.volume = if (isMuted) 0f else playerVolume
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = if (isMuted || playerVolume == 0f) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                    contentDescription = "Mute",
                                    tint = Color.White
                                )
                            }
                            IconButton(
                                onClick = {
                                    boostEnabled = !boostEnabled
                                    val sid = exoPlayer.audioSessionId
                                    if (sid > 0) {
                                        runCatching {
                                            LoudnessEnhancer(sid).apply {
                                                setTargetGain(if (boostEnabled) 600 else 0)
                                                enabled = boostEnabled
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.GraphicEq,
                                    contentDescription = "Volume Boost",
                                    tint = if (boostEnabled) Color(0xFF38BDF8) else Color.White
                                )
                            }
                        }
                        IconButton(
                            onClick = { onToggleFullScreen(!isFullScreen) },
                            modifier = Modifier.size(38.dp).focusRequester(shortViewFocus).focusable()
                        ) {
                            Icon(
                                imageVector = if (isFullScreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                contentDescription = if (isFullScreen) "Short View" else "Full Screen",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun ChannelBrowserPanel(modifier: Modifier) {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ScrollableTabRow(
                    selectedTabIndex = categories.indexOf(selectedCategory).coerceAtLeast(0),
                    edgePadding = 0.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    categories.forEach { cat ->
                        Tab(
                            selected = cat == selectedCategory,
                            onClick = { onSelectCategory(cat) },
                            text = { Text(cat, maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }
                IconButton(onClick = { showNewWatchlistDialog = true }) {
                    Icon(Icons.Default.PlaylistAdd, contentDescription = "New Watchlist")
                }
                IconButton(onClick = onOpenTvSettings) {
                    Icon(Icons.Default.SettingsInputComponent, contentDescription = "TV Settings")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = hideOffline,
                    onClick = { hideOffline = !hideOffline; if (hideOffline) onlyOffline = false },
                    label = { Text("Live Only", maxLines = 1, softWrap = false) }
                )
                FilterChip(
                    selected = onlyOffline,
                    onClick = { onlyOffline = !onlyOffline; if (onlyOffline) hideOffline = false },
                    label = { Text("Not Streaming", maxLines = 1, softWrap = false) }
                )
                IconButton(onClick = onScanStreams, enabled = !isScanningStreams) {
                    if (isScanningStreams) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Default.NetworkCheck, contentDescription = "Check Streams")
                }
            }
            OutlinedTextField(
                value = listSearchQuery,
                onValueChange = { listSearchQuery = it },
                placeholder = { Text("Search $selectedCategory channels...", maxLines = 1) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            LazyColumn(modifier = Modifier.fillMaxSize()) {
                itemsIndexed(filtered, key = { _, ch -> "${ch.number}-${ch.streamUrl}" }) { _, ch ->
                    val isFav = ch.streamUrl in favouriteUrls
                    val isSelected = ch.streamUrl == activeChannel?.streamUrl
                    ListItem(
                        headlineContent = {
                            Text(
                                text = "${ch.number}. ${ch.name}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        supportingContent = {
                            Text("${ch.language} • ${ch.group}", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                        },
                        trailingContent = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (customWatchlists.isNotEmpty()) {
                                    IconButton(onClick = { channelForWatchlist = ch }) {
                                        Icon(Icons.Default.PlaylistAddCheck, contentDescription = "Add to Watchlist")
                                    }
                                }
                                IconButton(onClick = { onToggleFavourite(ch.streamUrl) }) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = "Favourite",
                                        tint = if (isFav) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .focusable()
                            .onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown &&
                                    (ev.key == Key.DirectionCenter || ev.key == Key.Enter || ev.key == Key.NumPadEnter)
                                ) {
                                    currentChannelUrl = ch.streamUrl
                                    true
                                } else false
                            }
                            .clickable { currentChannelUrl = ch.streamUrl }
                            .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    )
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        if (isFullScreen && !showOverlayControls) {
                            showOverlayControls = true
                            true
                        } else false
                    }
                    Key.DirectionUp -> {
                        if (isFullScreen && !showOverlayControls) { nextChannel(); true } else false
                    }
                    Key.DirectionDown -> {
                        if (isFullScreen && !showOverlayControls) { prevChannel(); true } else false
                    }
                    Key.Zero, Key.One, Key.Two, Key.Three, Key.Four,
                    Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine -> {
                        val d = event.nativeKeyEvent.keyCode - android.view.KeyEvent.KEYCODE_0
                        if (numberBuffer.length < 4) numberBuffer += d.toString()
                        true
                    }
                    Key.Back -> {
                        if (isFullScreen) {
                            if (showOverlayControls) showOverlayControls = false else onToggleFullScreen(false)
                            true
                        } else false
                    }
                    else -> false
                }
            }
    ) {
        if (isFullScreen) {
            PlayerSurfaceBox(modifier = Modifier.fillMaxSize())
        } else if (isLandscape) {
            // Compact landscape split view: player left, categories + search + TV settings right
            Row(
                modifier = Modifier.fillMaxSize().padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PlayerSurfaceBox(modifier = Modifier.weight(0.56f).fillMaxHeight())
                ChannelBrowserPanel(modifier = Modifier.weight(0.44f).fillMaxHeight())
            }
        } else {
            // Compact portrait view: reduced player height so tabs, search, TV settings & list fit comfortably
            Column(
                modifier = Modifier.fillMaxSize().padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PlayerSurfaceBox(modifier = Modifier.fillMaxWidth().height(190.dp))
                ChannelBrowserPanel(modifier = Modifier.weight(1f).fillMaxWidth())
            }
        }

        if (numberBuffer.isNotEmpty()) {
            Surface(
                modifier = Modifier.align(Alignment.TopEnd).padding(16.dp),
                color = Color.Black.copy(alpha = 0.75f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("CH $numberBuffer", color = Color.White, modifier = Modifier.padding(12.dp))
            }
        }
    }

    if (showNewWatchlistDialog) {
        var newName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewWatchlistDialog = false },
            title = { Text("Create Watchlist") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Watchlist Name") },
                    placeholder = { Text("e.g., Telugu News") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newName.trim()
                        if (trimmed.isNotEmpty()) {
                            onCreateWatchlist(trimmed)
                            onSelectCategory(trimmed)
                        }
                        showNewWatchlistDialog = false
                    },
                    enabled = newName.isNotBlank()
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewWatchlistDialog = false }) { Text("Cancel") }
            }
        )
    }

    channelForWatchlist?.let { targetCh ->
        AlertDialog(
            onDismissRequest = { channelForWatchlist = null },
            title = { Text("Add to Watchlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(targetCh.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    customWatchlists.forEach { wl ->
                        val added = targetCh.streamUrl in wl.channelUrls
                        FilterChip(
                            selected = added,
                            onClick = { onToggleChannelInWatchlist(wl.id, targetCh.streamUrl) },
                            label = { Text(wl.name) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { channelForWatchlist = null }) { Text("Done") }
            }
        )
    }
}


private fun selectedNavSafeEffect(isFullScreen: Boolean, showOverlayControls: Boolean): Boolean = isFullScreen


data class FullScreenRemoteController(
    val isFullScreen: Boolean,
    val isOverlayVisible: Boolean,
    val showOverlay: () -> Unit,
    val nextChannel: () -> Unit,
    val prevChannel: () -> Unit,
    val onBackPressed: () -> Unit
)

fun launchStreamingApp(context: Context, app: StreamingApp) {
    val pm = context.packageManager
    val intent = app.packageName?.let { pm.getLeanbackLaunchIntentForPackage(it) ?: pm.getLaunchIntentForPackage(it) }
    if (intent != null) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    } else if (!app.launchUrl.isNullOrBlank()) {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(app.launchUrl)))
    }
}
