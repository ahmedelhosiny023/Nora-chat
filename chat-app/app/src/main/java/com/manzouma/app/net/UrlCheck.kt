package com.manzouma.app.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Did the link really come back?
 *
 * A publish is not done because the server said "ok": it is done when the address answers
 * with the page that was published. This fetches it, once, and looks for a word that only
 * the published page would have.
 */
object UrlCheck {

    /** The most of a page this reads: enough for a title, not a whole site. */
    private const val MAX_BYTES = 64 * 1024

    suspend fun reads(url: String, needle: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
                instanceFollowRedirects = true
                useCaches = false
            }
            try {
                if (connection.responseCode !in 200..299) return@runCatching false
                val text = connection.inputStream.use { stream ->
                    val buffer = ByteArray(MAX_BYTES)
                    val read = stream.read(buffer)
                    if (read <= 0) "" else String(buffer, 0, read, Charsets.UTF_8)
                }
                needle.isBlank() || text.contains(needle, ignoreCase = true)
            } finally {
                connection.disconnect()
            }
        }.getOrDefault(false)
    }
}
