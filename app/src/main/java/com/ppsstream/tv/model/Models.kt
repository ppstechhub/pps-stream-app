package com.ppsstream.tv.model

import kotlinx.serialization.Serializable

enum class StreamHealth {
    UNKNOWN,
    ONLINE,
    OFFLINE
}

@Serializable
data class Channel(
    val number: Int,
    val name: String,
    val logoUrl: String?,
    val group: String,         // Dynamic category from playlist metadata
    val language: String,      // Strict normalized language from metadata (Telugu, Hindi, English, etc.)
    val streamUrl: String,
    val sourceName: String = "",
    val userAgent: String? = null,
    val health: StreamHealth = StreamHealth.UNKNOWN
)

@Serializable
data class CustomWatchlist(
    val id: String,
    val name: String,
    val channelUrls: List<String> = emptyList()
)

@Serializable
data class SourceEntry(
    val id: String,
    val name: String,
    val url: String,
    val targetLanguage: String = "Auto",
    val isLocal: Boolean = false,
    val userAgent: String? = null,
    val isDefault: Boolean = false
)

@Serializable
data class StreamingApp(
    val id: String,
    val name: String,
    val packageName: String? = null,
    val launchUrl: String? = null,
    val category: String = "Streaming",
    val lastOpenedAt: Long? = null
)

@Serializable
data class TvSourceConfig(
    val sources: List<SourceEntry> = emptyList(),
    val defaultCategory: String = "All",
    val favouriteUrls: List<String> = emptyList(),
    val deadStreamUrls: List<String> = emptyList(),
    val customWatchlists: List<CustomWatchlist> = emptyList(),
    val watchlistOrder: List<String> = emptyList(),
    val defaultLaunchPage: String = "HOME", // HOME, LIVE_TV, LIVE_TV_FULLSCREEN, APPS, SEARCH, SETTINGS
    val deletedDefaultSourceIds: List<String> = emptyList()
)
