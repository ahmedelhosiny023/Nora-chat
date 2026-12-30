package com.manzouma.app.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Code execution through the router (added 2026-12-30).
 *
 * The router decides where a program runs: a warm sandbox first, a throwaway CI container when
 * that is not available. It is new code, so nothing here is trusted: a router that does not
 * answer, answers with an error, refuses the token, or answers in a shape this file does not
 * recognise returns null, and the caller runs the program the way it always did. A new brain
 * that is unsure must never fail his task.
 */
object RouterRun {

    const val BASE = "https://nora-router.noraassistant90.workers.dev"

    /** What the router answered, or null when the caller should use the direct path. */
    class Ran(val place: String, val ms: Long, val ok: Boolean, val text: String, val job: String)

    /** A test points this at its own stub. */
    @Volatile
    private var baseOverride: String? = null

    fun useBaseForTest(value: String?) {
        baseOverride = value
    }

    private fun base(): String = baseOverride ?: BASE

    suspend fun run(program: String, args: String, timeoutSeconds: Int, job: String): Ran? =
        withContext(Dispatchers.IO) {
            if (!AppConfig.isConfigured) return@withContext null
            val body = JSONObject().apply {
                put("job", job)
                put("kind", "code")
                put("payload", JSONObject().apply {
                    put("cmd", program)
                    put("args", args.lines().map { it.trim() }.filter { it.isNotEmpty() })
                    put("timeout_seconds", timeoutSeconds)
                })
            }
            val answer = post(base() + "/route/run", body) ?: return@withContext null
            read(answer, job)
        }

    /**
     * What the router said, in the terms this app can use. Null means "run it the old way":
     * a missing place, a route that did not run, or a refusal all come back as null.
     */
    fun read(answer: JSONObject, job: String): Ran? {
        val place = answer.optString("place").trim()
        if (place.isBlank()) return null
        val route = answer.optString("route").trim()
        val ok = answer.optBoolean("ok", false)
        if (route != "ran" && !ok) return null
        val result = answer.optJSONObject("result")
        val text = result?.optString("stdout").orEmpty().ifBlank { result?.optString("text").orEmpty() }
        return Ran(
            place = place,
            ms = answer.optLong("ms", 0L),
            ok = ok,
            text = text,
            job = answer.optString("job", job)
        )
    }

    /** The call itself. Null on any failure, because the caller has another way to run it. */
    private fun post(url: String, body: JSONObject): JSONObject? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = 45000
                doOutput = true
                setRequestProperty("content-type", "application/json")
                setRequestProperty("authorization", "Bearer " + AppConfig.APP_TOKEN)
            }
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            if (code !in 200..299) return null
            val text = connection.inputStream.bufferedReader().use { it.readText() }
            JSONObject(text)
        } catch (error: IOException) {
            null
        } catch (error: Exception) {
            null
        } finally {
            runCatching { connection?.disconnect() }
        }
    }
}
