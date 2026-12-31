package com.manzouma.app.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Re-arms reminders after reboot/update: AlarmManager registrations do not survive either. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                Reminders.rescheduleAll(context, ReminderStore(context))
                PlaceReminders.reregisterAll(context)
            }
        }
    }
}
