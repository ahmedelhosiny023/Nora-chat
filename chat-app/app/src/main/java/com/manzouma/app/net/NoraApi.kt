package com.manzouma.app.net

import com.manzouma.app.data.AppConfig
import com.manzouma.app.data.AuthState
import com.manzouma.app.data.LimitedRead
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * The one way out of the app: JSON over HTTPS to the worker, with the app's token on every
 * call. Nothing here decides what to say; it carries a body and brings one back, and turns
 * every failure into an exception the chat can show as a failed message instead of a blank
 * screen.
 */
object NoraApi {

    /**
     * The server answered, and the answer was not a success. The body is kept for the page
     * to decide on, but never in the message: a reply can carry the model's words, and an
     * exception message is the first thing that ends up in a log or a crash report.
     */
    class HttpException(val code: Int, val body: String) : IOException("HTTP " + code)

    /** No token yet: the app is built before the worker is live. */
    class NotConfigured : IOException("No server configured")

    suspend fun post(path: String, body: JSONObject): JSONObject = request("POST", path, body)

    /**
     * The same call, but it says the moment the request has actually gone out - so the app can
     * tell him "بتفكر" only once that is true, instead of guessing with a timer.
     */
    suspend fun post(path: String, body: JSONObject, onSent: (() -> Unit)?): JSONObject =
        request("POST", path, body, onSent)

    suspend fun get(path: String): JSONObject = request("GET", path, null)

    suspend fun delete(path: String): JSONObject = request("DELETE", path, null)

