package com.manzouma.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * His own machine, as a place tools can run.
 *
 * When he has a box with programs on it, the smallest bridge is the same shape as the worker's
 * job path and nothing more: an address, a token, a health check, and a run call. The phone
 * holds the address and the token's name; it never learns what is installed beyond what the
 * machine itself lists.
 */
class RemoteNode(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("nora_node", Context.MODE_PRIVATE)

    var address: String
        get() = prefs.getString("address", "").orEmpty()
        set(value) = prefs.edit().putString("address", value.trim().trimEnd('/')).apply()

    /** The token is kept by the vault, not here; this is only whether one was given. */
    var hasToken: Boolean
        get() = prefs.getBoolean("has_token", false)
        set(value) = prefs.edit().putBoolean("has_token", value).apply()

    val isReady: Boolean get() = address.startsWith("http") && hasToken

    /** The shape the machine must answer: one line, no secrets in it. */
    fun contract(): String = listOf(
        "GET  /health  -> {\"ok\":true,\"name\":\"...\"}",
        "GET  /tools   -> {\"tools\":[{\"name\":\"...\",\"about\":\"...\",\"inputs\":[...]}]}",
        "POST /run     -> {\"tool\":\"...\",\"params\":{...}} -> {\"job_id\":\"...\"}",
        "GET  /job/<id> -> {\"status\":\"queued|done|failed\",\"output\":{...}}"
    ).joinToString("\n")

    /**
     * The connection test: one real request to the machine's own health line, and a plain
     * answer either way. No machine is connected yet, so the honest outcome today is a
     * clean failure that says which step failed rather than a green tick.
     */
    suspend fun check(address: String, token: String): Reached {
        val refused = checkWithoutNetwork(address, token)
        if (refused != null) return Reached(false, refused)
        return probe(address.trim().trimEnd('/') + "/health", token)
    }

    /** The outcome of one connection test, in his words. */
    data class Reached(val ok: Boolean, val said: BiText)

    fun file(context: Context): File = File(context.filesDir, "nora/node.json")

    fun asJson(): JSONObject = JSONObject().apply {
        put("address", address)
        put("ready", isReady)
    }

    companion object {

        /**
         * What can be refused before a single byte goes out: an empty address, one without a
         * scheme, or no key. Null means it is worth trying.
         */
        fun checkWithoutNetwork(address: String, token: String): BiText? {
            val clean = address.trim()
            return when {
                clean.isBlank() -> BiText("ما كتبت عنوان الجهاز.", "No address was typed.")
                !clean.startsWith("http://") && !clean.startsWith("https://") -> BiText(
                    "العنوان لازم يبدأ بـ http:// أو https://.",
                    "The address has to start with http:// or https://."
                )
                token.isBlank() -> BiText("ما كتبت مفتاح الجهاز.", "No key was typed.")
                else -> null
            }
        }

        /** One GET on the machine's health line, with a four-second ceiling either way. */
        suspend fun probe(url: String, token: String): Reached = withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 4000
                    readTimeout = 4000
                    setRequestProperty("Authorization", "Bearer " + token)
                }
                val code = connection.responseCode
                if (code !in 200..299) {
                    Reached(
                        false,
                        BiText(
                            "الجهاز ردّ بـ " + code + " على " + url + ". يمكن المفتاح غلط.",
                            "The machine answered " + code + " on " + url + ". The key may be wrong."
                        )
                    )
                } else {
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    val json = runCatching { JSONObject(body) }.getOrNull()
                    val ok = json?.optBoolean("ok", false) ?: false
                    val name = json?.optString("name", "").orEmpty()
                    if (ok) {
                        Reached(
                            true,
                            BiText(
                                "وصلت للجهاز" + (if (name.isBlank()) "" else " — " + name) + ".",
                                "Reached the machine" + (if (name.isBlank()) "" else " — " + name) + "."
                            )
                        )
                    } else {
                        Reached(
                            false,
                            BiText(
                                "الجهاز ردّ بس مش بالشكل المتفق عليه.",
                                "The machine answered, but not in the agreed shape."
                            )
                        )
                    }
                }
            } catch (e: Exception) {
                Reached(
                    false,
                    BiText(
                        "ما وصلت للجهاز على " + url + ": " + (e.message ?: e.javaClass.simpleName),
                        "Could not reach the machine at " + url + ": " + (e.message ?: e.javaClass.simpleName)
                    )
                )
            } finally {
                connection?.disconnect()
            }
        }
    }
}
