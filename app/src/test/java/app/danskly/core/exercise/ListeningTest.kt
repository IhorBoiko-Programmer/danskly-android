package app.danskly.core.exercise

import app.danskly.core.model.Example
import app.danskly.core.model.ShadowSentence
import app.danskly.core.speech.Spoken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ListeningTest {

    private fun group(vararg words: String) = words.map { Example(it, "uk-$it") }

    @Test
    fun soundRoundsUseDifferentGroupsAndSaySomethingFromTheOptions() {
        val groups = listOf(group("by", "bi", "bo"), group("tre", "træ"), group("alone"), group("ti", "te"))
        val rounds = SoundDrill.rounds(groups, Random(1))
        assertEquals(3, rounds.size)
        rounds.forEach { assertTrue(it.said in it.options && it.options.size >= 2) }
        assertEquals(3, rounds.map { it.options.toSet() }.toSet().size)
        assertEquals(2, SoundDrill.rounds(groups, Random(2), count = 2).size)
    }

    @Test
    fun shadowingPicksTheLearnersLevelFirst() {
        val sentences = listOf(ShadowSentence("a", "", 1), ShadowSentence("b", "", 3), ShadowSentence("c", "", 2))
        assertEquals(setOf("a", "c"), Shadowing.pick(sentences, 2, Random(1), count = 2).map { it.danish }.toSet())
        assertEquals("b", Shadowing.pick(sentences, 1, Random(1)).last().danish)
    }

    @Test
    fun marksTheWordsThatWereHeard() {
        val c = Shadowing.check("Hvor kommer du fra?", listOf("hvor kommer fra", "Hvor kommer du fra"))
        assertEquals(Spoken.RIGHT, c.result)
        assertEquals(100, c.score)
        assertEquals("Hvor kommer du fra", c.heard)

        val close = Shadowing.check("Jeg bor i Odense.", listOf("jeg bor odensee"))
        assertEquals(listOf(true, true, false, true), close.words.map { it.heard })
        assertEquals(listOf("Jeg", "bor", "i", "Odense."), close.words.map { it.word })
        assertEquals(Spoken.CLOSE, close.result)

        val wrong = Shadowing.check("Vi ses i morgen.", listOf("hej"))
        assertEquals(Spoken.WRONG, wrong.result)
        // A short word must be exact, and each spoken word counts once.
        assertEquals(listOf(true, false), Shadowing.check("du du", listOf("du da")).words.map { it.heard })
    }

    @Test
    fun nothingHeard() {
        val c = Shadowing.check("Tak", emptyList())
        assertEquals("", c.heard)
        assertEquals(0, c.score)
        assertEquals(0, ShadowCheck(emptyList(), "").score)
    }
}
