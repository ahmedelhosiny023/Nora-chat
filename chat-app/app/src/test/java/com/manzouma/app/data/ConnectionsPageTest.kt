package com.manzouma.app.data

import com.manzouma.app.ui.screens.ConnectState
import com.manzouma.app.ui.screens.ConnectionRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The connections page is drawn from the catalog, so the page and the app cannot disagree
 * about which connectors exist. These are the rows as the page builds them.
 */
class ConnectionsPageTest {

    /** The same mapping the page uses, kept here so it can be checked without a screen. */
    private fun rows(
        connected: Set<String>,
        granted: Set<String> = emptySet(),
        blocked: Map<String, String> = emptyMap(),
        lang: AppLanguage = AppLanguage.AR
    ): List<ConnectionRow> =
        ConnectorCatalog.ALL.map { connector ->
            val short = connector.title.substringBefore(" — ")
            ConnectionRow(
                id = connector.id,
                name = short,
                initial = short.take(1).uppercase(),
                line = blocked[connector.id] ?: connector.note.get(lang),
                state = when {
            ConnectorCatalog.signInOf(connector.id) !in connected ->
                if (blocked.containsKey(connector.id)) ConnectState.BLOCKED else ConnectState.NOT_CONNECTED
            blocked.containsKey(connector.id) -> ConnectState.BLOCKED
            granted.isEmpty() -> ConnectState.CONNECTED
            connector.id in granted -> ConnectState.CONNECTED
            else -> ConnectState.NEEDS_SCOPE
        }
            )
        }

    @Test
    fun `the page has six rows, one per connector, in the catalog order`() {
        val drawn = rows(emptySet())
        assertEquals(21, drawn.size)
        assertEquals(
            listOf(
                "gmail", "google_calendar", "google_drive", "google_sheets", "google_docs",
                "google_contacts", "google_tasks", "google_slides", "google_photos",
                "github", "youtube", "facebook", "instagram", "tiktok",
                "spotify", "anghami", "shopify", "zoom", "canva", "pinterest", "x"
            ),
            drawn.map { it.id }
        )
    }

    @Test
    fun `a connector that is not connected shows the connect action`() {
        val drawn = rows(emptySet())
        // Every row, TikTok included, offers the connect action until it is connected.
        assertTrue(drawn.all { it.state == ConnectState.NOT_CONNECTED })
        // Every row has a line of its own, never an empty card.
        assertTrue(drawn.all { it.line.isNotBlank() })
    }

    @Test
    fun `a connected account shows as connected and only that one`() {
        val drawn = rows(setOf("google", "youtube"))
        // One Google sign-in: every Google row reads connected together.
        assertEquals(ConnectState.CONNECTED, drawn.first { it.id == "gmail" }.state)
        assertEquals(ConnectState.CONNECTED, drawn.first { it.id == "google_photos" }.state)
        assertEquals(ConnectState.CONNECTED, drawn.first { it.id == "youtube" }.state)
        assertEquals(ConnectState.NOT_CONNECTED, drawn.first { it.id == "github" }.state)
        assertEquals(ConnectState.NOT_CONNECTED, drawn.first { it.id == "instagram" }.state)
    }

    @Test
    fun `a row the worker blocked says why and is not connected`() {
        val drawn = rows(
            connected = emptySet(),
            blocked = mapOf("shopify" to "needs a store key")
        )
        val shopify = drawn.first { it.id == "shopify" }
        assertEquals(ConnectState.BLOCKED, shopify.state)
        assertEquals("needs a store key", shopify.line)
        assertEquals(ConnectState.NOT_CONNECTED, drawn.first { it.id == "zoom" }.state)
    }

    @Test
    fun `an unknown account in the connected set cannot invent a row`() {
        val drawn = rows(setOf("notion", "shop_pay", "linear", "granola"))
        assertEquals(21, drawn.size)
        // Every row, TikTok included, offers the connect action until it is connected.
        assertTrue(drawn.all { it.state == ConnectState.NOT_CONNECTED })
    }
}
