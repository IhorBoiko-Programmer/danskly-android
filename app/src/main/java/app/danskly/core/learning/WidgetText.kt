package app.danskly.core.learning

import app.danskly.core.model.DailyTask
import app.danskly.core.text.TextTools

/** The three lines of the home-screen widget. */
data class WidgetText(val streak: String, val goal: String, val next: String) {
    companion object {
        fun of(repo: LearningRepository): WidgetText {
            val streak = repo.currentStreak()
            val freezes = repo.progress.value.freezes
            val tasks = DailyTask.entries.size
            val done = tasks - repo.tasksLeft().size
            val due = repo.reviewCounts().first
            return WidgetText(
                streak = (if (streak > 0) "🔥 ${TextTools.days(streak)}" else "🔥 Почни серію") + if (freezes > 0) "  🧊 $freezes" else "",
                goal = if (done == tasks) "Мету дня виконано ✓" else "Завдання дня: $done з $tasks",
                next = if (due > 0) "Повторити слів: $due" else "Слово дня: ${repo.wordOfDay().danish}",
            )
        }
    }
}
