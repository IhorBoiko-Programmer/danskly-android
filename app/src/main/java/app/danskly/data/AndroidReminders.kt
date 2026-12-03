package app.danskly.data

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.danskly.DansklyActivity
import app.danskly.DansklyApplication
import app.danskly.R
import app.danskly.core.reminder.ReminderAlarm
import app.danskly.core.reminder.ReminderMessage
import app.danskly.core.reminder.Reminders

/** Wakes [ReminderReceiver] once a day at the chosen time (inexact, so it is kind to the battery). */
class AndroidReminderAlarm(private val context: Context, private val now: () -> Long = System::currentTimeMillis) : ReminderAlarm {
    override fun schedule(minutes: Int?) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val wake = wakeIntent(context)
        alarms.cancel(wake)
        if (minutes != null) alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, Reminders.nextTriggerMillis(now(), minutes), wake)
    }

    companion object {
        const val ACTION = "app.danskly.REMINDER"

        fun wakeIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, ReminderReceiver::class.java).setAction(ACTION),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}

/**
 * Shows the daily reminder (unless today's goal is already met) and sets the next one.
 * Also runs after a restart or an app update, when Android forgets alarms.
 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val graph = (context.applicationContext as DansklyApplication).graph()
        val minutes = graph.repository.progress.value.settings.reminderMinutes
        if (intent.action == AndroidReminderAlarm.ACTION && minutes != null) {
            Reminders.message(graph.repository)?.let { show(context, it) }
        }
        graph.reminders.schedule(minutes)
        // Once a day anyway: a good moment to show the new day on the widget.
        DansklyWidget.refresh(context)
    }

    private fun show(context: Context, message: ReminderMessage) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Щоденне нагадування", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, DansklyActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(message.title)
            .setContentText(message.text)
            .setStyle(Notification.BigTextStyle().bigText(message.text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        const val CHANNEL = "daily-reminder"
        const val NOTIFICATION_ID = 1
    }
}
