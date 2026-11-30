package app.danskly.core.exam

import app.danskly.core.TestContent
import app.danskly.core.ai.Role
import app.danskly.core.content.ContentParser
import app.danskly.core.json.JsonException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamSheetTest {

    private val exam = TestContent.content.mockExam!!

    @Test
    fun theMockExamHasTheShapeOfTheRealOne() {
        assertEquals(8, exam.texts.size)
        assertEquals(listOf("A", "B", "C", "D", "E", "F", "G", "H"), exam.texts.map { it.id })
        assertEquals(15, exam.findQuestions.size)
        exam.findQuestions.forEach { assertTrue(it.danish, it.answer in exam.texts.indices && it.ukrainian.isNotBlank()) }
        // Every text is the answer at least once.
        assertEquals(exam.texts.indices.toSet(), exam.findQuestions.map { it.answer }.toSet())
        assertEquals(3, exam.articleQuestions.size)
        exam.articleQuestions.forEach { assertTrue(it.options.size == 3 && it.answer in 0..2) }
        assertEquals(7, exam.paragraphOptions.size)
        assertEquals(5, exam.paragraphs.gaps.size)
        assertEquals(exam.paragraphs.gaps.size + 1, exam.paragraphs.parts.size)
        // Each paragraph is used at most once; two are left over.
        assertEquals(5, exam.paragraphs.gaps.map { it.answer }.toSet().size)
        assertEquals(8, exam.words.gaps.size)
        assertEquals(exam.words.gaps.size + 1, exam.words.parts.size)
        exam.words.gaps.forEach { assertTrue(it.options.size == 4 && it.answer in 0..3) }
        assertEquals(0, exam.email.minWords)
        assertEquals(200, exam.taskA.minWords)
        assertEquals(5, exam.taskA.chart.size)
        assertEquals(100, exam.taskA.chart.sumOf { it.second })
        assertEquals(4, exam.taskB.statements.size)
        assertTrue(exam.taskA.statements.isEmpty() && exam.taskB.chart.isEmpty())
        assertEquals(listOf(25, 65, 150), ExamPart.entries.map { it.minutes })
    }

    @Test
    fun theSheetCountsRightAnswers() {
        val r1 = exam.reading1()
        val r2 = exam.reading2()
        assertEquals(15, r1.size)
        assertEquals(16, r2.size)
        assertEquals(r1.size + r2.size, (r1 + r2).map { it.key }.toSet().size)
        var sheet = ExamSheet()
        assertEquals(15, sheet.unanswered(r1))
        assertNull(sheet.picked("find:0"))
        sheet = sheet.pick("find:0", r1[0].question.answer).pick("find:1", (r1[1].question.answer + 1) % 8)
        assertEquals(r1[0].question.answer, sheet.picked("find:0"))
        assertTrue(sheet.isRight(r1[0]))
        assertFalse(sheet.isRight(r1[1]))
        assertEquals(1, sheet.score(r1))
        assertEquals(13, sheet.unanswered(r1))
        val all = r2.fold(ExamSheet()) { s, q -> s.pick(q.key, q.question.answer) }
        assertEquals(16, all.score(r2))
    }

    @Test
    fun clockAndWords() {
        assertEquals("25:00", clockText(25 * 60))
        assertEquals("0:09", clockText(9))
        assertEquals("2:30:00", clockText(150 * 60))
        assertEquals("1:05:09", clockText(3909))
        assertEquals("0:00", clockText(-5))
        assertEquals(0, wordCount("   "))
        assertEquals(5, wordCount("Hej Karin! Tak for  invitationen – ."))
        assertEquals("C", letter(2))
    }

    @Test
    fun gradingQuotesTheTaskAndTheText() {
        val a = gradeMessages(exam.taskA, "Diagrammet viser, at 45 % kører bil.").single()
        assertEquals(Role.USER, a.role)
        assertTrue(a.content.contains("12, 10, 7, 4, 02, 00, −3"))
        assertTrue(a.content.contains("Bil 45 %"))
        assertTrue(a.content.contains("Мінімум 200 слів; у тексті кандидата 6 слів."))
        assertTrue(a.content.endsWith("Текст кандидата:\nDiagrammet viser, at 45 % kører bil."))
        val b = gradeMessages(exam.taskB, "Jeg er enig.").single().content
        assertTrue(b.contains("«Mobiltelefoner bør være forbudt i skolen.»"))
        val email = gradeMessages(exam.email, "Hej Karin").single().content
        assertFalse(email.contains("Мінімум"))
        assertFalse(email.contains("Дані діаграми"))
    }

    @Test
    fun aBrokenExamFileIsAnError() {
        val files = app.danskly.core.content.ContentFiles.ALL.associateWith { TestContent.read(it) }
        assertThrows(JsonException::class.java) {
            ContentParser.parse { if (it == app.danskly.core.content.ContentFiles.EXAM) "{}" else files.getValue(it) }
        }
    }
}
