package com.manzouma.app.data

import android.content.Context
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * The project she writes, as files on the phone.
 *
 * A project is a folder. She writes one file at a time and reads back what is there before
 * she changes it, so an edit is never a guess. What the phone holds is only what she wrote:
 * the gradle wrapper, the manifest and the build files come from the runner's template, so a
 * project does not start with a dozen files nobody asked for.
 *
 * Every path is resolved inside the project and nowhere else: a path that tries to climb out
 * is refused, not cleaned up.
 */
class ProjectStore(context: Context, val id: String = "app") {

    private val root = File(File(context.applicationContext.filesDir, "projects"), id)

    /** Every file in the project, as paths relative to its root, sorted. */
    fun list(): List<String> {
        if (!root.isDirectory) return emptyList()
        val prefix = root.absolutePath.length + 1
        return root.walkTopDown()
            .filter { it.isFile }
            .map { it.absolutePath.substring(prefix) }
            .sorted()
            .toList()
    }

    /** One file's words, or null when it is not there or the path is not inside the project. */
    fun read(path: String): String? {
        val file = safe(path) ?: return null
        if (!file.isFile) return null
        return runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
    }

    /** Writes one file, creating the folders above it. False when the path is refused. */
    fun write(path: String, text: String): Boolean {
        val file = safe(path) ?: return false
        return AtomicFile.write(file) { text.toByteArray(Charsets.UTF_8) }
    }

    /**
     * Writes one file and reads it back.
     *
     * A write that returns true only means nothing threw. This returns true only when the
     * bytes that came back are the bytes that went in, so "I wrote it" is a fact.
     */
    fun writeVerified(path: String, text: String): Boolean =
        write(path, text) && read(path) == text

    /** Deletes one file. False when it was not there. */
    fun remove(path: String): Boolean {
        val file = safe(path) ?: return false
        return runCatching { file.isFile && file.delete() }.getOrDefault(false)
    }

    /**
     * The project as one file, ready to be built.
     *
     * Null when there is nothing to build: an empty zip would only make the runner fail on
     * something that was never there.
     */
    fun zip(dest: File): File? {
        val files = list()
        if (files.isEmpty()) return null
        return runCatching {
            dest.parentFile?.mkdirs()
            ZipOutputStream(dest.outputStream().buffered()).use { zip ->
                files.forEach { path ->
                    val file = File(root, path)
                    if (!file.isFile) return@forEach
                    zip.putNextEntry(ZipEntry(path))
                    file.inputStream().use { input -> input.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            dest
        }.getOrNull()
    }

    /** The path inside the project, or null when it points outside it. */
    private fun safe(path: String): File? {
        val clean = path.trim().replace('\\', '/')
        if (clean.isEmpty()) return null
        if (clean.startsWith("/")) return null
        if (clean.split("/").any { it == ".." }) return null
        val file = File(root, clean)
        val rootPath = runCatching { root.canonicalPath }.getOrNull() ?: return null
        val filePath = runCatching { file.canonicalPath }.getOrNull() ?: return null
        return file.takeIf { it2 -> filePath == rootPath || filePath.startsWith(rootPath + File.separator) }
    }
}
