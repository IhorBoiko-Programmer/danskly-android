package app.danskly.core.exam

import app.danskly.core.TestContent
import app.danskly.core.ai.Role
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OralExamTest {

    private val content = TestContent.content

    @Test
    fun theContentHasTopicsAndPictureTalks() {
        assertEquals(10, content.oralTopics.size)
        assertEquals(8, content.pictureTalks.size)
        content.oralTopics.forEach { assertEquals(it.title, 4, it.points.size) }
        content.pictureTalks.forEach {
            assertEquals(it.title, 2, it.pictures.size)
            assertEquals(it.title, 3, it.questions.size)
            it.pictures.forEach { p -> assertTrue(p.emoji.isNotBlank() && p.danish.endsWith(".") && p.ukrainian.isNotBlank()) }
        }
    }

    @Test
    fun aPresentationTakesFourAnswersThenTheExaminerCloses() {
        var exam = OralExam.presentation(content.oralTopics.first())
        assertEquals(OralPart.PRESENTATION, exam.part)
        assertTrue(exam.turns.single().examiner)
        assertTrue(exam.turns.single().text.contains(content.oralTopics.first().title))
        assertFalse(exam.waitsForExaminer)

        exam = exam.answer("  Jeg cykler hver dag.  ")
        assertEquals("Jeg cykler hver dag.", exam.turns.last().text)
        assertTrue(exam.waitsForExaminer)
        val first = exam.examinerMessages()
        assertEquals(1, first.size)
        assertEquals(Role.USER, first.single().role)
        assertTrue(first.single().content.contains("Prøve i Dansk 3"))
        assertTrue(first.single().content.endsWith("Кандидат: Jeg cykler hver dag."))

        exam = exam.examinerSays("Hvorfor cykler du? ")
        assertFalse(exam.waitsForExaminer)
        exam = exam.answer("Det er sundt.")
        assertEquals(listOf(Role.USER, Role.ASSISTANT, Role.USER), exam.examinerMessages().map { it.role })
        exam = exam.examinerSays("Og om vinteren?").answer("Også.").examinerSays("Hvad med børnene?")
        assertFalse(exam.isOver)
        exam = exam.answer("De går i skole.")
        assertTrue(exam.isOver)
        assertFalse(exam.waitsForExaminer)
        assertEquals(4, exam.answered)
        assertEquals(OralExam.CLOSING, exam.turns.last().text)
    }

    @Test
    fun aPictureTalkDescribesBothPicturesAndTakesFiveAnswers() {
        val talk = content.pictureTalks.first()
        var exam = OralExam.pictures(talk)
        assertEquals(OralPart.PICTURES, exam.part)
        exam = exam.answer("Jeg ser en kvinde på en cykel.")
        val prompt = exam.examinerMessages().first().content
        talk.pictures.forEach { assertTrue(prompt.contains(it.danish)) }
        talk.questions.forEach { assertTrue(prompt.contains(it.danish)) }
        repeat(4) { exam = exam.examinerSays("Spørgsmål?").answer("Svar.") }
        assertTrue(exam.isOver)
    }

    @Test
    fun feedbackAsksForAGradeAndQuotesTheWholeConversation() {
        val exam = OralExam.presentation(content.oralTopics[1]).answer("Jeg er kok.").examinerSays("Kan du lide det?")
        val msg = exam.feedbackMessages().single()
        assertEquals(Role.USER, msg.role)
        assertTrue(msg.content.contains("12, 10, 7, 4, 02, 00, −3"))
        assertTrue(msg.content.contains("Кандидат: Jeg er kok."))
        assertTrue(msg.content.contains("Екзаменатор: Kan du lide det?"))
        assertTrue(msg.content.contains(content.oralTopics[1].title))
    }
}
