package com.ppsstream.tv.parser

import com.ppsstream.tv.model.Channel

object M3uParser {

    val CANONICAL_CATEGORIES = listOf(
        "Telugu",
        "Hindi",
        "English",
        "Kids",
        "Sports",
        "News",
        "Movies",
        "Infotainment",
        "Documentary",
        "Other"
    )

    private val teluguScriptRegex = Regex("[\u0C00-\u0C7F]")
    private val hindiScriptRegex = Regex("[\u0900-\u097F]")

    private val teluguKeywords = listOf(
        "telugu", "tollywood", "andhra", "telangana",
        "gemini tv", "maa tv", "star maa", "etv telugu", "etv plus", "etv cinema", "etv life", "etv abhiruchi",
        "zee telugu", "tv9 telugu", "ntv telugu", "sakshi tv", "v6 news", "10tv", "hmtv", "cvr news", "raj news telugu",
        "vanitha tv", "bhakti tv", "svbc", "t news", "mahaa news", "studio n"
    )

    private val hindiKeywords = listOf(
        "hindi", "bollywood", "bharat", "hindustan", "hin;",
        "aaj tak", "ndtv india", "india tv", "zee news", "republic bharat", "news18 india", "abp news",
        "dd national", "dd news", "dd bharati", "dd kisan", "sony pal", "sony sab", "colors tv", "star plus",
        "zee tv", "dangal", "b4u", "mastiii", "9xm", "sanskar", "aastha"
    )

    private val englishKeywords = listOf(
        "english", "eng;", "bbc", "cnn", "cnbc", "wion", "sky news", "france 24",
        "aljazeera", "al jazeera", "euronews", "bloomberg", "abc news", "cbs news", "nbc", "fox news",
        "ndtv 24x7", "india today", "times now", "republic world", "mirror now"
    )

    private val kidsKeywords = listOf(
        "kids", "cartoon", "children", "junior", "animation", "anime", "toons",
        "nick", "nickelodeon", "pogo", "disney", "cartoon network", "hungama",
        "chutti", "kushi", "etv bal bharat", "sonic", "discovery kids", "cbeebies", "baby tv"
    )

    private val sportsKeywords = listOf(
        "sport", "sports", "espn", "star sports", "sony ten", "sony sports", "cricket",
        "football", "soccer", "tennis", "wwe", "ufc", "f1", "formula 1", "dd sports", "eurosport"
    )

    private val newsKeywords = listOf(
        "news", "samachar", "headlines", "breaking", "live tv news", "tv9", "ntv", "abp",
        "aaj tak", "ndtv", "republic", "bbc", "cnn", "wion", "sakshi", "v6", "10tv", "hmtv", "dd news"
    )

    private val moviesKeywords = listOf(
        "movie", "movies", "cinema", "films", "box office", "hd movies", "action",
        "sony max", "star gold", "zee cinema", "etv cinema", "gemini movies", "maa movies", "movies now", "mnx"
    )

    private val infotainmentKeywords = listOf(
        "infotainment", "lifestyle", "food", "cook", "travel", "fashion", "culture",
        "discovery", "nat geo", "national geographic", "animal planet", "tlc", "history tv", "etv life", "etv abhiruchi"
    )

    private val documentaryKeywords = listOf(
        "documentary", "docu", "history", "science", "nature", "wildlife", "biography", "archive", "curiosity"
    )

    fun parse(content: String, targetLanguage: String = "Auto", sourceName: String = "", userAgent: String? = null): List<Channel> {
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
                val canonical = classifyStrictly(
                    name = name,
                    group = rawGroup,
                    languageTag = rawLang,
                    forcedCategory = targetLanguage
                )
                result.add(
                    Channel(
                        number = 0,
                        name = name.ifBlank { "Unnamed Channel" },
                        logoUrl = logo,
                        group = canonical,
                        streamUrl = line,
                        sourceName = sourceName,
                        userAgent = userAgent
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

    fun classifyStrictly(
        name: String,
        group: String,
        languageTag: String,
        forcedCategory: String = "Auto"
    ): String {
        val normalizedForced = normalizeCategoryName(forcedCategory)
        if (normalizedForced != null && forcedCategory != "Auto" && forcedCategory != "All") {
            return normalizedForced
        }

        val n = name.lowercase()
        val g = group.lowercase()
        val l = languageTag.lowercase()
        val combined = "$n $g $l"

        if (teluguScriptRegex.containsMatchIn(name) || teluguScriptRegex.containsMatchIn(group)) {
            return "Telugu"
        }
        if (hindiScriptRegex.containsMatchIn(name) || hindiScriptRegex.containsMatchIn(group)) {
            return "Hindi"
        }

        val tagCategory = normalizeCategoryName(group) ?: normalizeCategoryName(languageTag)
        if (tagCategory != null) {
            return tagCategory
        }

        if (containsAnyToken(combined, teluguKeywords) || hasWord(combined, "te") || hasWord(combined, "tel")) {
            return "Telugu"
        }
        if (containsAnyToken(combined, kidsKeywords)) {
            return "Kids"
        }
        if (containsAnyToken(combined, sportsKeywords)) {
            return "Sports"
        }
        if (containsAnyToken(combined, documentaryKeywords)) {
            return "Documentary"
        }
        if (containsAnyToken(combined, infotainmentKeywords)) {
            return "Infotainment"
        }
        if (containsAnyToken(combined, moviesKeywords)) {
            return "Movies"
        }
        if (containsAnyToken(combined, hindiKeywords) || hasWord(combined, "hi") || hasWord(combined, "hin")) {
            return "Hindi"
        }
        if (containsAnyToken(combined, englishKeywords) || hasWord(combined, "en") || hasWord(combined, "eng")) {
            return "English"
        }
        if (containsAnyToken(combined, newsKeywords)) {
            return "News"
        }

        return "Other"
    }

    fun normalizeCategoryName(raw: String): String? {
        val clean = raw.trim().lowercase()
        return when {
            clean.isEmpty() || clean == "all" || clean == "auto" -> null
            clean.contains("telugu") -> "Telugu"
            clean.contains("hindi") -> "Hindi"
            clean.contains("english") -> "English"
            clean.contains("kids") || clean.contains("cartoon") || clean.contains("children") -> "Kids"
            clean.contains("sport") -> "Sports"
            clean.contains("news") -> "News"
            clean.contains("movie") || clean.contains("cinema") || clean.contains("film") -> "Movies"
            clean.contains("infotainment") || clean.contains("lifestyle") -> "Infotainment"
            clean.contains("documentary") || clean.contains("docu") -> "Documentary"
            else -> null
        }
    }

    private fun containsAnyToken(text: String, tokens: List<String>): Boolean {
        return tokens.any { token -> text.contains(token) }
    }

    private fun hasWord(text: String, word: String): Boolean {
        return Regex("(^|[^a-z0-9])${Regex.escape(word)}([^a-z0-9]|$)").containsMatchIn(text)
    }

    fun buildDynamicCategories(channels: List<Channel>, favouriteUrls: List<String>): List<String> {
        val present = channels.map { normalizeCategoryName(it.group) ?: it.group.trim().ifBlank { "Other" } }.toSet()
        val ordered = mutableListOf("All", "Favourite")
        for (cat in CANONICAL_CATEGORIES) {
            if (cat in present || cat in listOf("Telugu", "Hindi", "English", "Kids", "Sports", "News", "Movies", "Infotainment", "Documentary")) {
                if (cat !in ordered) ordered.add(cat)
            }
        }
        val extra = present.filterNot { it in ordered }.sorted()
        ordered.addAll(extra)
        return ordered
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
