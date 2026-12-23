package app.danskly.core.games

import app.danskly.core.model.Content
import app.danskly.core.model.Word
import java.time.LocalDate
import kotlin.random.Random

/** How a guessed letter fits the hidden word. */
enum class LetterMark { RIGHT, PLACE, NONE }

/** Why a guess was not taken. */
enum class GuessProblem { SHORT, UNKNOWN }

/**
 * Ordle — Wordle in Danish: a hidden word of three to six letters (the length changes from game to game), six guesses. Every guess must be a real
 * word; each of its letters is marked: in the right place, in the word but elsewhere, or not in it.
 */
object Ordle {
    /** Words of these lengths can be hidden; each game picks one at random. */
    val LENGTHS = 3..6
    const val TRIES = 6
    private const val MAX_LEVEL = 2
    private const val ORDER_SEED = 2026

    private fun fits(text: String) = text.length in LENGTHS && text.all { it.isLetter() } && text == text.lowercase()

    /** The word to guess for [word]: a noun without its article, a verb without «at». */
    fun answerOf(word: Word): String = word.verbBase

    /** Words that can be hidden: nouns and verbs of three to six letters, not the hardest ones. */
    fun answers(words: List<Word>): List<Word> =
        words.filter { (it.article != null || it.isVerb) && it.level <= MAX_LEVEL && fits(answerOf(it)) }.distinctBy { answerOf(it) }

    /** The word of [day]: the same for everyone, a different one (and often a different length) each day. */
    fun wordOfDay(answers: List<Word>, day: LocalDate): Word {
        val order = answers.sortedBy { answerOf(it) }.shuffled(Random(ORDER_SEED))
        return order[Math.floorMod(day.toEpochDay(), order.size.toLong()).toInt()]
    }

    /** Another word to play: first a random length, then a random word of it, so short and long words come alike. */
    fun another(answers: List<Word>, not: Word, random: Random): Word {
        val pool = answers.filter { it != not }
        val length = pool.map { answerOf(it).length }.distinct().sorted().random(random)
        return pool.filter { answerOf(it).length == length }.random(random)
    }

    /** Every word of three to six letters the app knows: the dictionary, its forms, and the words of its texts and examples. */
    fun dictionary(content: Content): Set<String> {
        val texts = content.words.map { it.verbBase } +
            content.verbs.values.flatMap { listOf(it.present, it.past, it.participle) } +
            content.nouns.values.flatMap { listOf(it.definite, it.plural, it.pluralDefinite) } +
            content.adjectives.values.flatMap { listOf(it.neuter, it.plural, it.comparative, it.superlative) } +
            content.tables.verbs.flatMap { listOf(it.infinitive, it.present, it.past, it.participle) } +
            content.reading.map { it.danish } +
            content.details.values.flatMap { d -> d.examples.map { it.danish } } +
            content.grammar.flatMap { s -> s.rules.flatMap { r -> r.examples.map { it.danish } } }
        return texts.flatMap { WORD.findAll(it.lowercase()).map { m -> m.value } }.filter { it.length in LENGTHS }.toSet()
    }

    private val WORD = Regex("\\p{L}+")

    /** The marks of [guess] against [answer], counting each letter of the answer once (as Wordle does). */
    fun marks(guess: String, answer: String): List<LetterMark> {
        val marks = MutableList(guess.length) { LetterMark.NONE }
        val left = mutableMapOf<Char, Int>()
        guess.indices.forEach { i -> if (guess[i] == answer[i]) marks[i] = LetterMark.RIGHT else left[answer[i]] = (left[answer[i]] ?: 0) + 1 }
        guess.indices.forEach { i ->
            val c = guess[i]
            if (marks[i] != LetterMark.RIGHT && (left[c] ?: 0) > 0) {
                marks[i] = LetterMark.PLACE
                left[c] = left.getValue(c) - 1
            }
        }
        return marks
    }
}

/**
 * A game of Ordle: the hidden [answer], the [guesses] made, the letters being [typed] and the places whose letter
 * was opened as a hint ([revealed]).
 */
data class OrdleState(val answer: String, val guesses: List<String> = emptyList(), val typed: String = "", val revealed: List<Int> = emptyList()) {
    val isWon: Boolean get() = answer in guesses
    val isOver: Boolean get() = isWon || guesses.size >= Ordle.TRIES

    fun type(letter: Char): OrdleState = if (isOver || typed.length >= answer.length) this else copy(typed = typed + letter.lowercaseChar())

    fun back(): OrdleState = copy(typed = typed.dropLast(1))

    /** What is wrong with the typed word, or null when it can be guessed. */
    fun problem(dictionary: Set<String>): GuessProblem? = when {
        typed.length < answer.length -> GuessProblem.SHORT
        typed != answer && typed !in dictionary -> GuessProblem.UNKNOWN
        else -> null
    }

    /** Places whose letter is already known: guessed in the right place or opened. */
    private val known: Set<Int> get() = guesses.flatMap { g -> Ordle.marks(g, answer).withIndex().filter { it.value == LetterMark.RIGHT }.map { it.index } }.toSet() + revealed

    /** A letter can be opened while the game goes on, some place is still unknown, and not the whole word would be given. */
    val canReveal: Boolean get() = !isOver && revealed.size < answer.length - 1 && answer.indices.any { it !in known }

    /** Opens the letter of the first place not known yet. */
    fun reveal(): OrdleState = if (!canReveal) this else copy(revealed = revealed + answer.indices.first { it !in known })

    /** The typed word as a guess; call only when [problem] is null. */
    fun submit(): OrdleState = copy(guesses = guesses + typed, typed = "")

    /** The best mark each letter has had so far, for the keyboard. */
    val keyMarks: Map<Char, LetterMark>
        get() = guesses.flatMap { g -> g.toList().zip(Ordle.marks(g, answer)) }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, marks) -> marks.minBy { it.ordinal } }
}
