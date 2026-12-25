package com.ppsstream.tv.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ppsstream.tv.model.Channel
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

val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "pps_stream_prefs")

class AppRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    private val appsKey = stringPreferencesKey("streaming_apps_json")
    private val playlistUrlKey = stringPreferencesKey("playlist_url")
    private val defaultCatKey = stringPreferencesKey("default_category")
    private val configuredKey = booleanPreferencesKey("live_tv_configured")

    private val cacheFile: File
        get() = File(context.filesDir, "cached_playlist.m3u")

    private val defaultApps = listOf(
        StreamingApp("hotstar", "JioHotstar", "in.startv.hotstar", "https://www.hotstar.com"),
        StreamingApp("prime", "Prime Video", "com.amazon.avod.thirdpartyclient", "https://www.primevideo.com"),
        StreamingApp("netflix", "Netflix", "com.netflix.mediaclient", "https://www.netflix.com"),
        StreamingApp("aha", "aha Telugu", "ahaflix.tv", "https://www.aha.video"),
        StreamingApp("sonyliv", "SonyLIV", "com.sonyliv", "https://www.sonyliv.com"),
        StreamingApp("zee5", "ZEE5", "com.graymatrix.did", "https://www.zee5.com")
    )

    val sourceConfigFlow: Flow<TvSourceConfig> = context.appDataStore.data.map { prefs ->
        TvSourceConfig(
            playlistUrl = prefs[playlistUrlKey].orEmpty(),
            defaultCategory = prefs[defaultCatKey] ?: "All",
            isConfigured = prefs[configuredKey] ?: false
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

    suspend fun saveSourceConfig(url: String, defaultCategory: String) {
        context.appDataStore.edit { prefs ->
            prefs[playlistUrlKey] = url.trim()
            prefs[defaultCatKey] = defaultCategory.ifBlank { "All" }
            prefs[configuredKey] = url.isNotBlank() || cacheFile.exists()
        }
    }

    suspend fun fetchAndCachePlaylist(url: String): Result<List<Channel>> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                requestMethod = "GET"
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            cacheFile.writeText(body)
            M3uParser.parse(body)
        }
    }

    suspend fun saveLocalPlaylist(content: String, category: String): List<Channel> = withContext(Dispatchers.IO) {
        cacheFile.writeText(content)
        context.appDataStore.edit { prefs ->
            prefs[defaultCatKey] = category.ifBlank { "All" }
            prefs[configuredKey] = true
        }
        M3uParser.parse(content)
    }

    suspend fun loadCachedChannels(): List<Channel> = withContext(Dispatchers.IO) {
        if (!cacheFile.exists()) emptyList()
        else M3uParser.parse(cacheFile.readText())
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
}
