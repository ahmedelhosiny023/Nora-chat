package com.manzouma.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipFile

/** The project on the phone: files she writes, and the zip that goes to the build. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProjectStoreTest {

    private fun store(): ProjectStore = ProjectStore(RuntimeEnvironment.getApplication(), "test-app")

    @Test
    fun aFileIsWrittenAndReadBackAsItWas() {
        val project = store()
        assertTrue(project.write("app/src/main/java/Main.kt", "fun main() {}"))
        assertEquals("fun main() {}", project.read("app/src/main/java/Main.kt"))
        assertEquals(listOf("app/src/main/java/Main.kt"), project.list())
    }

    @Test
    fun writingAgainReplacesTheSameFile() {
        val project = store()
        project.write("notes.txt", "first")
        project.write("notes.txt", "second")
        assertEquals("second", project.read("notes.txt"))
        assertEquals(1, project.list().size)
    }

    @Test
    fun aPathThatClimbsOutIsRefused() {
        val project = store()
        assertFalse(project.write("../outside.txt", "nope"))
        assertFalse(project.write("/etc/passwd", "nope"))
        assertFalse(project.write("a/../../b.txt", "nope"))
        assertNull(project.read("../outside.txt"))
        assertFalse(File(RuntimeEnvironment.getApplication().filesDir, "outside.txt").exists())
    }

    @Test
    fun theZipCarriesEveryFileAndNothingElse() {
        val project = store()
        project.write("Main.kt", "fun main() {}")
        project.write("res/values/strings.xml", "<resources/>")
        val dest = File(RuntimeEnvironment.getApplication().cacheDir, "project.zip")
        val zip = project.zip(dest)
        assertNotNull(zip)
        ZipFile(zip!!).use { file ->
            val names = file.entries().asSequence().map { it.name }.sorted().toList()
            assertEquals(listOf("Main.kt", "res/values/strings.xml"), names)
            val main = file.getInputStream(file.getEntry("Main.kt")).readBytes().toString(Charsets.UTF_8)
            assertEquals("fun main() {}", main)
        }
    }

    @Test
    fun anEmptyProjectHasNothingToZip() {
        assertNull(store().zip(File(RuntimeEnvironment.getApplication().cacheDir, "empty.zip")))
    }
}
