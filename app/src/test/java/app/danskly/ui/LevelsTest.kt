package app.danskly.ui

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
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

    private fun answerLevelQuestions(n: Int) = repeat(n) {
        compose.onAllNodesWithTag("level-option")[0].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    @Test
    fun theLevelTestFindsTheLevel() {
        launch(g = testGraph(onboarded = false))
        clickTag("choice:Робота")
        click("Далі")
        clickTag("level-test")
        assertTrue(exists("Перевіримо твій рівень"))
        assertTrue(exists("1 / 16"))
        assertTrue(has("level-prompt"))
        answerLevelQuestions(1)
        assertTrue(exists("2 / 16"))
        // Leaving midway goes back to picking by hand.
        click("Вибрати рівень самому")
        assertTrue(exists("Крок 2 з 2"))
        clickTag("level-test")
        answerLevelQuestions(16)
        assertTrue(exists("Твій рівень:", substring = true))
        assertTrue(exists("Слова"))
        assertTrue(exists("Граматика"))
        click("Вибрати рівень самому")
        assertTrue(exists("Крок 2 з 2"))
        text("Почати").assertIsEnabled()
        clickTag("level-test")
        answerLevelQuestions(16)
        clickTag("level-start")
        assertTrue(settings.onboarded)
        assertEquals(LearningGoal.WORK, settings.goal)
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
        clickTag("level:3")
        assertEquals(Level.ADVANCED, settings.level)
        assertTrue(exists(Level.ADVANCED.description))
        assertTrue(exists("✓"))
        assertTrue(has("level-note"))
        clickTag("picker:goal")
        clickTag("option:goal:Подорожі й відпочинок")
        assertEquals(LearningGoal.TRAVEL, settings.goal)
        // The list closes again and the row shows the new goal.
        assertFalse(exists("Робота"))
        assertTrue(exists("Подорожі й відпочинок"))
    }

    @Test
    fun wordsScreenRecommendsTopicsForTheGoal() {
        val g = testGraph().apply { repository.setGoal(LearningGoal.TRAVEL) }
        launch(Route.Topics, g)
        assertTrue(exists("Для тебе · ✈️ Подорожі й відпочинок"))
    }

    @Test
    fun aTopicShowsAllItsWordsWithTheirLevelsEasiestFirst() {
        launch(Route.Topic("Подорожі"))
        val words = graph.repository.wordsIn("Подорожі")
        // Every level together, easier ones first, and the count is of all of them.
        assertEquals(graph.repository.activeWords.count { it.topic == "Подорожі" }, words.size)
        assertEquals(words.sortedBy { it.level }, words)
        assertEquals(setOf(1, 2, 3), words.map { it.level }.toSet())
        assertTrue(exists("0 з ${words.size}"))
        assertFalse(exists("вивчено", substring = true))
        assertTrue(has("topic-levels"))
        assertTrue(exists("Легші слова — першими"))
        assertFalse(has("all-levels"))
        assertTrue(compose.onAllNodesWithTag("level:1").fetchSemanticsNodes().size >= 2)
    }

    @Test
    fun quizUsesEveryWordOfTheTopic() {
        launch(Route.Quiz("Подорожі"), testGraph(level = Level.ADVANCED))
        val words = graph.repository.wordsIn("Подорожі")
        assertEquals(setOf(1, 2, 3), words.map { it.level }.toSet())
        // A big topic: 20 random words, not all 49.
        assertTrue(exists("Подорожі · 20 випадкових слів теми"))
    }
}
