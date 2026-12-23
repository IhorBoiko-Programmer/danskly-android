package app.danskly.core.games

import app.danskly.core.TestContent
import app.danskly.core.model.Article
import app.danskly.core.model.Word
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class OrdleTest {
    private val content = TestContent.content
    private val R = LetterMark.RIGHT
    private val P = LetterMark.PLACE
    private val N = LetterMark.NONE

    @Test
    fun marksCountEachLetterOnce() {
        assertEquals(listOf(R, R, R, R, R), Ordle.marks("rejse", "rejse"))
        assertEquals(listOf(N, N, P, N, P), Ordle.marks("tante", "onkel"))
        // Two e's guessed, one in the answer: only one is marked.
        assertEquals(listOf(P, N, N, N, N), Ordle.marks("exxxe", "bbbeb"))
        assertEquals(listOf(R, N, N, N, N), Ordle.marks("eeyyy", "exxxx"))
        assertEquals(listOf(N, N, N, N, R), Ordle.marks("eyyye", "xxxxe"))
        assertEquals(listOf(P, N, N, N, N), Ordle.marks("eyyyy", "xxxex"))
    }

    @Test
    fun hiddenWordsAreNounsOrVerbsOfThreeToSixLetters() {
        val answers = Ordle.answers(content.words)
        assertTrue(answers.size >= 60)
        assertTrue(answers.all { Ordle.answerOf(it).length in 3..6 && (it.article != null || it.isVerb) && it.level <= 2 })
        val day = LocalDate.of(2026, 12, 21)
        assertEquals(Ordle.wordOfDay(answers, day), Ordle.wordOfDay(answers.reversed(), day))
        assertTrue((0L..6).map { Ordle.wordOfDay(answers, day.plusDays(it)) }.toSet().size == 7)
        // Every answer can be typed as a guess.
        val dictionary = Ordle.dictionary(content)
        assertTrue(dictionary.size >= 500)
        assertTrue(answers.all { Ordle.answerOf(it) in dictionary })
        assertTrue("huset" in dictionary)
        assertTrue(dictionary.all { it.length in 3..6 && it == it.lowercase() })
        // Every length can be hidden; another word picks the length first, so each comes up.
        assertEquals(setOf(3, 4, 5, 6), answers.map { Ordle.answerOf(it).length }.toSet())
        val random = kotlin.random.Random(5)
        val first = answers.first()
        val more = (1..200).map { Ordle.another(answers, first, random) }
        assertTrue(first !in more)
        assertEquals(setOf(3, 4, 5, 6), more.map { Ordle.answerOf(it).length }.toSet())
    }

    @Test
    fun aGameIsTypedGuessedWonOrLost() {
        val dictionary = setOf("hotel", "tante", "onkel")
        var g = OrdleState("onkel")
        assertEquals(GuessProblem.SHORT, g.type('h').problem(dictionary))
        g = "hotelx".fold(g) { s, c -> s.type(c) }
        assertEquals("hotel", g.typed)
        assertEquals("hote", g.back().typed)
        assertNull(g.problem(dictionary))
        g = g.submit()
        assertEquals(listOf("hotel"), g.guesses)
        assertEquals("", g.typed)
        assertEquals(GuessProblem.UNKNOWN, "qqqqq".fold(g) { s, c -> s.type(c) }.problem(dictionary))
        // The key colours keep the best mark a letter has had.
        g = "tante".fold(g) { s, c -> s.type(c) }.submit()
        assertEquals(LetterMark.RIGHT, g.keyMarks['e'])
        assertEquals(LetterMark.NONE, g.keyMarks['a'])
        assertEquals(LetterMark.PLACE, g.keyMarks['o'])
        assertFalse(g.isOver)
        // The answer is always a word, even if not in the dictionary.
        g = "onkel".fold(g) { s, c -> s.type(c) }
        assertNull(g.problem(emptySet()))
        g = g.submit()
        assertTrue(g.isWon)
        assertTrue(g.isOver)
        assertEquals(g, g.type('a'))
        // Six wrong guesses: over, not won.
        val lost = (1..6).fold(OrdleState("onkel")) { s, _ -> "hotel".fold(s) { t, c -> t.type(c) }.submit() }
        assertTrue(lost.isOver)
        assertFalse(lost.isWon)
    }

    @Test
    fun aLetterCanBeOpenedAtATime() {
        var g = OrdleState("onkel")
        assertTrue(g.canReveal)
        g = g.reveal()
        assertEquals(listOf(0), g.revealed)
        // Places guessed right are skipped: «hotel» has e and l right.
        g = "hotel".fold(g) { s, c -> s.type(c) }.submit().reveal()
        assertEquals(listOf(0, 1), g.revealed)
        g = g.reveal()
        assertEquals(listOf(0, 1, 2), g.revealed)
        // Never the whole word: four of five at most, and nothing left to open here.
        assertFalse(g.canReveal)
        assertEquals(g, g.reveal())
        val short = OrdleState("hus").reveal().reveal()
        assertEquals(listOf(0, 1), short.revealed)
        assertFalse(short.canReveal)
    }

    @Test
    fun answersLeaveOutOtherWords() {
        val words = listOf(
            Word("hotel", "готель", "T", Article.ET, level = 1),
            Word("at rejse", "подорожувати", "T", level = 2),
            Word("meget", "дуже", "T", level = 1),
            Word("sygdom", "хвороба", "T", Article.EN, level = 1),
            Word("ansvar", "відповідальність", "T", Article.ET, level = 3),
            Word("kunst", "мистецтво", "T", Article.EN, level = 3),
        )
        assertEquals(listOf("hotel", "rejse", "sygdom"), Ordle.answers(words).map { Ordle.answerOf(it) })
    }
}
