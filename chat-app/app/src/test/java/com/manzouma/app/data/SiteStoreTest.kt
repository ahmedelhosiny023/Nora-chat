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

/** The site on the phone: its files, its slug, and the server files it refuses by name. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SiteStoreTest {

    private fun site(): SiteStore = SiteStore(RuntimeEnvironment.getApplication())

    @Test
    fun aPageIsWrittenAndReadAndTheSiteKnowsItHasOne() {
        val site = site()
        assertFalse(site.hasPage())
        assertTrue(site.project.write("index.html", "<html><title>قطع غيار</title></html>"))
        assertTrue(site.hasPage())
        assertEquals("<html><title>قطع غيار</title></html>", site.project.read("index.html"))
    }

    @Test
    fun aServerFileIsNamedRatherThanIgnored() {
        val site = site()
        site.project.write("index.html", "<html></html>")
        site.project.write("api/order.php", "<?php echo 1; ?>")
        assertEquals(listOf("api/order.php"), site.serverFiles())
    }

    @Test
    fun theSlugIsAStableNameAndNeverEmpty() {
        val site = site()
        assertEquals("shop-parts", site.slugFor("Shop Parts"))
        assertEquals("nora-site", site.slugFor("   "))
        assertEquals("قطع-غيار", site.slugFor("قطع غيار"))
        site.slug = "Shop Parts!"
        assertEquals("shop-parts", site.slug)
        assertEquals(
            "https://example.test/site/shop-parts/",
            site.url("https://example.test/")
        )
        site.slug = ""
        assertNull("no slug, no link", site.url("https://example.test/"))
    }

    @Test
    fun theZipCarriesThePagesOnly() {
        val site = site()
        site.project.write("index.html", "<html></html>")
        site.project.write("style.css", "body{}")
        val zip = site.zip(File(RuntimeEnvironment.getApplication().cacheDir, "site.zip"))
        assertNotNull(zip)
        ZipFile(zip!!).use { file ->
            val names = file.entries().asSequence().map { it.name }.sorted().toList()
            assertEquals(listOf("index.html", "style.css"), names)
        }
    }
}
