package com.manzouma.app.data

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

/**
 * A reminder, rung by the phone itself.
 *
 * The time goes on the phone's own alarm clock, so it rings with the app closed and with the
 * network off. Nothing is sent anywhere and no service is involved: the words are already on
 * the phone, and the alarm is what brings them back at the right minute.
 */
object Reminders {

    const val CHANNEL = "nora_reminders"
    const val EXTRA_ID = "reminder_id"
    const val EXTRA_TEXT = "reminder_text"

    /** Sets the alarm for this reminder: exact when the phone allows it, to the minute. */
    fun schedule(context: Context, reminder: Reminder) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        if (reminder.at <= System.currentTimeMillis()) return
        val pending = pendingIntent(context, reminder.id, reminder.text)
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarm.canScheduleExactAlarms()
        runCatching {
            if (exact) {
                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.at, pending)
            } else {
                // Without the exact-alarm permission the phone may ring a little late; it
                // still rings, and it still rings with the app closed.
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.at, pending)
            }
        }
    }

    fun cancel(context: Context, id: String) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = pendingIntent(context, id, "")
        alarm.cancel(pending)
        // Cancelling the alarm leaves the pending intent itself behind; cancelling that too is
        // what makes "is it scheduled?" answer honestly afterwards.
        runCatching { pending.cancel() }
    }

    /** After a restart: every reminder still to come is set on the alarm clock again. */
    fun rescheduleAll(context: Context, store: ReminderStore) {
        store.upcoming().forEach { schedule(context, it) }
    }

    /** The notification the alarm posts: her words, and a tap that opens the chat. */
    fun notify(context: Context, id: String, text: String) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "تذكيرات نورا", NotificationManager.IMPORTANCE_HIGH)
                    .apply { description = "التذكيرات اللي نورا بتحفظها" }
            )
        }
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val tap = open?.let {
            PendingIntent.getActivity(
                context,
                id.hashCode(),
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("نورا")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .apply { if (tap != null) setContentIntent(tap) }
            .build()
        runCatching { manager.notify(id.hashCode(), notification) }
    }

    private fun pendingIntent(context: Context, id: String, text: String): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_ID, id)
            putExtra(EXTRA_TEXT, text)
        }
        return PendingIntent.getBroadcast(
            context,
            id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
    /**
     * Is the alarm really in the system?
     *
     * Setting one and returning nothing is not the same as the system having it: this asks
     * for the pending intent that would fire, without creating one, and only a real answer
     * means it is there.
     */
    fun isScheduled(context: Context, reminder: Reminder): Boolean = pendingFor(context, reminder) != null

    /** The alarm's own pending intent, without creating one. */
    fun pendingFor(context: Context, reminder: Reminder): PendingIntent? = runCatching {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_ID, reminder.id)
            putExtra(EXTRA_TEXT, reminder.text)
        }
        PendingIntent.getBroadcast(
            context,
            reminder.id.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
    }.getOrNull()

}

/** The alarm going off: the reminder is marked done and its notification is posted. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(Reminders.EXTRA_ID).orEmpty()
        val text = intent.getStringExtra(Reminders.EXTRA_TEXT).orEmpty()
        if (text.isNotBlank()) Reminders.notify(context, id, text)
        if (id.isNotBlank()) ReminderStore(context).done(id)
    }
}
