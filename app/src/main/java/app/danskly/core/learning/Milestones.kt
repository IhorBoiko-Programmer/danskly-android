package app.danskly.core.learning

/** What has been achieved right now: the daily goal and the topics whose every word is learned. */
data class Achievements(val goalReached: Boolean, val learnedTopics: Set<String>)

/** Decides when to celebrate: the moment a topic becomes learned, or the daily goal is reached. */
object Milestones {

    fun of(repo: LearningRepository): Achievements = Achievements(
        goalReached = repo.todayLog().actions >= LearningRepository.DAILY_GOAL,
        learnedTopics = repo.topics.map { it.name }.filter { repo.progress.value.knowsAll(repo.wordsIn(it)) }.toSet(),
    )

    /** The message for something new in [now] compared with [before], or null when there is nothing new. */
    fun celebrate(before: Achievements, now: Achievements): String? {
        val topic = (now.learnedTopics - before.learnedTopics).firstOrNull()
        return when {
            topic != null -> "🏆 Тему «$topic» вивчено!"
            now.goalReached && !before.goalReached -> "🎉 Мету дня виконано!"
            else -> null
        }
    }
}
