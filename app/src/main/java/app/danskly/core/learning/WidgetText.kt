package app.danskly.core.learning

/** The three lines of the home-screen widget. */
data class WidgetText(val streak: String, val goal: String, val next: String) {
    companion object {
        fun of(repo: LearningRepository): WidgetText {
            val streak = repo.currentStreak()
            val freezes = repo.progress.value.freezes
            val actions = repo.todayLog().actions
            val due = repo.dueWords().size
            return WidgetText(
                streak = (if (streak > 0) "🔥 $streak дн." else "🔥 Почни серію") + if (freezes > 0) "  🧊 $freezes" else "",
                goal = if (actions >= LearningRepository.DAILY_GOAL) "Мету дня виконано ✓" else "Сьогодні: $actions з ${LearningRepository.DAILY_GOAL}",
                next = if (due > 0) "Повторити слів: $due" else "Слово дня: ${repo.wordOfDay().danish}",
            )
        }
    }
}
