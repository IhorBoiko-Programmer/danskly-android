package app.danskly.core.exercise

import app.danskly.core.TestContent
import app.danskly.core.model.Article
import app.danskly.core.model.Word
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QuizGeneratorTest {

    private val words = TestContent.content.words
    private val nouns = listOf(Word("bog", "книга", "T", Article.EN), Word("hus", "дім", "T", Article.ET))

    @Test
    fun everyModeGivesSolvableQuestions() {
        val g = QuizGenerator(words, Random(4))
        for (mode in QuizMode.entries) {
            g.round(mode, 50).questions.forEach { q ->
                assertTrue(q.answer in q.options)
                assertEquals(q.options.size, q.options.toSet().size)
            }
        }
    }

    @Test
    fun roundHasTheChosenLengthWithoutRepeats() {
        val g = QuizGenerator(words, Random(2))
        for (n in listOf(10, 20, 50)) {
            val round = g.round(QuizMode.TRANSLATE, n)
            assertEquals(n, round.size)
            assertEquals(n, round.questions.map { it.word }.toSet().size)
        }
    }

    @Test
    fun smallTopicsRepeatOnlyAfterEveryWordWasAsked() {
        val few = words.take(4)
        val round = QuizGenerator(few, Random(3)).round(QuizMode.TRANSLATE, 10)
        assertEquals(10, round.size)
        assertEquals(few.toSet(), round.questions.take(4).map { it.word }.toSet())
        assertEquals(few.toSet(), round.questions.drop(4).take(4).map { it.word }.toSet())
    }

    @Test
    fun reverseShowsUkrainianAndAsksDanish() {
        val q = QuizGenerator(words, Random(1)).round(QuizMode.REVERSE, 1).current
        assertEquals(q.word.ukrainian, q.prompt)
        assertEquals(q.word.display, q.answer)
        assertEquals(QuizMode.REVERSE, q.mode)
    }

    @Test
    fun theTopicTestMixesEveryWayOfAsking() {
        val round = QuizGenerator(words, Random(8)).mixed(40, listen = true)
        assertEquals(40, round.size)
        assertEquals(40, round.questions.map { it.word }.toSet().size)
        assertEquals(QuizMode.entries.toSet(), round.questions.map { it.mode }.toSet())
        round.questions.forEach { q ->
            assertTrue(q.answer in q.options)
            if (q.mode == QuizMode.ARTICLE) assertEquals(q.word.article!!.text, q.answer)
        }
    }

    @Test
    fun theTopicTestDoesNotAskByEarWithoutSpeechOrEnEtWithoutNouns() {
        val silent = QuizGenerator(words, Random(8)).mixed(40, listen = false)
        assertFalse(silent.questions.any { it.mode == QuizMode.LISTEN })
        val verbs = words.filter { it.isVerb }.take(6)
        val round = QuizGenerator(verbs, Random(2)).mixed(12, listen = true)
        assertEquals(12, round.size)
        assertFalse(round.questions.any { it.mode == QuizMode.ARTICLE })
        assertEquals(verbs.toSet(), round.questions.take(6).map { it.word }.toSet())
    }

    @Test(expected = IllegalArgumentException::class)
    fun anEmptyTopicTestIsRejected() {
        QuizGenerator(words).mixed(0, listen = true)
    }

    @Test
    fun articleModeNeedsNouns() {
        val verbs = words.filter { it.isVerb }.take(5)
        val g = QuizGenerator(verbs, Random(1))
        assertEquals(QuizMode.TRANSLATE, g.round(QuizMode.ARTICLE, 1).current.mode)
        val n = QuizGenerator(nouns, Random(1))
        val q = n.round(QuizMode.ARTICLE, 1).current
        assertEquals(listOf("en", "et"), q.options)
        assertEquals(q.word.article!!.text, q.answer)
        assertEquals(QuizMode.LISTEN, n.round(QuizMode.LISTEN, 1).current.mode)
    }

    @Test
    fun articleRoundsAskOnlyNouns() {
        val mixed = nouns + words.filter { it.isVerb }.take(3)
        val round = QuizGenerator(mixed, Random(5)).round(QuizMode.ARTICLE, 10)
        assertTrue(round.questions.all { it.mode == QuizMode.ARTICLE && it.word.article != null })
    }

    @Test
    fun roundCountsAnswersAndMistakes() {
        var round = QuizGenerator(words, Random(6)).round(QuizMode.TRANSLATE, 3)
        assertFalse(round.isFinished)
        round = round.answer(round.current.answer)
        assertSame(round, round.answer("again"))
        assertFalse(round.isLast)
        round = round.next()
        val missed = round.current
        round = round.answer(missed.options.first { it != missed.answer }).next()
        assertTrue(round.isLast)
        round = round.answer(round.current.answer).next()
        assertTrue(round.isFinished)
        assertEquals(2, round.correct)
        assertEquals(listOf(missed), round.mistakes)
        assertEquals(66, round.percent)
    }

    @Test(expected = IllegalArgumentException::class)
    fun needsTwoWords() {
        QuizGenerator(words.take(1))
    }

    @Test(expected = IllegalArgumentException::class)
    fun needsAtLeastOneQuestion() {
        QuizGenerator(words).round(QuizMode.TRANSLATE, 0)
    }

    @Test
    fun blitzAsksBothWaysAndCountsLives() {
        val words = app.danskly.core.TestContent.content.words.take(40)
        val gen = QuizGenerator(words, kotlin.random.Random(3))
        val modes = List(20) { gen.blitzQuestion().mode }.toSet()
        assertEquals(setOf(QuizMode.TRANSLATE, QuizMode.REVERSE), modes)
        var game = BlitzState(gen.blitzQuestion())
        game = game.answer(game.question.answer)
        assertEquals(1, game.score)
        assertEquals(game, game.answer("x"))
        repeat(BlitzState.LIVES) {
            game = game.next(gen.blitzQuestion())
            game = game.answer(game.question.options.first { it != game.question.answer })
        }
        assertTrue(game.isOver)
        assertEquals(1, game.score)
        assertEquals(0, game.lives)
    }

    @Test
    fun heartsShowTheLifeJustLostAsBroken() {
        val gen = QuizGenerator(app.danskly.core.TestContent.content.words.take(40), kotlin.random.Random(5))
        var game = BlitzState(gen.blitzQuestion())
        assertEquals("❤️❤️❤️", game.hearts)
        game = game.answer(game.question.answer)
        assertEquals("❤️❤️❤️", game.hearts)
        game = game.next(gen.blitzQuestion())
        game = game.answer(game.question.options.first { it != game.question.answer })
        assertEquals("❤️❤️💔", game.hearts)
        game = game.next(gen.blitzQuestion())
        assertEquals("❤️❤️🤍", game.hearts)
        game = game.answer(game.question.options.first { it != game.question.answer })
        assertEquals("❤️💔🤍", game.hearts)
    }

    @Test
    fun passingNeedsEightyPercent() {
        val round = QuizGenerator(app.danskly.core.TestContent.content.words.take(20), kotlin.random.Random(1)).round(QuizMode.TRANSLATE, 5)
        var r = round
        repeat(5) { i -> r = r.answer(if (i < 4) r.current.answer else "x").next() }
        assertTrue(r.passed)
        r = round
        repeat(5) { i -> r = r.answer(if (i < 3) r.current.answer else "x").next() }
        assertFalse(r.passed)
    }
}
