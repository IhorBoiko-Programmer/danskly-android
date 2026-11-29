package app.danskly.core.speech

import app.danskly.core.TestContent
import app.danskly.core.model.CardState
import app.danskly.core.model.Progress
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeakingPracticeTest {

    @Test
    fun startedWordsComeFirst() {
        val words = TestContent.content.words.take(30)
        val progress = Progress(cards = mapOf(words[20].danish to CardState(1, 0), words[25].danish to CardState(2, 0)))
        val picked = SpeakingPractice.pick(words, progress, Random(1))
        assertEquals(SpeakingPractice.LENGTH, picked.size)
        assertEquals(setOf(words[20], words[25]), picked.take(2).toSet())
        assertEquals(picked.size, picked.toSet().size)
    }

    @Test
    fun normalizesWhatPeopleLeaveOut() {
        assertEquals("bog", SpeakingPractice.normalize("En bog."))
        assertEquals("gå", SpeakingPractice.normalize("at gå"))
        assertEquals("tal langsomt tak", SpeakingPractice.normalize("Tal langsomt, tak!"))
        assertEquals("ending", SpeakingPractice.normalize("ending"))
    }

    @Test
    fun theBestOfTheGuessesCounts() {
        assertEquals(SpeakingCheck(Spoken.RIGHT, "bog"), SpeakingPractice.check("en bog", listOf("bug", "bog")))
        assertEquals(Spoken.RIGHT, SpeakingPractice.check("at gå", listOf("jeg vil gå hjem")).result)
        assertEquals(Spoken.RIGHT, SpeakingPractice.check("Tal langsomt, tak", listOf("tal langsomt tak")).result)
    }

    @Test
    fun nearlyAndWrong() {
        assertEquals(Spoken.CLOSE, SpeakingPractice.check("en kuffert", listOf("kufferter")).result)
        assertEquals(SpeakingCheck(Spoken.WRONG, "hund"), SpeakingPractice.check("en kat", listOf("hund")))
        assertEquals(SpeakingCheck(Spoken.WRONG, ""), SpeakingPractice.check("en kat", emptyList()))
    }

    @Test
    fun similarityOfEmptyTexts() {
        assertEquals(1.0, SpeakingPractice.similarity("", ""), 0.0)
        assertTrue(SpeakingPractice.similarity("abc", "") == 0.0)
    }
}
