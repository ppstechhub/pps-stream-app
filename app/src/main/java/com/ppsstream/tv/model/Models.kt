package com.ppsstream.tv.model

import kotlinx.serialization.Serializable

data class Channel(
    val number: Int,
    val name: String,
    val logoUrl: String?,
    val group: String,      // Normalized: Telugu, Hindi, English, Cartoon, Other
    val streamUrl: String,
    val sourceName: String = ""
)

@Serializable
data class SourceEntry(
    val id: String,
    val name: String,
    val url: String,
    val targetLanguage: String = "All", // All, Telugu, Hindi, English, Cartoon
    val isLocal: Boolean = false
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
    val favouriteUrls: List<String> = emptyList()
)
