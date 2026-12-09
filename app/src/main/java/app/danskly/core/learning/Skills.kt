package app.danskly.core.learning

import app.danskly.core.exercise.ExerciseType
import app.danskly.core.exercise.Question
import app.danskly.core.exercise.TypingQuestion
import app.danskly.core.model.Progress
import app.danskly.core.navigation.Route

/** The six things a learner gets better at, each with where to practise it. */
enum class Skill(val title: String, val practice: String, val route: Route) {
    WORDS("Слова", "Картки на повторення", Route.Review),
    READING("Читання", "Текст із питаннями", Route.ReadingList),
    WRITING("Письмо", "Напиши слова данською", Route.Exercise(ExerciseType.WRITE)),
    GRAMMAR("Граматика", "Встав слово й збери речення", Route.Exercise(ExerciseType.GAP)),
    LISTENING("Слух", "Диктант на слух", Route.Exercise(ExerciseType.DICTATION)),
    SPEAKING("Говоріння", "5 хв вголос", Route.Speaking),
}

/** How a skill is going: the share of right answers among the recent ones, or null before the first answer. */
data class SkillScore(val skill: Skill, val percent: Int?, val answers: Int)

object Skills {
    /** How many recent answers count for a skill, so old mistakes fade as the learner improves. */
    const val RECENT = 40

    /** The skill an exercise question trains: dictation is listening, typing a word is writing, the rest grammar. */
    fun of(question: Question): Skill = when {
        question is TypingQuestion && question.audio != null -> Skill.LISTENING
        question is TypingQuestion -> Skill.WRITING
        else -> Skill.GRAMMAR
    }

    /** One more answer for [skill]: the log keeps the last [RECENT] as '1' (right) and '0' (wrong). */
    fun add(log: String, correct: Boolean): String = (log + if (correct) '1' else '0').takeLast(RECENT)

    fun scores(p: Progress): List<SkillScore> = Skill.entries.map { s ->
        val log = p.skillLog[s.name].orEmpty()
        SkillScore(s, if (log.isEmpty()) null else log.count { it == '1' } * PERCENT / log.length, log.length)
    }

    /** The average of the skills practised so far, or null before any. */
    fun overall(scores: List<SkillScore>): Int? = scores.mapNotNull { it.percent }.takeIf { it.isNotEmpty() }?.average()?.toInt()

    /** What needs work most: skills never tried come first, then the lowest scores; at most [count]. */
    fun weakest(scores: List<SkillScore>, count: Int = 2): List<SkillScore> = scores.sortedBy { it.percent ?: -1 }.take(count)

    private const val PERCENT = 100
}
