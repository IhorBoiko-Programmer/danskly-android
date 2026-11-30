package app.danskly.ui

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import app.danskly.core.exercise.DanishNumbers
import app.danskly.core.navigation.Route
import app.danskly.support.UiTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NumbersScreenTest : UiTest() {

    /** The number just said, worked back from its words (the game only ever says them aloud). */
    private fun heardNumber(): Int {
        val words = speaker.last!!
        return (0..DanishNumbers.MAX).first { DanishNumbers.words(it) == words }
    }

    @Test
    fun opensFromExercisesAndSaysTheFirstNumber() {
        launch(Route.Exercises)
        click("Числа на слух")
        assertEquals(Route.Numbers, graph.navigator.current)
        assertTrue(speaker.spoken.isNotEmpty())
        text("Перевірити").assertIsNotEnabled()
        assertTrue(exists("1 з 10", substring = true))
    }

    @Test
    fun aRoundOfTenWithRightAndWrongAnswers() {
        launch(Route.Numbers)
        clickTag("kind:NUMBER")
        repeat(10) { i ->
            val n = heardNumber()
            if (i < 8) {
                tag("number-answer").performTextInput("$n")
                click("Перевірити")
                assertTrue(exists("✓ Правильно!"))
            } else {
                tag("number-answer").performTextInput("${n + 1}")
                tag("number-answer").performImeAction()
                assertTrue(exists("✗ Правильно: $n"))
                assertTrue(exists(DanishNumbers.words(n)))
            }
            click(if (i == 9) "Подивитися результат" else "Далі")
        }
        assertTrue(exists("Результат: 8 з 10"))
        assertTrue(exists("Чудово! Данські числа тобі вже не страшні."))
        assertEquals(10, graph.repository.progress.value.history.values.sumOf { it.actions })
        val said = speaker.spoken.size
        click("Ще раз")
        assertTrue(exists("1 з 10 · Числа", substring = true))
        assertEquals(said + 1, speaker.spoken.size)
    }

    @Test
    fun aWeakRoundSuggestsListeningSlowly() {
        launch(Route.Numbers)
        clickTag("kind:YEAR")
        repeat(10) { i ->
            tag("number-answer").performTextInput("1")
            click("Перевірити")
            click(if (i == 9) "Подивитися результат" else "Далі")
        }
        assertTrue(exists("Результат: 0 з 10"))
        assertTrue(exists("Тренуйся ще", substring = true))
    }

    @Test
    fun everyKindCanBeChosenAndSlowPlaybackWorks() {
        launch(Route.Numbers)
        for (kind in app.danskly.core.exercise.NumberKind.entries) {
            clickTag("kind:${kind.name}")
            assertTrue(exists(kind.hint))
        }
        clickTag("kind:all")
        val said = speaker.spoken.size
        compose.onNode(androidx.compose.ui.test.hasContentDescription("Повільно:", substring = true)).performClick()
        compose.waitForIdle()
        assertEquals(true, speaker.spoken.drop(said).lastOrNull()?.second)
    }

    @Test
    fun aPerfectRoundIsGreen() {
        launch(Route.Numbers)
        clickTag("kind:NUMBER")
        repeat(10) { i ->
            tag("number-answer").performTextInput("${heardNumber()}")
            click("Перевірити")
            click(if (i == 9) "Подивитися результат" else "Далі")
        }
        assertTrue(exists("Результат: 10 з 10"))
    }
}
