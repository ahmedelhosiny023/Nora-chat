package com.manzouma.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/** What she keeps, and the sentence she takes it out of. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MemoryTest {

    @Test
    fun theCommandIsNotPartOfTheFact() {
        assertEquals("المورد اسمه مجدي", MemoryKeeper.factIn("احفظي إن المورد اسمه مجدي"))
        assertEquals("الاجتماع يوم الاثنين الساعة ١١", MemoryKeeper.factIn("افتكري أن الاجتماع يوم الاثنين الساعة ١١"))
        assertEquals("بحب القهوة السادة", MemoryKeeper.factIn("تذكري: بحب القهوة السادة"))
        assertNull(MemoryKeeper.factIn("صباح الخير يا نورا"))
        assertNull(MemoryKeeper.factIn("احفظي"))
    }

    @Test
    fun theDeletionIsReadTheWayTheSaveIs() {
        assertEquals("المورد اسمه مجدي", MemoryKeeper.deletionIn("امسحي إن المورد اسمه مجدي")?.query)
        assertEquals("الاجتماع", MemoryKeeper.deletionIn("احذفي الاجتماع")?.query)
        assertTrue(MemoryKeeper.deletionIn("امسحي دي")!!.thisOne)
        assertTrue(MemoryKeeper.deletionIn("امسحي")!!.thisOne)
        assertNull(MemoryKeeper.deletionIn("صباح الخير يا نورا"))
    }

    @Test
    fun aFactIsFoundByItsOwnWords() {
        val store = MemoryStore(RuntimeEnvironment.getApplication())
        store.clear()
        store.add("المورّد اسمه مجدي، وبيتابع على الواتساب", "من كلامك")
        store.add("بيشتغل على شورتس يوم الأحد", "من كلامك")
        assertEquals(1, store.find("مجدي").size)
        assertEquals(1, store.find("شورتس").size)
        assertEquals(0, store.find("الفاتورة").size)
    }

    @Test
    fun theSameFactIsNotKeptTwice() {
        val store = MemoryStore(RuntimeEnvironment.getApplication())
        store.clear()
        assertNotNull(store.add("المورّد اسمه مجدي", "من كلامك"))
        assertNull(store.add("المورّد اسمه مجدي.", "من كلامك"))
        assertNull(store.add("  المورّد   اسمه مجدي  ", "من المحادثة"))
        assertEquals(1, store.all().size)
    }

    @Test
    fun theCopyFromDriveComesBackWithoutDoubling() {
        val store = MemoryStore(RuntimeEnvironment.getApplication())
        store.clear()
        store.add("بيشتغل على شورتس يوم الأحد", "من كلامك")
        val copy = store.toJson()
        assertTrue(copy.contains("بيشتغل على شورتس يوم الأحد"))
        assertEquals(0, store.mergeFrom(copy))
        val other = MemoryStore(RuntimeEnvironment.getApplication())
        other.clear()
        assertEquals(1, other.mergeFrom(copy))
        assertEquals("بيشتغل على شورتس يوم الأحد", other.all().first().text)
    }

    @Test
    fun theNewestFactsAreTheOnesSheIsGiven() {
        val store = MemoryStore(RuntimeEnvironment.getApplication())
        store.clear()
        val now = System.currentTimeMillis()
        store.add("قديم", "من كلامك", at = now - 90_000)
        store.add("جديد", "من كلامك", at = now)
        assertEquals(listOf("جديد", "قديم"), store.forRequest())
    }

    @Test
    fun aPlainFileIsReadTheWayTheOlderBuildWroteIt() {
        val app = RuntimeEnvironment.getApplication()
        val dir = File(app.filesDir, "nora").apply { mkdirs() }
        File(dir, "memory.json").writeText(
            """[{"id":"mem-1","text":"المورّد اسمه مجدي","source":"من كلامك","at":1}]"""
        )
        val store = MemoryStore(app)
        assertEquals(1, store.all().size)
        assertEquals("المورّد اسمه مجدي", store.all().first().text)
    }
}
