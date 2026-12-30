package com.manzouma.app.data

import android.content.Context
import org.json.JSONObject
import java.io.File

/**
 * The source of every build, kept so an update can be undone.
 *
 * Android will not install a lower versionCode, so "put the old one back" is not a downgrade:
 * it is the previous source built again with a higher number. That only works if the previous
 * source still exists, which is why each build keeps a copy of the project as it was.
 *
 * The newest ten are kept. Older ones are dropped rather than filling the phone.
 */
class BuildHistory(context: Context) {

    private val root = File(context.applicationContext.filesDir, "builds")

    data class Snapshot(val versionCode: Int, val files: Map<String, String>, val at: Long)

    /** Keeps the project as it is now, under the version it is about to be built as. */
    fun keep(projectId: String, versionCode: Int, project: ProjectStore): Boolean {
        val files = project.list().associateWith { path -> project.read(path).orEmpty() }
        if (files.isEmpty()) return false
        val folder = File(File(root, projectId), versionCode.toString())
        return runCatching {
            folder.deleteRecursively()
            folder.mkdirs()
            files.forEach { (path, text) ->
                AtomicFile.write(File(folder, path)) { text.toByteArray(Charsets.UTF_8) }
            }
            AtomicFile.write(File(folder, "build.json")) {
                JSONObject().apply {
                    put("version", versionCode)
                    put("at", System.currentTimeMillis())
                    put("files", files.size)
                }.toString().toByteArray()
            }
            prune(projectId)
            true
        }.getOrDefault(false)
    }

    /** The newest build older than [current]: the one to go back to. */
    fun previous(projectId: String, current: Int): Snapshot? = versions(projectId)
        .filter { it < current }
        .maxOrNull()
        ?.let { read(projectId, it) }

    fun read(projectId: String, versionCode: Int): Snapshot? {
        val folder = File(File(root, projectId), versionCode.toString())
        if (!folder.isDirectory) return null
        val prefix = folder.absolutePath.length + 1
        val files = folder.walkTopDown()
            .filter { it.isFile && it.name != "build.json" }
            .associate { it.absolutePath.substring(prefix) to it.readText(Charsets.UTF_8) }
        if (files.isEmpty()) return null
        val at = runCatching {
            JSONObject(File(folder, "build.json").readText()).optLong("at")
        }.getOrDefault(0L)
        return Snapshot(versionCode, files, at)
    }

    /** Puts a snapshot back into the project, replacing what is there now. */
    fun restore(snapshot: Snapshot, project: ProjectStore): Int {
        project.list().forEach { project.remove(it) }
        var written = 0
        snapshot.files.forEach { (path, text) ->
            if (project.writeVerified(path, text)) written++
        }
        return written
    }

    data class Cleaned(val deleted: List<Int>, val kept: List<Int>)

    /**
     * Drops the builds that nothing depends on, when he asks for it.
     *
     * Two are always kept: the current version, and the newest one before it — that is the one
     * «رجّعني للقديم» rebuilds from. Everything older goes. Nothing here runs by itself; the
     * only caller is his own sentence.
     */
    fun clean(projectId: String, current: Int): Cleaned {
        val all = versions(projectId)
        val rollback = all.filter { it < current }.maxOrNull()
        val keep = setOfNotNull(current, rollback)
        val drop = all.filter { it !in keep }
        drop.forEach { version ->
            runCatching { File(File(root, projectId), version.toString()).deleteRecursively() }
        }
        return Cleaned(deleted = drop, kept = keep.sorted())
    }

    fun versions(projectId: String): List<Int> =
        File(root, projectId).listFiles()
            ?.filter { it.isDirectory }
            ?.mapNotNull { it.name.toIntOrNull() }
            ?.sorted()
            .orEmpty()

    private fun prune(projectId: String, keep: Int = 10) {
        val all = versions(projectId)
        if (all.size <= keep) return
        all.dropLast(keep).forEach { old ->
            runCatching { File(File(root, projectId), old.toString()).deleteRecursively() }
        }
    }
}
