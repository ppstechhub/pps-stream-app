package com.ppsstream.tv.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.ppsstream.tv.model.Channel
import com.ppsstream.tv.model.CustomWatchlist
import com.ppsstream.tv.model.StreamHealth
import com.ppsstream.tv.model.StreamingApp
import com.ppsstream.tv.model.TvSourceConfig
import com.ppsstream.tv.parser.M3uParser
import com.ppsstream.tv.ui.components.StreamingBrandBadge
import kotlinx.coroutines.delay

data class FullScreenRemoteController(
    val isFullScreen: Boolean,
    val isOverlayVisible: Boolean,
    val showOverlay: () -> Unit,
    val nextChannel: () -> Unit,
    val prevChannel: () -> Unit,
    val onBackPressed: () -> Unit
)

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
                var liveFocused by remember { mutableStateOf(false) }
                Card(
                    modifier = Modifier
                        .weight(2.2f)
                        .onFocusChanged { liveFocused = it.isFocused }
                        .focusable()
                        .border(if (liveFocused) 2.dp else 0.dp, if (liveFocused) Color(0xFF38BDF8) else Color.Transparent, RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenLiveTv),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0F2942), contentColor = Color(0xFFF8FAFC)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LiveTv, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(34.dp))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Live TV", style = MaterialTheme.typography.titleLarge, color = Color(0xFFF8FAFC), maxLines = 1, softWrap = false)
                            Text(
                                text = if (sourceConfig.sources.isNotEmpty()) "$channelCount channels ready" else "Tap to add sources",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFCBD5E1),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                var settingsFocused by remember { mutableStateOf(false) }
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { settingsFocused = it.isFocused }
                        .focusable()
                        .border(if (settingsFocused) 2.dp else 0.dp, if (settingsFocused) Color(0xFF38BDF8) else Color.Transparent, RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenTvSettings),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF162033), contentColor = Color(0xFFF8FAFC)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.SettingsInputComponent, contentDescription = null, tint = Color(0xFFFBBF24))
                        Text("TV Settings", style = MaterialTheme.typography.titleSmall, color = Color(0xFFF8FAFC), maxLines = 1, softWrap = false)
                        Text("${sourceConfig.sources.size} sources", style = MaterialTheme.typography.bodySmall, color = Color(0xFFCBD5E1), maxLines = 1)
                    }
                }
            }
        }

        if (recentApps.isNotEmpty()) {
            item {
                Text("Recently Watched Streaming", style = MaterialTheme.typography.titleMedium, color = Color(0xFFF8FAFC), fontWeight = FontWeight.SemiBold, maxLines = 1)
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
                Text("All Streaming Apps", style = MaterialTheme.typography.titleMedium, color = Color(0xFFF8FAFC), fontWeight = FontWeight.SemiBold, maxLines = 1)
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
            Text("All Streaming Apps", style = MaterialTheme.typography.titleLarge, color = Color(0xFFF8FAFC), fontWeight = FontWeight.Bold, maxLines = 1)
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
    var focused by remember { mutableStateOf(false) }
    Card(
        modifier = modifier
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .border(if (focused) 2.dp else 0.dp, if (focused) Color(0xFF38BDF8) else Color.Transparent, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (focused) Color(0xFF1E3A5F) else Color(0xFF111827),
            contentColor = Color(0xFFF8FAFC)
        ),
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
                color = Color(0xFFF8FAFC),
                fontWeight = FontWeight.Medium,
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
                colors = ListItemDefaults.colors(containerColor = Color(0xFF111827), headlineColor = Color(0xFFF8FAFC), supportingColor = Color(0xFF94A3B8)),
                headlineContent = { Text("${ch.number}. ${ch.name}", color = Color(0xFFF8FAFC)) },
                supportingContent = { Text(ch.group, color = Color(0xFF94A3B8)) },
                modifier = Modifier.focusable().clickable { onSelectChannel(ch) }
            )
        }
        items(matchingApps) { app ->
            ListItem(
                leadingContent = { StreamingBrandBadge(name = app.name, packageName = app.packageName, size = 36.dp) },
                colors = ListItemDefaults.colors(containerColor = Color(0xFF111827), headlineColor = Color(0xFFF8FAFC)),
                headlineContent = { Text(app.name, color = Color(0xFFF8FAFC)) },
                modifier = Modifier.focusable().clickable { onLaunchApp(app) }
            )
        }
    }
}

