package app.danskly.ui

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import app.danskly.core.ai.AiErrorKind
import app.danskly.core.exam.ExamPart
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

    private val exam get() = graph.repository.content.mockExam!!

    private fun has(tag: String) = compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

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
    fun theExamPageOpensEveryPart() {
        launch(Route.Exam)
        assertTrue(exists("Пробний іспит"))
        click("Читання 1")
        assertEquals(Route.MockExam(ExamPart.READING1), graph.navigator.current)
        assertTrue(exists("Почати · 25 хв"))
        graph.navigator.back()
        compose.waitForIdle()
        click("Читання 2")
        assertEquals(Route.MockExam(ExamPart.READING2), graph.navigator.current)
        assertTrue(exists("Почати · 65 хв"))
        graph.navigator.back()
        compose.waitForIdle()
        click("Письмо")
        assertEquals(Route.MockExam(ExamPart.WRITING), graph.navigator.current)
        assertTrue(exists("Почати · 2,5 год"))
    }

    @Test
    fun readingOneAllRight() {
        start(Route.MockExam(ExamPart.READING1), "Почати · 25 хв")
        assertTrue(exists("⏱ 25:00"))
        assertTrue(exists("відповіді: 0 з 15"))
        assertTrue(exists("A · Genbrugsstationen"))
        assertFalse(exists(exam.texts.first().ukrainian))
        exam.findQuestions.forEachIndexed { i, q -> tap("opt:find:$i:${q.answer}") }
        assertTrue(exists("відповіді: 15 з 15"))
        handIn()
        assertTrue(exists("Результат: 15 з 15 (100 %)"))
        assertTrue(has("exam-result") && has("exam-result-end"))
        assertFalse(exists("⏰ Час вийшов — роботу здано автоматично."))
        // After handing in: translations and the right answers.
        assertTrue(exists(exam.texts.first().ukrainian))
        assertTrue(exists(exam.findQuestions.first().ukrainian))
        assertTrue(exists("✓ C"))
        assertEquals(1, graph.repository.progress.value.history.values.sum())
        // Options can no longer be changed.
        tag("opt:find:0:0").assertIsNotEnabled()
        // The clock has stopped, so the usual taps work again.
        compose.mainClock.autoAdvance = true
        click("Ще раз")
        assertTrue(compose.onRoot(useUnmergedTree = true).printToString(), exists("Почати · 25 хв"))
    }

    @Test
    fun readingOneIsHandedInWhenTimeRunsOut() {
        start(Route.MockExam(ExamPart.READING1), "Почати · 25 хв")
        val wrong = (exam.findQuestions.first().answer + 1) % exam.texts.size
        tap("opt:find:0:$wrong")
        compose.mainClock.advanceTimeBy(61_000)
        assertTrue(exists("⏱ 23:59"))
        compose.mainClock.advanceTimeBy(24 * 60_000L + 3_500)
        assertTrue(exists("⏰ Час вийшов — роботу здано автоматично."))
        assertTrue(exists("Результат: 0 з 15 (0 %)"))
        assertTrue(exists("✗ ${exam.texts[wrong].id}"))
        assertFalse(has("exam-clock"))
    }

    @Test
    fun readingTwoWithParagraphsAndWords() {
        start(Route.MockExam(ExamPart.READING2), "Почати · 65 хв")
        assertTrue(exists("⏱ 1:05:00"))
        assertTrue(exists("Opgave 2 · Manglende afsnit"))
        exam.articleQuestions.forEachIndexed { i, q -> tap("opt:mc:$i:${q.answer}") }
        // A picked paragraph is shown in its gap.
        val first = exam.paragraphs.gaps.first().answer
        assertEquals(1, count("${('A' + first)}. ${exam.paragraphOptions[first].danish}"))
        assertEquals(0, count(exam.paragraphOptions[first].danish))
        exam.paragraphs.gaps.forEachIndexed { i, q -> tap("opt:par:$i:${q.answer}") }
        assertEquals(1, count(exam.paragraphOptions[first].danish))
        // The words show up in the text; the last gap is left empty.
        exam.words.gaps.dropLast(1).forEachIndexed { i, q -> tap("opt:gap:$i:${q.answer}") }
        assertTrue(exists("(1) fordi", substring = true))
        assertTrue(exists("(8) ______", substring = true))
        assertTrue(exists("відповіді: 15 з 16"))
        handIn()
        assertTrue(exists("Результат: 15 з 16 (93 %)"))
        assertTrue(exists(exam.article.ukrainian))
        assertTrue(exists(exam.paragraphs.ukrainian))
        assertTrue(exists(exam.words.ukrainian))
        assertTrue(exists(exam.paragraphOptions.first().ukrainian))
        assertTrue(exists(exam.articleQuestions.first().ukrainian))
        assertTrue(exists("✓ nemt"))
    }

    @Test
    fun writingIsGradedByTheAi() {
        start(Route.MockExam(ExamPart.WRITING), "Почати · 2,5 год")
        assertTrue(exists("⏱ 2:30:00"))
        assertTrue(exists("на обидві частини"))
        tag("grade:email").assertIsNotEnabled()
        type("exam-email", "Hej Karin! Tak for invitationen.")
        assertTrue(exists("5 слів"))
        tap("grade:email")
        assertTrue(has("feedback:email"))
        assertTrue(ai.requests.last().single().content.endsWith("Текст кандидата:\nHej Karin! Tak for invitationen."))
        assertTrue(exists("✨ Оцінити ще раз"))
        assertTrue(has("report"))
        assertEquals(1, graph.repository.progress.value.history.values.sum())

        // Task A by default, with its chart; task B has statements.
        assertTrue(has("chart"))
        assertTrue(exists("0 слів · мінімум 200"))
        tap("task:B")
        assertFalse(has("chart"))
        assertTrue(exists("1. «${exam.taskB.statements.first().danish}»"))
        assertTrue(exists("● Opgave B · udsagn"))
        type("exam-essay", "Jeg synes, at børn skal lege mere udenfor.")
        assertTrue(exists("8 слів · мінімум 200"))
        tap("grade:essay")
        assertTrue(has("feedback:essay"))
        assertTrue(ai.requests.last().single().content.contains("Твердження:"))
        // Another task starts without the old feedback.
        tap("task:A")
        assertFalse(has("feedback:essay"))
        assertTrue(has("feedback:email"))
    }

    @Test
    fun theExaminerReadsThenAnErrorCanBeRetried() {
        val fake = FakeAiClient.smart().apply { gate = CompletableDeferred() }
        start(Route.MockExam(ExamPart.WRITING), "Почати · 2,5 год", testGraph(ai = fake))
        type("exam-email", "Hej Karin.")
        tap("grade:email")
        assertTrue(exists("Екзаменатор читає"))
        tag("grade:email").assertIsNotEnabled()
        fake.error = AiErrorKind.UNAVAILABLE
        fake.gate!!.complete(Unit)
        compose.mainClock.advanceTimeBy(100)
        assertTrue(exists(AiErrorKind.UNAVAILABLE.message))
        assertFalse(has("feedback:email"))
        assertEquals(0, graph.repository.progress.value.history.values.sum())
        fake.error = null
        tag("grade:email").assertIsEnabled()
        tap("grade:email")
        assertFalse(exists(AiErrorKind.UNAVAILABLE.message))
        assertTrue(has("feedback:email"))
    }

    @Test
    fun writingWithoutAServer() {
        start(Route.MockExam(ExamPart.WRITING), "Почати · 2,5 год", testGraph(serverUrl = ""))
        assertTrue(exists("Щоб отримати оцінку від ШІ, вкажи сервер ШІ в Налаштуваннях."))
        type("exam-email", "Hej Karin.")
        tag("grade:email").assertIsNotEnabled()
    }

    private companion object {
        const val SCROLL_MS = 1_000L
    }
}
