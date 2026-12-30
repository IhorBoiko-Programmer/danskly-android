package app.danskly.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import app.danskly.core.exam.CitizenExam
import app.danskly.core.model.CitizenQuestion
import app.danskly.core.navigation.Route
import app.danskly.feature.words.plural
import app.danskly.support.UiTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CitizenScreenTest : UiTest() {

    private val citizen get() = graph.repository.content.citizen

    /** The practice question on screen. */
    private fun shown(topic: String): CitizenQuestion = citizen.questions.first { it.topic == topic && exists(it.danish) }

    /** The mock test's question number [i] (from 0), read from the page. */
    private fun mockQuestion(i: Int): CitizenQuestion {
        val prefix = "${i + 1}. "
        val text = compose.onAllNodes(hasText(prefix, substring = true)).fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.Text].joinToString("") }
            .first { it.startsWith(prefix) }
        return citizen.questions.first { prefix + it.danish == text }
    }

    /** The test's clock ticks with delay(), so taps move time by hand. */
    private fun tap(tag: String) {
        tag(tag).performSemanticsAction(SemanticsActions.OnClick)
        compose.mainClock.advanceTimeBy(50)
    }

    private fun press(value: String) {
        text(value).performSemanticsAction(SemanticsActions.OnClick)
        compose.mainClock.advanceTimeBy(50)
    }

    private fun startMock() {
        launch(Route.CitizenTest(null))
        compose.mainClock.autoAdvance = false
        // As in the PD exam tests: scroll there and let the scroll settle before tapping.
        text("Почати · 30 хв").scrollIfPossible()
        compose.mainClock.advanceTimeBy(500)
        text("Почати · 30 хв").performClick()
        compose.mainClock.advanceTimeBy(100)
    }

    @Test
    fun opensFromExercisesWithTopics() {
        launch(Route.Exercises)
        click("Тест про Данію")
        assertEquals(Route.Citizen, graph.navigator.current)
        assertTrue(exists("треба правильних"))
        assertFalse(has("citizen-best"))
        citizen.topics.forEach { t -> assertTrue(exists("${t.danish} · ${plural(citizen.questions.count { it.topic == t.key }, "питання", "питання", "питань")}")) }
        click("Історія")
        assertEquals(Route.CitizenTest("history"), graph.navigator.current)
        assertEquals("Історія", titleOf(Route.CitizenTest("history"), graph))
        assertEquals("Пробний тест", titleOf(Route.CitizenTest(null), graph))
        assertEquals("Тест про Данію", titleOf(Route.Citizen, graph))
        graph.navigator.back()
        compose.waitForIdle()
        click("Пробний тест · 30 хв")
        assertEquals(Route.CitizenTest(null), graph.navigator.current)
    }

    @Test
    fun practiceATopic() {
        launch(Route.CitizenTest("culture"))
        repeat(CitizenExam.PRACTICE) { i ->
            assertTrue(exists("${i + 1} з ${CitizenExam.PRACTICE}"))
            val q = shown("culture")
            assertTrue(exists(q.ukrainian))
            if (i < 8) {
                clickTag("option:${q.options[q.answer].danish}")
                assertTrue(exists("✓ " + q.why))
            } else {
                clickTag("option:${q.options[(q.answer + 1) % q.options.size].danish}")
                assertTrue(exists("✗ Правильно: ${q.options[q.answer].danish} — ${q.options[q.answer].ukrainian}.", substring = true))
            }
            assertTrue(has("citizen-why"))
            click(if (i < CitizenExam.PRACTICE - 1) "Далі ›" else "Підсумок ›")
        }
        assertTrue(exists("8 з 10"))
        assertTrue(exists("Чудово, цю тему ти знаєш!"))
        click("Ще раз")
        repeat(CitizenExam.PRACTICE) { i ->
            val q = shown("culture")
            clickTag("option:${q.options[(q.answer + 1) % q.options.size].danish}")
            click(if (i < CitizenExam.PRACTICE - 1) "Далі ›" else "Підсумок ›")
        }
        assertTrue(exists("0 з 10"))
        assertTrue(exists("Повтори пояснення й спробуй ще раз."))
    }

    @Test
    fun anUnknownTopicStillWorks() {
        launch(Route.CitizenTest("nothing"))
        assertTrue(exists("0 з 0"))
        assertEquals("Пробний тест", titleOf(Route.CitizenTest("nothing"), graph))
    }

    @Test
    fun aPassedMockTest() {
        startMock()
        assertTrue(has("exam-clock"))
        assertTrue(exists("0 з 25 відповідей"))
        val first = mockQuestion(0)
        assertFalse(exists(first.ukrainian))
        // A pick can be changed before handing in.
        tap("cq:0:${first.options[(first.answer + 1) % first.options.size].danish}")
        repeat(CitizenExam.QUESTIONS) { i -> tap("cq:$i:${mockQuestion(i).let { it.options[it.answer].danish }}") }
        press("Здати роботу")
        compose.mainClock.advanceTimeBy(3_500)
        assertTrue(exists("25 з 25"))
        assertTrue(exists("Складено! Потрібно щонайменше 20 правильних."))
        assertTrue(exists(first.ukrainian))
        assertFalse(has("exam-clock"))
        assertEquals(25, graph.repository.progress.value.examBest[CitizenExam.SCORE_KEY])
        // The clock has stopped, so the usual taps work again.
        compose.mainClock.autoAdvance = true
        click("Ще раз")
        assertTrue(exists("Почати · 30 хв"))
        graph.navigator.replace(Route.Citizen)
        compose.waitForIdle()
        assertTrue(exists("Найкращий результат: 25 з 25 · складено ✓"))
    }

    @Test
    fun theTimeRunsOut() {
        startMock()
        val q = mockQuestion(0)
        tap("cq:0:${q.options[(q.answer + 1) % q.options.size].danish}")
        compose.mainClock.advanceTimeBy(CitizenExam.MINUTES * 60_000L + 3_500)
        assertTrue(exists("Час вийшов, роботу здано автоматично."))
        assertTrue(exists("0 з 25"))
        assertTrue(exists("Поки не складено", substring = true))
        compose.mainClock.autoAdvance = true
        graph.navigator.replace(Route.Citizen)
        compose.waitForIdle()
        assertTrue(exists("Найкращий результат: 0 з 25"))
    }
}
