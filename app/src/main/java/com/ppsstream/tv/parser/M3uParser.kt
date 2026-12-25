package com.ppsstream.tv.parser

import com.ppsstream.tv.model.Channel

object M3uParser {
    fun parse(content: String, targetLanguage: String = "All", sourceName: String = ""): List<Channel> {
        val result = mutableListOf<Channel>()
        val lines = content.lines().map { it.trim() }.filter { it.isNotEmpty() }

        var name = ""
        var logo: String? = null
        var rawGroup = ""
        var rawLang = ""

        for (line in lines) {
            if (line.startsWith("#EXTINF:")) {
                name = line.substringAfterLast(",").trim()
                logo = Regex("""tvg-logo="([^"]*)"""", RegexOption.IGNORE_CASE)
                    .find(line)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
                rawGroup = Regex("""group-title="([^"]*)"""", RegexOption.IGNORE_CASE)
                    .find(line)?.groupValues?.getOrNull(1).orEmpty()
                rawLang = Regex("""tvg-language="([^"]*)"""", RegexOption.IGNORE_CASE)
                    .find(line)?.groupValues?.getOrNull(1).orEmpty()
            } else if (!line.startsWith("#") && (line.startsWith("http://") || line.startsWith("https://"))) {
                val detected = if (targetLanguage != "All") {
                    targetLanguage
                } else {
                    detectLanguage(name = name, group = rawGroup, languageTag = rawLang)
                }
                result.add(
                    Channel(
                        number = 0, // Reassigned after merge & ascending sort
                        name = name.ifBlank { "Unnamed Channel" },
                        logoUrl = logo,
                        group = detected,
                        streamUrl = line,
                        sourceName = sourceName
                    )
                )
                name = ""
                logo = null
                rawGroup = ""
                rawLang = ""
            }
        }
        return result
    }

    private fun detectLanguage(name: String, group: String, languageTag: String): String {
        val combined = "$name $group $languageTag".lowercase()
        return when {
            combined.contains("telugu") || combined.contains("tel;") || combined.contains("tollywood") ||
                combined.contains("etv") || combined.contains("maa") || combined.contains("gemini") ||
                combined.contains("ntv") || combined.contains("tv9 telugu") || combined.contains("sakshi") -> "Telugu"
            combined.contains("cartoon") || combined.contains("kids") || combined.contains("animation") ||
                combined.contains("nick") || combined.contains("pogo") || combined.contains("disney") ||
                combined.contains("hungama") || combined.contains("chutti") || combined.contains("kushi") -> "Cartoon"
            combined.contains("hindi") || combined.contains("hin;") || combined.contains("bollywood") ||
                combined.contains("aaj tak") || combined.contains("ndtv india") || combined.contains("dd national") ||
                combined.contains("dd news") || combined.contains("sony") || combined.contains("zee ") ||
                combined.contains("colors") || combined.contains("sab") -> "Hindi"
            combined.contains("english") || combined.contains("eng;") || combined.contains("bbc") ||
                combined.contains("cnn") || combined.contains("cnbc") || combined.contains("wion") ||
                combined.contains("discovery") || combined.contains("nat geo") || combined.contains("history") -> "English"
            else -> group.ifBlank { "Other" }
        }
    }

    fun mergeAndSort(allChannels: List<Channel>): List<Channel> {
        val seen = HashSet<String>()
        val deduped = mutableListOf<Channel>()
        for (ch in allChannels) {
            val key = "${ch.name.trim().lowercase()}|${ch.streamUrl.trim()}"
            if (seen.add(key)) {
                deduped.add(ch)
            }
        }
        return deduped
            .sortedBy { it.name.lowercase() }
            .mapIndexed { index, ch -> ch.copy(number = index + 1) }
    }
}
