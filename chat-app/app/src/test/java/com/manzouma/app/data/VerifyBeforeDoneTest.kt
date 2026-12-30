package com.manzouma.app.data

import com.manzouma.app.docs.DocWriter
import com.manzouma.app.net.UrlCheck
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.net.InetSocketAddress

/**
 * Nothing is said to be done until it has been checked.
 *
 * Each test here is a claim the app used to make on trust: a write that returned, a document
 * that was written, a link that was published, a file that arrived.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VerifyBeforeDoneTest {

    private lateinit var server: HttpServer
    private var page = "<html><title>قطع غيار</title><body>ok</body></html>"
    private var status = 200

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/site/shop/") { exchange ->
            val bytes = page.toByteArray()
            exchange.sendResponseHeaders(status, if (status == 200) bytes.size.toLong() else -1)
            if (status == 200) exchange.responseBody.use { it.write(bytes) } else exchange.close()
        }
        server.start()
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    @Test
    fun aWriteIsReadBackBeforeItIsCalledWritten() {
        val store = ProjectStore(RuntimeEnvironment.getApplication(), "verify")
        assertTrue(store.writeVerified("a/b.txt", "hello"))
        assertFalse("a path outside the project is not a write", store.writeVerified("../x.txt", "nope"))
    }

    @Test
    fun aDocumentIsCheckedBeforeItIsOffered() {
        val dir = RuntimeEnvironment.getApplication().cacheDir
        val docx = File(dir, "checked.docx")
        DocWriter.writeDocx("فاتورة\nسطر تاني", docx, title = "فاتورة")
        assertTrue("a real docx carries word/document.xml", DocWriter.verify(docx, "docx"))

        val empty = File(dir, "empty.docx").apply { writeBytes(ByteArray(0)) }
        assertFalse("an empty file is not a document", DocWriter.verify(empty, "docx"))

        val notPdf = File(dir, "not.pdf").apply { writeText("this is not a pdf at all, it is text" + " ".repeat(80)) }
        assertFalse("a file that is not a PDF is not offered as one", DocWriter.verify(notPdf, "pdf"))

        val pdf = File(dir, "real.pdf").apply { writeText("%PDF-1.7\n" + "x".repeat(200)) }
        assertTrue(DocWriter.verify(pdf, "pdf"))
    }

    @Test
    fun anAlarmIsReadBackFromTheSystem() {
        val app = RuntimeEnvironment.getApplication()
        val store = ReminderStore(app)
        val reminder = store.add("كلّم المورد", System.currentTimeMillis() + 3_600_000)
        assertTrue(reminder != null)
        Reminders.schedule(app, reminder!!)
        assertTrue("the alarm is really registered", Reminders.isScheduled(app, reminder))
        Reminders.cancel(app, reminder.id)
        assertFalse("and it is gone after cancel", Reminders.isScheduled(app, reminder))
    }

    @Test
    fun aPublishedLinkIsFetchedBeforeItIsCalledLive() = runBlocking {
        val url = "http://127.0.0.1:" + server.address.port + "/site/shop/"
        assertTrue(UrlCheck.reads(url, "قطع غيار"))
        assertFalse("a page without the word is not the page", UrlCheck.reads(url, "مخبز"))

        status = 404
        assertFalse("a link that does not answer is not live", UrlCheck.reads(url, "قطع غيار"))
    }

    @Test
    fun aFileThatArrivedIsCheckedBeforeItIsShown() {
        val app = RuntimeEnvironment.getApplication()
        val jobs = MediaJobs(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined), File(app.cacheDir, "media"))
        val empty = File(app.cacheDir, "empty.png").apply { writeBytes(ByteArray(0)) }
        assertFalse("a zero-byte picture is not a picture", jobs.usable(empty))
        val text = File(app.cacheDir, "notes.txt").apply { writeText("hello") }
        assertTrue("a text file with words is fine", jobs.usable(text))
    }
}
