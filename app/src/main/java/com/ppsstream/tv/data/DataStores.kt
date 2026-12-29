package com.ppsstream.tv.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ppsstream.tv.model.Channel
import com.ppsstream.tv.model.CustomWatchlist
import com.ppsstream.tv.model.SourceEntry
import com.ppsstream.tv.model.StreamingApp
import com.ppsstream.tv.model.StreamHealth
import com.ppsstream.tv.model.TvSourceConfig
import com.ppsstream.tv.parser.M3uParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "pps_stream_prefs_v2")

class AppRepository(private val context: Context) {

    companion object {
        const val DEFAULT_PPS_TV_SOURCE_ID = "default_pps_tv_channels_01"
        private const val DEFAULT_SOURCE_PROPS_ASSET = "default_sources.properties"
    }

    private fun loadDefaultMasterSource(): SourceEntry {
        val props = java.util.Properties()
        runCatching {
            context.assets.open(DEFAULT_SOURCE_PROPS_ASSET).use { props.load(it) }
        }
        val id = props.getProperty("default.source.id", DEFAULT_PPS_TV_SOURCE_ID).trim().ifBlank { DEFAULT_PPS_TV_SOURCE_ID }
        val name = props.getProperty("default.source.name", "PPS TV Channels").trim().ifBlank { "PPS TV Channels" }
        val assetName = props.getProperty("default.source.asset", "pps_tv_stream_channels_01.m3u").trim()
        val lang = props.getProperty("default.source.target_language", "All").trim().ifBlank { "All" }
        val ua = props.getProperty("default.source.user_agent", "VLC/3.0.20 LibVLC/3.0.20").trim().ifBlank { null }
        val cacheFile = cacheFileFor(id)
        if (!cacheFile.exists() && assetName.isNotBlank()) {
            runCatching {
                context.assets.open(assetName).use { input ->
                    cacheFile.parentFile?.mkdirs()
                    cacheFile.writeBytes(input.readBytes())
                }
            }
        }
        return SourceEntry(
            id = id,
            name = name,
            url = "local://$id",
            targetLanguage = lang,
            isLocal = true,
            userAgent = ua,
            isDefault = true
        )
    }

    private val json = Json { ignoreUnknownKeys = true }

    private val appsKey = stringPreferencesKey("streaming_apps_json")
    private val sourcesKey = stringPreferencesKey("tv_sources_json")
    private val defaultCatKey = stringPreferencesKey("default_category")
    private val defaultLaunchPageKey = stringPreferencesKey("default_launch_page")
    private val favsKey = stringPreferencesKey("favourite_urls_json")
    private val deadKey = stringPreferencesKey("dead_stream_urls_json")
    private val watchlistsKey = stringPreferencesKey("custom_watchlists_json")
    private val watchlistOrderKey = stringPreferencesKey("watchlist_order_json")
    private val deletedDefaultsKey = stringPreferencesKey("deleted_default_source_ids_json")
    private val manualChannelsKey = stringPreferencesKey("manual_channels_json")

    private val cacheDir: File
        get() = File(context.filesDir, "source_cache").apply { mkdirs() }

    private fun cacheFileFor(sourceId: String) = File(cacheDir, "$sourceId.m3u")

    private val defaultApps = listOf(
        StreamingApp("hotstar", "JioHotstar", "in.startv.hotstar", "https://www.hotstar.com"),
        StreamingApp("prime", "Prime Video", "com.amazon.avod.thirdpartyclient", "https://www.primevideo.com"),
        StreamingApp("netflix", "Netflix", "com.netflix.mediaclient", "https://www.netflix.com"),
        StreamingApp("aha", "aha Telugu", "ahaflix.tv", "https://www.aha.video"),
        StreamingApp("sonyliv", "SonyLIV", "com.sonyliv", "https://www.sonyliv.com"),
        StreamingApp("zee5", "ZEE5", "com.graymatrix.did", "https://www.zee5.com"),
        StreamingApp("youtube", "YouTube", "com.google.android.youtube.tv", "https://www.youtube.com"),
        StreamingApp("etvwin", "ETV Win", "com.etvwin.mobile", "https://www.etvwin.com")
    )

