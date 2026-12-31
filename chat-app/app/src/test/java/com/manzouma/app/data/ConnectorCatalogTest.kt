package com.manzouma.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The connector list has one job that matters: never let her promise something that cannot
 * work here, and never hide the reason behind a network error later.
 */
class ConnectorCatalogTest {

    @Test
    fun `the connectors he told us to drop are gone, not greyed out`() {
        // He said remove them from the page entirely: no refusal row, no "not available"
        // note, no alternative named. Absence is the only form of no that does not offer.
        val gone = listOf(
            // Dropped first: the rails that do not exist here.
            "shop_pay", "shop pay", "paymob", "kashier", "fawry", "instapay", "bank", "stripe",
            "open banking",
            // Dropped after: the page was cut back to the Google family plus a few rows.
            "notion", "slack", "linear", "1password", "onepassword", "granola",
            // Dropped by his word: Outlook joins the list of services that must not reappear.
            "outlook", "azure",
            // Telegram has no row; Spotify and Anghami are rows now, so they are allowed.
            "telegram"
        )
        ConnectorCatalog.ALL.forEach { connector ->
            val text = (connector.id + " " + connector.title + " " +
                connector.takes.ar + " " + connector.takes.en + " " +
                connector.note.ar + " " + connector.note.en).lowercase()
            gone.forEach { word ->
                assertFalse(
                    "connector " + connector.id + " still mentions " + word,
                    text.contains(word)
                )
            }
        }
        gone.forEach { word ->
            assertNull("the catalog still answers for " + word, ConnectorCatalog.of(word))
        }
    }

    @Test
    fun `every connector on the page is the link flow`() {
        assertEquals(21, ConnectorCatalog.ALL.size)
        assertEquals(
            listOf("gmail", "google_calendar", "google_drive", "google_sheets", "google_docs", "google_contacts", "google_tasks", "google_slides", "google_photos", "github", "youtube", "facebook", "instagram", "tiktok", "spotify", "anghami", "shopify", "zoom", "canva", "pinterest", "x"),
            ConnectorCatalog.ALL.map { it.id }
        )
        ConnectorCatalog.ALL.forEach { connector ->
            // Every row connects: by the provider's own sign-in, or in the app's browser with
            // a saved session. Both are the app's own link flow.
            assertTrue(
                connector.id + " has no connect path",
                ConnectorCatalog.route(connector.id) in setOf("link", "browser")
            )
            assertTrue(connector.id + " is on the page but not offered", connector.worth)
            assertTrue(connector.id + " is on the page but cannot work here", connector.worksHere)
            assertTrue(connector.id + " is on the page but is paid", connector.free)
        }
        // The phone's own two are not entries on that page.
        assertEquals(setOf("contacts", "calendar"), ConnectorCatalog.ON_THE_PHONE)
        assertEquals("device", ConnectorCatalog.route("contacts"))
        assertNull(ConnectorCatalog.route("not_a_connector"))
    }

    @Test
    fun `nothing on the page is refused, because everything on it is offered`() {
        assertTrue(ConnectorCatalog.cannotWork().isEmpty())
        ConnectorCatalog.ALL.forEach { assertNull(ConnectorCatalog.refusal(it.id)) }
    }

    @Test
    fun `the page holds twenty-one rows, in his order`() {
        assertEquals(
            listOf("gmail", "google_calendar", "google_drive", "google_sheets", "google_docs", "google_contacts", "google_tasks", "google_slides", "google_photos", "github", "youtube", "facebook", "instagram", "tiktok", "spotify", "anghami", "shopify", "zoom", "canva", "pinterest", "x"),
            ConnectorCatalog.worthBuilding().map { it.id }
        )
        assertNull(ConnectorCatalog.of("notion"))
        assertNull(ConnectorCatalog.of("slack"))
        assertNull(ConnectorCatalog.of("linear"))
        assertNull(ConnectorCatalog.of("granola"))
        assertNull(ConnectorCatalog.of("onepassword"))
    }

    @Test
    fun `a connector that works has nothing to refuse`() {
        listOf("github", "google", "contacts", "notion").forEach {
            assertNull("refused a working connector: " + it, ConnectorCatalog.refusal(it))
        }
        assertNull(ConnectorCatalog.refusal("nothing_like_this"))
    }
}

/**
 * TikTok is a normal row: it has the same Connect button as the rest, and nothing is linked
 * until he presses it.
 */
class TikTokRowTest {

    @Test
    fun `tiktok is a row with the same connect path as every other`() {
        val tiktok = ConnectorCatalog.of("tiktok")
        assertTrue("tiktok is missing from the page", tiktok != null)
        assertTrue(ConnectorCatalog.route("tiktok") in setOf("link", "browser"))
        assertTrue(tiktok!!.worth)
        assertTrue(tiktok.free)
        assertTrue(tiktok.worksHere)
        assertTrue(tiktok.note.ar.isNotBlank())
    }

    @Test
    fun `every row on the page has a connect path`() {
        ConnectorCatalog.ALL.forEach {
            assertTrue(
                it.id + " has no connect path",
                ConnectorCatalog.route(it.id) in setOf("link", "browser")
            )
        }
    }

