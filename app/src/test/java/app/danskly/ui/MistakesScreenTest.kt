package app.danskly.ui

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performTextInput
import app.danskly.core.exercise.ChoiceQuestion
import app.danskly.core.exercise.ExerciseType
import app.danskly.core.exercise.TypingQuestion
import app.danskly.core.navigation.Route
import app.danskly.core.time.FixedClock
import app.danskly.support.UiTest
import app.danskly.support.testGraph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MistakesScreenTest : UiTest() {

    private val clock = FixedClock(20_000 * FixedClock.DAY_MILLIS)
    private val gap = ChoiceQuestion("Встав слово", "Hun ___ tre sprog.", "Вона знає три мови.", listOf("kan", "ved", "kender", "véd"), "kan", "Hun kan tre sprog.")
    private val dictation = TypingQuestion("Диктант", "Послухай і запиши", null, listOf("Jeg bor her."), speak = "Jeg bor her.", audio = "Jeg bor her.")

    private fun hasNode(tag: String) = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun emptyAtFirst() {
        launch(Route.Exercises)
        assertTrue(exists("Тут збираються неправильні відповіді"))
        click("Мої помилки")
        assertEquals(Route.Mistakes, graph.navigator.current)
        assertTrue(exists("Поки що помилок немає 🎉"))
    }

    @Test
    fun aWrongAnswerInAnExerciseIsKept() {
        launch(Route.Exercise(ExerciseType.GAP))
        var tries = 0
        while (graph.repository.progress.value.mistakeLog.isEmpty() && tries++ < 10) {
            // The first option is often wrong; keep going until one is.
            val first = compose.onAllNodes(tagStartsWith("option:")).fetchSemanticsNodes().first()
            clickTag(first.config[androidx.compose.ui.semantics.SemanticsProperties.TestTag])
            click(if (tries == 10) "Результат" else "Далі")
        }
        val kept = graph.repository.progress.value.mistakeLog.single().question
        assertEquals("Встав слово", kept.tag)
    }

    @Test
    fun keptMistakesComeBackAndMoveOn() {
        val g = testGraph(clock = clock)
        g.repository.recordMistake(gap)
        g.repository.recordMistake(dictation)
        launch(Route.Exercises, g)
        assertTrue(exists("На сьогодні: 0 · усього: 2"))
        click("Мої помилки")
        text("На сьогодні все повторено ✓").assertIsNotEnabled()
        // The dictation is listed by its task, not by the sentence it asks for.
        assertTrue(exists("Послухай і запиши"))
        assertTrue(exists("Встав слово · через 1 дн. · ○○○"))

        click("Повторити всі зараз (2)")
        clickTag("option:kan")
        assertTrue(exists("Правильно!"))
        click("Далі")
        tag("answer-field").performTextInput("Vi spiser nu.")
        click("Перевірити")
        assertTrue(exists("Не зовсім."))
        click("Результат")
        assertTrue(exists("1/2"))
        // Going over mistakes is not «Вправа дня».
        assertFalse(app.danskly.core.model.DailyTask.EXERCISE in g.repository.todayLog().done)
        click("До списку")
        // Back to the list: the right one moved on, the wrong one starts again.
        assertTrue(exists("Встав слово · через 3 дн. · ●○○"))
        assertTrue(exists("Диктант · через 1 дн. · ○○○"))
    }

    @Test
    fun todaysMistakesAndASingleOne() {
        val g = testGraph(clock = clock)
        g.repository.recordMistake(gap)
        clock.advanceDays(1)
        launch(Route.Mistakes, g)
        assertTrue(exists("Встав слово · сьогодні · ○○○"))
        click("Повторити на сьогодні (1)")
        assertTrue(exists("1 з 1 · Встав слово"))
        clickTag("option:ved")
        click("Результат")
        click("До списку")
        // A wrong answer: tomorrow again. Tapping the row practises just that question.
        click("Hun ___ tre sprog.")
        assertTrue(exists("1 з 1 · Встав слово"))
    }

    @Test
    fun todayShowsMistakesThatAreDue() {
        val g = testGraph(clock = clock)
        g.repository.recordMistake(gap)
        clock.advanceDays(1)
        launch(Route.Today, g)
        assertTrue(exists("Сьогодні повертається: 1"))
        click("Мої помилки")
        assertEquals(Route.Mistakes, graph.navigator.current)
    }

    @Test
    fun aWrongAnswerInATopicTestIsKept() {
        launch(Route.Quiz("Подорожі"))
        click("Почати тест")
        var tries = 0
        while (graph.repository.progress.value.mistakeLog.isEmpty() && tries++ < 20) {
            val first = compose.onAllNodes(tagStartsWith("option:")).fetchSemanticsNodes().first()
            clickTag(first.config[androidx.compose.ui.semantics.SemanticsProperties.TestTag])
            click(if (hasNode("quiz-counter") && exists("Результат")) "Результат" else "Далі")
        }
        assertEquals("Тест теми", graph.repository.progress.value.mistakeLog.first().question.tag)
    }
}
