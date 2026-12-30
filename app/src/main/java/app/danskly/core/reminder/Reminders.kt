package app.danskly.core.reminder

import app.danskly.core.learning.LearningRepository
import app.danskly.core.model.DailyTask
import app.danskly.core.text.TextTools
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** Sets or cancels the daily reminder on the phone. Tests use a fake. */
fun interface ReminderAlarm {
    /** [minutes] after midnight, local time; null cancels the reminder. */
    fun schedule(minutes: Int?)

    companion object {
        val NONE = ReminderAlarm { }
    }
}

/**
 * What the daily reminder says: a [title] that changes from day to day, a short [text] for the collapsed
 * notification and a longer [details] with the word of the day when it is pulled open.
 */
data class ReminderMessage(val title: String, val text: String, val details: String = text)

object Reminders {
    const val DEFAULT_TIME = 20 * 60

    /** The minutes column of the time picker moves in steps of this many minutes. */
    const val MINUTE_STEP = 5
    private const val HOURS = 24
    private const val MINUTES = 60

    /** [minutes] after midnight with the hour moved by [by], round the clock; the minutes stay. */
    fun shiftHour(minutes: Int, by: Int): Int = Math.floorMod(minutes / MINUTES + by, HOURS) * MINUTES + minutes % MINUTES

    /** [minutes] after midnight with the minutes moved by [by] steps, round the hour; the hour stays. */
    fun shiftMinute(minutes: Int, by: Int): Int =
        minutes / MINUTES * MINUTES + Math.floorMod(minutes % MINUTES / MINUTE_STEP * MINUTE_STEP + by * MINUTE_STEP, MINUTES)

    fun label(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)

    /** The next moment at [minutes] after midnight that is after [nowMillis]. */
    fun nextTriggerMillis(nowMillis: Long, minutes: Int, zone: ZoneId = ZoneId.systemDefault()): Long {
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val today = now.toLocalDate().atTime(LocalTime.of(minutes / 60, minutes % 60)).atZone(zone)
        return (if (today.isAfter(now)) today else today.plusDays(1)).toInstant().toEpochMilli()
    }

    /**
     * Today's reminder, or null when today's goal is already reached (no need to nag).
     * A streak at risk comes first; otherwise the title takes turns day by day, so it never feels like the same alarm.
     */
    fun message(repo: LearningRepository): ReminderMessage? {
        if (repo.dayComplete()) return null
        val (due, fresh) = repo.reviewCounts()
        val streak = repo.currentStreak()
        val left = repo.tasksLeft().size
        val word = repo.wordOfDay()
        val title = if (streak > 1) {
            "Серія: ${TextTools.days(streak)}. Продовж її сьогодні"
        } else {
            when (Math.floorMod(repo.today().toEpochDay(), TITLES)) {
                0L -> "Hej! Час для данської"
                1L -> "П’ять хвилин данської?"
                2L -> "Слово дня: ${word.display}"
                else -> "Klar? Твоя сесія чекає"
            }
        }
        val what = when {
            due > 0 -> "$due ${words(due)} на повторення"
            fresh > 0 -> "$fresh ${newWords(fresh)}"
            else -> "Кілька хвилин практики"
        }
        // «4 завдання на сьогодні» before starting, then how far it is to the day's goal.
        val tasks = if (left == DailyTask.entries.size) "$left завдання на сьогодні" else "до мети дня: $left завдання"
        val text = "$what · $tasks"
        return ReminderMessage(title, text, "$text\n\n🇩🇰 ${word.display} — ${word.ukrainian}")
    }

    private const val TITLES = 4L

    private fun words(n: Int): String = form(n, "слово", "слова", "слів")

    private fun newWords(n: Int): String = form(n, "нове слово", "нові слова", "нових слів")

    private fun form(n: Int, one: String, few: String, many: String): String = when {
        n % 10 == 1 && n % 100 != 11 -> one
        n % 10 in 2..4 && n % 100 !in 12..14 -> few
        else -> many
    }
}