    val sourceConfigFlow: Flow<TvSourceConfig> = context.appDataStore.data.map { prefs ->
        val deletedDefaults = decodeList<String>(prefs[deletedDefaultsKey]).toSet()
        val storedSources = decodeList<SourceEntry>(prefs[sourcesKey])
        val effectiveSources = buildList {
            val defaultMaster = loadDefaultMasterSource()
            if (DEFAULT_PPS_TV_SOURCE_ID !in deletedDefaults && storedSources.none { it.id == DEFAULT_PPS_TV_SOURCE_ID || it.url == defaultMaster.url }) {
                add(defaultMaster)
            }
            addAll(storedSources)
        }
        TvSourceConfig(
            sources = effectiveSources,
            defaultCategory = prefs[defaultCatKey] ?: "All",
            favouriteUrls = decodeList<String>(prefs[favsKey]),
            deadStreamUrls = decodeList<String>(prefs[deadKey]),
            customWatchlists = decodeList<CustomWatchlist>(prefs[watchlistsKey]),
            watchlistOrder = decodeList<String>(prefs[watchlistOrderKey]),
            defaultLaunchPage = prefs[defaultLaunchPageKey] ?: "HOME",
            deletedDefaultSourceIds = deletedDefaults.toList()
        )
    }

    val allStreamingAppsFlow: Flow<List<StreamingApp>> = context.appDataStore.data.map { prefs ->
        val raw = prefs[appsKey]
        if (raw.isNullOrBlank()) defaultApps
        else runCatching { json.decodeFromString<List<StreamingApp>>(raw) }.getOrDefault(defaultApps)
    }

    val recentStreamingAppsFlow: Flow<List<StreamingApp>> = allStreamingAppsFlow.map { list ->
        list.filter { it.lastOpenedAt != null }
            .sortedByDescending { it.lastOpenedAt }
            .take(5)
    }

    suspend fun upsertSource(entry: SourceEntry): SourceEntry {
        val finalEntry = if (entry.id.isBlank()) entry.copy(id = UUID.randomUUID().toString()) else entry
        context.appDataStore.edit { prefs ->
            val current = decodeList<SourceEntry>(prefs[sourcesKey]).toMutableList()
            val idx = current.indexOfFirst { it.id == finalEntry.id }
            if (idx >= 0) current[idx] = finalEntry else current.add(finalEntry)
            prefs[sourcesKey] = json.encodeToString(current)
        }
        return finalEntry
    }

    suspend fun deleteSource(sourceId: String) {
        context.appDataStore.edit { prefs ->
            if (sourceId == DEFAULT_PPS_TV_SOURCE_ID || sourceId == "default_pps_tv_channels_01") {
                val deleted = decodeList<String>(prefs[deletedDefaultsKey]).toMutableSet()
                deleted.add(sourceId)
                prefs[deletedDefaultsKey] = json.encodeToString(deleted.toList())
            }
            val updated = decodeList<SourceEntry>(prefs[sourcesKey]).filterNot { it.id == sourceId }
            prefs[sourcesKey] = json.encodeToString(updated)
        }
        runCatching { cacheFileFor(sourceId).delete() }
    }

    suspend fun restoreDefaultSource() {
        context.appDataStore.edit { prefs ->
            val deleted = decodeList<String>(prefs[deletedDefaultsKey]).toMutableSet()
            deleted.remove(DEFAULT_PPS_TV_SOURCE_ID)
            prefs[deletedDefaultsKey] = json.encodeToString(deleted.toList())
        }
    }

    suspend fun saveLocalSourceContent(name: String, targetLanguage: String, content: String): SourceEntry =
        withContext(Dispatchers.IO) {
            val id = UUID.randomUUID().toString()
            cacheFileFor(id).writeText(content)
            val entry = SourceEntry(
                id = id,
                name = name.ifBlank { "Local Playlist" },
                url = "local://$id",
                targetLanguage = targetLanguage,
                isLocal = true
            )
            upsertSource(entry)
            entry
        }