@Composable
private fun TvControlButton(
    onClick: () -> Unit,
    contentDescription: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color = Color.White,
    focusRequester: FocusRequester? = null,
    sizeDp: Int = 40
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(10.dp))
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = if (focused) Color(0xFF38BDF8) else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            )
            .background(if (focused) Color(0xFF0284C7).copy(alpha = 0.5f) else Color.Transparent)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown &&
                    (event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter)
                ) {
                    onClick()
                    true
                } else false
            }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = contentDescription, tint = tint)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LiveTvPanel(
    channels: List<Channel>,
    favouriteUrls: List<String>,
    deadStreamUrls: List<String>,
    customWatchlists: List<CustomWatchlist>,
    onCreateWatchlist: (String) -> Unit,
    watchlistOrder: List<String> = emptyList(),
    onSaveWatchlistOrder: (List<String>) -> Unit = {},
    onToggleChannelInWatchlist: (watchlistId: String, streamUrl: String) -> Unit,
    onRemoveChannelFromWatchlist: (watchlistId: String, streamUrl: String) -> Unit = { id, url -> onToggleChannelInWatchlist(id, url) },
    onReorderChannelInWatchlist: (watchlistId: String, streamUrl: String, delta: Int) -> Unit = { _, _, _ -> },
    onAddManualChannelToWatchlist: (name: String, streamUrl: String, watchlistId: String?, userAgent: String?) -> Unit = { _, _, _, _ -> },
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
    isActiveTab: Boolean = true,
    externalPauseSignal: Int = 0,
    statusMessage: String?
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val activity = context as? Activity
    val keyboard = LocalSoftwareKeyboardController.current
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val categories = remember(channels, customWatchlists, watchlistOrder) {
        M3uParser.buildDynamicCategories(channels, customWatchlists, watchlistOrder)
    }
    var movingWatchlistName by remember { mutableStateOf<String?>(null) }
    val watchlistRowState = rememberLazyListState()
    val watchlistRequesters = remember { mutableStateMapOf<String, FocusRequester>() }
    var overlayInteractionTick by remember { mutableIntStateOf(0) }

    var listSearchQuery by remember(selectedCategory) { mutableStateOf("") }
    var isSearchEditing by remember(selectedCategory) { mutableStateOf(false) }
    var searchFocused by remember { mutableStateOf(false) }
    val searchFieldFocus = remember { FocusRequester() }

    var hideOffline by remember { mutableStateOf(true) }
    var onlyOffline by remember { mutableStateOf(false) }
    var showNewWatchlistDialog by remember { mutableStateOf(false) }
    var showAddIptvLinkDialog by remember { mutableStateOf(false) }
    val channelListState = rememberLazyListState()
    var channelForWatchlist by remember { mutableStateOf<Channel?>(null) }

    val filtered = remember(channels, selectedCategory, favouriteUrls, deadStreamUrls, customWatchlists, listSearchQuery, hideOffline, onlyOffline) {
        val matchedWatchlist = customWatchlists.firstOrNull { it.name.equals(selectedCategory, ignoreCase = true) }
        val base = when {
            selectedCategory == "All" -> channels
            selectedCategory == "Favourite" -> channels.filter { it.streamUrl in favouriteUrls }
            matchedWatchlist != null -> {
                val orderMap = matchedWatchlist.channelUrls.mapIndexed { idx, u -> u.trim().lowercase() to idx }.toMap()
                channels.filter {
                    it.streamUrl.trim().lowercase() in orderMap ||
                        it.group.equals(matchedWatchlist.name, ignoreCase = true) ||
                        it.language.equals(matchedWatchlist.name, ignoreCase = true)
                }.sortedWith(
                    compareBy<Channel> { orderMap[it.streamUrl.trim().lowercase()] ?: Int.MAX_VALUE }
                        .thenBy { it.name.lowercase() }
                )
            }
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
    LaunchedEffect(selectedCategory, filtered) {
        if (filtered.isNotEmpty() && filtered.none { it.streamUrl == currentChannelUrl }) {
            currentChannelUrl = filtered.first().streamUrl
        }
    }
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

    var playerErrorMessage by remember { mutableStateOf<String?>(null) }
    var retryTick by remember { mutableIntStateOf(0) }

    val defaultIptvUserAgent = "VLC/3.0.20 LibVLC/3.0.20"
    val exoPlayer = remember {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(defaultIptvUserAgent)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
            .setKeepPostFor302Redirects(true)
        val trackSelector = DefaultTrackSelector(context).apply {
            setParameters(
                buildUponParameters()
                    .setTunnelingEnabled(false)
                    .setAllowVideoMixedMimeTypeAdaptiveness(true)
                    .setAllowAudioMixedMimeTypeAdaptiveness(true)
            )
        }
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 15_000,
                /* maxBufferMs = */ 50_000,
                /* bufferForPlaybackMs = */ 2_500,
                /* bufferForPlaybackAfterRebufferMs = */ 5_000
            )
            .build()
        ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
            .build()
            .apply {
                playWhenReady = true
                videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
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
                playerErrorMessage = "Playback error (${error.errorCodeName}): ${error.message ?: "Stream unavailable"}"
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(activeChannel?.streamUrl, isActiveTab, retryTick) {
        val ch = activeChannel ?: return@LaunchedEffect
        val target = ch.streamUrl.trim()
        if (!isActiveTab) {
            runCatching { exoPlayer.pause() }
            return@LaunchedEffect
        }
        if (!target.startsWith("http://", ignoreCase = true) && !target.startsWith("https://", ignoreCase = true)) {
            playerErrorMessage = "Unsupported stream URL format"
            return@LaunchedEffect
        }
        val currentUri = exoPlayer.currentMediaItem?.localConfiguration?.uri?.toString()
        if (currentUri != target || retryTick > 0) {
            playerErrorMessage = null
            runCatching {
                val ua = ch.userAgent?.takeIf { it.isNotBlank() } ?: defaultIptvUserAgent
                val httpFactory = DefaultHttpDataSource.Factory()
                    .setUserAgent(ua)
                    .setAllowCrossProtocolRedirects(true)
                    .setConnectTimeoutMs(15_000)
                    .setReadTimeoutMs(20_000)
                    .setKeepPostFor302Redirects(true)
                    .setDefaultRequestProperties(
                        mapOf(
                            "Accept" to "*/*",
                            "Connection" to "keep-alive"
                        )
                    )
                val isHls = target.contains(".m3u8", ignoreCase = true) ||
                    target.contains("/hls/", ignoreCase = true) ||
                    target.contains("/live/", ignoreCase = true)
                val mediaItemBuilder = MediaItem.Builder().setUri(target)
                if (isHls) {
                    mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
                }
                val mediaItem = mediaItemBuilder.build()
                val mediaSource = if (isHls) {
                    HlsMediaSource.Factory(httpFactory)
                        .setAllowChunklessPreparation(true)
                        .createMediaSource(mediaItem)
                } else {
                    DefaultMediaSourceFactory(httpFactory).createMediaSource(mediaItem)
                }
                exoPlayer.stop()
                exoPlayer.setMediaSource(mediaSource)
                exoPlayer.prepare()
                exoPlayer.volume = if (isMuted) 0f else playerVolume
                exoPlayer.playWhenReady = true
                exoPlayer.play()
            }.onFailure { err ->
                playerErrorMessage = "Could not start stream: ${err.localizedMessage ?: "Unknown error"}"
            }
        } else if (!exoPlayer.isPlaying && isPlaying) {
            runCatching { exoPlayer.play() }
        }
        currentChannelUrl = target
        onChannelPlaying(target)
    }

    LaunchedEffect(externalPauseSignal) {
        if (externalPauseSignal > 0) {
            exoPlayer.pause()
            isPlaying = false
        }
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
        currentChannelUrl = filtered[(idx + 1).mod(filtered.size)].streamUrl
    }

    fun prevChannel() {
        if (filtered.isEmpty()) return
        val idx = filtered.indexOfFirst { it.streamUrl == activeChannel?.streamUrl }
        currentChannelUrl = filtered[if (idx <= 0) filtered.lastIndex else idx - 1].streamUrl
    }

    fun moveWatchlist(name: String, delta: Int) {
        val list = categories.toMutableList()
        val idx = list.indexOf(name)
        val newIdx = idx + delta
        if (idx != -1 && newIdx in list.indices) {
            val item = list.removeAt(idx)
            list.add(newIdx, item)
            onSaveWatchlistOrder(list)
        }
    }

    LaunchedEffect(movingWatchlistName, categories) {
        val target = movingWatchlistName ?: return@LaunchedEffect
        val idx = categories.indexOf(target)
        if (idx >= 0) {
            runCatching { watchlistRowState.animateScrollToItem(idx) }
        }
    }

    val playPauseFocus = remember { FocusRequester() }
    val playerSurfaceFocus = remember { FocusRequester() }

    LaunchedEffect(isFullScreen, showOverlayControls, activeChannel?.streamUrl) {
        if (isFullScreen) {
            onRemoteControllerChanged(
                FullScreenRemoteController(
                    isFullScreen = true,
                    isOverlayVisible = showOverlayControls,
                    showOverlay = { showOverlayControls = true },
                    nextChannel = { nextChannel() },
                    prevChannel = { prevChannel() },
                    onBackPressed = {
                        if (showOverlayControls) showOverlayControls = false
                        else onToggleFullScreen(false)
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
        if (isFullScreen) {
            if (showOverlayControls) {
                delay(120)
                runCatching { playPauseFocus.requestFocus() }
            } else {
                delay(120)
                runCatching { playerSurfaceFocus.requestFocus() }
            }
        }
    }

    LaunchedEffect(isFullScreen, showOverlayControls, overlayInteractionTick) {
        if (isFullScreen && showOverlayControls) {
            delay(8000)
            showOverlayControls = false
        }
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
            val activeUrl = currentChannelUrl
            if (activeUrl != null) {
                val chIdx = filtered.indexOfFirst { it.streamUrl == activeUrl }
                if (chIdx >= 0) {
                    runCatching { channelListState.requestScrollToItem(chIdx) }
                }
            }
            val catIdx = categories.indexOf(selectedCategory)
            if (catIdx >= 0) {
                runCatching { watchlistRowState.requestScrollToItem(catIdx) }
            }
        }
        onDispose {}
    }

    @Composable
    fun PlayerSurfaceBox(modifier: Modifier) {
        var playerFocused by remember { mutableStateOf(false) }
        Box(
            modifier = modifier
                .background(Color.Black)
                .focusRequester(playerSurfaceFocus)
                .onFocusChanged { playerFocused = it.isFocused }
                .focusable()
                .border(
                    width = if (!isFullScreen && playerFocused) 2.5.dp else 0.dp,
                    color = if (!isFullScreen && playerFocused) Color(0xFF38BDF8) else Color.Transparent,
                    shape = RoundedCornerShape(10.dp)
                )
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown || event.nativeKeyEvent.repeatCount > 0) return@onPreviewKeyEvent false
                    if (!isFullScreen) {
                        when (event.key) {
                            Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                                onToggleFullScreen(true)
                                true
                            }
                            else -> false
                        }
                    } else if (!showOverlayControls) {
                        when (event.key) {
                            Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                                showOverlayControls = true
                                overlayInteractionTick++
                                true
                            }
                            Key.DirectionUp -> { nextChannel(); true }
                            Key.DirectionDown -> { prevChannel(); true }
                            Key.Back -> { onToggleFullScreen(false); true }
                            else -> false
                        }
                    } else false
                }
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) {
                    if (!isFullScreen) onToggleFullScreen(true)
                    else {
                        showOverlayControls = !showOverlayControls
                        if (showOverlayControls) overlayInteractionTick++
                    }
                }
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = false
                        keepScreenOn = true
                        isFocusable = false
                        isFocusableInTouchMode = false
                    }
                },
                update = { view ->
                    if (view.player !== exoPlayer) {
                        view.player = exoPlayer
                    }
                },
                onRelease = { view ->
                    view.player = null
                },
                modifier = Modifier.fillMaxSize()
            )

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

            AnimatedVisibility(
                visible = showOverlayControls || !isFullScreen,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().focusGroup()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.78f))
                        .onPreviewKeyEvent {
                            if (isFullScreen) overlayInteractionTick++
                            false
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    val isSeekable = durationMs > 0L
                    var trackFocused by remember { mutableStateOf(false) }
                    val fraction = if (isSeekable) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 1f
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .onFocusChanged { trackFocused = it.isFocused }
                            .border(
                                width = if (trackFocused) 1.5.dp else 0.dp,
                                color = if (trackFocused) Color(0xFF38BDF8) else Color.Transparent,
                                shape = RoundedCornerShape(6.dp)
                            )
                            .onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown && isSeekable) {
                                    when (ev.key) {
                                        Key.DirectionLeft -> {
                                            exoPlayer.seekTo((positionMs - 10_000L).coerceAtLeast(0L))
                                            true
                                        }
                                        Key.DirectionRight -> {
                                            exoPlayer.seekTo((positionMs + 10_000L).coerceAtMost(durationMs))
                                            true
                                        }
                                        else -> false
                                    }
                                } else false
                            }
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = if (isSeekable) Color(0xFF38BDF8) else Color(0xFFEF4444),
                            trackColor = Color.White.copy(alpha = 0.25f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TvControlButton(
                                onClick = { prevChannel() },
                                contentDescription = "Previous Channel",
                                icon = Icons.Default.SkipPrevious
                            )
                            TvControlButton(
                                onClick = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                focusRequester = playPauseFocus
                            )
                            TvControlButton(
                                onClick = { nextChannel() },
                                contentDescription = "Next Channel",
                                icon = Icons.Default.SkipNext
                            )
                            if (!isSeekable) {
                                Text("LIVE", color = Color(0xFFEF4444), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 4.dp))
                            }
                            TvControlButton(
                                onClick = {
                                    isMuted = !isMuted
                                    exoPlayer.volume = if (isMuted) 0f else playerVolume
                                },
                                contentDescription = "Mute",
                                icon = if (isMuted || playerVolume == 0f) Icons.Default.VolumeOff else Icons.Default.VolumeUp
                            )
                            TvControlButton(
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
                                contentDescription = "Volume Boost",
                                icon = Icons.Default.GraphicEq,
                                tint = if (boostEnabled) Color(0xFF38BDF8) else Color.White
                            )
                        }
                        TvControlButton(
                            onClick = { onToggleFullScreen(!isFullScreen) },
                            contentDescription = if (isFullScreen) "Short View" else "Full Screen",
                            icon = if (isFullScreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen
                        )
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
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LazyRow(
                    state = watchlistRowState,
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(categories, key = { it }) { cat ->
                        val isSelected = cat == selectedCategory
                        val isMoving = cat == movingWatchlistName
                        var chipFocused by remember { mutableStateOf(false) }
                        val chipRequester = remember(cat) {
                            watchlistRequesters.getOrPut(cat) { FocusRequester() }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = when {
                                isMoving -> Color(0xFFF59E0B)
                                chipFocused -> Color(0xFF38BDF8)
                                isSelected -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier
                                .focusRequester(chipRequester)
                                .onFocusChanged { chipFocused = it.isFocused }
                                .focusable()
                                .border(
                                    width = if (chipFocused || isMoving) 2.dp else 0.dp,
                                    color = if (isMoving) Color.White else if (chipFocused) Color(0xFF38BDF8) else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .onPreviewKeyEvent { ev ->
                                    if (ev.type == KeyEventType.KeyDown) {
                                        if (isMoving) {
                                            when (ev.key) {
                                                Key.DirectionLeft -> { moveWatchlist(cat, -1); true }
                                                Key.DirectionRight -> { moveWatchlist(cat, 1); true }
                                                Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Back -> {
                                                    movingWatchlistName = null
                                                    true
                                                }
                                                else -> false
                                            }
                                        } else {
                                            val isOk = ev.key == Key.DirectionCenter || ev.key == Key.Enter || ev.key == Key.NumPadEnter
                                            if (isOk && ev.nativeKeyEvent.repeatCount >= 1) {
                                                // Long-press OK activates move mode for this watchlist!
                                                movingWatchlistName = cat
                                                true
                                            } else if (isOk) {
                                                onSelectCategory(cat)
                                                true
                                            } else false
                                        }
                                    } else false
                                }
                                .combinedClickable(
                                    onClick = {
                                        if (isMoving) movingWatchlistName = null else onSelectCategory(cat)
                                    },
                                    onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        movingWatchlistName = if (isMoving) null else cat
                                    }
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (isMoving) {
                                    Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.Black)
                                }
                                val chipCount = remember(cat, channels, favouriteUrls, customWatchlists, deadStreamUrls, hideOffline, onlyOffline) {
                                    val wl = customWatchlists.firstOrNull { it.name.equals(cat, ignoreCase = true) }
                                    val baseList = when {
                                        cat == "All" -> channels
                                        cat == "Favourite" -> channels.filter { it.streamUrl in favouriteUrls }
                                        wl != null -> channels.filter {
                                            it.streamUrl in wl.channelUrls ||
                                                it.group.equals(wl.name, ignoreCase = true) ||
                                                it.language.equals(wl.name, ignoreCase = true)
                                        }
                                        else -> channels.filter {
                                            it.language.equals(cat, ignoreCase = true) ||
                                                it.group.equals(cat, ignoreCase = true)
                                        }
                                    }
                                    when {
                                        onlyOffline -> baseList.count { it.health == StreamHealth.OFFLINE || it.streamUrl in deadStreamUrls }
                                        hideOffline -> baseList.count { it.health != StreamHealth.OFFLINE && it.streamUrl !in deadStreamUrls }
                                        else -> baseList.size
                                    }
                                }
                                Text(
                                    text = "$cat ($chipCount)",
                                    maxLines = 1,
                                    softWrap = false,
                                    fontWeight = if (isSelected || isMoving) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isMoving) Color.Black else if (chipFocused) Color.Black else MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
                TvControlButton(
                    onClick = { showAddIptvLinkDialog = true },
                    contentDescription = "Add Channel Link",
                    icon = Icons.Default.AddLink,
                    tint = Color(0xFF38BDF8),
                    sizeDp = 36
                )
                TvControlButton(
                    onClick = { showNewWatchlistDialog = true },
                    contentDescription = "New Watchlist",
                    icon = Icons.Default.PlaylistAdd,
                    tint = MaterialTheme.colorScheme.onSurface,
                    sizeDp = 36
                )
                TvControlButton(
                    onClick = onOpenTvSettings,
                    contentDescription = "TV Settings",
                    icon = Icons.Default.SettingsInputComponent,
                    tint = MaterialTheme.colorScheme.onSurface,
                    sizeDp = 36
                )
            }

            if (movingWatchlistName != null) {
                Text(
                    text = "Move mode: use Left/Right arrows to reorder '$movingWatchlistName', press OK to confirm.",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFBBF24)
                )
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
                TvControlButton(
                    onClick = { if (!isScanningStreams) onScanStreams() },
                    contentDescription = "Check Streams",
                    icon = Icons.Default.NetworkCheck,
                    tint = MaterialTheme.colorScheme.onSurface,
                    sizeDp = 36
                )
            }

            // Search box: highlights on focus WITHOUT auto-opening keyboard; OK enters edit mode and shows keyboard!
            if (!isSearchEditing) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .onFocusChanged { searchFocused = it.isFocused }
                        .focusable()
                        .border(
                            width = if (searchFocused) 2.dp else 1.dp,
                            color = if (searchFocused) Color(0xFF38BDF8) else MaterialTheme.colorScheme.outline,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .background(if (searchFocused) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f) else Color.Transparent)
                        .onPreviewKeyEvent { ev ->
                            if (ev.type == KeyEventType.KeyDown &&
                                (ev.key == Key.DirectionCenter || ev.key == Key.Enter || ev.key == Key.NumPadEnter)
                            ) {
                                isSearchEditing = true
                                true
                            } else false
                        }
                        .clickable { isSearchEditing = true }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFFCBD5E1), modifier = Modifier.size(18.dp))
                    Text(
                        text = if (listSearchQuery.isBlank()) "Search $selectedCategory (press OK to type)" else listSearchQuery,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (listSearchQuery.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                LaunchedEffect(Unit) {
                    runCatching { searchFieldFocus.requestFocus() }
                    keyboard?.show()
                }
                OutlinedTextField(
                    value = listSearchQuery,
                    onValueChange = { listSearchQuery = it },
                    placeholder = { Text("Search $selectedCategory channels...", maxLines = 1) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFFCBD5E1)) },
                    trailingIcon = {
                        IconButton(onClick = {
                            isSearchEditing = false
                            keyboard?.hide()
                        }) {
                            Icon(Icons.Default.Check, contentDescription = "Done Searching")
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(searchFieldFocus)
                        .onPreviewKeyEvent { ev ->
                            if (ev.type == KeyEventType.KeyDown && ev.key == Key.Back) {
                                isSearchEditing = false
                                keyboard?.hide()
                                true
                            } else false
                        }
                )
            }

            LazyColumn(state = channelListState, modifier = Modifier.fillMaxSize()) {
                itemsIndexed(filtered, key = { idx, ch -> "$idx-${ch.streamUrl}" }) { _, ch ->
                    val isFav = ch.streamUrl in favouriteUrls
                    val isPlayingCh = ch.streamUrl == activeChannel?.streamUrl
                    var rowFocused by remember { mutableStateOf(false) }

                    ListItem(
                        colors = ListItemDefaults.colors(
                            containerColor = Color.Transparent,
                            headlineColor = Color(0xFFF8FAFC),
                            supportingColor = Color(0xFF94A3B8)
                        ),
                        headlineContent = {
                            Text(
                                text = "${ch.number}. ${ch.name}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = Color(0xFFF8FAFC),
                                fontWeight = if (isPlayingCh) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        supportingContent = {
                            Text(
                                text = "${ch.language} • ${ch.group}${if (isPlayingCh) " • Playing" else ""}",
                                maxLines = 1,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isPlayingCh) Color(0xFF38BDF8) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingContent = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val currentCustomWl = customWatchlists.firstOrNull { it.name.equals(selectedCategory, ignoreCase = true) }
                                if (currentCustomWl != null && ch.streamUrl in currentCustomWl.channelUrls) {
                                    TvControlButton(
                                        onClick = { onReorderChannelInWatchlist(currentCustomWl.id, ch.streamUrl, -1) },
                                        contentDescription = "Move Channel Up",
                                        icon = Icons.Default.ArrowUpward,
                                        tint = Color(0xFFFBBF24),
                                        sizeDp = 32
                                    )
                                    TvControlButton(
                                        onClick = { onReorderChannelInWatchlist(currentCustomWl.id, ch.streamUrl, 1) },
                                        contentDescription = "Move Channel Down",
                                        icon = Icons.Default.ArrowDownward,
                                        tint = Color(0xFFFBBF24),
                                        sizeDp = 32
                                    )
                                    TvControlButton(
                                        onClick = { onRemoveChannelFromWatchlist(currentCustomWl.id, ch.streamUrl) },
                                        contentDescription = "Remove from Watchlist",
                                        icon = Icons.Default.DeleteOutline,
                                        tint = Color(0xFFEF4444),
                                        sizeDp = 34
                                    )
                                } else if (selectedCategory == "Favourite" && isFav) {
                                    TvControlButton(
                                        onClick = { onToggleFavourite(ch.streamUrl) },
                                        contentDescription = "Remove from Favourite",
                                        icon = Icons.Default.DeleteOutline,
                                        tint = Color(0xFFEF4444),
                                        sizeDp = 34
                                    )
                                }
                                TvControlButton(
                                    onClick = {
                                        if (customWatchlists.isEmpty()) showNewWatchlistDialog = true
                                        else channelForWatchlist = ch
                                    },
                                    contentDescription = "Add to Watchlist",
                                    icon = Icons.Default.PlaylistAddCheck,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    sizeDp = 34
                                )
                                TvControlButton(
                                    onClick = { onToggleFavourite(ch.streamUrl) },
                                    contentDescription = "Favourite",
                                    icon = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    tint = if (isFav) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    sizeDp = 34
                                )
                            }
                        },
                        modifier = Modifier
                            .onFocusChanged { rowFocused = it.isFocused }
                            .focusable()
                            .border(
                                width = if (rowFocused) 2.dp else 0.dp,
                                color = if (rowFocused) Color(0xFF38BDF8) else Color.Transparent,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .background(
                                when {
                                    isPlayingCh -> MaterialTheme.colorScheme.primaryContainer
                                    rowFocused -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                                    else -> Color.Transparent
                                }
                            )
                            .onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown) {
                                    when {
                                        ev.key == Key.DirectionCenter || ev.key == Key.Enter || ev.key == Key.NumPadEnter -> {
                                            currentChannelUrl = ch.streamUrl
                                            true
                                        }
                                        ev.key == Key.Back -> {
                                            val req = watchlistRequesters[selectedCategory]
                                            if (req != null) {
                                                runCatching { req.requestFocus() }
                                                true
                                            } else false
                                        }
                                        else -> false
                                    }
                                } else false
                            }
                            .clickable { currentChannelUrl = ch.streamUrl }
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
                    Key.Zero, Key.One, Key.Two, Key.Three, Key.Four,
                    Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine -> {
                        if (!isSearchEditing) {
                            val d = event.nativeKeyEvent.keyCode - android.view.KeyEvent.KEYCODE_0
                            if (numberBuffer.length < 4) numberBuffer += d.toString()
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
            Row(
                modifier = Modifier.fillMaxSize().padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PlayerSurfaceBox(modifier = Modifier.weight(0.54f).fillMaxHeight())
                ChannelBrowserPanel(modifier = Modifier.weight(0.46f).fillMaxHeight())
            }
        } else {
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
            containerColor = Color(0xFF0F172A),
            titleContentColor = Color(0xFFF8FAFC),
            textContentColor = Color(0xFFE2E8F0),
            title = { Text("Create Watchlist", color = Color(0xFFF8FAFC)) },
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
            containerColor = Color(0xFF0F172A),
            titleContentColor = Color(0xFFF8FAFC),
            textContentColor = Color(0xFFE2E8F0),
            title = { Text("Add to Watchlist", color = Color(0xFFF8FAFC)) },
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

@Composable
fun AboutScreen() {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("About App", "How to Use")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF090D16))
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "About PpsStream TV",
            style = MaterialTheme.typography.headlineSmall,
            color = Color(0xFFF8FAFC),
            fontWeight = FontWeight.Bold
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            tabs.forEachIndexed { idx, label ->
                var focused by remember { mutableStateOf(false) }
                val isSelected = selectedTab == idx
                FilterChip(
                    selected = isSelected,
                    onClick = { selectedTab = idx },
                    label = {
                        Text(
                            text = label,
                            color = if (focused) Color.Black else if (isSelected) Color.White else Color(0xFFE2E8F0),
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = if (focused) Color(0xFF38BDF8) else Color(0xFF1E293B),
                        selectedContainerColor = if (focused) Color(0xFF38BDF8) else Color(0xFF0284C7),
                        labelColor = Color(0xFFE2E8F0),
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier
                        .onFocusChanged { focused = it.isFocused }
                        .border(
                            width = if (focused) 2.dp else 1.dp,
                            color = if (focused) Color(0xFFFDE047) else if (isSelected) Color(0xFF38BDF8) else Color(0xFF334155),
                            shape = RoundedCornerShape(8.dp)
                        )
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (selectedTab == 0) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("PpsStream TV", style = MaterialTheme.typography.titleLarge, color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold)
                            Text("Version 3.17 • Android Mobile & Android TV", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFCBD5E1))
                            Text(
                                "A fast, TV-first IPTV and streaming launcher built with Kotlin, Jetpack Compose, and AndroidX Media3 ExoPlayer. Supports multi-channel .m3u playlists, direct single-stream .m3u8 links, local storage playlist imports, custom watchlists, and D-pad remote navigation.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFE2E8F0)
                            )
                        }
                    }
                }
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Key Features", style = MaterialTheme.typography.titleMedium, color = Color(0xFFF8FAFC), fontWeight = FontWeight.SemiBold)
                            Text("• Built-in default IPTV-Org master source (configured in assets/default_sources.properties and deletable)", color = Color(0xFFCBD5E1))
                            Text("• Direct .m3u8 single-channel URL support (synthesized automatically as playable channels)", color = Color(0xFFCBD5E1))
                            Text("• Local .m3u / .m3u8 file import from device Downloads / storage", color = Color(0xFFCBD5E1))
                            Text("• Custom watchlists with channel counts, reordering (Up/Down), and Favourite toggles", color = Color(0xFFCBD5E1))
                            Text("• High-contrast dark theme designed for TV remotes and phones", color = Color(0xFFCBD5E1))
                        }
                    }
                }
            } else {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("1. Adding Remote Playlists & Single .m3u8 Links", style = MaterialTheme.typography.titleMedium, color = Color(0xFF38BDF8), fontWeight = FontWeight.SemiBold)
                            Text(
                                "Go to Settings → Manage Sources → Add Source. Enter a Source Name, paste your .m3u or direct .m3u8 URL (e.g. http://.../index.m3u8), pick your target watchlist under Assign to List, and press Save. Single-stream .m3u8 links are automatically added as 1 playable channel.",
                                color = Color(0xFFE2E8F0)
                            )
                        }
                    }
                }
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("2. Importing a Local .m3u File", style = MaterialTheme.typography.titleMedium, color = Color(0xFF38BDF8), fontWeight = FontWeight.SemiBold)
                            Text(
                                "Copy your .m3u file into your device Downloads folder. Open Settings → Manage Sources → Add Source, enter a Source Name and target list, then tap 'Pick Local .m3u File Instead' to import it directly without a web URL.",
                                color = Color(0xFFE2E8F0)
                            )
                        }
                    }
                }
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("3. Managing Watchlists & TV Remote Controls", style = MaterialTheme.typography.titleMedium, color = Color(0xFF38BDF8), fontWeight = FontWeight.SemiBold)
                            Text("• Use Up/Down arrows on custom watchlist channels to change their order.", color = Color(0xFFCBD5E1))
                            Text("• Use Add to Watchlist and Favourite icons to organize channels.", color = Color(0xFFCBD5E1))
                            Text("• In Fullscreen Live TV: press OK to show/hide controls, Left/Right to navigate controls (Previous, Play/Pause, Next, Mute, Boost, Exit Fullscreen), and Back to hide controls or exit fullscreen.", color = Color(0xFFCBD5E1))
                        }
                    }
                }
            }
        }
    }
}
