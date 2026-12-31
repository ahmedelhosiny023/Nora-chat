package com.manzouma.app.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import android.os.Build
import androidx.core.app.NotificationCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

/**
 * Reminders that fire when he arrives somewhere.
 *
 * The phone's own proximity alerts do the watching — no extra library, no server round trip,
 * and nothing runs in the background that Android would have to keep alive. A place name is
 * turned into a point with the phone's geocoder, and the alert is registered with the radius
 * he asked for.
 *
 * It says plainly when it cannot do it: no permission, a place it could not find, or a phone
 * that has location switched off.
 */
object PlaceReminders {

    private const val CHANNEL = "nora-places"
    private const val PREFS = "nora-place-reminders"

    private fun store(context: Context): File =
        File(context.filesDir, "nora").apply { if (!exists()) mkdirs() }.let { File(it, "places.json") }

    private fun read(context: Context): JSONArray {
        val file = store(context)
        if (!file.exists()) return JSONArray()
        return runCatching { JSONArray(file.readText()) }.getOrDefault(JSONArray())
    }

    private fun write(context: Context, array: JSONArray) {
        AtomicFile.write(store(context)) { array.toString().toByteArray() }
    }

    /** The point for a place name, or null when the geocoder has nothing. */
    @Suppress("DEPRECATION")
    private fun resolve(context: Context, place: String): Pair<Double, Double>? {
        val geocoder = Geocoder(context, Locale("ar"))
        val results = runCatching { geocoder.getFromLocationName(place, 1) }.getOrNull()
        val first = results?.firstOrNull() ?: return null
        return first.latitude to first.longitude
    }

    private fun hasLocation(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Registers a reminder for a place. Returns the line he reads. */
    @SuppressLint("MissingPermission") // hasLocation() checked above
    fun add(context: Context, place: String, radiusMeters: Int, note: String): String {
        if (place.isBlank()) return "محتاج اسم المكان."
        if (!hasLocation(context)) {
            return "محتاج إذن الموقع الأول — دوست على «اسمح» مرة واحدة، وبعدها التذكير بالمكان يشتغل."
        }
        val point = resolve(context, place)
            ?: return "ما لقيتش المكان «$place». جرّب اسم أوضح، أو ابعت الإحداثيات."
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        if (!manager.isProviderEnabled(LocationManager.GPS_PROVIDER) &&
            !manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        ) {
            return "الموقع مقفول على الموبايل — افتحه من الإعدادات وأنا أكمّل."
        }
        val radius = radiusMeters.coerceIn(50, 5000).toFloat()
        val id = "place-" + System.currentTimeMillis()
        val intent = Intent(context, PlaceReceiver::class.java).apply {
            putExtra("note", note.ifBlank { "وصلت $place" })
            putExtra("place", place)
            putExtra("id", id)
        }
        val pending = PendingIntent.getBroadcast(
            context,
            id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return runCatching {
            manager.addProximityAlert(point.first, point.second, radius, -1L, pending)
            val array = read(context)
            array.put(
                JSONObject().apply {
                    put("id", id)
                    put("place", place)
                    put("lat", point.first)
                    put("lon", point.second)
                    put("radius", radius.toInt())
                    put("note", note)
                    put("at", System.currentTimeMillis())
                }
            )
            write(context, array)
            "تمام — هفتكرك لما توصل «$place» في حدود " + radius.toInt() + " متر."
        }.getOrElse { error ->
            "ما قدرتش أسجّل التذكير: " + (error.message ?: "سبب غير معروف")
        }
    }

    /** After a reboot: proximity alerts are gone, so register the saved ones again. */
    @SuppressLint("MissingPermission") // hasLocation() checked first
    fun reregisterAll(context: Context) {
        if (!hasLocation(context)) return
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
        val array = read(context)
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val id = item.optString("id")
            if (id.isBlank()) continue
            val intent = Intent(context, PlaceReceiver::class.java).apply {
                putExtra("note", item.optString("note").ifBlank { "وصلت " + item.optString("place") })
                putExtra("place", item.optString("place"))
                putExtra("id", id)
            }
            val pending = PendingIntent.getBroadcast(
                context, id.hashCode(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            runCatching {
                manager.addProximityAlert(
                    item.optDouble("lat"), item.optDouble("lon"),
                    item.optInt("radius", 200).coerceIn(50, 5000).toFloat(), -1L, pending
                )
            }
        }
    }

    /** What is registered, in his words. */
    fun list(context: Context): String {
        val array = read(context)
        if (array.length() == 0) return "مفيش تذكيرات أماكن مسجّلة."
        val lines = ArrayList<String>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            lines.add("• " + item.optString("place") + " — " + item.optInt("radius") + " متر")
        }
        return "تذكيرات الأماكن:\n" + lines.joinToString("\n")
    }

    /** Removes every registered place reminder. */
    fun clear(context: Context): String {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val array = read(context)
        var removed = 0
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val id = item.optString("id")
            val pending = PendingIntent.getBroadcast(
                context,
                id.hashCode(),
                Intent(context, PlaceReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            runCatching { manager.removeProximityAlert(pending) }
            removed++
        }
        write(context, JSONArray())
        return if (removed == 0) "مفيش حاجة أشيلها." else "شلت $removed تذكير مكان."
    }

    /** Shows the arrival as a notification. */
    fun notifyArrival(context: Context, place: String, note: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "تذكير بالمكان", NotificationManager.IMPORTANCE_HIGH)
            )
        }
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val pending = open?.let {
            PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setContentTitle("نورا — وصلت $place")
            .setContentText(note)
            .setAutoCancel(true)
            .apply { if (pending != null) setContentIntent(pending) }
            .build()
        manager.notify(place.hashCode(), notification)
    }
}

/** What Android calls when he walks into the radius. */
class PlaceReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val entering = !intent.hasExtra(LocationManager.KEY_PROXIMITY_ENTERING) ||
            intent.getBooleanExtra(LocationManager.KEY_PROXIMITY_ENTERING, false)
        if (!entering) return
        val place = intent.getStringExtra("place").orEmpty()
        val note = intent.getStringExtra("note").orEmpty()
        PlaceReminders.notifyArrival(context, place, note)
    }
}
