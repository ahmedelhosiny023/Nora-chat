package com.manzouma.app.data

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Searching the web (plan item 57): a question goes out, and what comes back is a short list
 * of answers with the page each one came from — the source is part of the answer, never left
 * out, because a claim without its page is not something he can check.
 *
 * The parsing is its own function so it can be tested on a saved page without a network.
 */
object WebSearch {

    class Hit(val title: String, val url: String, val snippet: String)

    /** The search itself. Empty when the page could not be reached, and that is said. */
    suspend fun search(query: String, limit: Int = 5): Pair<BiText, List<Hit>> =
        withContext(Dispatchers.IO) {
            val clean = query.trim()
            if (clean.isBlank()) {
                return@withContext BiText("بدور على إيه؟", "What should I look for?") to emptyList()
            }
            val html = runCatching { fetch(clean) }.getOrNull()
                ?: return@withContext BiText(
                    "ما قدرت أوصل لمحرك البحث. جرّب تاني.",
                    "I could not reach the search engine. Try again."
                ) to emptyList()
            val hits = parse(html).take(limit.coerceIn(1, 10))
            if (hits.isEmpty()) {
                return@withContext BiText(
                    "ما لقيت نتايج عن «" + clean + "».",
                    "I found no results for \"" + clean + "\"."
                ) to emptyList()
            }
            val lines = hits.mapIndexed { index, hit ->
                (index + 1).toString() + ". " + hit.title + "\n" + hit.url +
                    (if (hit.snippet.isBlank()) "" else "\n" + hit.snippet)
            }
            BiText(lines.joinToString("\n\n"), lines.joinToString("\n\n")) to hits
        }

    private fun fetch(query: String): String {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = URL("https://html.duckduckgo.com/html/?q=" + encoded)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) nora-app")
            connectTimeout = 20_000
            readTimeout = 30_000
        }
        return try {
            connection.inputStream.use { LimitedRead.text(it, 2L * 1024 * 1024) }
        } finally {
            connection.disconnect()
        }
    }

    /** The results, in the page's own order: the link, its title, and the line under it. */
    fun parse(html: String): List<Hit> {
        val hits = ArrayList<Hit>()
        val pattern = Regex(
            "<a[^>]+class=\"result__a\"[^>]*href=\"([^\"]+)\"[^>]*>(.*?)</a>" +
                "(?:.*?class=\"result__snippet\"[^>]*>(.*?)</a>)?",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
        )
        for (match in pattern.findAll(html)) {
            val url = match.groupValues[1].trim()
            val title = clean(match.groupValues[2])
            val snippet = clean(match.groupValues.getOrElse(3) { "" })
            if (url.isBlank() || title.isBlank()) continue
            hits.add(Hit(title, unwrap(url), snippet))
            if (hits.size >= 10) break
        }
        return hits
    }

    /** DuckDuckGo wraps a result in a redirect: the real address is inside it. */
    private fun unwrap(url: String): String {
        val marker = "uddg="
        val at = url.indexOf(marker)
        if (at < 0) return url
        val tail = url.substring(at + marker.length).substringBefore('&')
        return runCatching { java.net.URLDecoder.decode(tail, "UTF-8") }.getOrDefault(url)
    }

    private fun clean(raw: String): String = raw
        .replace(Regex("<[^>]+>"), "")
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#x27;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace(Regex("\\s+"), " ")
        .trim()

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "web_search", "ابحث في النت",
            "بتدوّر على أي حاجة وترجّع النتايج مع مصدر كل واحدة — الصفحة نفسها، مش كلام من غير دليل",
            ToolKind.PHONE, "web_search",
            listOf(ToolInput("query", "text"), ToolInput("limit", "number", required = false)),
            returns = "text"
        )
    )

    suspend fun run(target: String, values: Map<String, String>): BiText = when (target) {
        "web_search" -> {
            val limit = values["limit"]?.toIntOrNull() ?: 5
            search(values["query"].orEmpty(), limit).first
        }
        else -> BiText("ما عندي أداة بحث بهذا الاسم.", "I have no search tool by that name.")
    }
}
