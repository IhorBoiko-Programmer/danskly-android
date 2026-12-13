package app.danskly.data

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import app.danskly.DansklyApplication
import app.danskly.core.learning.finishDay
import app.danskly.core.reminder.Reminders
import app.danskly.support.testGraph
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class ReminderReceiverTest {

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val alarms get() = shadowOf(app.getSystemService(AlarmManager::class.java))
    private val notifications get() = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications
    private val now = 20_000 * 86_400_000L

    private fun graph(reminder: Int?) = testGraph(reminders = AndroidReminderAlarm(app) { now }).also { g ->
        g.repository.updateSettings { it.copy(reminderMinutes = reminder) }
        (app as DansklyApplication).graph = g
    }

    private fun receive(action: String) = ReminderReceiver().onReceive(app, Intent(action))

    @After
    fun forgetGraph() {
        (app as DansklyApplication).graph = null
    }

    @Test
    fun showsTheReminderAndSetsTheNextOne() {
        graph(20 * 60)
        receive(AndroidReminderAlarm.ACTION)
        val shown = notifications.single()
        val g = (app as DansklyApplication).graph()
        val message = Reminders.message(g.repository)!!
        assertEquals(message.title, shown.extras.getString("android.title"))
        assertEquals("10 нових слів · 4 завдання на сьогодні", shown.extras.getString("android.text"))
        // Pulled open it shows the word of the day; the button starts today's session.
        assertEquals(message.details, shown.extras.getCharSequence("android.bigText").toString())
        assertEquals("▶ Почати сесію", shown.actions.single().title.toString())
        assertEquals(g.repository.progress.value.settings.accent.light.toInt(), shown.color)
        assertNotNull(shown.contentIntent)
        assertNotNull(app.getSystemService(NotificationManager::class.java).getNotificationChannel(ReminderReceiver.CHANNEL))
        assertTrue(alarms.nextScheduledAlarm!!.triggerAtTime > now)
    }

    @Test
    fun staysQuietWhenTodaysGoalIsReached() {
        val g = graph(20 * 60)
        g.repository.finishDay()
        receive(AndroidReminderAlarm.ACTION)
        assertTrue(notifications.isEmpty())
        assertNotNull(alarms.nextScheduledAlarm)
    }

    @Test
    fun afterARestartOnlyTheAlarmIsSetAgain() {
        graph(7 * 60)
        receive(Intent.ACTION_BOOT_COMPLETED)
        assertTrue(notifications.isEmpty())
        assertEquals(now + 7 * 3_600_000L - java.util.TimeZone.getDefault().getOffset(now), alarms.nextScheduledAlarm!!.triggerAtTime)
    }

    @Test
    fun turnedOffMeansNoReminderAndNoAlarm() {
        graph(20 * 60).reminders.schedule(20 * 60)
        graph(null)
        receive(AndroidReminderAlarm.ACTION)
        assertTrue(notifications.isEmpty())
        assertNull(alarms.nextScheduledAlarm)
    }
}
