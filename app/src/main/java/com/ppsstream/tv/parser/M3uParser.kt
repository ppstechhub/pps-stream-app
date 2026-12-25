package com.ppsstream.tv.parser

import com.ppsstream.tv.model.Channel

object M3uParser {
    fun parse(content: String): List<Channel> {
        val result = mutableListOf<Channel>()
        val lines = content.lines().map { it.trim() }.filter { it.isNotEmpty() }

        var name = ""
        var logo: String? = null
        var group = "Other"
        var number = 1

        for (line in lines) {
            if (line.startsWith("#EXTINF:")) {
                name = line.substringAfterLast(",").trim()
                logo = Regex("""tvg-logo="([^"]*)"""").find(line)?.groupValues?.getOrNull(1)
                group = Regex("""group-title="([^"]*)"""").find(line)?.groupValues?.getOrNull(1)
                    ?.ifBlank { "Other" } ?: "Other"
            } else if (!line.startsWith("#") && (line.startsWith("http://") || line.startsWith("https://"))) {
                result.add(
                    Channel(
                        number = number++,
                        name = name.ifBlank { "Channel $number" },
                        logoUrl = logo,
                        group = group,
                        streamUrl = line
                    )
                )
                name = ""
                logo = null
                group = "Other"
            }
        }
        return result
    }
}
