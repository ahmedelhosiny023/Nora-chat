package com.manzouma.app.data

import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The phone's own contacts and calendar: the search has to survive how numbers are typed,
 * and a missing permission has to read as a request rather than as an empty life.
 */
class DeviceDataTest {

    private val people = listOf(
        DeviceData.Person("أحمد السيد", "+20 111 607 8741"),
        DeviceData.Person("Mona Hassan", "0100 123 4567"),
        DeviceData.Person("محمد السيد", "+201276709443"),
        DeviceData.Person("Karim", "")
    )

    @Test
    fun `a name in either script finds the person`() {
        assertEquals(1, DeviceData.search(people, "Mona").size)
        assertEquals(2, DeviceData.search(people, "السيد").size)
        assertEquals(0, DeviceData.search(people, "nobody").size)
    }

    @Test
    fun `a number finds the person however it is typed`() {
        // With country code, without it, and with spaces.
        assertEquals(1, DeviceData.search(people, "01116078741").size)
        assertEquals(1, DeviceData.search(people, "+20 111 607 8741").size)
        assertEquals("أحمد السيد", DeviceData.search(people, "1116078741").first().name)
    }

    @Test
    fun `an empty query is not a search of everybody`() {
        assertTrue(DeviceData.search(people, "").isEmpty())
        assertTrue(DeviceData.search(people, "   ").isEmpty())
        // A three-digit fragment is too short to be a number and too short to be a name.
        assertTrue(DeviceData.search(people, "741").isEmpty())
    }

    @Test
    fun `a person with no number is still found by name and never duplicated`() {
        val found = DeviceData.search(people, "Karim")
        assertEquals(1, found.size)
        assertEquals("", found.first().phone)
        assertEquals(1, DeviceData.search(people + people, "Mona").size)
    }

    @Test
    fun `finding nobody says so plainly instead of failing`() {
        val line = DeviceData.answer(emptyList(), "زينب")
        assertTrue(line.ar.contains("زينب"))
        assertFalse(line.ar.contains("خطأ"))
        val english = DeviceData.answer(emptyList(), "Zeinab").en
        assertTrue(english.contains("Zeinab"))
        assertFalse(english.contains("error", ignoreCase = true))
    }

    @Test
    fun `the agenda keeps the next days in order and drops what already ended`() {
        val zone = TimeZone.getTimeZone("Africa/Cairo")
        TimeZone.setDefault(zone)
        val noon = 1_800_000_000_000L // fixed instant, so the test does not drift with today
        val events = listOf(
            DeviceData.Event("بعد يومين", noon + 2 * 86_400_000L, false, "البيت"),
            DeviceData.Event("بعد ساعة", noon + 3_600_000L, false, ""),
            DeviceData.Event("بعد شهر", noon + 30 * 86_400_000L, false, ""),
            DeviceData.Event("قبل ساعة", noon - 3_600_000L, false, "")
        )
        val week = DeviceData.agenda(events, noon, days = 7)
        assertEquals(listOf("بعد ساعة", "بعد يومين"), week.map { it.title })
        // The month-long one is outside the window, the past one is not "next".
        assertFalse(week.any { it.title == "بعد شهر" })
        assertFalse(week.any { it.title == "قبل ساعة" })
    }

    @Test
    fun `an empty agenda is an answer, not a failure`() {
        val line = DeviceData.agendaAnswer(emptyList(), days = 7)
        assertTrue(line.ar.contains("7"))
        assertTrue(line.en.contains("7"))
    }

    @Test
    fun `a missing permission is a request in his words`() {
        val contacts = DeviceData.noPermission("contacts")
        val calendar = DeviceData.noPermission("calendar")
        assertTrue(contacts.ar.contains("إذن"))
        assertTrue(calendar.ar.contains("إذن"))
        assertFalse(contacts.ar == calendar.ar)
    }

    @Test
    fun `an all-day event reads as a whole day and a timed one reads as a clock`() {
        val zone = TimeZone.getTimeZone("Africa/Cairo")
        val start = 1_800_000_000_000L
        val timed = DeviceData.line(DeviceData.Event("اجتماع", start, false, "المكتب"), zone)
        val allDay = DeviceData.line(DeviceData.Event("عطلة", start, true, ""), zone)
        assertTrue(timed.contains("اجتماع"))
        assertTrue(timed.contains("المكتب"))
        assertTrue(allDay.contains("يوم كامل"))
        assertFalse(allDay.contains("المكتب"))
    }
}
