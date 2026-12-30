package com.manzouma.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

/**
 * The reading half of [DeviceData]: the phone's own contacts and calendar.
 *
 * It asks for nothing it has not been given: every read checks the permission first and
 * reports back that it is missing, so the caller can ask him instead of showing an empty list
 * that looks like "you have no contacts".
 */
object DeviceReaders {

    fun has(context: Context, what: String): Boolean {
        val permission = if (what == "contacts") {
            Manifest.permission.READ_CONTACTS
        } else {
            Manifest.permission.READ_CALENDAR
        }
        return ContextCompat.checkSelfPermission(context, permission) ==
            PackageManager.PERMISSION_GRANTED
    }

    /** Null means the permission is missing; an empty list means he really has nobody matching. */
    fun contacts(context: Context, query: String, limit: Int = 5): List<DeviceData.Person>? {
        if (!has(context, "contacts")) return null
        val people = ArrayList<DeviceData.Person>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
            )?.use { cursor ->
                val nameAt = cursor.getColumnIndexOrThrow(projection[0])
                val numberAt = cursor.getColumnIndexOrThrow(projection[1])
                while (cursor.moveToNext() && people.size < 2000) {
                    val name = cursor.getString(nameAt) ?: ""
                    val number = cursor.getString(numberAt) ?: ""
                    if (name.isNotBlank() || number.isNotBlank()) {
                        people.add(DeviceData.Person(name.trim(), number.trim()))
                    }
                }
            }
        }
        return DeviceData.search(people, query, limit)
    }

    /** Null means the permission is missing. */
    fun agenda(context: Context, days: Int, from: Long = System.currentTimeMillis()):
        List<DeviceData.Event>? {
        if (!has(context, "calendar")) return null
        val events = ArrayList<DeviceData.Event>()
        val horizon = from + days.coerceIn(1, 31) * 24L * 60L * 60L * 1000L
        val projection = arrayOf(
            CalendarContract.Events.TITLE,
            CalendarContract.Events.DTSTART,
            CalendarContract.Events.ALL_DAY,
            CalendarContract.Events.EVENT_LOCATION
        )
        val where = CalendarContract.Events.DTSTART + " >= ? AND " +
            CalendarContract.Events.DTSTART + " <= ?"
        runCatching {
            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                projection,
                where,
                arrayOf(from.toString(), horizon.toString()),
                CalendarContract.Events.DTSTART + " ASC"
            )?.use { cursor ->
                val titleAt = cursor.getColumnIndexOrThrow(projection[0])
                val startAt = cursor.getColumnIndexOrThrow(projection[1])
                val allDayAt = cursor.getColumnIndexOrThrow(projection[2])
                val placeAt = cursor.getColumnIndexOrThrow(projection[3])
                while (cursor.moveToNext()) {
                    events.add(
                        DeviceData.Event(
                            title = cursor.getString(titleAt) ?: "",
                            startMillis = cursor.getLong(startAt),
                            allDay = cursor.getInt(allDayAt) == 1,
                            place = cursor.getString(placeAt) ?: ""
                        )
                    )
                }
            }
        }
        return DeviceData.agenda(events, from, days)
    }
}
