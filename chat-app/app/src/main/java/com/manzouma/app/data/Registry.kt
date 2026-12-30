package com.manzouma.app.data

import android.content.Context
import com.manzouma.app.net.NoraApi
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * The tools and models the app knows, in one place, mirrored to the server.
 *
 * Each entry says what it is, what it does, where it goes, and which vault label holds its
 * credential — never the credential itself. The app holds this copy and pushes the same list to
 * the worker, so a task can use a registered tool while the phone is locked or off.
 *
 * Adding one is one step: the entry exists on both sides straight away, with no rebuild and no
 * app update. A tool that fails is marked in the registry instead of being retried forever.
 */
object Registry {

    data class Entry(
        val id: String,
        val name: String,
        val kind: String,
        val what: String,
        val endpoint: String,
        val method: String,
        val credentialLabel: String,
        val enabled: Boolean,
        val status: String,
        val note: String,
        val updated: Long,
        val isModel: Boolean
    ) {
        fun toJson(): JSONObject = JSONObject().apply {
            put("id", id)
            put("name", name)
            put("kind", kind)
            put("what", what)
            put("endpoint", endpoint)
            put("method", method)
            put("credential_label", credentialLabel)
            put("enabled", enabled)
            put("status", status)
            put("note", note)
            put("updated", updated)
        }
    }

    @Volatile
    private var appContext: Context? = null

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    private fun file(context: Context): File {
        val base = File(context.filesDir, "nora")
        if (!base.exists()) base.mkdirs()
        return File(base, "registry.json")
    }

    private fun load(context: Context): List<Entry> = runCatching {
        val target = file(context)
        if (!target.isFile) return@runCatching emptyList()
        val bytes = target.readBytes()
        if (bytes.isEmpty()) return@runCatching emptyList()
        val text = String(if (NoraCipher.isSealed(bytes)) NoraCipher.open(bytes) else bytes, Charsets.UTF_8)
        val array = JSONArray(text)
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            Entry(
                id = item.optString("id"),
                name = item.optString("name"),
                kind = item.optString("kind", "tool"),
                what = item.optString("what"),
                endpoint = item.optString("endpoint"),
                method = item.optString("method", "POST"),
                credentialLabel = item.optString("credential_label"),
                enabled = item.optBoolean("enabled", true),
                status = item.optString("status", "unknown"),
                note = item.optString("note"),
                updated = item.optLong("updated"),
                isModel = item.optBoolean("model", false)
            )
        }
    }.getOrDefault(emptyList())

    private fun save(context: Context, items: List<Entry>) {
        runCatching {
            val array = JSONArray()
            items.forEach { entry ->
                array.put(entry.toJson().apply { put("model", entry.isModel) })
            }
            val bytes = NoraCipher.seal(array.toString().toByteArray(Charsets.UTF_8))
            AtomicFile.write(file(context)) { bytes }
        }
    }

    fun all(context: Context? = appContext): List<Entry> {
        val ctx = context ?: return emptyList()
        return load(ctx)
    }

    fun tools(): List<Entry> = all().filter { !it.isModel }
    fun models(): List<Entry> = all().filter { it.isModel }

    /** Adds or replaces one entry on the phone, and pushes it to the worker straight away. */
    fun put(
        name: String,
        kind: String,
        what: String,
        endpoint: String,
        method: String,
        credentialLabel: String,
        isModel: Boolean
    ): Entry? {
        val context = appContext ?: return null
        val clean = name.trim()
        if (clean.isBlank()) return null
        val id = clean.lowercase().replace(Regex("[^a-z0-9\\u0600-\\u06ff]+"), "-").trim('-')
        val entry = Entry(
            id = id,
            name = clean,
            kind = kind.ifBlank { if (isModel) "model" else "tool" },
            what = what,
            endpoint = endpoint,
            method = method.ifBlank { "POST" },
            credentialLabel = credentialLabel,
            enabled = true,
            status = "unknown",
            note = "",
            updated = System.currentTimeMillis(),
            isModel = isModel
        )
        val items = all(context).toMutableList()
        val existing = items.indexOfFirst { it.id == id }
        if (existing >= 0) items[existing] = entry else items.add(entry)
        save(context, items)
        return entry
    }

    /** Marks a tool or model as failed or unusable, so it is not retried forever. */
    suspend fun mark(id: String, status: String, note: String): Entry? {
        val context = appContext ?: return null
        val items = all(context).toMutableList()
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return null
        val updated = items[index].copy(
            status = status.ifBlank { "failed" },
            note = note,
            updated = System.currentTimeMillis()
        )
        items[index] = updated
        save(context, items)
        runCatching {
            NoraApi.post("/registry/mark", JSONObject().apply {
                put("kind", if (updated.isModel) "model" else "tool")
                put("id", updated.id)
                put("status", updated.status)
                put("note", updated.note)
            })
        }
        return updated
    }

    /** Pushes the phone's copy to the worker, which keeps the same list for phone-off work. */
    suspend fun mirror(): Boolean {
        val context = appContext ?: return false
        val items = all(context)
        if (items.isEmpty()) return false
        val body = JSONObject().apply {
            put("tools", JSONArray().apply {
                items.filter { !it.isModel }.forEach { put(it.toJson()) }
            })
            put("models", JSONArray().apply {
                items.filter { it.isModel }.forEach { put(it.toJson()) }
            })
        }
        val reply = runCatching { NoraApi.post("/registry/sync", body) }.getOrNull() ?: return false
        return reply.optBoolean("ok", false)
    }

    /** Reads the worker's copy back: an entry it has and the phone does not is added. */
    suspend fun pull(): Int {
        val context = appContext ?: return 0
        val reply = runCatching { NoraApi.get("/registry") }.getOrNull() ?: return 0
        val items = all(context).toMutableList()
        var added = 0
        for ((key, isModel) in listOf("tools" to false, "models" to true)) {
            val array = reply.optJSONArray(key) ?: continue
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val id = item.optString("id")
                if (id.isBlank() || items.any { it.id == id }) continue
                items.add(
                    Entry(
                        id = id,
                        name = item.optString("name", id),
                        kind = item.optString("kind", if (isModel) "model" else "tool"),
                        what = item.optString("what"),
                        endpoint = item.optString("endpoint"),
                        method = item.optString("method", "POST"),
                        credentialLabel = item.optString("credential_label"),
                        enabled = item.optInt("enabled", 1) == 1,
                        status = item.optString("status", "unknown"),
                        note = item.optString("note"),
                        updated = item.optLong("updated"),
                        isModel = isModel
                    )
                )
                added++
            }
        }
        if (added > 0) save(context, items)
        return added
    }

    fun lines(): List<String> {
        val items = all()
        if (items.isEmpty()) return emptyList()
        val out = ArrayList<String>()
        out.add("المسجل من الأدوات والموديلات (" + items.size + "):")
        for (entry in items.sortedBy { it.name }) {
            out.add(
                "- " + entry.name + " [" + entry.kind + "]" +
                    (if (entry.isModel) " (موديل)" else "") +
                    " — " + entry.what +
                    " — " + entry.method + " " + entry.endpoint +
                    (if (entry.credentialLabel.isNotBlank()) " — المفتاح من الخزنة: " + entry.credentialLabel else "") +
                    " — الحالة: " + entry.status +
                    (if (!entry.enabled) " (متوقف)" else "")
            )
        }
        return out
    }
}
