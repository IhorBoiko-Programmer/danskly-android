package app.danskly.core.reminder

import app.danskly.core.learning.LearningRepository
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

/** What the daily reminder says. */
data class ReminderMessage(val title: String, val text: String)

object Reminders {
    /** Times offered in Settings, in minutes after midnight. */
    val TIMES = listOf(7 * 60, 9 * 60, 12 * 60, 18 * 60, 20 * 60, 21 * 60 + 30)
    const val DEFAULT_TIME = 20 * 60

    fun label(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)

    /** The next moment at [minutes] after midnight that is after [nowMillis]. */
    fun nextTriggerMillis(nowMillis: Long, minutes: Int, zone: ZoneId = ZoneId.systemDefault()): Long {
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val today = now.toLocalDate().atTime(LocalTime.of(minutes / 60, minutes % 60)).atZone(zone)
        return (if (today.isAfter(now)) today else today.plusDays(1)).toInstant().toEpochMilli()
    }

    /** Today's reminder, or null when today's goal is already reached (no need to nag). */
    fun message(repo: LearningRepository): ReminderMessage? {
        val done = repo.todayLog().actions
        if (done >= LearningRepository.DAILY_GOAL) return null
        val due = repo.dueWords().size
        val fresh = repo.newWordsToday().count { it.danish !in repo.progress.value.cards }
        val streak = repo.currentStreak()
        val parts = buildList {
            when {
                due > 0 -> add("$due ${words(due)} чекають на повторення")
                fresh > 0 -> add("$fresh нових ${words(fresh)} на сьогодні")
                else -> add("Кілька хвилин практики — і мета дня виконана")
            }
            if (streak > 1 && !repo.dayComplete()) add("зроби завдання дня, щоб не перервати серію: $streak дн. 🔥")
        }
        return ReminderMessage("Час для данської 🇩🇰", parts.joinToString(" · "))
    }

    private fun words(n: Int): String = when {
        n % 10 == 1 && n % 100 != 11 -> "слово"
        n % 10 in 2..4 && n % 100 !in 12..14 -> "слова"
        else -> "слів"
    }
}
