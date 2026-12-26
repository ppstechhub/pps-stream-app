package com.ppsstream.tv.model

import kotlinx.serialization.Serializable

enum class StreamHealth {
    UNKNOWN,
    ONLINE,
    OFFLINE
}

data class Channel(
    val number: Int,
    val name: String,
    val logoUrl: String?,
    val group: String,      // Strict canonical category: Telugu, Hindi, English, Kids, Sports, News, Movies, Infotainment, Documentary, Other
    val streamUrl: String,
    val sourceName: String = "",
    val userAgent: String? = null,
    val health: StreamHealth = StreamHealth.UNKNOWN
)

@Serializable
data class SourceEntry(
    val id: String,
    val name: String,
    val url: String,
    val targetLanguage: String = "Auto", // Auto, Telugu, Hindi, English, Kids, Sports, News, Movies, Infotainment, Documentary, All
    val isLocal: Boolean = false,
    val userAgent: String? = null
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
    val deadStreamUrls: List<String> = emptyList()
)
