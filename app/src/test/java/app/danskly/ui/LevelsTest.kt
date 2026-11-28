package app.danskly.ui

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import app.danskly.core.model.LearningGoal
import app.danskly.core.model.Level
import app.danskly.core.navigation.Route
import app.danskly.support.UiTest
import app.danskly.support.testGraph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** First start asks for a goal and a level; words, tests and exercises follow the level. */
class OnboardingTest : UiTest() {

    private val settings get() = graph.repository.progress.value.settings

    @Test
    fun firstStartAsksForGoalThenLevel() {
        launch(g = testGraph(onboarded = false))
        assertTrue(exists("Крок 1 з 2"))
        assertTrue(exists("Для чого ти вчиш данську?"))
        text("Далі").assertIsNotEnabled()
        clickTag("choice:Робота")
        text("Далі").assertIsEnabled()
        click("Далі")
        assertTrue(exists("Крок 2 з 2"))
        text("Почати").assertIsNotEnabled()
        click("Назад")
        assertTrue(exists("Крок 1 з 2"))
        click("Далі")
        clickTag("choice:Рівень 1 · A1–A2 · Початківець")
        click("Почати")
        assertTrue(settings.onboarded)
        assertEquals(LearningGoal.WORK, settings.goal)
        assertEquals(Level.BEGINNER, settings.level)
        tag("my-level").assertExists()
        assertTrue(exists("💼 Робота · Рівень 1 · A1–A2"))
    }

    @Test
    fun shownOnlyOnce() {
        launch()
        assertFalse(exists("Для чого ти вчиш данську?"))
        assertTrue(exists("Рівень 2 · A2–B1"))
    }
}

class LevelsScreensTest : UiTest() {

    private val settings get() = graph.repository.progress.value.settings

    @Test
    fun homeLineOpensSettingsWhereLevelAndGoalChange() {
        launch()
        clickTag("my-level")
        assertEquals(Route.Settings, graph.navigator.current)
        click("3 · B2+")
        assertEquals(Level.ADVANCED, settings.level)
        assertTrue(exists(Level.ADVANCED.description))
        click("Подорожі й відпочинок")
        assertEquals(LearningGoal.TRAVEL, settings.goal)
    }

    @Test
    fun wordsScreenRecommendsTopicsForTheGoal() {
        val g = testGraph().apply { repository.setGoal(LearningGoal.TRAVEL) }
        launch(Route.Topics, g)
        assertTrue(exists("Для тебе · ✈️ Подорожі й відпочинок"))
    }

    @Test
    fun topicListFiltersByLevel() {
        launch(Route.Topic("Подорожі"))
        val all = graph.repository.wordsIn("Подорожі")
        val mine = graph.repository.atLevel(all, Level.INTERMEDIATE)
        assertTrue(exists("${mine.size} слів", substring = true))
        clickTag("level:all")
        assertTrue(exists("${all.size} слів · вивчено 0"))
        Level.entries.filter { graph.repository.atLevel(all, it).isNotEmpty() }.forEach { l ->
            clickTag("level:${l.number}")
            assertTrue(exists("${graph.repository.atLevel(all, l).size} слів · вивчено 0"))
        }
    }

    @Test
    fun quizCanChooseALevel() {
        launch(Route.Quiz("Подорожі"))
        assertTrue(exists("Рівень"))
        clickTag("level:all")
        assertTrue(exists("Подорожі · ${graph.repository.wordsIn("Подорожі").size} слів"))
    }
}
