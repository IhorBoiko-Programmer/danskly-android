package app.danskly.ui

import androidx.compose.ui.test.performClick
import app.danskly.support.UiTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The welcome screen greets the learner on a fresh start and then opens the app. */
class IntroTest : UiTest() {

    @Test
    fun greetsAndThenOpensHome() {
        compose.mainClock.autoAdvance = false
        launch(intro = true)
        compose.mainClock.advanceTimeBy(900)
        assertTrue(exists("Velkommen! 🇩🇰"))
        assertTrue(exists("Ласкаво просимо до Danskly"))
        assertFalse(exists("Сьогодні"))
        compose.mainClock.advanceTimeBy(3_000)
        assertTrue(exists("Сьогодні"))
        assertFalse(exists("Velkommen! 🇩🇰"))
    }

    @Test
    fun tapSkipsIt() {
        compose.mainClock.autoAdvance = false
        launch(intro = true)
        compose.mainClock.advanceTimeBy(100)
        tag("intro").assertExists()
        tag("intro").performClick()
        compose.mainClock.advanceTimeBy(1_000)
        assertTrue(exists("Сьогодні"))
    }

    @Test
    fun notShownWhenNotAsked() {
        launch()
        assertFalse(exists("Velkommen! 🇩🇰"))
        assertTrue(exists("Сьогодні"))
    }
}
