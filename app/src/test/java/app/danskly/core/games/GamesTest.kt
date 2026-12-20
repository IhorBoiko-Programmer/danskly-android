package app.danskly.core.games

import app.danskly.core.model.Article
import app.danskly.core.model.Word
import app.danskly.core.TestContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GamesTest {

    private val words = TestContent.content.words

    @Test
    fun gamesUseShortTranslationsOfTheLearnersLevel() {
        val pool = gameWords(words, 1)
        assertTrue(pool.size >= 30)
        assertTrue(pool.all { it.level <= 1 && it.ukrainian.length <= 24 })
        // Too few at a level: every word with a short translation.
        val few = words.take(40).mapIndexed { i, w -> w.copy(level = if (i < 5) 1 else 3) }
        assertEquals(few.filter { it.ukrainian.length <= 24 }, gameWords(few, 1))
    }

    @Test
    fun pairsMatchMissAndFinish() {
        val board = PairsState.start(words, Random(3))
        assertEquals(PairsState.PAIRS, board.words.size)
        assertEquals(2 * PairsState.PAIRS, board.tiles.size)
        assertEquals(PairsState.PAIRS, board.words.map { it.ukrainian.lowercase() }.toSet().size)
        val da = board.tiles.filter { it.danish }
        val uk = board.tiles.filter { !it.danish }
        var s = board.tap(da[0].id)
        assertEquals(da[0].id, s.selected)
        // Another Danish tile just takes the selection.
        s = s.tap(da[1].id)
        assertEquals(da[1].id, s.selected)
        val wrong = uk.first { it.pair != da[1].pair }
        s = s.tap(wrong.id)
        assertEquals(1, s.misses)
        assertEquals(setOf(da[1].id, wrong.id), s.lastMiss)
        assertEquals(null, s.selected)
        // A translation first, then its word: a match.
        val right = uk.first { it.pair == da[1].pair }
        s = s.tap(right.id).tap(da[1].id)
        assertTrue(s.isGone(right))
        assertEquals(emptySet<Int>(), s.lastMiss)
        // A tile already gone does nothing.
        assertEquals(s, s.tap(right.id))
        da.forEach { d -> s = s.tap(d.id).tap(uk.first { it.pair == d.pair }.id) }
        assertTrue(s.isDone)
        assertEquals(1, s.misses)
    }

    @Test
    fun claimsAreTrueOrNotAndAMultiplierGrows() {
        val claims = (0 until 200).map { TrueFalseState.claim(words, Random(it)) }
        assertTrue(claims.any { it.isTrue })
        assertTrue(claims.any { !it.isTrue })
        // A false claim shows a translation of the same kind of word.
        claims.filter { !it.isTrue }.forEach { c ->
            val other = words.first { it.ukrainian == c.shown }
            assertEquals(c.word.isVerb, other.isVerb)
        }
        val one = listOf(words.first())
        assertTrue(TrueFalseState.claim(one, Random(1)).isTrue || TrueFalseState.claim(one, Random(2)).isTrue)
        repeat(10) { assertEquals(one.single().ukrainian, TrueFalseState.claim(one, Random(it)).shown) }
        val noun = words.first { it.article != null }

        val yes = Claim(noun, noun.ukrainian)
        val no = Claim(noun, "щось інше")
        var s = TrueFalseState()
        repeat(TrueFalseState.STEP) { s = s.answer(yes, saidTrue = true) }
        assertEquals(TrueFalseState.STEP, s.score)
        assertEquals(2, s.multiplier)
        s = s.answer(no, saidTrue = false)
        assertEquals(TrueFalseState.STEP + 2, s.score)
        s = s.answer(no, saidTrue = true)
        assertEquals(0, s.streak)
        assertEquals(1, s.multiplier)
        assertEquals(1, s.wrong)
        repeat(40) { s = s.answer(yes, saidTrue = true) }
        assertEquals(TrueFalseState.MAX, s.multiplier)
    }

    @Test
    fun articlesGetFasterAndEndWithTheLives() {
        val noun = Word("bil", "машина", "Транспорт", Article.EN)
        var s = ArticlesState()
        assertEquals(ArticlesState.START_MS, s.timeMs)
        s = s.answer(noun, Article.EN)
        assertEquals(1, s.score)
        assertFalse(s.lastWrong)
        assertEquals(ArticlesState.START_MS - ArticlesState.STEP_MS, s.timeMs)
        assertEquals(ArticlesState.MIN_MS, ArticlesState(score = 1000).timeMs)
        s = s.answer(noun, Article.ET)
        assertTrue(s.lastWrong)
        s = s.miss().miss()
        assertTrue(s.isOver)
        assertEquals(1, s.score)
        assertTrue(ArticlesState.nouns(words, words).all { it.article != null })
        val fewNouns = words.filter { it.article == null }.take(5) + noun
        assertEquals(words.filter { it.article != null }, ArticlesState.nouns(fewNouns, words))
    }

    @Test
    fun everyGameHasItsOwnRecord() {
        assertEquals(GameKind.entries.size, GameKind.entries.map { it.key }.toSet().size)
        assertTrue(GameKind.PAIRS.lowerIsBetter)
        assertNotEquals(true, GameKind.TRUE_FALSE.lowerIsBetter)
    }
}
