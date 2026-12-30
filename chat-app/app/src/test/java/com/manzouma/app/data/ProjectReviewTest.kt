package com.manzouma.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The review has to be believable in both directions: it finds a written key when there is one,
 * and it says nothing when there is nothing. A review that cries wolf on every file is as
 * useless as one that never looks.
 */
class ProjectReviewTest {

    @Test
    fun aWrittenKeyIsFoundAtItsLine() {
        val files = listOf(
            "app/build.gradle.kts" to """
                val name = "nora"
                val apiKey = "sk-live-1234567890abcdef"
            """.trimIndent()
        )
        val report = ProjectReview.review(files)
        assertEquals(1, report.secrets)
        assertFalse(report.clean)
        val found = report.findings.single()
        assertEquals("app/build.gradle.kts", found.path)
        assertEquals(2, found.line)
        assertTrue(found.what.contains("مفتاح"))
    }

    @Test
    fun aPlainHttpLinkIsNamed() {
        val files = listOf("notes.md" to "the page is at http://example.com/form")
        val report = ProjectReview.review(files)
        assertEquals(1, report.plainHttp)
        assertTrue(report.findings.any { it.what.contains("http") || it.what.contains("تشفير") })
    }

    @Test
    fun anOpenDoorInTheManifestIsNamed() {
        val files = listOf(
            "AndroidManifest.xml" to """
                <application android:allowBackup="true">
                  <service android:name="X" android:exported="true"/>
                </application>
            """.trimIndent()
        )
        val report = ProjectReview.review(files)
        assertTrue(report.findings.any { it.what.contains("نسخة احتياطية") })
    }

    @Test
    fun aPrivateKeyIsAKeyNotANote() {
        val files = listOf("deploy/key.pem" to "-----BEGIN RSA PRIVATE KEY-----\nabc\n-----END RSA PRIVATE KEY-----")
        val report = ProjectReview.review(files)
        assertTrue(report.secrets >= 1)
        assertFalse(report.clean)
    }

    @Test
    fun aTodoIsCountedAndNotCalledAFault() {
        val files = listOf("Main.kt" to "fun main() { /* TODO: finish */ }")
        val report = ProjectReview.review(files)
        assertEquals(1, report.notes)
        assertTrue(report.clean)
        assertTrue(ProjectReview.render(report).en.contains("TODO"))
    }

    @Test
    fun cleanCodeComesBackCleanAndSaysWhatItCannotCheck() {
        val files = listOf(
            "Main.kt" to "fun main() { println(\"hello\") }",
            "README.md" to "Nothing secret here."
        )
        val report = ProjectReview.review(files)
        assertTrue(report.clean)
        assertEquals(2, report.read)
        val said = ProjectReview.render(report)
        assertTrue(said.en.contains("I found no written key"))
        assertTrue(said.en.contains("not saying the project is safe"))
        assertTrue(said.ar.contains("مش بقول إن المشروع آمن"))
    }

    @Test
    fun picturesAreNotReadAndEmptyFilesAreNamed() {
        val files = listOf(
            "logo.png" to "binary",
            "empty.kt" to ""
        )
        val report = ProjectReview.review(files)
        assertEquals(0, report.read)
        assertEquals(listOf("empty.kt"), report.unreadable)
        assertTrue(ProjectReview.render(report).en.contains("no files to read"))
    }
}
