package com.manzouma.app.data

import java.util.Calendar
import java.util.TimeZone

/**
 * What the phone already knows: his people and his days.
 *
 * This is the one class of connector that needs nothing from anyone — no link, no key, no
 * account, no worker. It does need a permission, and when that permission is missing the
 * answer is a plain request, not a failure.
 *
 * Everything here that can be decided without Android is decided here, so it can be tested
 * off the phone. The reading itself lives in [DeviceReaders].
 */
object DeviceData {

    data class Person(val name: String, val phone: String)

    data class Event(
        val title: String,
        val startMillis: Long,
        val allDay: Boolean,
        val place: String
    )

    /** The permission the phone is missing, in his words, with the way to give it. */
    fun noPermission(what: String): BiText = when (what) {
        "contacts" -> BiText(
            "محتاج إذن أشوف جهات الاتصال على تلفونك. قلّي «جهات الاتصال» وأنا بطلبه منك.",
            "I need permission to read your contacts. Say \"contacts\" and I will ask you for it."
        )
        else -> BiText(
            "محتاج إذن أشوف التقويم على تلفونك. قلّي «التقويم» وأنا بطلبه منك.",
            "I need permission to read the calendar on your phone. Say \"calendar\" and I will ask you for it."
        )
    }

    /** Only the digits and a leading plus: +20 111 607 8741 and 01116078741 find the same person. */
    fun digits(text: String): String = text.filter { it.isDigit() }

    /**
     * A search that forgives the way people actually type: part of a name in either script,
     * or a number with any spacing or country code. An empty query is not a search.
     */
    fun matches(person: Person, query: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return false
        if (person.name.contains(q, ignoreCase = true)) return true
        val wanted = digits(q)
        if (wanted.length < 4) return false
        val have = digits(person.phone)
        if (have.isEmpty()) return false
        // A number typed without its country code still finds the one that has it.
        return have.endsWith(wanted) || wanted.endsWith(have) || have.contains(wanted)
    }

    fun search(people: List<Person>, query: String, limit: Int = 5): List<Person> =
        people.asSequence()
            .filter { matches(it, query) }
            .distinctBy { digits(it.phone) to it.name }
            .sortedBy { it.name }
            .take(limit)
            .toList()

    /** What she reads back: one line per person, or a plain "nothing" that is not an error. */
    fun answer(found: List<Person>, query: String): BiText = when {
        found.isEmpty() -> BiText(
            "ما لقيت حدا بـ«" + query + "» بجهات الاتصال.",
            "I found nobody for \"" + query + "\" in your contacts."
        )
        else -> BiText(
            found.joinToString("\n") { it.name + " — " + it.phone },
            found.joinToString("\n") { it.name + " — " + it.phone }
        )
    }

    /**
     * The next [days] days from [from], in order. The window starts at the phone's own
     * midnight, so today counts whole; a timed event that already started is not "next",
     * while an all-day one still belongs to the day it is on.
     */
    fun agenda(events: List<Event>, from: Long, days: Int, limit: Int = 8): List<Event> {
        val zone = TimeZone.getDefault()
        val start = Calendar.getInstance(zone).apply {
            timeInMillis = from
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startMillis = start.timeInMillis
        val end = Calendar.getInstance(zone).apply {
            timeInMillis = startMillis
            add(Calendar.DAY_OF_YEAR, days.coerceIn(1, 31))
        }.timeInMillis
        return events
            .filter { it.startMillis in startMillis until end }
            .filter { it.allDay || it.startMillis >= from }
            .sortedBy { it.startMillis }
            .take(limit)
    }

    fun agendaAnswer(events: List<Event>, days: Int, zone: TimeZone = TimeZone.getDefault()): BiText {
        if (events.isEmpty()) {
            return BiText(
                "ما في شي بالتقويم على مدى " + days + " يوم.",
                "Nothing in the calendar over the next " + days + " day(s)."
            )
        }
        val lines = events.joinToString("\n") { line(it, zone) }
        return BiText(lines, lines)
    }

    /** "الأحد ٢٨ — ٧:٣٠ م — عنوان" without a locale library: two clocks, day and time. */
    fun line(event: Event, zone: TimeZone = TimeZone.getDefault()): String {
        val when0 = Calendar.getInstance(zone).apply { timeInMillis = event.startMillis }
        val day = when0.get(Calendar.DAY_OF_MONTH)
        val month = when0.get(Calendar.MONTH) + 1
        val hour24 = when0.get(Calendar.HOUR_OF_DAY)
        val minute = when0.get(Calendar.MINUTE)
        val hour = if (hour24 % 12 == 0) 12 else hour24 % 12
        val half = if (hour24 < 12) "ص" else "م"
        val clock = hour.toString() + ":" + minute.toString().padStart(2, '0') + " " + half
        val title = event.title.ifBlank { "(بلا عنوان)" }
        val place = if (event.place.isBlank()) "" else " — " + event.place
        return if (event.allDay) {
            day.toString() + "/" + month + " — يوم كامل — " + title + place
        } else {
            day.toString() + "/" + month + " — " + clock + " — " + title + place
        }
    }
}
