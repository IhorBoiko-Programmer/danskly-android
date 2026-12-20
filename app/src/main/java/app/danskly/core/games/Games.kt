package app.danskly.core.games

import app.danskly.core.model.Article
import app.danskly.core.model.Word
import kotlin.random.Random

/** The games of the «Ігри» tab. [key] names the game's record; [lowerIsBetter] for a record kept as a time. */
enum class GameKind(val emoji: String, val title: String, val danish: String, val about: String, val key: String, val lowerIsBetter: Boolean = false) {
    PAIRS("🧩", "Знайди пару", "Find parret", "Шість слів і шість перекладів — з’єднай їх якнайшвидше", "pairs", lowerIsBetter = true),
    TRUE_FALSE("✅", "Правда чи ні", "Sandt eller falsk", "Переклад правильний? 60 секунд, серія правильних — множник очок", "truefalse"),
    ARTICLES("🔤", "en чи et", "En eller et", "Іменники летять один за одним, швидкість зростає. Три життя", "articles"),
}

/**
 * The words games use: the learner's level and below, with a short, single translation, so a tile or a
 * button can show it. Too few at the learner's level (a new learner): all the words.
 */
fun gameWords(words: List<Word>, level: Int): List<Word> {
    val fit = words.filter { it.ukrainian.length <= MAX_TRANSLATION && it.danish.isNotBlank() }
    return fit.filter { it.level <= level }.takeIf { it.size >= MIN_POOL } ?: fit
}

private const val MAX_TRANSLATION = 24
private const val MIN_POOL = 30

// ---------- Знайди пару ----------

/** One tile of «Знайди пару»: a Danish word or its translation. Tiles of one pair share [pair]. */
data class PairTile(val id: Int, val text: String, val danish: Boolean, val pair: Int)

/**
 * «Знайди пару»: [PAIRS] words and their translations, mixed. Tap a tile, then its match: a match takes both
 * away, a miss counts and frees the first tile. [lastMiss] is the pair of tiles just missed, to shake them.
 */
data class PairsState(
    val words: List<Word>,
    val tiles: List<PairTile>,
    val matched: Set<Int> = emptySet(),
    val selected: Int? = null,
    val misses: Int = 0,
    val lastMiss: Set<Int> = emptySet(),
) {
    val isDone: Boolean get() = matched.size == words.size

    fun isGone(tile: PairTile): Boolean = tile.pair in matched

    fun tap(id: Int): PairsState {
        val tile = tiles.first { it.id == id }
        val first = selected?.let { s -> tiles.first { it.id == s } }
        return when {
            isGone(tile) -> this
            first == null || first.danish == tile.danish -> copy(selected = id, lastMiss = emptySet())
            first.pair == tile.pair -> copy(matched = matched + tile.pair, selected = null, lastMiss = emptySet())
            else -> copy(selected = null, misses = misses + 1, lastMiss = setOf(first.id, id))
        }
    }

    companion object {
        const val PAIRS = 6

        /** A new board: [PAIRS] words with different Danish forms and different translations. */
        fun start(pool: List<Word>, random: Random): PairsState {
            val words = pool.shuffled(random).distinctBy { it.danish.lowercase() }.distinctBy { it.ukrainian.lowercase() }.take(PAIRS)
            val tiles = words.flatMapIndexed { i, w -> listOf(PairTile(2 * i, w.display, true, i), PairTile(2 * i + 1, w.ukrainian, false, i)) }
            return PairsState(words, tiles.shuffled(random))
        }
    }
}

// ---------- Правда чи ні ----------

/** One claim of «Правда чи ні»: [word] means [shown] — true or not. */
data class Claim(val word: Word, val shown: String) {
    val isTrue: Boolean get() = shown == word.ukrainian
}

/**
 * «Правда чи ні»: claims for a minute. Every [STEP] right answers in a row raise the multiplier (up to [MAX]);
 * a wrong one starts the series again.
 */
data class TrueFalseState(val score: Int = 0, val streak: Int = 0, val right: Int = 0, val wrong: Int = 0) {
    val multiplier: Int get() = minOf(MAX, 1 + streak / STEP)

    fun answer(claim: Claim, saidTrue: Boolean): TrueFalseState =
        if (claim.isTrue == saidTrue) copy(score = score + multiplier, streak = streak + 1, right = right + 1) else copy(streak = 0, wrong = wrong + 1)

    companion object {
        const val SECONDS = 60
        const val STEP = 5
        const val MAX = 4

        /** A claim: half the time the real translation, else the translation of another word of the same kind. */
        fun claim(pool: List<Word>, random: Random): Claim {
            val word = pool.random(random)
            if (random.nextBoolean()) return Claim(word, word.ukrainian)
            val others = pool.filter { it.ukrainian != word.ukrainian && it.isVerb == word.isVerb && (it.article == null) == (word.article == null) }
                .ifEmpty { pool.filter { it.ukrainian != word.ukrainian } }
            return Claim(word, others.ifEmpty { listOf(word) }.random(random).ukrainian)
        }
    }
}

// ---------- en чи et ----------

/**
 * «en чи et»: nouns one after another, each with less time than the last; a wrong answer or the time running
 * out takes a life.
 */
data class ArticlesState(val score: Int = 0, val lives: Int = LIVES, val lastWrong: Boolean = false) {
    val isOver: Boolean get() = lives == 0

    /** How long the current noun waits: [START_MS] at first, [STEP_MS] less for every point, never under [MIN_MS]. */
    val timeMs: Int get() = maxOf(MIN_MS, START_MS - score * STEP_MS)

    fun answer(word: Word, article: Article): ArticlesState =
        if (word.article == article) copy(score = score + 1, lastWrong = false) else miss()

    fun miss(): ArticlesState = copy(lives = lives - 1, lastWrong = true)

    companion object {
        const val LIVES = 3
        const val START_MS = 4000
        const val STEP_MS = 120
        const val MIN_MS = 1200

        fun nouns(pool: List<Word>, all: List<Word>): List<Word> =
            pool.filter { it.article != null }.takeIf { it.size >= MIN_NOUNS } ?: all.filter { it.article != null }

        private const val MIN_NOUNS = 10
    }
}
