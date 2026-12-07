package app.danskly.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import app.danskly.core.ai.AiErrorKind
import app.danskly.core.exam.ExamLevel
import app.danskly.core.exam.sheet
import app.danskly.core.model.GapTask
import app.danskly.core.model.MockExam
import app.danskly.core.model.QuestionsTask
import app.danskly.core.model.ReadingPart
import app.danskly.core.navigation.Route
import app.danskly.support.FakeAiClient
import app.danskly.support.UiTest
import app.danskly.support.testGraph
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MockExamScreenTest : UiTest() {

    private val pd3 get() = graph.repository.content.mockExams.getValue("pd3")
    private val pd2 get() = graph.repository.content.mockExams.getValue("pd2")

    private fun MockExam.questions(part: Int, task: Int) = reading[part].tasks[task] as QuestionsTask

    private fun MockExam.gaps(part: Int, task: Int) = reading[part].tasks[task] as GapTask

    /** Answers every question of a reading part, right except the keys in [wrong] (left empty). */
    private fun answer(part: ReadingPart, skip: Set<String> = emptySet()) =
        part.sheet().filter { it.key !in skip }.forEach { tap("opt:${it.key}:${it.question.answer}") }


    private fun count(value: String) = compose.onAllNodes(androidx.compose.ui.test.hasText(value)).fetchSemanticsNodes().size

    /**
     * Scrolling animates, and the clock does not move by itself here: let the scroll finish so the click lands
     * where the node now is.
     */
    private fun androidx.compose.ui.test.SemanticsNodeInteraction.scrollThere(): androidx.compose.ui.test.SemanticsNodeInteraction {
        scrollIfPossible()
        compose.mainClock.advanceTimeBy(SCROLL_MS)
        return this
    }

    /** The exam clock ticks with delay(), so these tests move time by hand. */
    private fun start(route: Route, button: String, g: app.danskly.AppGraph = testGraph()) {
        launch(route, g)
        compose.mainClock.autoAdvance = false
        text(button).scrollThere().performClick()
        compose.mainClock.advanceTimeBy(100)
    }

    private fun tap(t: String) {
        tag(t).performSemanticsAction(SemanticsActions.OnClick)
        compose.mainClock.advanceTimeBy(50)
    }

    private fun press(value: String) {
        text(value).performSemanticsAction(SemanticsActions.OnClick)
        compose.mainClock.advanceTimeBy(50)
    }

    /** Hands in; the first try earns a badge, so wait for its confetti to go away. */
    private fun handIn() {
        press("Здати роботу")
        compose.mainClock.advanceTimeBy(3_500)
    }

    private fun type(t: String, value: String) {
        tag(t).scrollThere().performTextInput(value)
        compose.mainClock.advanceTimeBy(50)
    }

    @Test
    fun bothExamsAreUnderExercises() {
        launch(Route.Exercises)
        click("Іспит PD2")
        assertEquals(Route.Exam(ExamLevel.PD2), graph.navigator.current)
        assertTrue(exists("📖 Читання 1 · 30 хв"))
        assertTrue(exists("Збірка текстів і оголошення з пропущеними словами · 30 хв"))
        assertTrue(exists("Презентація, розмова за картинкою й розмова в парі"))
        graph.navigator.back()
        compose.waitForIdle()
        click("Іспит PD3")
        assertEquals(Route.Exam(ExamLevel.PD3), graph.navigator.current)
        assertTrue(exists("Презентація теми й розмова за картинками"))
    }

    @Test
    fun theExamPageOpensEveryPart() {
        launch(Route.Exam(ExamLevel.PD3))
        assertTrue(exists("Пробний іспит"))
        click("Читання 1")
        assertEquals(Route.MockExam(ExamLevel.PD3, 0), graph.navigator.current)
        assertTrue(exists("Почати · 25 хв"))
        graph.navigator.back()
        compose.waitForIdle()
        click("Читання 2")
        assertEquals(Route.MockExam(ExamLevel.PD3, 1), graph.navigator.current)
        assertTrue(exists("Почати · 65 хв"))
        graph.navigator.back()
        compose.waitForIdle()
        click("Письмо")
        assertEquals(Route.MockExam(ExamLevel.PD3, 2), graph.navigator.current)
        assertTrue(exists("Почати · 2,5 год"))
        graph.navigator.back()
        compose.waitForIdle()
        click("Усна частина з ШІ")
        assertEquals(Route.Oral(ExamLevel.PD3), graph.navigator.current)
    }

    @Test
    fun readingOneAllRight() {
        start(Route.MockExam(ExamLevel.PD3, 0), "Почати · 25 хв")
        val booklet = pd3.questions(0, 0)
        assertTrue(exists("⏱ 25:00"))
        assertTrue(exists("відповіді: 0 з 15"))
        assertTrue(exists("A · Genbrugsstationen"))
        assertFalse(exists(booklet.texts.first().ukrainian))
        answer(pd3.reading[0])
        assertTrue(exists("відповіді: 15 з 15"))
        handIn()
        assertTrue(exists("Результат: 15 з 15 (100 %)"))
        assertTrue(has("exam-result") && has("exam-result-end"))
        assertFalse(exists("⏰ Час вийшов — роботу здано автоматично."))
        // After handing in: translations and the right answers.
        assertTrue(exists(booklet.texts.first().ukrainian))
        assertTrue(exists(booklet.questions.first().ukrainian))
        assertTrue(exists("✓ C"))
        assertEquals(15, graph.repository.progress.value.examBest["pd3:0"])
        assertEquals(1, graph.repository.progress.value.history.values.sum())
        // Options can no longer be changed.
        tag("opt:t0:0:0").assertIsNotEnabled()
        // The clock has stopped, so the usual taps work again.
        compose.mainClock.autoAdvance = true
        click("Ще раз")
        assertTrue(exists("Почати · 25 хв"))
    }

    @Test
    fun readingOneIsHandedInWhenTimeRunsOut() {
        start(Route.MockExam(ExamLevel.PD3, 0), "Почати · 25 хв")
        val booklet = pd3.questions(0, 0)
        val wrong = (booklet.questions.first().answer + 1) % booklet.texts.size
        tap("opt:t0:0:$wrong")
        compose.mainClock.advanceTimeBy(61_000)
        assertTrue(exists("⏱ 23:59"))
        compose.mainClock.advanceTimeBy(24 * 60_000L + 3_500)
        assertTrue(exists("⏰ Час вийшов — роботу здано автоматично."))
        assertTrue(exists("Результат: 0 з 15 (0 %)"))
        assertTrue(exists("✗ ${booklet.texts[wrong].id}"))
        assertFalse(has("exam-clock"))
    }

    @Test
    fun readingTwoWithParagraphsAndWords() {
        start(Route.MockExam(ExamLevel.PD3, 1), "Почати · 65 хв")
        assertTrue(exists("⏱ 1:05:00"))
        assertTrue(exists("Opgave 2 · Manglende afsnit"))
        val paragraphs = pd3.gaps(1, 1)
        // A picked paragraph is shown in its gap.
        val first = paragraphs.questions.first().answer
        assertEquals(1, count("${('A' + first)}. ${paragraphs.bank[first].danish}"))
        assertEquals(0, count(paragraphs.bank[first].danish))
        // The last word gap is left empty.
        answer(pd3.reading[1], skip = setOf("t2:7"))
        assertEquals(1, count(paragraphs.bank[first].danish))
        assertTrue(exists("(1) fordi", substring = true))
        assertTrue(exists("(8) ______", substring = true))
        assertTrue(exists("відповіді: 15 з 16"))
        handIn()
        assertTrue(exists("Результат: 15 з 16 (93 %)"))
        val article = pd3.questions(1, 0)
        assertTrue(exists(article.texts.single().ukrainian))
        assertTrue(exists(article.questions.first().ukrainian))
        assertTrue(exists(paragraphs.text.ukrainian))
        assertTrue(exists(paragraphs.bank.first().ukrainian))
        assertTrue(exists(pd3.gaps(1, 2).text.ukrainian))
        assertTrue(exists("✓ nemt"))
    }

    @Test
    fun pd2ReadingOneWithAdsAndWordLists() {
        start(Route.MockExam(ExamLevel.PD2, 0), "Почати · 30 хв")
        assertTrue(exists("⏱ 30:00"))
        assertTrue(exists("відповіді: 0 з 14"))
        // Questions with their own answers, then word lists matched to ads by letter.
        assertTrue(exists("A) Kl. 17"))
        assertTrue(exists("1. stand · overtræk"))
        answer(pd2.reading[0], skip = setOf("t1:5"))
        tap("opt:t1:5:4")
        handIn()
        assertTrue(exists("Результат: 13 з 14 (92 %)"))
        assertTrue(exists("✗ E"))
        assertTrue(exists(pd2.questions(0, 1).texts.first().ukrainian))
        assertEquals(13, graph.repository.progress.value.examBest["pd2:0"])
    }

    @Test
    fun pd2ReadingTwoWithAWordBankSentencesAndPeople() {
        start(Route.MockExam(ExamLevel.PD2, 1), "Почати · 60 хв")
        assertTrue(exists("⏱ 1:00:00"))
        val words = pd2.gaps(1, 0)
        assertTrue(exists("Ord: ${words.bank.joinToString(" · ") { it.danish }}"))
        assertTrue(exists("Hul 1"))
        answer(pd2.reading[1])
        assertTrue(exists("Tak for dit (1) lange brev", substring = true))
        handIn()
        assertTrue(exists("Результат: 18 з 18 (100 %)"))
        assertTrue(exists(words.text.ukrainian))
        assertTrue(exists(pd2.gaps(1, 1).bank.first().ukrainian))
    }

    @Test
    fun writingIsGradedByTheAi() {
        start(Route.MockExam(ExamLevel.PD3, 2), "Почати · 2,5 год")
        assertTrue(exists("⏱ 2:30:00"))
        assertTrue(exists("на всі частини"))
        tag("grade:0").assertIsNotEnabled()
        type("exam-text:0", "Hej Karin! Tak for invitationen.")
        assertTrue(exists("5 слів"))
        // Like the real exam, the task is in Danish only until the text is graded.
        assertFalse(has("task-translation"))
        tap("grade:0")
        assertTrue(has("feedback:0"))
        assertTrue(exists(pd3.writing.slots[0].choices[0].ukrainian))
        val prompt = ai.requests.last().single().content
        assertTrue(prompt.contains("Prøve i Dansk 3"))
        assertTrue(prompt.endsWith("Текст кандидата:\nHej Karin! Tak for invitationen."))
        assertTrue(exists("✨ Оцінити ще раз"))
        assertTrue(has("report"))
        assertEquals(1, graph.repository.progress.value.history.values.sum())

        // Task A by default, with its chart; task B has statements.
        val b = pd3.writing.slots[1].choices[1]
        assertTrue(has("chart"))
        assertTrue(exists("0 слів · мінімум 200"))
        tap("task:1:B")
        assertFalse(has("chart"))
        assertTrue(exists("1. «${b.statements.first().danish}»"))
        tag("task:1:B").assertIsSelected()
        type("exam-text:1", "Jeg synes, at børn skal lege mere udenfor.")
        assertTrue(exists("8 слів · мінімум 200"))
        assertFalse(exists(b.statements.first().ukrainian))
        tap("grade:1")
        assertTrue(has("feedback:1"))
        assertTrue(exists(b.statements.first().ukrainian))
        assertTrue(ai.requests.last().single().content.contains("Твердження:"))
        // Another task starts without the old feedback.
        tap("task:1:A")
        assertFalse(has("feedback:1"))
        assertTrue(has("feedback:0"))
    }

    @Test
    fun pd2WritingHasAChoiceFirstAndAnEmailOfAHundredWords() {
        start(Route.MockExam(ExamLevel.PD2, 2), "Почати · 1,5 год")
        assertTrue(exists("⏱ 1:30:00"))
        tag("task:0:A").assertIsSelected()
        assertTrue(exists("0 слів · мінімум 100"))
        // The e-mail first, then task B instead of A.
        type("exam-text:1", "Hej Jonas!")
        tap("grade:1")
        assertTrue(has("feedback:1"))
        tap("task:0:B")
        assertTrue("clock " + exists("⏱ 1:30:00"), compose.onAllNodes(androidx.compose.ui.test.isSelected()).fetchSemanticsNodes().any { it.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.TestTag) == "task:0:B" })
        assertTrue(exists("Opgave B · Mad i mit hjemland og i Danmark"))
        assertTrue(ai.requests.last().single().content.contains("Prøve i Dansk 2 (рівень A2–B1)"))
    }

    @Test
    fun theExaminerReadsThenAnErrorCanBeRetried() {
        val fake = FakeAiClient.smart().apply { gate = CompletableDeferred() }
        start(Route.MockExam(ExamLevel.PD3, 2), "Почати · 2,5 год", testGraph(ai = fake))
        type("exam-text:0", "Hej Karin.")
        tap("grade:0")
        assertTrue(exists("Екзаменатор читає"))
        tag("grade:0").assertIsNotEnabled()
        fake.error = AiErrorKind.UNAVAILABLE
        fake.gate!!.complete(Unit)
        compose.mainClock.advanceTimeBy(100)
        assertTrue(exists(AiErrorKind.UNAVAILABLE.message))
        assertFalse(has("feedback:0"))
        assertEquals(0, graph.repository.progress.value.history.values.sum())
        fake.error = null
        tag("grade:0").assertIsEnabled()
        tap("grade:0")
        assertFalse(exists(AiErrorKind.UNAVAILABLE.message))
        assertTrue(has("feedback:0"))
    }

    @Test
    fun writingWithoutAServer() {
        start(Route.MockExam(ExamLevel.PD3, 2), "Почати · 2,5 год", testGraph(serverUrl = ""))
        assertTrue(exists("Щоб отримати оцінку від ШІ, вкажи сервер ШІ в Налаштуваннях."))
        type("exam-text:0", "Hej Karin.")
        tag("grade:0").assertIsNotEnabled()
    }

    private companion object {
        const val SCROLL_MS = 1_000L
    }
}
