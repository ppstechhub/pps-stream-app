package com.ppsstream.tv.parser

import com.ppsstream.tv.model.Channel
import com.ppsstream.tv.model.CustomWatchlist

object M3uParser {

    private val teluguScriptRegex = Regex("[\u0C00-\u0C7F]")
    private val hindiScriptRegex = Regex("[\u0900-\u097F]")
    private val tamilScriptRegex = Regex("[\u0B80-\u0BFF]")
    private val kannadaScriptRegex = Regex("[\u0C80-\u0CFF]")
    private val malayalamScriptRegex = Regex("[\u0D00-\u0D7F]")

    // Well-known Telugu channels (especially News & Entertainment) whose names may NOT contain the word "Telugu"
    private val knownTeluguChannelRegex = Regex(
        """\b(tv9 telugu|tv5 news|tv5|ntv|v6 news|v6|10tv|hmtv|sakshi|abn andhra jyothy|abn andhrajyothy|andhra jyothy|""" +
        """t news|t-news|mahaa news|cvr news|cvr health|cvr om|raj news telugu|raj musix telugu|studio n|big tv|prime9 news|""" +
        """etv|etv plus|etv cinema|etv life|etv abhiruchi|etv andhra|etv telangana|""" +
        """gemini tv|gemini movies|gemini music|gemini comedy|gemini life|""" +
        """star maa|maa tv|maa movies|maa gold|maa music|zee telugu|zee cinemalu|""" +
        """bhakti tv|svbc|hindu dharmam|subhavaartha|aradhana|divyavani|vanitha tv|6tv|99tv|i news|inews|""" +
        """mango news|bharat today|tolivelugu|rtv|ap24x7|ap 24x7|dd yadagiri|dd saptagiri|kushi tv)\b""",
        RegexOption.IGNORE_CASE
    )

    // Non-Telugu regional/language signals to strictly reject from Telugu when metadata is ambiguous
    private val nonTeluguRegex = Regex(
        """\b(tamil|malayalam|kannada|bengali|bangla|marathi|gujarati|punjabi|odia|oriya|assamese|urdu|bhojpuri|hindi|""" +
        """sun tv|vijay tv|kalaignar|jaya tv|polimer|puthiya thalaimurai|thanthi|asianet|mazhavil|surya tv|""" +
        """udaya|suvarna|kasturi|public tv|tv9 kannada|tv9 marathi|tv9 gujarati|tv9 bangla|tv9 bharatvarsh|""" +
        """abp ananda|abp majha|abp asmita|abp sanjha|abp news|aaj tak|ndtv india|zee news|republic bharat)\b""",
        RegexOption.IGNORE_CASE
    )

