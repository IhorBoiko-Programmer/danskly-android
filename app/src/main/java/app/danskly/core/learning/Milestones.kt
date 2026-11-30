package app.danskly.core.learning

/** What has been achieved right now: the daily goal, the topics whose test was passed and the badges earned. */
data class Achievements(val goalReached: Boolean, val learnedTopics: Set<String>, val badges: Set<String> = emptySet())

/** Decides when to celebrate: the moment a topic test is passed, a badge is earned or the daily goal is reached. */
object Milestones {

    fun of(repo: LearningRepository): Achievements = Achievements(
        goalReached = repo.todayLog().actions >= LearningRepository.DAILY_GOAL,
        learnedTopics = repo.topics.map { it.name }.filter { repo.isTopicDone(it) }.toSet(),
        badges = Badges.of(repo).filter { it.earned }.map { "${it.icon} ${it.title}" }.toSet(),
    )

    /** The message for something new in [now] compared with [before], or null when there is nothing new. */
    fun celebrate(before: Achievements, now: Achievements): String? {
        val topic = (now.learnedTopics - before.learnedTopics).firstOrNull()
        val badge = (now.badges - before.badges).firstOrNull()
        return when {
            topic != null -> "🏆 Тему «$topic» пройдено!"
            badge != null -> "🏅 Нова нагорода: $badge"
            now.goalReached && !before.goalReached -> "🎉 Мету дня виконано!"
            else -> null
        }
    }
}
