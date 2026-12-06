package app.danskly.core.learning

/** What has been achieved right now: the daily goal, the topics whose test was passed and the badges earned. */
data class Achievements(val goalReached: Boolean, val learnedTopics: Set<String>, val badges: Set<String> = emptySet())

/** A moment to mark: [quiet] ones get a small note at the top instead of confetti over the screen. */
data class Moment(val text: String, val quiet: Boolean = false)

/** Decides when to celebrate: the moment a topic test is passed, a badge is earned or the daily goal is reached. */
object Milestones {

    fun of(repo: LearningRepository): Achievements = Achievements(
        goalReached = repo.dayComplete(),
        learnedTopics = repo.topics.map { it.name }.filter { repo.isTopicDone(it) }.toSet(),
        badges = Badges.of(repo).filter { it.earned }.map { "${it.icon} ${it.title}" }.toSet(),
    )

    /** What to show for something new in [now] compared with [before], or null when there is nothing new. */
    fun celebrate(before: Achievements, now: Achievements): Moment? {
        val topic = (now.learnedTopics - before.learnedTopics).firstOrNull()
        val badge = (now.badges - before.badges).firstOrNull()
        return when {
            topic != null -> Moment("Тему «$topic» пройдено", quiet = true)
            badge != null -> Moment("🏅 Нова нагорода: $badge")
            now.goalReached && !before.goalReached -> Moment("🎉 Мету дня виконано!")
            else -> null
        }
    }
}