    fun parse(
        content: String,
        targetLanguage: String = "Auto",
        sourceName: String = "",
        userAgent: String? = null,
        sourceUrl: String = ""
    ): List<Channel> {
        val result = mutableListOf<Channel>()
        val lines = content.lines().map { it.trim() }.filter { it.isNotEmpty() }

        var name = ""
        var logo: String? = null
        var rawGroup = ""
        var rawLang = ""
        var tvgId = ""
        var tvgCountry = ""

        for (line in lines) {
            if (line.startsWith("#EXTINF:")) {
                name = line.substringAfterLast(",").trim()
                logo = extractAttr(line, "tvg-logo")
                rawGroup = extractAttr(line, "group-title").orEmpty()
                rawLang = extractAttr(line, "tvg-language").orEmpty()
                tvgId = extractAttr(line, "tvg-id").orEmpty()
                tvgCountry = extractAttr(line, "tvg-country").orEmpty()
            } else if (!line.startsWith("#") && (line.startsWith("http://") || line.startsWith("https://"))) {
                val forced = targetLanguage.trim()
                val detectedLang = if (forced.isNotBlank() && !forced.equals("Auto", true) && !forced.equals("All", true)) {
                    forced
                } else {
                    detectStrictLanguage(name, rawGroup, rawLang, tvgId, tvgCountry)
                }

                val dynamicGroup = if (forced.isNotBlank() && !forced.equals("Auto", true) && !forced.equals("All", true)) {
                    forced
                } else {
                    resolveDynamicCategory(rawGroup, detectedLang, name)
                }

                result.add(
                    Channel(
                        number = 0,
                        name = name.ifBlank { "Unnamed Channel" },
                        logoUrl = logo,
                        group = dynamicGroup,
                        language = detectedLang,
                        streamUrl = line,
                        sourceName = sourceName,
                        userAgent = userAgent
                    )
                )
                name = ""
                logo = null
                rawGroup = ""
                rawLang = ""
                tvgId = ""
                tvgCountry = ""
            }
        }

        // Fallback for single-channel HLS / direct .m3u8 stream URLs (no #EXTINF entries)
        if (result.isEmpty() && sourceUrl.isNotBlank()) {
            val trimmedUrl = sourceUrl.trim()
            val looksLikeHls = content.contains("#EXTM3U", ignoreCase = true) ||
                content.contains("#EXT-X-STREAM-INF", ignoreCase = true) ||
                content.contains("#EXT-X-TARGETDURATION", ignoreCase = true) ||
                content.contains(".ts", ignoreCase = true) ||
                content.contains(".m4s", ignoreCase = true) ||
                trimmedUrl.contains(".m3u8", ignoreCase = true)
            if (looksLikeHls && (trimmedUrl.startsWith("http://", true) || trimmedUrl.startsWith("https://", true))) {
                val forced = targetLanguage.trim()
                val label = sourceName.trim().ifBlank {
                    trimmedUrl.substringBeforeLast("/").substringAfterLast("/").replace("_", " ").ifBlank { "Stream" }
                }
                val lang = if (forced.isNotBlank() && !forced.equals("Auto", true) && !forced.equals("All", true)) {
                    forced
                } else {
                    detectStrictLanguage(label, "", "", "", "")
                }
                val group = if (forced.isNotBlank() && !forced.equals("Auto", true) && !forced.equals("All", true)) {
                    forced
                } else if (lang != "Other") {
                    lang
                } else {
                    "Custom"
                }
                result.add(
                    Channel(
                        number = 0,
                        name = label,
                        logoUrl = null,
                        group = group,
                        language = lang,
                        streamUrl = trimmedUrl,
                        sourceName = sourceName.ifBlank { label },
                        userAgent = userAgent?.takeIf { it.isNotBlank() } ?: "VLC/3.0.20 LibVLC/3.0.20"
                    )
                )
            }
        }
        return result
    }

