package app.danskly.core.learning

import app.danskly.core.model.Article
import app.danskly.core.model.CardState
import app.danskly.core.model.Word
import app.danskly.core.time.FixedClock
import app.danskly.core.time.SystemClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class SpacedRepetitionTest {
    private val srs = SpacedRepetition()
    private val day = FixedClock.DAY_MILLIS

    @Test
    fun climbsOneLevelADayWhenDueAndCapsAtTheTop() {
        var s: CardState? = null
        var now = 0L
        val expectedDays = listOf(1, 3, 7, 21, 21)
        for ((i, d) in expectedDays.withIndex()) {
            s = srs.grade(s, Recall.GOOD, now, i.toLong())
            assertEquals(now + d * day, s.dueAt)
            // Not due yet: the same again changes nothing.
            assertEquals(s, srs.grade(s, Recall.EASY, now, i.toLong()))
            now = s.dueAt
        }
        assertEquals(srs.maxBox, s!!.box)
    }

    @Test
    fun hardKeepsTheLevelAndEasyWaitsTwiceAsLong() {
        // Hard: the same level, again later today.
        assertEquals(CardState(2, 0, 4), srs.grade(CardState(2, 999, 4), Recall.HARD, 0, 5))
        assertEquals(CardState(3, 14 * day, 5), srs.grade(CardState(2, 0), Recall.EASY, 0, 5))
        assertEquals(CardState(0, 0), srs.grade(null, Recall.HARD, 0, 5))
        assertEquals(listOf(0, 0, 7, 14), Recall.entries.map { srs.daysAfter(2, it) })
        assertEquals(42, srs.daysAfter(4, Recall.EASY))
    }

    @Test
    fun aMistakeTakesOneLevelAndItCannotComeBackTheSameDay() {
        val s = srs.grade(CardState(3, 999), Recall.WRONG, 100, 7)
        assertEquals(CardState(2, 100, 7), s)
        assertTrue(srs.isDue(s, 100))
        assertEquals(CardState(0, 100, 7), srs.grade(CardState(0, 0), Recall.WRONG, 100, 7))
        // Right the same day: still level 2, out of today's review until tomorrow.
        assertEquals(CardState(2, 100 + day, 7), srs.grade(s, Recall.GOOD, 100, 7))
        // The next day it climbs again.
        assertEquals(3, srs.grade(s, Recall.GOOD, 100 + day, 8).box)
        assertFalse(srs.isDue(CardState(1, 101), 100))
    }

    @Test(expected = IllegalArgumentException::class)
    fun needsIntervals() {
        SpacedRepetition(emptyList())
    }
}

class CustomWordFactoryTest {

    @Test
    fun detectsKindFromTypedText() {
        assertEquals(WordKind.NOUN_EN, CustomWordFactory.detectKind(" En bog"))
        assertEquals(WordKind.NOUN_ET, CustomWordFactory.detectKind("et hus"))
        assertEquals(WordKind.VERB, CustomWordFactory.detectKind("at gå"))
        assertNull(CustomWordFactory.detectKind("hurtig"))
    }

    @Test
    fun cleansNounsVerbsAndOthers() {
        assertEquals(NewWordResult.Ok(Word("skraldespand", "смітник", "T", Article.EN, true)), CustomWordFactory.create(" en  skraldespand ", "смітник ", WordKind.NOUN_EN, "T"))
        assertEquals(NewWordResult.Ok(Word("vindue", "вікно", "T", Article.ET, true)), CustomWordFactory.create("vindue", "вікно", WordKind.NOUN_ET, "T"))
        assertEquals(NewWordResult.Ok(Word("at støvsuge", "пилососити", "T", null, true)), CustomWordFactory.create("støvsuge", "пилососити", WordKind.VERB, "T"))
        assertEquals(NewWordResult.Ok(Word("at gå", "йти", "T", null, true)), CustomWordFactory.create("at gå", "йти", WordKind.VERB, "T"))
        assertEquals(NewWordResult.Ok(Word("bil", "авто", "T", Article.EN, true)), CustomWordFactory.create("at bil", "авто", WordKind.NOUN_EN, "T"))
        assertEquals(NewWordResult.Ok(Word("hurtig", "швидкий", "T", null, true)), CustomWordFactory.create("hurtig", "швидкий", WordKind.OTHER, "T"))
    }

    @Test
    fun requiresBothFields() {
        assertEquals(NewWordResult.MissingFields, CustomWordFactory.create(" ", "x", WordKind.OTHER, "T"))
        assertEquals(NewWordResult.MissingFields, CustomWordFactory.create("bog", " ", WordKind.OTHER, "T"))
        assertEquals(NewWordResult.MissingFields, CustomWordFactory.create("", "x", WordKind.VERB, "T"))
    }
}

class ClockTest {
    @Test
    fun fixedClockAdvancesByDays() {
        val c = FixedClock(0)
        assertEquals(LocalDate.of(1970, 1, 1), c.today())
        c.advanceDays(2)
        assertEquals(LocalDate.of(1970, 1, 3), c.today())
        assertEquals(2 * FixedClock.DAY_MILLIS, c.nowMillis())
    }

    @Test
    fun systemClockReturnsNow() {
        val c = SystemClock(ZoneId.of("UTC"))
        assertTrue(Math.abs(c.nowMillis() - System.currentTimeMillis()) < 5_000)
        assertEquals(LocalDate.now(ZoneId.of("UTC")), c.today())
        assertTrue(SystemClock().today().year >= 2024)
    }
}

class WordModelTest {
    @Test
    fun displayAndVerbHelpers() {
        val verb = Word("at glæde sig", "радіти", "T")
        assertTrue(verb.isVerb)
        assertEquals("glæde sig", verb.verbBase)
        assertEquals("at glæde sig", verb.display)
        assertEquals("et hus", Word("hus", "дім", "T", Article.ET).display)
        assertNull(Article.fromText("xx"))
        assertNull(Article.fromText(null))
    }
}
