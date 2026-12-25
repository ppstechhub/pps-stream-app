package com.ppsstream.tv.model

import kotlinx.serialization.Serializable

data class Channel(
    val number: Int,
    val name: String,
    val logoUrl: String?,
    val group: String,
    val streamUrl: String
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
    val playlistUrl: String = "",
    val defaultCategory: String = "All",
    val isConfigured: Boolean = false
)
