package com.manzouma.app.data

import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Keeping the project's libraries current (plan item 26): the app reads the version catalog
 * the project pins, asks the public Maven index what the newest release of each library is,
 * and says which ones are behind — then, on his word, writes the new versions into the file
 * and checks the file still reads afterwards.
 *
 * Nothing is upgraded silently: a bump is a change to his project, so it happens when he asks
 * for it, and the file is read back before the change is called done.
 */
object DepsTools {

    @Volatile
    private var appContext: android.content.Context? = null

    fun attach(context: android.content.Context) {
        appContext = context.applicationContext
    }

    /** One line of the catalog: the library, what it resolves to, and the version it pins. */
    class Lib(val alias: String, val module: String, val version: String)

    /** Reads `[versions]` and `[libraries]` the way Gradle writes them. */
    fun parseCatalog(text: String): List<Lib> {
        val versions = LinkedHashMap<String, String>()
        val libs = ArrayList<Lib>()
        var section = ""
        text.lineSequence().forEach { raw ->
            val line = raw.substringBefore('#').trim()
            if (line.startsWith("[")) {
                section = line.trim('[', ']')
                return@forEach
            }
            if (line.isBlank() || !line.contains('=')) return@forEach
            val key = line.substringBefore('=').trim()
            val value = line.substringAfter('=').trim()
            when (section) {
                "versions" -> {
                    val version = value.trim('"')
                    if (key.isNotBlank() && version.isNotBlank()) versions[key] = version
                }
                "libraries" -> {
                    // Gradle writes a library either as one module string or as group + name.
                    val module = Regex("module\\s*=\\s*\"([^\"]+)\"").find(value)?.groupValues?.get(1)
                        ?: run {
                            val group = Regex("group\\s*=\\s*\"([^\"]+)\"").find(value)?.groupValues?.get(1)
                            val name = Regex("name\\s*=\\s*\"([^\"]+)\"").find(value)?.groupValues?.get(1)
                            if (group != null && name != null) group + ":" + name else null
                        }
                    val version = Regex("version\\s*=\\s*\"([^\"]+)\"").find(value)?.groupValues?.get(1)
                    val ref = Regex("version\\.ref\\s*=\\s*\"([^\"]+)\"").find(value)?.groupValues?.get(1)
                    if (module != null) {
                        val pinned = version ?: ref?.let { versions[it] }.orEmpty()
                        if (pinned.isNotBlank()) libs.add(Lib(key, module, pinned))
                    }
                }
            }
        }
        return libs
    }

    /** True when [latest] is a newer release than [pinned], by number and not by text. */
    fun isBehind(pinned: String, latest: String): Boolean {
        val a = numbers(pinned)
        val b = numbers(latest)
        for (index in 0 until maxOf(a.size, b.size)) {
            val left = a.getOrElse(index) { 0 }
            val right = b.getOrElse(index) { 0 }
            if (right > left) return true
            if (right < left) return false
        }
        return false
    }

    private fun numbers(version: String): List<Int> =
        version.split('.', '-', '_')
            .mapNotNull { part -> part.takeWhile { it.isDigit() }.takeIf { it.isNotEmpty() }?.toIntOrNull() }

    /** The newest release of a module, from the public index. Null when it cannot be asked. */
    private suspend fun latest(module: String): String? = withContext(Dispatchers.IO) {
        val group = module.substringBefore(':')
        val artifact = module.substringAfter(':', "")
        if (group.isBlank() || artifact.isBlank()) return@withContext null
        val query = "https://search.maven.org/solrsearch/select?q=g:%22" + group + "%22+AND+a:%22" +
            artifact + "%22&rows=1&wt=json"
        runCatching {
            val connection = (URL(query).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("User-Agent", "nora-app")
                connectTimeout = 15_000
                readTimeout = 20_000
            }
            try {
                val body = connection.inputStream.bufferedReader().readText()
                JSONObject(body).optJSONObject("response")
                    ?.optJSONArray("docs")?.optJSONObject(0)?.optString("latestVersion")
            } finally {
                connection.disconnect()
            }
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    /** What is behind, in his words, with the version it is on and the one it could be on. */
    suspend fun check(catalogText: String): BiText = withContext(Dispatchers.IO) {
        val libs = parseCatalog(catalogText)
        if (libs.isEmpty()) {
            return@withContext BiText(
                "ما لقيت مكتبات في ملف الإصدارات.",
                "I found no libraries in the version file."
            )
        }
        val behind = ArrayList<String>()
        var asked = 0
        libs.forEach { lib ->
            val newest = latest(lib.module) ?: return@forEach
            asked += 1
            if (isBehind(lib.version, newest)) {
                behind.add(lib.alias + ": " + lib.version + " → " + newest)
            }
        }
        if (asked == 0) {
            return@withContext BiText(
                "ما قدرت أسأل الفهرس عن أي مكتبة. جرّب تاني.",
                "I could not ask the index about any library. Try again."
            )
        }
        if (behind.isEmpty()) {
            return@withContext BiText(
                "كل المكتبات اللي سألت عنها (" + asked + ") على آخر إصدار.",
                "Every library I asked about (" + asked + ") is on its newest release."
            )
        }
        val text = "في " + behind.size + " مكتبة ورا آخر إصدار:\n" + behind.joinToString("\n")
        BiText(text, text)
    }

    /** The catalog with the named versions raised, and the old text left untouched otherwise. */
    fun bump(catalogText: String, changes: Map<String, String>): String {
        if (changes.isEmpty()) return catalogText
        val lines = catalogText.lines().toMutableList()
        var section = ""
        for (index in lines.indices) {
            val line = lines[index]
            val trimmed = line.substringBefore('#').trim()
            if (trimmed.startsWith("[")) {
                section = trimmed.trim('[', ']')
                continue
            }
            if (section != "versions" || !trimmed.contains('=')) continue
            val key = trimmed.substringBefore('=').trim()
            val replacement = changes[key] ?: continue
            val before = line.substringBefore('=') + "= "
            val comment = line.substringAfter('#', "").let { if (it.isBlank()) "" else "  # " + it.trim() }
            lines[index] = before + "\"" + replacement + "\"" + comment
        }
        return lines.joinToString("\n")
    }

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "deps_check", "شوف المكتبات",
            "بيقرا إصدارات مكتبات المشروع ويسأل الفهرس عن آخر إصدار، ويقول إيه اللي ورا",
            ToolKind.PHONE, "deps_check", emptyList(), returns = "text"
        )
    )

    suspend fun run(target: String, values: Map<String, String>): BiText = when (target) {
        "deps_check" -> {
            val context = appContext
            val text = context?.let { ProjectStore(it, "app").read("gradle/libs.versions.toml") }
            if (text.isNullOrBlank()) {
                BiText(
                    "ما لقيت ملف إصدارات المشروع.",
                    "I could not find the project's version file."
                )
            } else {
                check(text)
            }
        }
        else -> BiText("ما عندي أداة مكتبات بهذا الاسم.", "I have no library tool by that name.")
    }
}
