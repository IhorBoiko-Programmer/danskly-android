package app.danskly.core.learning

import app.danskly.core.TestContent
import app.danskly.core.model.Word
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WordFrequencyTest {
    private fun w(danish: String, rank: Int, level: Int = 1) = Word(danish, "x", "T", level = level, rank = rank)

    @Test
    fun theMostUsedWordsAreTagged() {
        assertEquals("ТОП-100", WordFrequency.tag(w("a", 1)))
        assertEquals("ТОП-100", WordFrequency.tag(w("a", 100)))
        assertEquals("ТОП-1000", WordFrequency.tag(w("a", 101)))
        assertEquals("ТОП-1000", WordFrequency.tag(w("a", 1000)))
        assertNull(WordFrequency.tag(w("a", 1001)))
        assertNull(WordFrequency.tag(w("a", 0)))
    }

    @Test
    fun wordsGoByTopicFrequencyPd3OrLevel() {
        val phrase = w("phrase", 0, level = 1)
        val rareHard = w("rareHard", 900, level = 3)
        val common = w("common", 5, level = 2)
        val own = w("own", 0, level = 0)
        val easy = w("easy", 300, level = 1)
        val words = listOf(phrase, rareHard, common, own, easy)
        assertEquals(words, WordFrequency.order(words, WordOrder.TOPICS))
        assertEquals(listOf(common, easy, rareHard, phrase, own), WordFrequency.order(words, WordOrder.FREQUENT))
        assertEquals(listOf(common, easy, phrase, rareHard, own), WordFrequency.order(words, WordOrder.PD3))
        assertEquals(listOf(easy, phrase, common, rareHard, own), WordFrequency.order(words, WordOrder.LEVEL))
    }

    @Test
    fun theContentHasRanksForSingleWordsOnly() {
        val words = TestContent.content.words
        assertEquals(1, words.first { it.danish == "at være" }.rank)
        assertTrue(words.first { it.danish == "hus" }.rank in 1..WordFrequency.TOP_LARGE)
        // Phrases have no place in a list of single words.
        assertTrue(words.filter { it.danish.removePrefix("at ").contains(' ') }.all { it.rank == 0 })
        // Each place is given once.
        val ranks = words.map { it.rank }.filter { it > 0 }
        assertEquals(ranks.size, ranks.toSet().size)
    }
}
