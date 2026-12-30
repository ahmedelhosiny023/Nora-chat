package com.manzouma.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reading a search page: the title, the real address and the line under it, from the page's
 * own markup, with the redirect DuckDuckGo wraps results in taken off.
 */
class WebSearchTest {

    private val page = """
        <div class="result results_links">
          <h2 class="result__title">
            <a rel="nofollow" class="result__a" href="//duckduckgo.com/l/?uddg=https%3A%2F%2Fexample.com%2Fplan&amp;rut=abc">
              خطة الأسبوع &amp; الملاحظات
            </a>
          </h2>
          <a class="result__snippet" href="https://example.com/plan">
            كيف ترتّب <b>خطة</b> أسبوعك في عشر دقايق.
          </a>
        </div>
        <div class="result results_links">
          <h2 class="result__title">
            <a rel="nofollow" class="result__a" href="https://second.example/page">Second result</a>
          </h2>
        </div>
    """.trimIndent()

    @Test
    fun theTitleTheAddressAndTheSnippetAreRead() {
        val hits = WebSearch.parse(page)
        assertEquals(2, hits.size)
        assertEquals("خطة الأسبوع & الملاحظات", hits[0].title)
        assertEquals("https://example.com/plan", hits[0].url)
        assertTrue(hits[0].snippet, hits[0].snippet.contains("عشر دقايق"))
        assertEquals("https://second.example/page", hits[1].url)
    }

    @Test
    fun aPageWithNoResultsGivesNothing() {
        assertTrue(WebSearch.parse("<html><body>nothing here</body></html>").isEmpty())
    }

    @Test
    fun anEmptyQuestionIsAskedBack() {
        val (said, hits) = kotlinx.coroutines.runBlocking { WebSearch.search("   ") }
        assertTrue(hits.isEmpty())
        assertTrue(said.ar.contains("بدور على إيه"))
    }
}
