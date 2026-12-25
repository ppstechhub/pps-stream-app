package com.ppsstream.tv.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ppsstream.tv.model.Channel
import com.ppsstream.tv.model.SourceEntry
import com.ppsstream.tv.model.StreamingApp
import com.ppsstream.tv.model.TvSourceConfig
import com.ppsstream.tv.parser.M3uParser
import kotlinx.coroutines.Dispatchers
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
    private val json = Json { ignoreUnknownKeys = true }

    private val appsKey = stringPreferencesKey("streaming_apps_json")
    private val sourcesKey = stringPreferencesKey("tv_sources_json")
    private val defaultCatKey = stringPreferencesKey("default_category")
    private val favsKey = stringPreferencesKey("favourite_urls_json")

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
        val sourcesRaw = prefs[sourcesKey]
        val sources = if (sourcesRaw.isNullOrBlank()) emptyList()
        else runCatching { json.decodeFromString<List<SourceEntry>>(sourcesRaw) }.getOrDefault(emptyList())

        val favRaw = prefs[favsKey]
        val favs = if (favRaw.isNullOrBlank()) emptyList()
        else runCatching { json.decodeFromString<List<String>>(favRaw) }.getOrDefault(emptyList())

        TvSourceConfig(
            sources = sources,
            defaultCategory = prefs[defaultCatKey] ?: "All",
            favouriteUrls = favs
        )
    }

    val allStreamingAppsFlow: Flow<List<StreamingApp>> = context.appDataStore.data.map { prefs ->
        decodeApps(prefs[appsKey])
    }

    val recentStreamingAppsFlow: Flow<List<StreamingApp>> = allStreamingAppsFlow.map { list ->
        list.filter { it.lastOpenedAt != null }
            .sortedByDescending { it.lastOpenedAt }
            .take(5)
    }

    suspend fun upsertSource(entry: SourceEntry): SourceEntry {
        val finalEntry = if (entry.id.isBlank()) entry.copy(id = UUID.randomUUID().toString()) else entry
        context.appDataStore.edit { prefs ->
            val current = decodeSources(prefs[sourcesKey]).toMutableList()
            val idx = current.indexOfFirst { it.id == finalEntry.id }
            if (idx >= 0) current[idx] = finalEntry else current.add(finalEntry)
            prefs[sourcesKey] = json.encodeToString(current)
        }
        return finalEntry
    }

    suspend fun deleteSource(sourceId: String) {
        context.appDataStore.edit { prefs ->
            val updated = decodeSources(prefs[sourcesKey]).filterNot { it.id == sourceId }
            prefs[sourcesKey] = json.encodeToString(updated)
        }
        runCatching { cacheFileFor(sourceId).delete() }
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
            if (file.exists()) {
                merged.addAll(M3uParser.parse(file.readText(), src.targetLanguage, src.name))
            }
        }
        Pair(M3uParser.mergeAndSort(merged), successCount)
    }

    suspend fun loadCachedMergedChannels(sources: List<SourceEntry>): List<Channel> = withContext(Dispatchers.IO) {
        val merged = mutableListOf<Channel>()
        for (src in sources) {
            val file = cacheFileFor(src.id)
            if (file.exists()) {
                merged.addAll(M3uParser.parse(file.readText(), src.targetLanguage, src.name))
            }
        }
        M3uParser.mergeAndSort(merged)
    }

    suspend fun toggleFavourite(streamUrl: String) {
        context.appDataStore.edit { prefs ->
            val current = decodeFavs(prefs[favsKey]).toMutableSet()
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

    private fun decodeSources(raw: String?): List<SourceEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<SourceEntry>>(raw) }.getOrDefault(emptyList())
    }

    private fun decodeFavs(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
    }
}
