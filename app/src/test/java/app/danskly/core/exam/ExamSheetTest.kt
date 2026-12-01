package app.danskly.core.exam

import app.danskly.core.TestContent
import app.danskly.core.ai.Role
import app.danskly.core.content.ContentFiles
import app.danskly.core.content.ContentParser
import app.danskly.core.json.JsonException
import app.danskly.core.model.GapTask
import app.danskly.core.model.MockExam
import app.danskly.core.model.QuestionsTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamSheetTest {

    private val exams = TestContent.content.mockExams
    private val pd2 = exams.getValue("pd2")
    private val pd3 = exams.getValue("pd3")

    private fun MockExam.questions(part: Int, task: Int) = reading[part].tasks[task] as QuestionsTask

    private fun MockExam.gaps(part: Int, task: Int) = reading[part].tasks[task] as GapTask

    /** Every question has its answer among its options; a text's letter for "which text" questions. */
    private fun MockExam.checkAnswers() = reading.flatMap { it.sheet() }.forEach { q ->
        assertTrue(q.key, q.question.answer in q.question.options.indices)
    }

    @Test
    fun bothExamsAreThere() {
        assertEquals(setOf("pd2", "pd3"), exams.keys)
        ExamLevel.entries.forEach { assertEquals(it.title, exams.getValue(it.key).title) }
        assertEquals(ExamLevel.PD2, ExamLevel.of("pd2"))
        listOf(pd2, pd3).forEach { exam ->
            exam.checkAnswers()
            assertEquals(4, exam.about.size)
            assertEquals(2, exam.reading.size)
        }
    }

    @Test
    fun pd3HasTheShapeOfTheRealOne() {
        assertEquals(listOf(25, 65), pd3.reading.map { it.minutes })
        assertEquals(150, pd3.writing.minutes)
        val booklet = pd3.questions(0, 0)
        assertEquals(listOf("A", "B", "C", "D", "E", "F", "G", "H"), booklet.texts.map { it.id })
        assertEquals(15, booklet.questions.size)
        // Every text is the answer at least once.
        assertEquals(booklet.texts.indices.toSet(), booklet.questions.map { it.answer }.toSet())
        val article = pd3.questions(1, 0)
        assertEquals(1, article.texts.size)
        assertTrue(article.questions.all { it.options.size == 3 })
        val paragraphs = pd3.gaps(1, 1)
        assertEquals(7, paragraphs.bank.size)
        assertEquals(5, paragraphs.questions.size)
        assertEquals(paragraphs.questions.size + 1, paragraphs.text.parts.size)
        // Each paragraph is used at most once; two are left over.
        assertEquals(5, paragraphs.questions.map { it.answer }.toSet().size)
        val words = pd3.gaps(1, 2)
        assertTrue(words.bank.isEmpty())
        assertEquals(8, words.questions.size)
        assertTrue(words.questions.all { it.options.size == 4 })
        assertEquals(listOf(15, 16), pd3.reading.map { it.sheet().size })
        val (email, essay) = pd3.writing.slots
        assertEquals(1, email.choices.size)
        assertEquals(0, email.choices.single().minWords)
        val (a, b) = essay.choices
        assertEquals(listOf(200, 200), listOf(a.minWords, b.minWords))
        assertEquals(100, a.chart.sumOf { it.second })
        assertEquals(4, b.statements.size)
        assertEquals(listOf("e-mail", "diagram", "udsagn"), listOf(email.choices.single().short, a.short, b.short))
    }

    @Test
    fun pd2HasTheShapeOfTheRealOne() {
        assertEquals(listOf(30, 60), pd2.reading.map { it.minutes })
        assertEquals(90, pd2.writing.minutes)
        val find = pd2.questions(0, 0)
        assertTrue(find.questions.all { it.options.size == 3 })
        // Six word lists for eight ads: two ads are left over, and no ad is used twice.
        val ads = pd2.questions(0, 1)
        assertEquals(8, ads.texts.size)
        assertEquals(6, ads.questions.size)
        assertEquals(6, ads.questions.map { it.answer }.toSet().size)
        assertTrue(ads.questions.all { it.options == ads.texts.map { t -> t.id } })
        // Each ad has two gaps, and its list two words.
        ads.questions.forEach { q ->
            assertEquals(q.danish, 2, ads.texts[q.answer].danish.split("___").size - 1)
            assertEquals(q.danish, 2, q.danish.substringAfter(": ").split(" · ").size)
        }
        val words = pd2.gaps(1, 0)
        assertEquals(13, words.bank.size)
        assertEquals(8, words.questions.size)
        assertEquals(8, words.questions.map { it.answer }.toSet().size)
        val sentences = pd2.gaps(1, 1)
        assertEquals(6, sentences.bank.size)
        assertEquals(5, sentences.questions.map { it.answer }.toSet().size)
        val people = pd2.questions(1, 2)
        assertEquals(7, people.texts.size)
        assertEquals(5, people.questions.map { it.answer }.toSet().size)
        val (part1, part2) = pd2.writing.slots
        assertEquals(2, part1.choices.size)
        assertEquals(100, part2.choices.single().minWords)
    }

    @Test
    fun theSheetCountsRightAnswers() {
        val r1 = pd3.reading[0].sheet()
        val r2 = pd3.reading[1].sheet()
        assertEquals("t0:0", r1.first().key)
        assertEquals(listOf("t0:0", "t1:0", "t2:0"), listOf(r2[0].key, r2[3].key, r2[8].key))
        var sheet = ExamSheet()
        assertEquals(15, sheet.unanswered(r1))
        assertNull(sheet.picked("t0:0"))
        sheet = sheet.pick("t0:0", r1[0].question.answer).pick("t0:1", (r1[1].question.answer + 1) % 8)
        assertEquals(r1[0].question.answer, sheet.picked("t0:0"))
        assertTrue(sheet.isRight(r1[0]))
        assertFalse(sheet.isRight(r1[1]))
        assertEquals(1, sheet.score(r1))
        assertEquals(13, sheet.unanswered(r1))
        val all = r2.fold(ExamSheet()) { s, q -> s.pick(q.key, q.question.answer) }
        assertEquals(16, all.score(r2))
        assertEquals("pd2:1", scoreKey(ExamLevel.PD2, 1))
    }

    @Test
    fun clockWordsAndTimes() {
        assertEquals("25:00", clockText(25 * 60))
        assertEquals("0:09", clockText(9))
        assertEquals("2:30:00", clockText(150 * 60))
        assertEquals("1:05:09", clockText(3909))
        assertEquals("0:00", clockText(-5))
        assertEquals(0, wordCount("   "))
        assertEquals(5, wordCount("Hej Karin! Tak for  invitationen – ."))
        assertEquals("C", letter(2))
        assertEquals(listOf("25 хв", "60 хв", "65 хв", "1,5 год", "2 год", "2,5 год"), listOf(25, 60, 65, 90, 120, 150).map { minutesText(it) })
    }

    @Test
    fun gradingQuotesTheTaskAndTheText() {
        val (a, b) = pd3.writing.slots[1].choices
        val msg = gradeMessages(ExamLevel.PD3, a, "Diagrammet viser, at 45 % kører bil.").single()
        assertEquals(Role.USER, msg.role)
        assertTrue(msg.content.contains("Prøve i Dansk 3 (рівень B1–B2)"))
        assertTrue(msg.content.contains("12, 10, 7, 4, 02, 00, −3"))
        assertTrue(msg.content.contains("Bil 45 %"))
        assertTrue(msg.content.contains("Мінімум 200 слів; у тексті кандидата 6 слів."))
        assertTrue(msg.content.endsWith("Текст кандидата:\nDiagrammet viser, at 45 % kører bil."))
        assertTrue(gradeMessages(ExamLevel.PD3, b, "Jeg er enig.").single().content.contains("«Mobiltelefoner bør være forbudt i skolen.»"))
        val email = gradeMessages(ExamLevel.PD2, pd2.writing.slots[0].choices[0], "Hej Karin").single().content
        assertTrue(email.contains("Prøve i Dansk 2 (рівень A2–B1)"))
        assertFalse(email.contains("Мінімум"))
        assertFalse(email.contains("Дані діаграми"))
    }

    @Test
    fun aBrokenExamFileIsAnError() {
        val files = ContentFiles.ALL.associateWith { TestContent.read(it) }
        assertThrows(JsonException::class.java) {
            ContentParser.parse { if (it == ContentFiles.EXAM) """{"pd2":{"title":"x"}}""" else files.getValue(it) }
        }
    }
}
