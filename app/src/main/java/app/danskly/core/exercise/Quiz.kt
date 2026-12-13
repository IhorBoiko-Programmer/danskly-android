package app.danskly.core.exercise

import app.danskly.core.model.Word
import kotlin.random.Random

enum class QuizMode(val label: String) {
    TRANSLATE("Данська → укр"),
    REVERSE("Укр → данська"),
    LISTEN("На слух"),
    ARTICLE("en чи et"),
}

/** One quiz question about [word]. In [QuizMode.LISTEN] the prompt is spoken, not shown. */
data class QuizQuestion(val word: Word, val mode: QuizMode, val prompt: String, val options: List<String>, val answer: String)

/** The question as an exercise for «Мої помилки»; a listening question is then shown as text. */
fun QuizQuestion.asChoice(): ChoiceQuestion = ChoiceQuestion(
    tag = "Тест теми",
    prompt = if (mode == QuizMode.LISTEN) word.display else prompt,
    hint = mode.label,
    options = options,
    answer = answer,
    speak = word.display,
)

/** Multiple-choice vocabulary quiz over a set of words (a topic or all words). */
class QuizGenerator(private val words: List<Word>, private val random: Random = Random.Default) {

    private val nouns = words.filter { it.article != null }

    init {
        require(words.size >= 2) { "A quiz needs at least two words" }
    }

    /**
     * [count] questions in [mode]. Words do not repeat until every word of the set has been asked,
     * so a 50-question test on a small topic goes through the topic several times.
     */
    fun round(mode: QuizMode, count: Int): QuizRound {
        require(count > 0) { "A round needs at least one question" }
        val pool = if (mode == QuizMode.ARTICLE && nouns.size >= 2) nouns else words
        val picked = generateSequence { pool.shuffled(random) }.flatten().take(count).toList()
        return QuizRound(picked.map { question(mode, it) })
    }

    private fun question(mode: QuizMode, w: Word): QuizQuestion {
        if (mode == QuizMode.ARTICLE && w.article != null && nouns.size >= 2) {
            return QuizQuestion(w, mode, "${w.danish} (${w.ukrainian})", listOf("en", "et"), w.article.text)
        }
        val others = words.filter { it != w && it.ukrainian != w.ukrainian && it.display != w.display }.shuffled(random).take(3)
        val choices = (others + w).shuffled(random)
        return if (mode == QuizMode.REVERSE) {
            QuizQuestion(w, mode, w.ukrainian, choices.map { it.display }, w.display)
        } else {
            QuizQuestion(w, if (mode == QuizMode.ARTICLE) QuizMode.TRANSLATE else mode, w.display, choices.map { it.ukrainian }, w.ukrainian)
        }
    }

    /**
     * The topic test: [count] different words, each asked in a way picked at random — translated either way,
     * heard (when [listen], i.e. the phone can speak) or, for a noun, en or et — so one test checks the word every way.
     */
    fun mixed(count: Int, listen: Boolean): QuizRound {
        require(count > 0) { "A round needs at least one question" }
        val picked = generateSequence { words.shuffled(random) }.flatten().take(count).toList()
        return QuizRound(
            picked.map { w ->
                val ways = listOfNotNull(
                    QuizMode.TRANSLATE,
                    QuizMode.REVERSE,
                    QuizMode.LISTEN.takeIf { listen },
                    QuizMode.ARTICLE.takeIf { w.article != null && nouns.size >= 2 },
                )
                question(ways.random(random), w)
            },
        )
    }

    /** One question for Бліц: a random word, translated one way or the other. */
    fun blitzQuestion(): QuizQuestion = round(if (random.nextBoolean()) QuizMode.TRANSLATE else QuizMode.REVERSE, 1).questions.single()
}

/**
 * A test of a fixed number of questions. Immutable: every answer returns a new round,
 * which keeps the screen state simple.
 */
data class QuizRound(
    val questions: List<QuizQuestion>,
    val index: Int = 0,
    val chosen: String? = null,
    val correct: Int = 0,
    val mistakes: List<QuizQuestion> = emptyList(),
) {
    val size: Int get() = questions.size
    val isFinished: Boolean get() = index >= size
    val current: QuizQuestion get() = questions[index]
    val isLast: Boolean get() = index == size - 1
    val percent: Int get() = correct * 100 / size

    /** A topic test counts as passed from [PASS_PERCENT] right answers. */
    val passed: Boolean get() = percent >= PASS_PERCENT

    /** The first answer counts; later taps on the same question are ignored. */
    fun answer(option: String): QuizRound {
        if (chosen != null) return this
        val right = option == current.answer
        return copy(chosen = option, correct = correct + if (right) 1 else 0, mistakes = if (right) mistakes else mistakes + current)
    }

    fun next(): QuizRound = copy(index = index + 1, chosen = null)
}

const val PASS_PERCENT = 80

/**
 * Бліц: answer as many words as possible in [SECONDS] seconds; every wrong answer costs one of
 * [LIVES] lives. Immutable, like [QuizRound]; the screen keeps the clock.
 */
data class BlitzState(val question: QuizQuestion, val score: Int = 0, val lives: Int = LIVES, val chosen: String? = null) {
    val isOver: Boolean get() = lives == 0

    fun answer(option: String): BlitzState {
        if (chosen != null) return this
        val right = option == question.answer
        return copy(chosen = option, score = score + if (right) 1 else 0, lives = lives - if (right) 0 else 1)
    }

    /** The next question, keeping the score and the lives. */
    fun next(question: QuizQuestion): BlitzState = copy(question = question, chosen = null)

    /** ❤️ for each life left and 🤍 for each lost one; while a wrong answer is on screen, the life it cost is 💔. */
    val hearts: String
        get() {
            val justLost = chosen != null && chosen != question.answer
            return (0 until LIVES).joinToString("") { i -> if (i < lives) "❤️" else if (i == lives && justLost) "💔" else "🤍" }
        }

    companion object {
        const val LIVES = 3
        const val SECONDS = 60
    }
}
