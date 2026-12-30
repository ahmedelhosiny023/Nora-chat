package com.manzouma.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The project's rules: Compose screens, and build files that belong to the template. */
class ProjectGuideTest {

    @Test
    fun theBuildBelongsToTheTemplate() {
        listOf(
            "build.gradle.kts",
            "app/build.gradle.kts",
            "settings.gradle.kts",
            "gradle.properties",
            "gradle/libs.versions.toml",
            "gradle/wrapper/gradle-wrapper.properties",
            "gradle/wrapper/gradle-wrapper.jar"
        ).forEach { path ->
            assertTrue("$path is the build's", ProjectGuide.isBuildFile(path))
        }
    }

    @Test
    fun theAppsOwnFilesAreHersToWrite() {
        listOf(
            "app/src/main/java/com/example/shop/MainActivity.kt",
            "app/src/main/AndroidManifest.xml",
            "app/src/main/res/values/strings.xml",
            "index.html",
            "style.css",
            "notes.md"
        ).forEach { path ->
            assertFalse("$path is the app's", ProjectGuide.isBuildFile(path))
        }
    }

    @Test
    fun aBuildFileChangeIsRecordedAndAVersionPinnedOnPurposeIsNamed() {
        val gradle = """
            plugins {
                id("com.android.application") version "9.1.1"
            }
            dependencies {
                implementation("androidx.core:core-ktx:1.20.0")
            }
        """.trimIndent()
        val note = ProjectGuide.buildNote("app/build.gradle.kts", gradle).ar
        assertTrue("the file is named", note.contains("app/build.gradle.kts"))
        assertTrue("the pinned versions are named", note.contains("9.1.1"))
        assertTrue("and the reason is said to be recorded", note.contains("السبب متسجّل"))

        val plain = ProjectGuide.buildNote("build.gradle.kts", """plugins { id("com.android.application") }""").ar
        assertTrue("a change with no pins says the template keeps the rest", plain.contains("القالب"))
    }

    @Test
    fun theScreenSentenceNeverPretendsAPictureExists() {
        val screen = ProjectGuide.cannotDraw().ar
        assertTrue(screen.contains("ما بقدر أصوّرها"))
        assertFalse(screen.contains("هيدا"))
        assertTrue(ProjectGuide.composeOnly().ar.contains("Compose"))
    }

    @Test
    fun theRunnersRefusalBecomesHisSentence() {
        val activity = ProjectGuide.screenshotFailure(
            "this app draws its screen in an activity rather than a composable, and this tool can only draw composables for now"
        ).ar
        assertTrue(activity.contains("ما بقدر أصوّرها"))
        assertTrue("no pretending", !activity.contains("هيدا الملف"))

        val unnamed = ProjectGuide.screenshotFailure(
            "no composable that takes no arguments was found in this app; name one with the composable parameter"
        ).ar
        assertTrue(unnamed.contains("سمّيلي الشاشة"))

        val other = ProjectGuide.screenshotFailure("layoutlib crashed").ar
        assertTrue(other.contains("ما قدرت أصوّر"))
        assertTrue("the runner's own line is kept for the record", other.contains("layoutlib crashed"))
    }
}
