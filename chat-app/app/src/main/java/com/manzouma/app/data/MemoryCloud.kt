package com.manzouma.app.data

import android.content.Context
import com.manzouma.app.net.NoraApi
import org.json.JSONArray
import org.json.JSONObject

/**
 * The copy of her memory that is not on the phone.
 *
 * The phone's file is the live one. This is the copy that survives a broken phone: it goes up
 * whole after every change, and a phone that has nothing reads it back before it is allowed to
 * write anything. That order matters — a new phone that pushed its empty memory first would
 * wipe the copy it came to fetch.
 *
 * Where the copy lands is the server's business: the worker keeps it as a file in Drive, so
 * nothing here holds a Drive key, a Google account or a folder id.
 */
object MemoryCloud {

    const val PATH = "/memory"

    private const val PREFS = "nora_cloud"
    private const val KEY_AT = "saved_at"

    /** When the copy last landed, or null when it never did on this phone. */
    fun savedAt(context: Context): Long? = prefs(context).getLong(KEY_AT, 0L).takeIf { it > 0L }

    /**
     * Sends the whole memory up, and returns the moment it landed.
     *
     * Whole, not a difference: the file on the other side is replaced, so the two copies
     * cannot drift apart and a fact he deleted here is gone there too. Null means it did not
     * land, and the phone's own copy is still the only one.
     */
    suspend fun save(context: Context, json: String): Long? {
        if (!AppConfig.isConfigured) return null
        val facts = runCatching { JSONArray(json) }.getOrNull() ?: return null
        val body = JSONObject().put("memory", facts)
        return runCatching {
            NoraApi.post(PATH, body)
            System.currentTimeMillis().also { at ->
                prefs(context).edit().putLong(KEY_AT, at).apply()
            }
        }.getOrNull()
    }

    /**
     * The copy as it is on the server.
     *
     * Success with null is a server that has nothing yet — a first run, and the phone is the
     * one that knows. A failure is a server that did not answer, and it is told apart on
     * purpose: a phone that cannot read the copy must not write over it.
     */
    suspend fun load(): Result<String?> {
        if (!AppConfig.isConfigured) return Result.success(null)
        return runCatching {
            val reply = NoraApi.get(PATH)
            val facts = reply.optJSONArray("memory")
            if (facts == null || facts.length() == 0) null else facts.toString(2)
        }
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
