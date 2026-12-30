package com.manzouma.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reading the version catalog and deciding what is behind: no network, no project, just the
 * text Gradle writes and the numbers in it.
 */
class DepsToolsTest {

    private val catalog = """
        [versions]
        composeBom = "2026.12.00"
        robolectric = "4.18.1"

        [libraries]
        androidx-compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "composeBom" }
        robolectric = { module = "org.robolectric:robolectric", version.ref = "robolectric" }
        junit = { module = "junit:junit", version = "4.13.2" }
    """.trimIndent()

    @Test
    fun theCatalogIsReadTheWayGradleWritesIt() {
        val libs = DepsTools.parseCatalog(catalog)
        assertEquals(3, libs.size)
        assertEquals("org.robolectric:robolectric", libs[1].module)
        assertEquals("4.18.1", libs[1].version)
        assertEquals("4.13.2", libs[2].version)
    }

    @Test
    fun aNewerNumberIsBehindAndAnOlderOneIsNot() {
        assertTrue(DepsTools.isBehind("4.18.1", "4.19.0"))
        assertTrue(DepsTools.isBehind("2026.12.00", "2027.1.00"))
        assertTrue(!DepsTools.isBehind("4.19.0", "4.18.1"))
        assertTrue(!DepsTools.isBehind("4.18.1", "4.18.1"))
        assertTrue(DepsTools.isBehind("1.9.0", "1.10.0"))
    }

    @Test
    fun aBumpChangesOnlyTheVersionItNames() {
        val bumped = DepsTools.bump(catalog, mapOf("robolectric" to "4.19.0"))
        assertTrue(bumped.contains("robolectric = \"4.19.0\""))
        assertTrue(bumped.contains("composeBom = \"2026.12.00\""))
        assertTrue(bumped.contains("[libraries]"))
    }
}
