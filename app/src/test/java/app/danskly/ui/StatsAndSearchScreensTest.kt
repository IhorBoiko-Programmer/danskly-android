package app.danskly.ui

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import app.danskly.core.learning.LearningRepository
import app.danskly.core.learning.finishDay
import app.danskly.core.navigation.Route
import app.danskly.feature.words.SEARCH_HELP
import app.danskly.support.UiTest
import app.danskly.support.testGraph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsAndSearchScreensTest : UiTest() {

    private fun hasTag(tag: String) = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun searchFindsFormsAndOpensTheWord() {
        launch(Route.Topics)
        clickTag("search-bar")
        assertEquals(Route.Search, graph.navigator.current)
        assertTrue(exists(SEARCH_HELP))
        tag("search-field").performTextInput("bøger")
        assertTrue(hasTag("word:bog"))
        clickTag("word:bog")
        assertEquals(Route.WordDetails("bog"), graph.navigator.current)
    }

    @Test
    fun nothingFoundOffersToAddTheWord() {
        launch(Route.Search)
        tag("search-field").performTextInput("qqqzz")
        assertTrue(exists("Нічого не знайдено", substring = true))
        click("Додати своє слово")
        assertEquals(Route.AddWord(null), graph.navigator.current)
    }

    @Test
    fun searchFindsUkrainianToo() {
        launch(Route.Search)
        tag("search-field").performTextInput("ка")
        tag("search-field").performTextReplacement("книга")
        assertTrue(hasTag("word:bog"))
    }

    @Test
    fun freshLearner() {
        launch()
        clickTag("tab:Прогрес")
        assertEquals(Route.Stats, graph.navigator.current)
        // Nothing done yet: one message and a way to start, no zeros.
        assertTrue(exists("Тут з’явиться твій прогрес"))
        assertFalse(exists("Разом 0 дій", substring = true))
        click("Почати заняття")
        assertEquals(Route.Today, graph.navigator.current)
    }

    @Test
    fun theFirstAnswerShowsTheWholePage() {
        val g = testGraph()
        g.repository.recordQuizAnswer(true)
        launch(Route.Stats, g)
        assertTrue(exists("Поки що важких слів немає", substring = true))
        assertTrue(exists("Разом 0 дій", substring = true))
    }

    @Test
    fun weekHardWordsAndQuizResults() {
        val g = testGraph()
        val repo = g.repository
        val bog = repo.findWord("bog")!!
        repo.grade(bog, false)
        repo.finishDay()
        repo.recordQuizAnswer(true)
        repo.recordQuizAnswer(false)
        launch(Route.Stats, g)
        assertTrue(exists("50%"))
        assertTrue(exists("мету дня виконано 1 з 7 днів", substring = true))
        assertTrue(exists("книга · помилок: 1"))
        click("Повторити важкі слова (1)")
        assertEquals(Route.Cards(LearningRepository.HARD_WORDS), graph.navigator.current)
        graph.navigator.back()
        compose.waitForIdle()
        click("en bog")
        assertEquals(Route.WordDetails("bog"), graph.navigator.current)
    }
}
