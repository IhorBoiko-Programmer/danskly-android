package app.danskly.core.exam

import app.danskly.core.TestContent
import app.danskly.core.model.CitizenQuestion
import app.danskly.core.model.Example
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CitizenExamTest {

    private val citizen = TestContent.content.citizen

    @Test
    fun theMaterialCoversAllFourParts() {
        assertEquals(listOf("democracy", "everyday", "culture", "history"), citizen.topics.map { it.key })
        assertTrue(citizen.questions.size >= 60)
        citizen.topics.forEach { t -> assertTrue(t.key, citizen.questions.count { it.topic == t.key } >= CitizenExam.PRACTICE) }
        citizen.questions.forEach { q ->
            assertTrue(q.danish, q.options.size in 2..3 && q.answer in q.options.indices && q.why.isNotBlank() && q.ukrainian.isNotBlank())
            assertTrue(q.danish, q.options.all { it.ukrainian.isNotBlank() } && q.options.map { it.danish }.toSet().size == q.options.size)
        }
        assertEquals(citizen.questions.size, citizen.questions.map { it.danish }.toSet().size)
    }

    @Test
    fun aMockTestHas25QuestionsFromEveryTopic() {
        val test = CitizenExam.mock(citizen.questions, Random(3))
        assertEquals(CitizenExam.QUESTIONS, test.size)
        assertEquals(test.size, test.toSet().size)
        citizen.topics.forEach { t -> assertTrue(test.count { it.topic == t.key } >= 6) }
        // With too few questions it takes what there is.
        assertEquals(2, CitizenExam.mock(citizen.questions.take(2), Random(1)).size)
    }

    @Test
    fun practiceAndScore() {
        val practice = CitizenExam.practice(citizen.questions, "history", Random(1))
        assertEquals(CitizenExam.PRACTICE, practice.size)
        assertTrue(practice.all { it.topic == "history" })
        val q = CitizenQuestion("x", "?", "?", listOf(Example("a", "a"), Example("b", "b")), 1, "")
        assertEquals(1, CitizenExam.score(listOf(q, q, q), listOf(1, 0, null)))
        assertEquals(0, CitizenExam.score(listOf(q), emptyList()))
        assertTrue(CitizenExam.passed(20))
        assertFalse(CitizenExam.passed(19))
    }

    @Test
    fun optionsComeInAMixedOrderWithTheSameRightAnswer() {
        val mixed = citizen.questions.map { it.mixed(Random(3)) }
        citizen.questions.zip(mixed).forEach { (q, m) ->
            assertEquals(q.options.toSet(), m.options.toSet())
            assertEquals(q.options[q.answer], m.options[m.answer])
        }
        // The right answer is no longer mostly the first one.
        assertTrue(mixed.count { it.answer == 0 } < citizen.questions.size / 2)
        val listen = TestContent.content.listening.dialogues.flatMap { it.questions }
        listen.forEach { q -> q.mixed(Random(5)).let { m -> assertEquals(q.options[q.answer], m.options[m.answer]) } }
    }
}