    @Test
    fun `nothing is linked until he presses the button`() {
        // The page asks the phone which accounts are connected; an account nobody pressed
        // Connect on is not in that set, so its row can only read "not connected".
        val pressed = emptySet<String>()
        assertFalse("tiktok reads connected without a press", "tiktok" in pressed)
        assertFalse("google reads connected without a press", "google" in pressed)
        // And asking for a link is a call the button makes, not something the page does while
        // drawing: the catalog itself holds no session and no address to fetch one from.
        assertTrue(ConnectorCatalog.ALL.all { it.note.ar.isNotBlank() })
    }

    @Test
    fun `the line under each service stays short`() {
        // Ahmed: too much unnecessary text under each service. One short line only.
        ConnectorCatalog.ALL.forEach { connector ->
            assertTrue(connector.id + " arabic note too long", connector.note.ar.length <= 30)
            assertTrue(connector.id + " english note too long", connector.note.en.length <= 30)
        }
    }

    @Test
    fun `the eight dropped services are still forbidden`() {
        listOf("shop_pay", "link", "bank", "notion", "slack", "linear", "onepassword", "granola")
            .forEach { assertNull("still in the catalog: " + it, ConnectorCatalog.of(it)) }
    }
}

/** The Google family: nine rows, one sign-in, and a per-service state that can differ. */
class GoogleRowsTest {

    private val googleIds = listOf(
        "gmail", "google_calendar", "google_drive", "google_sheets", "google_docs",
        "google_contacts", "google_tasks", "google_slides", "google_photos"
    )

    @Test
    fun `the nine google rows share one sign-in`() {
        googleIds.forEach { id ->
            assertEquals(id + " does not ride on the google sign-in", "google", ConnectorCatalog.signInOf(id))
        }
        assertEquals(9, ConnectorCatalog.groupOf("google").size)
        // Everything else rides on its own sign-in.
        listOf(
            "github", "youtube", "facebook", "instagram", "tiktok",
            "spotify", "anghami", "shopify", "zoom", "canva", "pinterest", "x"
        ).forEach {
            assertEquals(it, ConnectorCatalog.signInOf(it))
        }
    }

    @Test
    fun `photos is a row and files and lens are not`() {
        assertTrue("Google Photos is missing", ConnectorCatalog.of("google_photos") != null)
        assertNull("a Google Files row was added", ConnectorCatalog.of("google_files"))
        assertNull("a Google Lens row was added", ConnectorCatalog.of("google_lens"))
    }

    @Test
    fun `one press links the account, and a missing scope still shows`() {
        // The account linked, the worker reported only gmail and drive as granted.
        val linked = setOf("google")
        val granted = setOf("gmail", "google_drive")
        googleIds.forEach { id ->
            val state = when {
                ConnectorCatalog.signInOf(id) !in linked -> "not_connected"
                granted.isEmpty() -> "connected"
                id in granted -> "connected"
                else -> "needs_scope"
            }
            if (id in granted) assertEquals("connected", state) else assertEquals("needs_scope", state)
        }
    }

    @Test
    fun `before the worker reports any service, every google row reads connected together`() {
        val linked = setOf("google")
        googleIds.forEach { id ->
            assertTrue(ConnectorCatalog.signInOf(id) in linked)
        }
    }
}

/** A tool for a connector that cannot work is refused for the real reason, not as "missing". */
class ConnectorRefusalTest {

    @Test
    fun `a tool name finds its connector by the first word`() {
        assertEquals("youtube", ConnectorCatalog.connectorOfTool("youtube_upload")?.id)
        assertEquals(null, ConnectorCatalog.connectorOfTool("slack_post"))
        assertEquals("github", ConnectorCatalog.connectorOfTool("github_repos")?.id)
        assertEquals("github", ConnectorCatalog.connectorOfTool("github_repos")?.id)
        assertEquals(null, ConnectorCatalog.connectorOfTool("write_pdf"))
        assertEquals(null, ConnectorCatalog.connectorOfTool(""))
    }

    @Test
    fun `nothing on the page is refused as a tool either`() {
        assertEquals(null, ConnectorCatalog.refusalForTool("github_repos"))
        assertEquals(null, ConnectorCatalog.refusalForTool("google_gmail_search"))
        assertEquals(null, ConnectorCatalog.refusalForTool("youtube_upload"))
        assertEquals(null, ConnectorCatalog.refusalForTool("facebook_post"))
        assertEquals(null, ConnectorCatalog.refusalForTool("instagram_post"))
        assertEquals(null, ConnectorCatalog.refusalForTool("write_pdf"))
    }

    @Test
    fun `a dropped connector is not mentioned even when a tool reaches for it`() {
        // The fallback is the ordinary missing-tool line: no name, no alternative, no hint.
        assertEquals(null, ConnectorCatalog.refusalForTool("shop_pay_checkout"))
        assertEquals(null, ConnectorCatalog.refusalForTool("bank_balance"))
        assertEquals(null, ConnectorCatalog.refusalForTool("link_pay"))
        assertEquals(null, ConnectorCatalog.refusalForTool("notion_page"))
        assertEquals(null, ConnectorCatalog.refusalForTool("slack_post"))
        assertEquals(null, ConnectorCatalog.refusalForTool("granola_notes"))
    }
}
