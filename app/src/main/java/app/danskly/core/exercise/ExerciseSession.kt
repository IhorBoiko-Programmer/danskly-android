package app.danskly.core.exercise

/** Where a session gets its questions: the generator, or the learner's kept mistakes. */
fun interface QuestionSource {
    fun next(type: ExerciseType): Question
}

/** The kept mistakes in turn, for a «Мої помилки» session. */
class ListSource(private val questions: List<Question>) : QuestionSource {
    private var index = 0

    override fun next(type: ExerciseType): Question = questions[index++ % questions.size]
}

/** A mistake shown on the results screen. */
data class Mistake(val question: String, val correctAnswer: String)

/** An immutable snapshot of a session, for the UI to draw. */
data class SessionState(
    val type: ExerciseType,
    val index: Int,
    val length: Int,
    val score: Int,
    val question: Question,
    val verdict: Verdict?,
    val isLast: Boolean,
    val isFinished: Boolean,
    val mistakes: List<Mistake>,
)

/**
 * A run of [length] questions of one type. Keeps the score and the mistakes, and, when [distinct], does not ask
 * the same thing twice in one session (the same prompt, or the same word or sentence). A list of kept mistakes
 * is asked as it is, each once, so it is not [distinct].
 */
class ExerciseSession(
    val type: ExerciseType,
    private val generator: QuestionSource,
    val length: Int = DEFAULT_LENGTH,
    private val distinct: Boolean = true,
) {
    private var index: Int = 0
    var score: Int = 0
        private set
    var question: Question = generator.next(type)
        private set
    var verdict: Verdict? = null
        private set
    private val mistakeList = mutableListOf<Mistake>()
    private val asked = mutableSetOf<String>()
    val mistakes: List<Mistake> get() = mistakeList

    val isAnswered: Boolean get() = verdict != null
    val isLast: Boolean get() = index + 1 >= length
    var isFinished: Boolean = false
        private set

    fun state(): SessionState = SessionState(type, index, length, score, question, verdict, isLast, isFinished, mistakes.toList())

    fun answerChoice(option: String): Verdict = record(AnswerChecker.check(question as ChoiceQuestion, option))

    fun answerTiles(tiles: List<String>): Verdict = record(AnswerChecker.check(question as TilesQuestion, tiles))

    fun answerTyped(text: String): Verdict = record(AnswerChecker.check(question as TypingQuestion, text))

    /** Moves to the next question, or finishes the session after the last one. */
    fun next() {
        check(isAnswered) { "Answer the current question first" }
        if (isLast) {
            isFinished = true
            return
        }
        index++
        verdict = null
        asked += keysOf(question)
        var candidate = generator.next(type)
        var tries = 0
        while (distinct && keysOf(candidate).any { it in asked } && tries++ < MAX_RETRIES) candidate = generator.next(type)
        question = candidate
    }

    private fun record(v: Verdict): Verdict {
        check(!isAnswered) { "Question already answered" }
        verdict = v
        if (v.correct) score++ else mistakeList += Mistake(promptOf(question), v.correctAnswer)
        return v
    }

    companion object {
        const val DEFAULT_LENGTH = 10
        private const val MAX_RETRIES = 30

        /** What makes two questions the same: the prompt, or the word or sentence it is about. */
        private fun keysOf(q: Question): List<String> = listOf("p:" + promptOf(q), "s:" + q.speak)

        /** How a question is listed: a dictation by its task, so the list does not give the sentence away. */
        fun titleOf(q: Question): String = if (q is TypingQuestion && q.audio != null) q.prompt else promptOf(q)

        fun promptOf(q: Question): String = when (q) {
            is ChoiceQuestion -> q.prompt
            is TilesQuestion -> q.prompt
            is TypingQuestion -> q.audio ?: q.prompt
        }
    }
}
