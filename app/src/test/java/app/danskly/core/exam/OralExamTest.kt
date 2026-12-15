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
        var exam = OralExam.presentation(content.oralTopics.first(), ExamLevel.PD3)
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
        assertTrue(first.single().content.contains("Prøve i Dansk 3 (рівень B1–B2)"))
        assertTrue(first.single().content.contains("Ти — екзаменатор"))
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
        var exam = OralExam.pictures(talk, ExamLevel.PD3)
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
        val exam = OralExam.presentation(content.oralTopics[1], ExamLevel.PD3).answer("Jeg er kok.").examinerSays("Kan du lide det?")
        val msg = exam.feedbackMessages().single()
        assertEquals(Role.USER, msg.role)
        assertTrue(msg.content.contains("12, 10, 7, 4, 02, 00, −3"))
        assertTrue(msg.content.contains("Кандидат: Jeg er kok."))
        assertTrue(msg.content.contains("Екзаменатор: Kan du lide det?"))
        assertTrue(msg.content.contains(content.oralTopics[1].title))
    }

    @Test
    fun pd2HasItsOwnTopicsAndAPairTalk() {
        assertEquals(6, content.pd2Topics.size)
        content.pd2Topics.forEach { assertEquals(it.title, 4, it.points.size) }
        assertEquals(5, content.pairTasks.size)
        content.pairTasks.forEach { assertTrue(it.situation.danish.startsWith("I ") || it.situation.danish.contains(" I ")) }

        val talk = OralExam.presentation(content.pd2Topics.first(), ExamLevel.PD2)
        assertTrue(talk.turns.single().text.contains("halvandet minut"))
        assertTrue(talk.answer("Jeg kom i 2022.").examinerMessages().single().content.contains("простими словами"))

        // One picture only in PD2.
        val pictures = OralExam.pictures(content.pictureTalks.first(), ExamLevel.PD2).answer("Jeg ser en kvinde.")
        val prompt = pictures.examinerMessages().single().content
        assertTrue(prompt.contains(content.pictureTalks.first().pictures[0].danish))
        assertFalse(prompt.contains(content.pictureTalks.first().pictures[1].danish))
        assertTrue(pictures.turns.first().text.endsWith("Se på billedet, og fortæl, hvad du ser."))

        var pair = OralExam.pair(content.pairTasks.first())
        assertEquals(OralPart.PAIR, pair.part)
        assertTrue(pair.turns.single().text.endsWith("Du starter."))
        pair = pair.answer("Skal vi holde festen på fredag?")
        val partner = pair.examinerMessages().single().content
        assertTrue(partner.contains("другий кандидат") && partner.contains("Prøve i Dansk 2 (рівень A2–B1)"))
        repeat(4) { pair = pair.examinerSays("Ja, god idé. Hvad med maden?").answer("Vi kan lave pizza.") }
        assertTrue(pair.isOver)
        val feedback = pair.feedbackMessages().single().content
        assertTrue(feedback.contains("Партнер: Ja, god idé."))
        assertTrue(feedback.contains("Частина 3 · Розмова в парі"))
    }

    @Test
    fun aReadingTopicStartsWithItsPicturesAndAsksItsQuestions() {
        val text = content.reading.first { it.isTopic }
        var exam = OralExam.topic(text)
        assertEquals(OralPart.TOPIC, exam.part)
        assertEquals(ExamLevel.PD3, exam.level)
        assertEquals(text.title, exam.title)
        assertEquals("Nu skal vi tale om emnet ${text.titleDanish.lowercase()}. Se på billederne, og fortæl, hvad du ser.", exam.turns.single().text)
        exam = exam.answer("Jeg ser en familie.")
        val prompt = exam.examinerMessages().first().content
        text.pictures.forEach { assertTrue(prompt.contains(it.danish)) }
        text.talk.forEach { assertTrue(prompt.contains(it.danish)) }
        repeat(5) { exam = exam.examinerSays("Spørgsmål?").answer("Svar.") }
        assertTrue(exam.isOver)
        assertEquals("Розмова на тему", OralPart.TOPIC.title(ExamLevel.PD3))
        assertTrue(exam.feedbackMessages().single().content.contains("Розмова на тему"))
    }

    @Test
    fun partTitlesDependOnTheExam() {
        assertEquals("Частина 2 · Розмова за картинкою", OralPart.PICTURES.title(ExamLevel.PD2))
        assertEquals("Частина 2 · Розмова за картинками", OralPart.PICTURES.title(ExamLevel.PD3))
        assertEquals("Частина 1 · Презентація", OralPart.PRESENTATION.title(ExamLevel.PD2))
        ExamLevel.entries.forEach { level ->
            OralPart.entries.forEach { assertTrue(it.subtitle(level).isNotBlank()) }
        }
        assertTrue(OralPart.PRESENTATION.subtitle(ExamLevel.PD2).contains("1,5 хв"))
        assertTrue(OralPart.PICTURES.subtitle(ExamLevel.PD2).contains("6 хв"))
    }
}
