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
        assertTrue(Reminders.DEFAULT_TIME in Reminders.TIMES)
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
    fun aFreshLearnerIsToldAboutNewWords() {
        val message = Reminders.message(repo)!!
        assertEquals("Час для данської 🇩🇰", message.title)
        assertEquals("10 нових слів на сьогодні", message.text)
    }

    @Test
    fun dueWordsComeFirstAndAStreakIsMentionedUntilTheLearnerStarts() {
        val words = repo.words.take(3)
        words.forEach { repo.grade(it, true) }
        repo.finishDay()
        clock.advanceDays(1)
        repo.finishDay()
        clock.advanceDays(1)
        // A two-day streak that today has not continued yet.
        val m = Reminders.message(repo)!!
        assertTrue(m.text, m.text.startsWith("3 слова чекають на повторення"))
        assertTrue(m.text, m.text.contains("зроби завдання дня, щоб не перервати серію: 2 дн."))
        // Practice alone keeps the hint; with the day's tasks done there is no reminder at all.
        repo.grade(words[0], true)
        assertTrue(Reminders.message(repo)!!.text.contains("серію"))
        repo.finishDay()
        assertNull(Reminders.message(repo))
        // A lost streak is not mentioned.
        clock.advanceDays(5)
        assertEquals(false, Reminders.message(repo)!!.text.contains("серію"))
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
        assertEquals("Кілька хвилин практики — і мета дня виконана", m.text)
    }

    @Test
    fun ukrainianPlurals() {
        repo.words.take(21).forEach { repo.grade(it, false) }
        clock.advanceDays(30)
        assertTrue(Reminders.message(repo)!!.text.startsWith("21 слово"))
    }
}