    suspend fun fetchSource(entry: SourceEntry): Result<Unit> = withContext(Dispatchers.IO) {
        if (entry.isLocal) return@withContext Result.success(Unit)
        runCatching {
            val conn = (URL(entry.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                requestMethod = "GET"
                entry.userAgent?.takeIf { it.isNotBlank() }?.let { setRequestProperty("User-Agent", it) }
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            cacheFileFor(entry.id).writeText(body)
        }
    }

    suspend fun syncAllSources(sources: List<SourceEntry>): Pair<List<Channel>, Int> = withContext(Dispatchers.IO) {
        var successCount = 0
        val merged = mutableListOf<Channel>()
        for (src in sources) {
            if (!src.isLocal) {
                val res = fetchSource(src)
                if (res.isSuccess) successCount++
            } else {
                successCount++
            }
            val file = cacheFileFor(src.id)
            val parsed = if (file.exists()) {
                M3uParser.parse(file.readText(), src.targetLanguage, src.name, src.userAgent, src.url)
            } else {
                emptyList()
            }
            if (parsed.isNotEmpty()) {
                merged.addAll(parsed)
            } else if (!src.isLocal && src.url.startsWith("http", ignoreCase = true)) {
                val fallback = M3uParser.parse("#EXTM3U\n", src.targetLanguage, src.name, src.userAgent, src.url)
                merged.addAll(fallback)
            }
        }
        val manual = loadManualChannels()
        Pair(M3uParser.mergeAndSort(merged + manual), successCount)
    }


    suspend fun addManualChannelToWatchlist(name: String, streamUrl: String, watchlistId: String?, userAgent: String? = null) {
        val cleanName = name.trim().ifBlank { "Custom Channel" }
        val cleanUrl = streamUrl.trim()
        if (cleanUrl.isEmpty()) return
        val newCh = Channel(
            number = 0,
            name = cleanName,
            logoUrl = null,
            group = "Custom",
            language = "Custom",
            streamUrl = cleanUrl,
            sourceName = "Manual",
            userAgent = userAgent?.trim()?.ifBlank { "VLC/3.0.20 LibVLC/3.0.20" }
        )
        context.appDataStore.edit { prefs ->
            val currentManual = decodeList<Channel>(prefs[manualChannelsKey]).toMutableList()
            currentManual.removeAll { it.streamUrl == cleanUrl }
            currentManual.add(newCh)
            prefs[manualChannelsKey] = json.encodeToString(currentManual)

            if (watchlistId != null) {
                val updatedWl = decodeList<CustomWatchlist>(prefs[watchlistsKey]).map { wl ->
                    if (wl.id != watchlistId) wl
                    else wl.copy(channelUrls = (wl.channelUrls + cleanUrl).distinct())
                }
                prefs[watchlistsKey] = json.encodeToString(updatedWl)
            }
        }
    }

    suspend fun loadManualChannels(): List<Channel> {
        var result: List<Channel> = emptyList()
        context.appDataStore.edit { prefs ->
            result = decodeList<Channel>(prefs[manualChannelsKey])
        }
        return result
    }

    suspend fun loadCachedMergedChannels(sources: List<SourceEntry>, deadUrls: Set<String> = emptySet()): List<Channel> =
        withContext(Dispatchers.IO) {
            val merged = mutableListOf<Channel>()
            for (src in sources) {
                val file = cacheFileFor(src.id)
                if (file.exists()) {
                    val parsed = M3uParser.parse(file.readText(), src.targetLanguage, src.name, src.userAgent, src.url)
                merged.addAll(parsed)
                }
            }
            val manual = loadManualChannels()
            M3uParser.mergeAndSort(merged + manual).map { ch ->
                if (ch.streamUrl in deadUrls) ch.copy(health = StreamHealth.OFFLINE) else ch
            }
        }

    suspend fun checkStreamHealth(channels: List<Channel>, existingDead: Set<String>): List<Channel> =
        withContext(Dispatchers.IO) {
            coroutineScope {
                val sample = channels.take(120)
                val results = sample.map { ch ->
                    async {
                        val alive = probeUrl(ch.streamUrl, ch.userAgent)
                        ch.streamUrl to if (alive) StreamHealth.ONLINE else StreamHealth.OFFLINE
                    }
                }.awaitAll().toMap()

                val newlyDead = results.filterValues { it == StreamHealth.OFFLINE }.keys
                val updatedDead = (existingDead + newlyDead) - results.filterValues { it == StreamHealth.ONLINE }.keys

                context.appDataStore.edit { prefs ->
                    prefs[deadKey] = json.encodeToString(updatedDead.toList())
                }

                channels.map { ch ->
                    when {
                        results[ch.streamUrl] != null -> ch.copy(health = results.getValue(ch.streamUrl))
                        ch.streamUrl in updatedDead -> ch.copy(health = StreamHealth.OFFLINE)
                        else -> ch
                    }
                }
            }
        }

    private fun probeUrl(streamUrl: String, userAgent: String? = null): Boolean {
        return runCatching {
            val conn = (URL(streamUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 4000
                readTimeout = 4000
                requestMethod = "GET"
                setRequestProperty("User-Agent", userAgent?.takeIf { it.isNotBlank() } ?: "VLC/3.0.20 LibVLC/3.0.20")
            }
            val code = conn.responseCode
            if (code !in 200..299 && code != 206) {
                conn.disconnect()
                return@runCatching false
            }
            val preview = conn.inputStream.bufferedReader().use { r ->
                val buf = CharArray(256)
                val n = r.read(buf)
                if (n > 0) String(buf, 0, n) else ""
            }
            conn.disconnect()
            if (streamUrl.contains(".m3u8", ignoreCase = true)) {
                preview.contains("#EXTM3U", ignoreCase = true)
            } else {
                preview.isNotEmpty()
            }
        }.getOrDefault(false)
    }

    suspend fun markStreamOffline(streamUrl: String) {
        context.appDataStore.edit { prefs ->
            val current = decodeList<String>(prefs[deadKey]).toMutableSet()
            current.add(streamUrl)
            prefs[deadKey] = json.encodeToString(current.toList())
        }
    }


    suspend fun createWatchlist(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        context.appDataStore.edit { prefs ->
            val current = decodeList<CustomWatchlist>(prefs[watchlistsKey]).toMutableList()
            if (current.none { it.name.equals(clean, ignoreCase = true) }) {
                current.add(CustomWatchlist(id = UUID.randomUUID().toString(), name = clean))
                prefs[watchlistsKey] = json.encodeToString(current)
            }
        }
    }

    suspend fun deleteWatchlist(watchlistId: String) {
        context.appDataStore.edit { prefs ->
            val updated = decodeList<CustomWatchlist>(prefs[watchlistsKey]).filterNot { it.id == watchlistId }
            prefs[watchlistsKey] = json.encodeToString(updated)
        }
    }



    suspend fun reorderChannelInWatchlist(watchlistId: String, streamUrl: String, delta: Int) {
        val targetUrl = streamUrl.trim()
        context.appDataStore.edit { prefs ->
            val updated = decodeList<CustomWatchlist>(prefs[watchlistsKey]).map { wl ->
                if (wl.id != watchlistId) wl
                else {
                    val list = wl.channelUrls.map { it.trim() }.toMutableList()
                    val idx = list.indexOfFirst { it.equals(targetUrl, ignoreCase = true) }
                    val newIdx = idx + delta
                    if (idx != -1 && newIdx in list.indices) {
                        val item = list.removeAt(idx)
                        list.add(newIdx, item)
                    }
                    wl.copy(channelUrls = list)
                }
            }
            prefs[watchlistsKey] = json.encodeToString(updated)
        }
    }

    suspend fun removeChannelFromWatchlist(watchlistId: String, streamUrl: String) {
        context.appDataStore.edit { prefs ->
            val updated = decodeList<CustomWatchlist>(prefs[watchlistsKey]).map { wl ->
                if (wl.id != watchlistId) wl
                else wl.copy(channelUrls = wl.channelUrls.filterNot { it == streamUrl })
            }
            prefs[watchlistsKey] = json.encodeToString(updated)
        }
    }


    private fun syncedMarkerFile(sourceId: String) = File(cacheDir, "$sourceId.synced")

    fun hasMissingCache(sources: List<SourceEntry>): Boolean =
        sources.any { src ->
            !src.isLocal && !cacheFileFor(src.id).exists() && !syncedMarkerFile(src.id).exists()
        }

    fun markSourceSyncedOnce(sources: List<SourceEntry>) {
        sources.filter { !it.isLocal }.forEach { src ->
            runCatching { syncedMarkerFile(src.id).writeText("1") }
        }
    }

    suspend fun addChannelToWatchlist(watchlistId: String, streamUrl: String) {
        val cleanUrl = streamUrl.trim()
        if (cleanUrl.isEmpty()) return
        context.appDataStore.edit { prefs ->
            val updated = decodeList<CustomWatchlist>(prefs[watchlistsKey]).map { wl ->
                if (wl.id != watchlistId) wl
                else wl.copy(channelUrls = (wl.channelUrls + cleanUrl).distinct())
            }
            prefs[watchlistsKey] = json.encodeToString(updated)
        }
    }

    suspend fun toggleChannelInWatchlist(watchlistId: String, streamUrl: String) {
        context.appDataStore.edit { prefs ->
            val updated = decodeList<CustomWatchlist>(prefs[watchlistsKey]).map { wl ->
                if (wl.id != watchlistId) wl
                else {
                    val set = wl.channelUrls.toMutableSet()
                    if (!set.add(streamUrl)) set.remove(streamUrl)
                    wl.copy(channelUrls = set.toList())
                }
            }
            prefs[watchlistsKey] = json.encodeToString(updated)
        }
    }



    suspend fun saveDefaultCategory(category: String) {
        context.appDataStore.edit { prefs ->
            prefs[defaultCatKey] = category.ifBlank { "All" }
        }
    }

    suspend fun saveDefaultLaunchPage(page: String) {
        context.appDataStore.edit { prefs ->
            prefs[defaultLaunchPageKey] = page.ifBlank { "HOME" }
        }
    }

    suspend fun saveWatchlistOrder(order: List<String>) {
        context.appDataStore.edit { prefs ->
            prefs[watchlistOrderKey] = json.encodeToString(order)
        }
    }

    suspend fun toggleFavourite(streamUrl: String) {
        context.appDataStore.edit { prefs ->
            val current = decodeList<String>(prefs[favsKey]).toMutableSet()
            if (!current.add(streamUrl)) current.remove(streamUrl)
            prefs[favsKey] = json.encodeToString(current.toList())
        }
    }

    suspend fun addStreamingApp(name: String, packageName: String, launchUrl: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val item = StreamingApp(
            id = UUID.randomUUID().toString(),
            name = clean,
            packageName = packageName.trim().ifBlank { null },
            launchUrl = launchUrl.trim().ifBlank { null }
        )
        context.appDataStore.edit { prefs ->
            val current = decodeApps(prefs[appsKey])
            prefs[appsKey] = json.encodeToString(current + item)
        }
    }

    suspend fun markAppOpened(appId: String) {
        val now = System.currentTimeMillis()
        context.appDataStore.edit { prefs ->
            val updated = decodeApps(prefs[appsKey]).map {
                if (it.id == appId) it.copy(lastOpenedAt = now) else it
            }
            prefs[appsKey] = json.encodeToString(updated)
        }
    }

    private fun decodeApps(raw: String?): List<StreamingApp> {
        if (raw.isNullOrBlank()) return defaultApps
        return runCatching { json.decodeFromString<List<StreamingApp>>(raw) }.getOrDefault(defaultApps)
    }

    private inline fun <reified T> decodeList(raw: String?): List<T> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<T>>(raw) }.getOrDefault(emptyList())
    }
}
