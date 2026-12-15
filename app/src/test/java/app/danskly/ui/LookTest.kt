package app.danskly.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import app.danskly.core.learning.LearningRepository
import app.danskly.core.learning.finishDay
import app.danskly.core.model.AccentColor
import app.danskly.core.model.ThemeMode
import app.danskly.core.navigation.Route
import app.danskly.core.time.FixedClock
import app.danskly.support.UiTest
import app.danskly.support.testGraph
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The look: theme, accent colour, haptics, text size, the goal ring, holidays, empty screens and flip cards. */
class LookTest : UiTest() {


    private val settings get() = graph.repository.progress.value.settings

    private fun lightStatusBar(): Boolean {
        val activity = (compose as androidx.compose.ui.test.junit4.AndroidComposeTestRule<*, *>).activity as android.app.Activity
        return androidx.core.view.WindowCompat.getInsetsController(activity.window, activity.window.decorView).isAppearanceLightStatusBars
    }

    @Test
    fun themeAndAccentAreChosenInSettings() {
        launch(Route.Settings, dark = null)
        // Dark by default; the phone's setting is no longer an option.
        assertEquals(ThemeMode.DARK, settings.theme)
        assertFalse(exists("Як у телефоні"))
        assertTrue(exists("Колір акценту: червоний"))
        clickTag("accent:BLUE")
        assertEquals(AccentColor.BLUE, settings.accent)
        assertTrue(exists("Колір акценту: синій"))
        click("Світла")
        assertEquals(ThemeMode.LIGHT, settings.theme)
        // Dark clock and battery icons on the light look.
        assertTrue(lightStatusBar())
        clickTag("accent:PURPLE")
        assertEquals(AccentColor.PURPLE, settings.accent)
        click("Темна")
        assertEquals(ThemeMode.DARK, settings.theme)
        assertFalse(lightStatusBar())
    }

    @Test
    fun hapticsCanBeTurnedOff() {
        launch(Route.Settings)
        assertTrue(settings.haptics)
        click("Вібрація при натисканні")
        assertFalse(settings.haptics)
        // Buttons still work, just without the buzz.
        click("Перевірити голос")
        assertTrue(speaker.spoken.isNotEmpty())
        click("Вібрація при натисканні")
        assertTrue(settings.haptics)
    }

    @Test
    fun readingTextSize() {
        launch(Route.Reading(0))
        assertTrue(exists("100%"))
        clickTag("text-bigger")
        assertTrue(exists("115%"))
        assertEquals(1.15f, settings.readingSize)
        repeat(4) { clickTag("text-bigger") }
        assertTrue(exists("150%"))
        tag("text-bigger").assertIsNotEnabled()
        repeat(5) { clickTag("text-smaller") }
        assertTrue(exists("85%"))
        tag("text-smaller").assertIsNotEnabled()
        clickTag("translate-toggle")
        assertTrue(has("reading-translation"))
    }

    @Test
    fun theGoalRingCloses() {
        launch(Route.Today)
        assertTrue(has("goal-ring"))
        assertTrue(exists("0/4"))
        graph.repository.finishDay()
        compose.waitForIdle()
        assertTrue(exists("✓"))
        assertTrue(exists("Мету дня виконано"))
    }

    @Test
    fun aDanishHolidayGreetingWithSnow() {
        val december = FixedClock(LocalDate.of(2026, 12, 2).toEpochDay() * FixedClock.DAY_MILLIS)
        launch(g = testGraph(clock = december), dark = true)
        assertTrue(has("season"))
        assertTrue(exists("Snart er det jul."))
        assertTrue(exists("Скоро Різдво."))
        assertTrue(has("snow"))
        // Snow falls on the home screen only.
        click("Граматика")
        assertFalse(has("snow"))
    }

    @Test
    fun homeSettingsButtonSitsBesideTheGreeting() {
        launch()
        // No bar over the home screen: the gear is in the greeting's row and scrolls away with the page.
        assertFalse(has("top-bar"))
        val gear = compose.onNodeWithTag("settings").fetchSemanticsNode().boundsInRoot
        val greeting = compose.onNodeWithText("! · ", substring = true).fetchSemanticsNode().boundsInRoot
        assertTrue("$gear vs $greeting", gear.top < greeting.bottom && gear.bottom > greeting.top)
        compose.onNodeWithTag("tile:ШІ-тренер").performScrollTo()
        compose.waitForIdle()
        assertTrue(compose.onNodeWithTag("settings").fetchSemanticsNode().boundsInRoot.top < gear.top)
        compose.onNodeWithTag("settings").performScrollTo()
        compose.waitForIdle()
        clickTag("settings")
        assertTrue(has("top-bar"))
    }

    @Test
    fun onlyTheHomePageHasTheSettingsGear() {
        launch()
        assertTrue(has("settings"))
        for (route in listOf(Route.Topics, Route.Exercises, Route.Stats, Route.Topic(null), Route.Grammar)) {
            graph.navigator.open(route)
            compose.waitForIdle()
            assertFalse("$route", has("settings"))
        }
        // A section of the tab bar has no bar on top; a page further in keeps «Назад».
        graph.navigator.switchTab(Route.Topics)
        compose.waitForIdle()
        assertFalse(has("top-bar"))
        graph.navigator.open(Route.Grammar)
        compose.waitForIdle()
        assertTrue(has("top-bar"))
    }

    @Test
    fun backFromATopicLandsWhereThatTopicWas() {
        launch()
        graph.navigator.switchTab(Route.Topics)
        compose.waitForIdle()
        compose.onNodeWithTag("topic:Прийменники").performScrollTo()
        val before = compose.onNodeWithTag("topic:Прийменники").fetchSemanticsNode().boundsInRoot.top
        clickTag("topic:Прийменники")
        assertEquals(Route.Topic("Прийменники"), graph.navigator.current)
        clickTag("back")
        compose.waitForIdle()
        assertEquals(before, compose.onNodeWithTag("topic:Прийменники").fetchSemanticsNode().boundsInRoot.top, 1f)
        compose.onNodeWithTag("search-bar").assertIsNotDisplayed()
        // Leaving the section forgets the place: it opens at the top next time.
        graph.navigator.switchTab(Route.Stats)
        compose.waitForIdle()
        graph.navigator.switchTab(Route.Topics)
        compose.waitForIdle()
        compose.onNodeWithTag("search-bar").assertIsDisplayed()
    }

    @Test
    fun noGreetingOnAnOrdinaryDay() {
        launch()
        assertFalse(has("season"))
        assertFalse(has("snow"))
    }

    @Test
    fun anEmptyTopicSaysWhatToDo() {
        launch(Route.Topic(LearningRepository.MY_WORDS))
        assertTrue(has("empty-state"))
        assertTrue(exists("Тут поки порожньо"))
        assertTrue(has("da:Mine ord"))
        // Nothing to learn or test yet, so no cards, test or "all words learned".
        assertFalse(exists("Картки"))
        assertFalse(has("topic-test-status"))
    }

    @Test
    fun theBackOfACardHasAnExample() {
        launch(Route.Cards("Подорожі"))
        clickTag("flip-card")
        compose.waitForIdle()
        assertTrue(has("card-example"))
    }
}
