package app.danskly.core.reminder

import app.danskly.core.TestContent
import app.danskly.core.learning.LearningRepository
import app.danskly.core.learning.finishDay
import app.danskly.core.progress.InMemoryProgressStore
import app.danskly.core.time.FixedClock
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemindersTest {

    private val day = FixedClock.DAY_MILLIS
    private val clock = FixedClock(20_000 * day)
    private val repo = LearningRepository(TestContent.content, InMemoryProgressStore(), clock)
    private val utc = ZoneId.of("UTC")

    @Test
    fun labelsTimes() {
        assertEquals("07:00", Reminders.label(7 * 60))
        assertEquals("21:30", Reminders.label(21 * 60 + 30))
        assertEquals(20 * 60, Reminders.DEFAULT_TIME)
        // The picker's columns: hours round the clock, minutes in fives round the hour.
        assertEquals(21 * 60 + 30, Reminders.shiftHour(20 * 60 + 30, 1))
        assertEquals(23 * 60, Reminders.shiftHour(0, -1))
        assertEquals(0, Reminders.shiftHour(23 * 60, 1))
        assertEquals(20 * 60 + 5, Reminders.shiftMinute(20 * 60, 1))
        assertEquals(20 * 60 + 55, Reminders.shiftMinute(20 * 60, -1))
        assertEquals(20 * 60, Reminders.shiftMinute(20 * 60 + 55, 1))
        assertEquals(7 * 60 + 35, Reminders.shiftMinute(7 * 60 + 32, 1))
        ReminderAlarm.NONE.schedule(5)
    }

    @Test
    fun nextReminderIsTodayIfTheTimeIsStillAheadElseTomorrow() {
        val midnight = 20_000 * day
        val morning = midnight + 8 * 3_600_000L
        assertEquals(midnight + 20 * 3_600_000L, Reminders.nextTriggerMillis(morning, 20 * 60, utc))
        assertEquals(midnight + day + 7 * 3_600_000L, Reminders.nextTriggerMillis(morning, 7 * 60, utc))
        assertEquals(midnight + day + 8 * 3_600_000L, Reminders.nextTriggerMillis(morning, 8 * 60, utc))
    }

    @Test
    fun aFreshLearnerIsToldAboutNewWordsAndTheWordOfTheDay() {
        val message = Reminders.message(repo)!!
        assertEquals("10 нових слів · 4 завдання на сьогодні", message.text)
        val word = repo.wordOfDay()
        assertEquals("10 нових слів · 4 завдання на сьогодні\n\n🇩🇰 ${word.display} — ${word.ukrainian}", message.details)
    }

    @Test
    fun theTitleChangesFromDayToDay() {
        val titles = (0 until 4).map {
            val title = Reminders.message(repo)!!.title
            clock.advanceDays(1)
            title
        }
        assertEquals(4, titles.toSet().size)
        assertTrue(titles.toString(), titles.any { it.startsWith("Hej! 👋") })
        assertTrue(titles.toString(), titles.any { it.startsWith("☕") })
        assertTrue(titles.toString(), titles.any { it.startsWith("🇩🇰 Klar?") })
        assertTrue(titles.toString(), titles.any { it.startsWith("📖 Слово дня: ") })
    }

    @Test
    fun dueWordsComeFirstAndAStreakAtRiskLeadsTheTitle() {
        val words = repo.words.take(3)
        words.forEach { repo.grade(it, true) }
        repo.finishDay()
        clock.advanceDays(1)
        repo.finishDay()
        clock.advanceDays(1)
        // A two-day streak that today has not continued yet.
        val m = Reminders.message(repo)!!
        assertEquals("3 слова на повторення · 4 завдання на сьогодні", m.text)
        assertEquals("🔥 Серія 2 дн. — не дай їй згаснути", m.title)
        // With the day's tasks done there is no reminder at all.
        repo.finishDay()
        assertNull(Reminders.message(repo))
        // A lost streak is not mentioned.
        clock.advanceDays(5)
        assertEquals(false, Reminders.message(repo)!!.title.contains("Серія"))
    }

    @Test
    fun noReminderOnceTodaysGoalIsReached() {
        // Practice alone is not the goal; the four tasks of «Сьогодні» are.
        repeat(25) { repo.recordAction() }
        assertNotNull(Reminders.message(repo))
        repo.finishDay()
        assertNull(Reminders.message(repo))
    }

    @Test
    fun withNothingDueOrNewItStillEncourages() {
        repo.newWordsToday().forEach { repo.grade(it, true) }
        val m = Reminders.message(repo)!!
        assertEquals("Кілька хвилин практики · до мети дня: ще 3 завдання", m.text)
    }

    @Test
    fun ukrainianPlurals() {
        repo.words.take(21).forEach { repo.grade(it, false) }
        clock.advanceDays(30)
        assertTrue(Reminders.message(repo)!!.text.startsWith("21 слово"))
    }
}
