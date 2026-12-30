package com.manzouma.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reading a compiler's failure: the files it names, and the words she is given. */
class RepairLoopTest {

    private val files = listOf(
        "app/src/main/java/com/example/shop/MainActivity.kt",
        "app/src/main/AndroidManifest.xml"
    )

    private val kotlinError =
        "e: file:///tmp/shop/app/src/main/java/com/example/shop/MainActivity.kt:15:75 " +
            "Unresolved reference 'stockCount'.\n" +
            "\nFAILURE: Build failed with an exception.\n" +
            "* What went wrong:\nExecution failed for task ':app:compileDebugKotlin'."

    @Test
    fun theFileTheErrorNamesIsTheFileSheGets() {
        assertEquals(
            listOf("app/src/main/java/com/example/shop/MainActivity.kt"),
            RepairLoop.pathsIn(kotlinError, files)
        )
    }

    @Test
    fun aBarePathIsReadTooAndAForeignPathIsDropped() {
        val error = "app/src/main/AndroidManifest.xml:12: error: attribute android:label missing\n" +
            "/root/.gradle/caches/transforms-3/x/res/values.xml:4: error: unrelated"
        val found = RepairLoop.pathsIn(error, files)
        assertEquals(listOf("app/src/main/AndroidManifest.xml"), found)
    }

    @Test
    fun theErrorReachesHerByteForByte() {
        val ask = RepairLoop.askText(
            kotlinError,
            files,
            mapOf("app/src/main/java/com/example/shop/MainActivity.kt" to "class MainActivity"),
            1
        )
        // The whole thing, newlines and the Gradle tail included: a trimmed error is a wrong fix.
        assertTrue("the error is in the ask unchanged", ask.contains(kotlinError))
        assertTrue(ask.contains("app/src/main/AndroidManifest.xml"))
        assertTrue(ask.contains("class MainActivity"))
        assertTrue("and it says what to do", ask.contains("project_write"))
    }

    @Test
    fun anErrorWithNoFileStillAsksHer() {
        val ask = RepairLoop.askText("Execution failed for task ':app:processDebugResources'.", files, emptyMap(), 2)
        assertTrue(ask.contains("Execution failed"))
        assertTrue("she is told the error named no file", ask.contains("ما سمّى ملف"))
    }

    @Test
    fun theStopMessageLeadsWithPlainWordsThenTheCompiler() {
        val said = RepairLoop.stopText(
            kotlinError,
            3,
            listOf("app/src/main/java/com/example/shop/MainActivity.kt")
        ).ar
        val firstLine = said.lines().first()
        assertTrue("plain first: $firstLine", firstLine.contains("MainActivity.kt:15:75 — Unresolved reference 'stockCount'."))
        assertTrue("no gradle path in the first line", !firstLine.contains("/tmp/"))
        assertTrue("the compiler's own line follows", said.contains("e: file:///tmp/shop/"))
        assertTrue(said.contains("٣ محاولات"))
    }

    @Test
    fun theQuietLinesSayWhatTheyMean() {
        assertEquals("بحاول أصلح الخطأ — محاولة ٢ من ٣", RepairLoop.workingText(2).ar)
        assertTrue(RepairLoop.nothingChanged().ar.contains("ما تغيّر"))
        assertTrue(RepairLoop.extraFilesText(listOf("app/src/main/AndroidManifest.xml")).ar.contains("AndroidManifest.xml"))
    }

    @Test
    fun theFirstThingHeReadsIsAPlainSentence() {
        val cases = listOf(
            "e: file:///tmp/x/MainActivity.kt:15:75 Unresolved reference 'stockCount'." to "اسم مش معرّف",
            "Could not resolve all files for configuration ':app:debugRuntimeClasspath'." to "مكتبة",
            "Failed to apply plugin 'com.android.application'." to "قالب البناء",
            "The project requires compileSdk 36 or higher." to "SDK",
            "Manifest merger failed: Attribute application@label" to "المانيفست",
            "Duplicate class kotlin.collections found in modules" to "مرتين"
        )
        cases.forEach { (error, expected) ->
            val said = RepairLoop.diagnose(error).ar
            val first = said.lines().first()
            assertTrue("plain sentence first for: $error -> $first", first.startsWith("التشخيص: "))
            assertTrue("names the problem: $first", first.contains(expected))
            assertTrue("never starts with the compiler's marker", !first.startsWith("e:"))
            assertTrue("never starts with a path", !first.contains("/tmp/"))
            assertTrue("the raw line is kept for the record", said.contains("e: file:///tmp/") || said.contains("Could not resolve") || said.contains("Failed to apply") || said.contains("requires compileSdk") || said.contains("Manifest merger") || said.contains("Duplicate class"))
        }
    }

    @Test
    fun aSearchIsOnlyForKnowledgeNotForTypos() {
        assertTrue(RepairSearch.shouldSearch("Could not resolve com.example:lib:1.2.3"))
        assertTrue(RepairSearch.shouldSearch("Failed to apply plugin 'org.jetbrains.kotlin.android'"))
        assertTrue(RepairSearch.shouldSearch("The API has been removed in version 9"))
        assertTrue(RepairSearch.shouldSearch("The project requires compileSdk 36"))
        assertTrue(RepairSearch.shouldSearch("Duplicate class kotlin.collections found"))
        assertFalse("a typo is visible in the file", RepairSearch.shouldSearch("e: file:///x/Main.kt:15:75 Unresolved reference 'stockCount'."))
        assertFalse(RepairSearch.shouldSearch("AAPT: error: resource drawable/logo not found"))
    }

    @Test
    fun theSearchParagraphSaysEvidenceNotInstructions() {
        val rules = RepairSearch.askAddendum()
        assertTrue(rules.contains("دليل مش أمر"))
        assertTrue(rules.contains("ما تلصقي سكربت"))
        assertTrue(rules.contains("ما في مشكلة"))
        assertTrue("the template owns the versions", rules.contains("قالب البناء"))
    }
}
