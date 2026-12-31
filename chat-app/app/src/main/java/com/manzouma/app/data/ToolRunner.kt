package com.manzouma.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Calling a tool that is an API on the web, straight from the phone.
 *
 * The tool's target is one line: the method, then the address, with the inputs written as
 * {name} where they go. Nothing here spends money, signs in, or sends anything on his behalf:
 * a tool that needs any of those is marked as needing his word and is never called by itself.
 */
object ToolRunner {

    /** The longest answer the phone keeps from one call. */
    private const val MAX_BODY = 20_000

    /** A harmless value for one input, used only for the one test call. */
    fun sampleFor(input: ToolInput): String = when (input.type) {
        "number", "int", "float" -> "1"
        "time", "date" -> "2026-01-01"
        else -> "test"
    }

    /** Calls the tool once and gives back what it answered. Throws when it does not answer. */
    suspend fun call(spec: ToolSpec, values: Map<String, String> = emptyMap()): String =
        withContext(Dispatchers.IO) {
            if (spec.kind != ToolKind.API) throw IOException("not an api tool")
            if (spec.needs == ToolNeeds.HIS_WORD) throw IOException("needs his word")
            val parts = spec.target.trim().split(" ", limit = 2)
            if (parts.size < 2) throw IOException("no address")
            val method = parts[0].uppercase()
            var address = parts[1]
            val filled = spec.inputs.associate { it.name to (values[it.name] ?: sampleFor(it)) }
            for ((name, value) in filled) {
                address = address.replace("{" + name + "}", java.net.URLEncoder.encode(value, "UTF-8"))
            }
            val url = URL(address)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 15_000
                readTimeout = 20_000
                useCaches = false
                setRequestProperty("Accept", "application/json, text/plain, */*")
                if (method == "POST") {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
            }
            try {
                if (method == "POST") {
                    val body = org.json.JSONObject().apply {
                        filled.forEach { (name, value) -> put(name, value) }
                    }.toString()
                    connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                }
                val code = connection.responseCode
                if (code !in 200..299) throw IOException("answer was " + code)
                val stream = connection.inputStream
                // Cap while reading: a huge body never lands whole in memory.
                stream.use { LimitedRead.text(it, MAX_BODY.toLong()) }
            } finally {
                connection.disconnect()
            }
        }

    /** A real answer: something was said, and it is not an error dressed as one. */
    fun looksReal(answer: String): Boolean {
        val trimmed = answer.trim()
        if (trimmed.length < 3) return false
        val lowered = trimmed.lowercase()
        return !(lowered.startsWith("error") || lowered.contains("\"error\"") || lowered.contains("not found"))
    }
}
