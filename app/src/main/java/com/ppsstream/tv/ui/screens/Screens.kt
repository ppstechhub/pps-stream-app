package com.ppsstream.tv.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.ppsstream.tv.model.Channel
import com.ppsstream.tv.model.StreamingApp
import com.ppsstream.tv.model.TvSourceConfig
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
                    Row(modifier = Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LiveTv, contentDescription = null, modifier = Modifier.size(36.dp))
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text("Live TV", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = if (sourceConfig.isConfigured) "$channelCount channels ready" else "Tap to configure playlist",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
                Card(
                    modifier = Modifier.weight(1f).clickable(onClick = onOpenTvSettings),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.SettingsInputComponent, contentDescription = null)
                        Text("TV Settings", style = MaterialTheme.typography.titleMedium)
                        Text("Scan/URL/file", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        if (recentApps.isNotEmpty()) {
            item {
                Text("Recently Watched Streaming", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(recentApps.take(5), key = { it.id }) { app ->
                        StreamingAppCard(app = app, modifier = Modifier.width(150.dp), onClick = { onLaunchApp(app) })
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
                Text("All Streaming Apps", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onOpenAddApp) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Add App")
                }
            }
        }
        items(allApps.chunked(3)) { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { app ->
                    StreamingAppCard(app = app, modifier = Modifier.weight(1f), onClick = { onLaunchApp(app) })
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun StreamingAppCard(app: StreamingApp, modifier: Modifier, onClick: () -> Unit) {
    Card(modifier = modifier.clickable(onClick = onClick), shape = RoundedCornerShape(14.dp)) {
        Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.OndemandVideo, contentDescription = app.name, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(6.dp))
            Text(app.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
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
        items(matchingChannels.take(15)) { ch ->
            ListItem(
                headlineContent = { Text("${ch.number}. ${ch.name}") },
                supportingContent = { Text(ch.group) },
                modifier = Modifier.clickable { onSelectChannel(ch) }
            )
        }
        items(matchingApps) { app ->
            ListItem(
                headlineContent = { Text(app.name) },
                supportingContent = { Text(app.category) },
                modifier = Modifier.clickable { onLaunchApp(app) }
            )
        }
    }
}

@Composable
fun LiveTvPanel(
    channels: List<Channel>,
    initialCategory: String,
    isFullScreen: Boolean,
    onToggleFullScreen: (Boolean) -> Unit,
    onOpenTvSettings: () -> Unit,
    statusMessage: String?
) {
    val context = LocalContext.current
    val activity = context as? Activity

    var category by remember(initialCategory) { mutableStateOf(initialCategory) }
    val categories = listOf("All", "Telugu", "Hindi", "English", "Cartoon")
    val filtered = remember(channels, category) {
        if (category == "All") channels else channels.filter { it.group.contains(category, ignoreCase = true) }
    }

    var currentIndex by remember { mutableIntStateOf(0) }
    var numberBuffer by remember { mutableStateOf("") }
    var showFsControls by remember { mutableStateOf(false) }

    val currentChannel = filtered.getOrNull(currentIndex)

    fun nextChannel() {
        if (filtered.isNotEmpty()) currentIndex = (currentIndex + 1) % filtered.size
    }

    fun prevChannel() {
        if (filtered.isNotEmpty()) currentIndex = if (currentIndex - 1 < 0) filtered.lastIndex else currentIndex - 1
    }

    LaunchedEffect(numberBuffer) {
        if (numberBuffer.isNotEmpty()) {
            delay(1200)
            val target = numberBuffer.toIntOrNull()
            if (target != null) {
                val idx = filtered.indexOfFirst { it.number == target }
                if (idx != -1) currentIndex = idx
            }
            numberBuffer = ""
        }
    }

    LaunchedEffect(isFullScreen, showFsControls) {
        if (isFullScreen && showFsControls) {
            delay(4000)
            showFsControls = false
        }
    }

    DisposableEffect(isFullScreen) {
        val window = activity?.window
        if (isFullScreen) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            window?.let {
                WindowCompat.getInsetsController(it, it.decorView).hide(WindowInsetsCompat.Type.systemBars())
            }
        } else {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            window?.let {
                WindowCompat.getInsetsController(it, it.decorView).show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {}
    }

    val exoPlayer = remember { ExoPlayer.Builder(context).build().apply { playWhenReady = true } }
    LaunchedEffect(currentChannel?.streamUrl) {
        currentChannel?.let {
            exoPlayer.setMediaItem(MediaItem.fromUri(it.streamUrl))
            exoPlayer.prepare()
            exoPlayer.play()
        }
    }
    DisposableEffect(Unit) { onDispose { exoPlayer.release() } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        if (isFullScreen) { showFsControls = !showFsControls; true } else false
                    }
                    Key.DirectionUp -> { nextChannel(); true }
                    Key.DirectionDown -> { prevChannel(); true }
                    Key.Zero, Key.One, Key.Two, Key.Three, Key.Four,
                    Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine -> {
                        val d = event.nativeKeyEvent.keyCode - android.view.KeyEvent.KEYCODE_0
                        if (numberBuffer.length < 4) numberBuffer += d.toString()
                        true
                    }
                    Key.Back -> {
                        if (isFullScreen) {
                            if (showFsControls) showFsControls = false else onToggleFullScreen(false)
                            true
                        } else false
                    }
                    else -> false
                }
            }
    ) {
        if (isFullScreen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { showFsControls = !showFsControls }
            ) {
                AndroidView(
                    factory = { ctx -> PlayerView(ctx).apply { player = exoPlayer; useController = false; keepScreenOn = true } },
                    modifier = Modifier.fillMaxSize()
                )
                AnimatedVisibility(
                    visible = showFsControls,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(20.dp)
                ) {
                    Surface(color = Color.Black.copy(alpha = 0.8f), shape = RoundedCornerShape(16.dp)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("CH ${currentChannel?.number ?: "-"} ${currentChannel?.name.orEmpty()}", color = Color.White)
                            IconButton(onClick = { prevChannel() }) {
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = Color.White)
                            }
                            IconButton(onClick = { nextChannel() }) {
                                Icon(Icons.Default.KeyboardArrowUp, contentDescription = null, tint = Color.White)
                            }
                            Button(onClick = { showFsControls = false; onToggleFullScreen(false) }) {
                                Icon(Icons.Default.FullscreenExit, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Short View")
                            }
                        }
                    }
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = currentChannel?.let { "CH ${it.number} • ${it.name}" } ?: (statusMessage ?: "No channels loaded"),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    OutlinedButton(onClick = onOpenTvSettings) {
                        Icon(Icons.Default.SettingsInputComponent, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("TV Settings")
                    }
                }

                Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black)) {
                    AndroidView(
                        factory = { ctx -> PlayerView(ctx).apply { player = exoPlayer; useController = false; keepScreenOn = true } },
                        modifier = Modifier.fillMaxSize()
                    )
                    Row(
                        modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp)
                            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    ) {
                        IconButton(onClick = { prevChannel() }) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = Color.White)
                        }
                        IconButton(onClick = { nextChannel() }) {
                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = null, tint = Color.White)
                        }
                        IconButton(onClick = { onToggleFullScreen(true) }) {
                            Icon(Icons.Default.Fullscreen, contentDescription = null, tint = Color.White)
                        }
                    }
                }

                ScrollableTabRow(selectedTabIndex = categories.indexOf(category).coerceAtLeast(0)) {
                    categories.forEach { cat ->
                        Tab(selected = cat == category, onClick = { category = cat; currentIndex = 0 }, text = { Text(cat) })
                    }
                }

                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(filtered) { index, ch ->
                        ListItem(
                            headlineContent = { Text("${ch.number}. ${ch.name}") },
                            supportingContent = { Text(ch.group) },
                            modifier = Modifier
                                .clickable { currentIndex = index }
                                .background(if (index == currentIndex) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        )
                    }
                }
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