    private fun extractAttr(line: String, attr: String): String? {
        return Regex("""$attr="([^"]*)"""", RegexOption.IGNORE_CASE)
            .find(line)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun detectStrictLanguage(
        name: String,
        rawGroup: String,
        rawLang: String,
        tvgId: String,
        tvgCountry: String
    ): String {
        val langLower = rawLang.lowercase()
        val idLower = tvgId.lowercase()
        val groupLower = rawGroup.lowercase()
        val nameLower = name.lowercase()
        val metaAll = "$langLower $groupLower $idLower"

        // 1. Explicit Unicode script check
        if (teluguScriptRegex.containsMatchIn(name) || teluguScriptRegex.containsMatchIn(rawGroup)) return "Telugu"
        if (hindiScriptRegex.containsMatchIn(name) || hindiScriptRegex.containsMatchIn(rawGroup)) return "Hindi"
        if (tamilScriptRegex.containsMatchIn(name) || tamilScriptRegex.containsMatchIn(rawGroup)) return "Tamil"
        if (kannadaScriptRegex.containsMatchIn(name) || kannadaScriptRegex.containsMatchIn(rawGroup)) return "Kannada"
        if (malayalamScriptRegex.containsMatchIn(name) || malayalamScriptRegex.containsMatchIn(rawGroup)) return "Malayalam"

        // 2. Strict tvg-language metadata check (highest authority for iptv-org & master playlists)
        if (langLower.isNotBlank()) {
            val langTokens = langLower.split(";", ",", "/").map { it.trim() }
            if (langTokens.any { it == "tel" || it == "te" || it == "telugu" }) return "Telugu"
            if (langTokens.any { it == "hin" || it == "hi" || it == "hindi" }) return "Hindi"
            if (langTokens.any { it == "eng" || it == "en" || it == "english" }) return "English"
            if (langTokens.any { it == "tam" || it == "ta" || it == "tamil" }) return "Tamil"
            if (langTokens.any { it == "kan" || it == "kn" || it == "kannada" }) return "Kannada"
            if (langTokens.any { it == "mal" || it == "ml" || it == "malayalam" }) return "Malayalam"
            return langTokens.first().replaceFirstChar { it.uppercase() }
        }

        // 3. Explicit language in tvg-id (e.g., ETVTelugu.in, TV9Telugu.in, StarMaa.in) or group-title
        if (metaAll.contains("telugu") || idLower.contains(".te.") || Regex("""\b(tel|te)\b""").containsMatchIn(groupLower)) {
            return "Telugu"
        }

        // 4. Reject explicit non-Telugu channels before matching known Telugu names (prevents TV9 Kannada / TV9 Marathi leaking!)
        if (nonTeluguRegex.containsMatchIn(nameLower) || nonTeluguRegex.containsMatchIn(groupLower)) {
            return when {
                metaAll.contains("hindi") || nameLower.contains("hindi") -> "Hindi"
                metaAll.contains("tamil") || nameLower.contains("tamil") -> "Tamil"
                metaAll.contains("kannada") || nameLower.contains("kannada") -> "Kannada"
                metaAll.contains("malayalam") || nameLower.contains("malayalam") -> "Malayalam"
                else -> "Other"
            }
        }

        // 5. Known Telugu channels (captures Telugu News & Entertainment without "Telugu" in name)
        if (knownTeluguChannelRegex.containsMatchIn(nameLower)) {
            return "Telugu"
        }

        // 6. Fallback explicit language words
        if (metaAll.contains("hindi") || nameLower.contains("hindi")) return "Hindi"
        if (metaAll.contains("english") || nameLower.contains("english")) return "English"

        return "Other"
    }

    private fun resolveDynamicCategory(rawGroup: String, detectedLang: String, name: String): String {
        val cleaned = rawGroup.split(";", "|").firstOrNull()?.trim().orEmpty()
        if (cleaned.isNotBlank() && !cleaned.equals("Undefined", true) && !cleaned.equals("General", true)) {
            return cleaned.replaceFirstChar { it.uppercase() }
        }
        return if (detectedLang != "Other") detectedLang else "Other"
    }

    /**
     * Purely dynamic category tabs derived from the loaded .m3u metadata + user-created custom watchlists.
     * Zero hardcoded static category list except "All" and "Favourite".
     */
    fun buildDynamicCategories(
        channels: List<Channel>,
        customWatchlists: List<CustomWatchlist>,
        savedOrder: List<String> = emptyList()
    ): List<String> {
        val dynamic = LinkedHashSet<String>()
        dynamic.add("All")
        dynamic.add("Favourite")

        // User-created custom watchlists
        customWatchlists.forEach { wl ->
            if (wl.name.isNotBlank()) dynamic.add(wl.name.trim())
        }

        // Languages actually present in channel metadata
        val langs = channels.map { it.language.trim() }
            .filter { it.isNotBlank() && !it.equals("Other", true) }
            .distinct()
            .sorted()
        dynamic.addAll(langs)

        // Groups/categories actually present in channel metadata
        val groups = channels.map { it.group.trim() }
            .filter { it.isNotBlank() && !it.equals("Other", true) }
            .distinct()
            .sorted()
        dynamic.addAll(groups)

        if (channels.any { it.group.equals("Other", true) || it.language.equals("Other", true) }) {
            dynamic.add("Other")
        }
        val rawList = dynamic.toList()
        if (savedOrder.isEmpty()) return rawList
        val ordered = savedOrder.filter { it in rawList }
        val remaining = rawList.filterNot { it in ordered }
        return ordered + remaining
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
