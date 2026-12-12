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
            val accent = graph.repository.progress.value.settings.accent.light.toInt()
            Reminders.message(graph.repository)?.let { show(context, it, accent) }
        }
        graph.reminders.schedule(minutes)
        // Once a day anyway: a good moment to show the new day on the widget.
        DansklyWidget.refresh(context)
    }

    private fun show(context: Context, message: ReminderMessage, accent: Int) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Щоденне нагадування", NotificationManager.IMPORTANCE_DEFAULT))
        val app = Intent(context, DansklyActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val open = PendingIntent.getActivity(context, 0, app, PendingIntent.FLAG_IMMUTABLE)
        // «Почати сесію» opens the app straight in the first step of today's session.
        val start = PendingIntent.getActivity(
            context,
            1,
            Intent(app).putExtra(DansklyActivity.START_SESSION, true),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = Notification.Builder(context, CHANNEL)
            // The «d.» of the app icon, tinted in the learner's theme colour.
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(accent)
            .setContentTitle(message.title)
            .setContentText(message.text)
            .setStyle(Notification.BigTextStyle().bigText(message.details))
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, "▶ Почати сесію", start).build())
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        const val CHANNEL = "daily-reminder"
        const val NOTIFICATION_ID = 1
    }
}