    /**
     * A file, straight to disk.
     *
     * The JSON path above caps a reply at 512K characters, and a video result is twenty
     * megabytes, so a result never travels as JSON: this streams it and stops at [maxBytes]
     * instead of filling the phone's memory. The partial file is removed on failure, so a
     * download that dies half way never looks like a finished one.
     */
    suspend fun getToFile(
        path: String,
        dest: File,
        maxBytes: Long = 20L * 1024 * 1024
    ): Long = withContext(Dispatchers.IO) {
        if (!AppConfig.isConfigured) throw NotConfigured()
        val url = URL(AppConfig.baseUrl.trimEnd('/') + path)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = AppConfig.CONNECT_TIMEOUT_MS
            readTimeout = 120_000
            useCaches = false
            setRequestProperty("Authorization", "Bearer " + AppConfig.APP_TOKEN)
        }
        // The real file is only replaced by a complete one: a failure never destroys what was
        // already there, and a half download never wears the final name.
        dest.parentFile?.mkdirs()
        val part = File(dest.path + ".part")
        try {
            val code = connection.responseCode
            if (code == 401 || code == 403) AuthState.tokenRefused()
            if (code !in 200..299) throw HttpException(code, "")
            var total = 0L
            connection.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > maxBytes) {
                            part.delete()
                            throw IOException("file too large")
                        }
                        output.write(buffer, 0, read)
                    }
                }
            }
            // A connection that closes early ends the read loop with no error at all: the file
            // would be renamed into place at half its length and offered to him as a result.
            // The promised length is the check, when the server sends one.
            if (stoppedShort(connection.contentLengthLong, total)) {
                part.delete()
                throw IOException("the file stopped early")
            }
            // Rename replaces the old file in one step; deleting first leaves nothing behind if
            // the rename then fails.
            if (!part.renameTo(dest)) {
                dest.writeBytes(part.readBytes())
                part.delete()
            }
            total
        } catch (e: Exception) {
            part.delete()
            throw e
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Did the download stop short?
     *
     * [expected] is the server's own Content-Length, or a value <= 0 when it sent none. A
     * download that ends early ends without an exception, so this comparison is the only thing
     * that notices - and a half file wearing the final name is worse than a failure.
     */
    internal fun stoppedShort(expected: Long, got: Long): Boolean = expected > 0L && got != expected

    /** The most of a reply the app will hold in memory: 512K characters. */
    private const val MAX_BODY_CHARS = 12 * 1024 * 1024

    /**
     * A file, straight from disk, as the request body.
     *
     * Base64 in JSON costs a third more and the worker refuses a body past its cap, so a big
     * file goes up as itself, streamed from the file: the phone never holds a second copy.
     */
    /**
     * The same call as [post], answered as it is written.
     *
     * The worker sends Server-Sent Events: `delta` for each piece of the answer as the model
     * produces it, then `done` carrying the whole answer and its facts, or `error`. Each piece
     * goes to [onDelta] the moment it arrives, so the bubble fills in instead of sitting empty
     * until the end. The return value is the `done` object - the same shape [post] returns -
     * so nothing downstream needs a second code path.
     *
     * A refusal before the stream starts is thrown as [HttpException], exactly like [post], so
     * the retry rules in NoraBrain apply unchanged.
     */
    suspend fun postStream(
        path: String,
        body: JSONObject,
        onDelta: (String) -> Unit
    ): JSONObject = withContext(Dispatchers.IO) {
        if (!AppConfig.isConfigured) throw NotConfigured()
        val url = URL(AppConfig.baseUrl.trimEnd('/') + path)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = AppConfig.CONNECT_TIMEOUT_MS
            // A streamed answer can think for a long time before its first word.
            readTimeout = 300_000
            useCaches = false
            doOutput = true
            setRequestProperty("Authorization", "Bearer " + AppConfig.APP_TOKEN)
            setRequestProperty("Accept", "text/event-stream")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        try {
            connection.outputStream.use { out ->
                out.write(body.toString().toByteArray(Charsets.UTF_8))
                out.flush()
            }
            val code = connection.responseCode
            if (code == 401 || code == 403) AuthState.tokenRefused()
            if (code !in 200..299) {
                val text = connection.errorStream?.use { LimitedRead.text(it, MAX_BODY_CHARS.toLong()) }.orEmpty()
                throw HttpException(code, text)
            }
            AuthState.accepted()
            var done: JSONObject? = null
            var failure: String? = null
            val reader = connection.inputStream.bufferedReader(Charsets.UTF_8)
            var event = ""
            var data = StringBuilder()
            fun flushEvent() {
                if (event.isEmpty() && data.isEmpty()) return
                val payload = data.toString().trim()
                if (payload.isNotEmpty()) {
                    when (event) {
                        "delta" -> runCatching {
                            val piece = JSONObject(payload).optString("text")
                            if (piece.isNotEmpty()) onDelta(piece)
                        }
                        "done" -> runCatching { done = JSONObject(payload) }
                        "corrected" -> runCatching {
                            val whole = JSONObject(payload).optString("text")
                            if (whole.isNotEmpty()) onDelta(whole)
                        }
                        "error" -> runCatching {
                            failure = JSONObject(payload).optString("error").ifBlank { "the answer did not come" }
                        }
                    }
                }
                event = ""
                data = StringBuilder()
            }
            var streamedChars = 0L
            reader.use { input ->
                while (true) {
                    val line = input.readLine() ?: break
                    streamedChars += line.length
                    if (line.length > MAX_BODY_CHARS || streamedChars > MAX_BODY_CHARS * 4L) {
                        throw IOException("reply too large")
                    }
                    when {
                        line.isEmpty() -> flushEvent()
                        line.startsWith("event:") -> event = line.removePrefix("event:").trim()
                        line.startsWith("data:") -> {
                            if (data.isNotEmpty()) data.append('\n')
                            data.append(line.removePrefix("data:").trim())
                        }
                    }
                }
                flushEvent()
            }
            failure?.let { throw IOException(it) }
            done ?: throw IOException("the answer stopped before it finished")
        } finally {
            connection.disconnect()
        }
    }

    suspend fun postFile(path: String, file: File, mime: String, name: String): JSONObject =
        withContext(Dispatchers.IO) {
            if (!AppConfig.isConfigured) throw NotConfigured()
            val url = URL(AppConfig.baseUrl.trimEnd('/') + path)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = AppConfig.CONNECT_TIMEOUT_MS
                // A 90 MB upload on a slow line is minutes, not a minute.
                readTimeout = 300_000
                useCaches = false
                doOutput = true
                setFixedLengthStreamingMode(file.length())
                setRequestProperty("Authorization", "Bearer " + AppConfig.APP_TOKEN)
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Content-Type", mime)
                setRequestProperty("x-file-name", java.net.URLEncoder.encode(name, "UTF-8").replace("+", "%20"))
                setRequestProperty("x-file-mime", mime)
            }
            try {
                connection.outputStream.use { output ->
                    file.inputStream().use { input -> input.copyTo(output, 64 * 1024) }
                }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                // The whole body, not one buffer's worth. A generated picture travels inside
                // the reply as base64 (about a megabyte), and reading only the first 512K of it
                // left broken JSON - which failed the send, and failed every retry after it.
                if (connection.contentLengthLong > MAX_BODY_CHARS) throw IOException("reply too large")
                val text = stream?.use { LimitedRead.text(it, MAX_BODY_CHARS.toLong()) }.orEmpty()
                // A refused token is the one failure the app answers with a step of its
                // own, so it is remembered here rather than only shown as a failed message.
                if (code == 401 || code == 403) AuthState.tokenRefused()
                if (code !in 200..299) throw HttpException(code, text)
                AuthState.accepted()
                if (text.isBlank()) JSONObject() else try {
                    JSONObject(text)
                } catch (error: org.json.JSONException) {
                    // A captive portal or an error page that answered 200: the app must treat
                    // it as a failed send, not crash on the parse.
                    throw IOException("bad reply: " + text.take(120))
                }
            } finally {
                connection.disconnect()
            }
        }

    private suspend fun request(
        method: String,
        path: String,
        body: JSONObject?,
        onSent: (() -> Unit)? = null
    ): JSONObject =
        withContext(Dispatchers.IO) {
            if (!AppConfig.isConfigured) throw NotConfigured()
            val url = URL(AppConfig.baseUrl.trimEnd('/') + path)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = AppConfig.CONNECT_TIMEOUT_MS
                readTimeout = AppConfig.READ_TIMEOUT_MS
                useCaches = false
                setRequestProperty("Authorization", "Bearer " + AppConfig.APP_TOKEN)
                setRequestProperty("Accept", "application/json")
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
            }
            try {
                if (body != null) {
                    connection.outputStream.use { stream ->
                        stream.write(body.toString().toByteArray(Charsets.UTF_8))
                    }
                }
                // The bytes are out. From here the wait is the server's thinking, and that is
                // a true thing to say - not a timer guessing.
                onSent?.invoke()
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                // The whole reply. A generated picture travels inside it as base64, so a
                // one-buffer read cut the JSON in half and failed the send - and every retry.
                // The cap is a guard against a runaway answer, not a size to truncate at.
                if (connection.contentLengthLong > MAX_BODY_CHARS) throw IOException("reply too large")
                val text = stream?.use { LimitedRead.text(it, MAX_BODY_CHARS.toLong()) }.orEmpty()
                if (code == 401 || code == 403) AuthState.tokenRefused()
                if (code !in 200..299) throw HttpException(code, text)
                AuthState.accepted()
                if (text.isBlank()) JSONObject() else try {
                    JSONObject(text)
                } catch (error: org.json.JSONException) {
                    // A captive portal or an error page that answered 200: the app must treat
                    // it as a failed send, not crash on the parse.
                    throw IOException("bad reply: " + text.take(120))
                }
            } finally {
                connection.disconnect()
            }
        }
}
