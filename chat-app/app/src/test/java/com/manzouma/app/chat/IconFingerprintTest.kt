package com.manzouma.app.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/**
 * The icon is a constant.
 *
 * His rule, 03:37: the launcher icon, the chat's shape and its windows do not change; work goes
 * into tools and capabilities only. A rule that lives in a document gets broken by the next
 * helpful change, so it lives here: the icon set is hashed file by file, and the gate fails if
 * any of them moves, disappears, or a new one appears.
 *
 * The hashes were taken from the set that is inside the APK he is installing.
 * [golden/icon-fingerprints.txt] is the record; changing it is a separate, explicit decision.
 */
class IconFingerprintTest {

    private val res = File("src/main/res")

    @Test
    fun theIconSetIsByteForByteWhatHeChose() {
        val recorded = readRecord()
        assertTrue("the fingerprint record is missing: ${recordPath()}", recorded.isNotEmpty())

        val now = fingerprintNow()
        val moved = recorded.filter { (path, hash) -> now[path] != hash }.keys.sorted()
        val missing = recorded.keys.filter { it !in now }.sorted()
        val added = now.keys.filter { it !in recorded }.sorted()

        assertEquals(
            "the icon changed - the icon is a constant, and a change needs his word first. " +
                "Files whose bytes moved: $moved. Files that disappeared: $missing. " +
                "New files in the icon set: $added",
            emptyList<String>(),
            moved + missing + added
        )
    }

    /** The record itself, so a silent edit to the record is caught as well. */
    @Test
    fun theRecordCoversEveryIconFileThatShips() {
        val recorded = readRecord()
        val onDisk = iconFiles().map { it.relativeTo(res).invariantSeparatorsPath }.sorted()
        assertEquals(
            "every file of the icon set must be in the record, and nothing else: " +
                "recorded=${recorded.keys.sorted()} onDisk=$onDisk",
            onDisk,
            recorded.keys.sorted()
        )
    }

    private fun recordPath() = File("src/test/resources/golden/icon-fingerprints.txt")

    private fun readRecord(): Map<String, String> {
        val file = recordPath()
        if (!file.isFile) return emptyMap()
        return file.readLines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .mapNotNull { line ->
                val parts = line.split(Regex("\\s+"), limit = 2)
                if (parts.size != 2) null else parts[1] to parts[0]
            }
            .toMap()
    }

    private fun fingerprintNow(): Map<String, String> =
        iconFiles().associate { file ->
            file.relativeTo(res).invariantSeparatorsPath to sha256(file)
        }

    /** Every file that makes up the launcher icon and the splash, whatever density. */
    private fun iconFiles(): List<File> = res.walkTopDown()
        .filter { it.isFile }
        .filter { file ->
            val path = file.relativeTo(res).invariantSeparatorsPath
            val name = file.name
            when {
                path.startsWith("mipmap-") && name.startsWith("ic_launcher") -> true
                path == "drawable/ic_launcher_monochrome.xml" -> true
                path == "drawable-nodpi/splash_icon.png" -> true
                else -> false
            }
        }
        .toList()

    private fun sha256(file: File): String =
        MessageDigest.getInstance("SHA-256").digest(file.readBytes())
            .joinToString("") { "%02x".format(it) }
}
