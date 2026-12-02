package app.danskly.ui

import androidx.compose.ui.test.hasTestTag
import app.danskly.core.learning.LearningRepository
import app.danskly.core.learning.finishDay
import app.danskly.core.navigation.Route
import app.danskly.core.time.FixedClock
import app.danskly.support.UiTest
import app.danskly.support.testGraph
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreakFreezeScreenTest : UiTest() {

    private val clock = FixedClock(20_000 * FixedClock.DAY_MILLIS)

    private fun has(tag: String) = compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    /** A learner with a week in a row behind them (and so one freeze), who then skipped [skipped] days. */
    private fun weekThenSkip(skipped: Long) = testGraph(clock = clock).also { g ->
        repeat(7) {
            g.repository.finishDay()
            clock.advanceDays(1)
        }
        clock.advanceDays(skipped)
    }

    @Test
    fun aFreezeWillSaveTheStreakAndThenSaysItDid() {
        launch(Route.Today, weekThenSkip(1))
        assertTrue(exists("🧊 Ти пропустив 1 дн. Виконай сьогодні всі завдання дня — і заморозка збереже серію."))
        assertTrue(exists(" серія 7 дн. · 🧊 1"))
        graph.repository.finishDay()
        compose.waitForIdle()
        assertTrue(exists("🧊 Заморозка врятувала твою серію! Нова — за кожні 7 днів поспіль."))
        assertTrue(exists(" серія 8 дн."))
    }

    @Test
    fun aLostStreakIsNotShown() {
        launch(Route.Today, weekThenSkip(3))
        assertFalse(has("freeze-note"))
        assertFalse(exists(" серія 7 дн.", substring = true))
        graph.navigator.back()
        compose.waitForIdle()
        assertFalse(exists(" серія 7 дн.", substring = true))
    }

    @Test
    fun statsShowFreezesAndBadges() {
        launch(Route.Stats, weekThenSkip(0))
        assertTrue(exists("🧊 Заморозки серії: 1 з ${LearningRepository.MAX_FREEZES}", substring = true))
        assertTrue(exists("Найдовша серія: 7 дн.", substring = true))
        assertTrue(exists("Нагороди · 2 з 24"))
        assertTrue(has("badge:streak7"))
        assertTrue(exists("Тиждень поспіль"))
        assertTrue(exists("7 / 30"))
        assertTrue(exists("✓ Отримано"))
    }

    @Test
    fun aNewBadgeIsCelebrated() {
        val g = testGraph(clock = clock)
        repeat(2) {
            g.repository.finishDay()
            clock.advanceDays(1)
        }
        launch(Route.Today, g)
        compose.mainClock.autoAdvance = false
        g.repository.finishDay()
        compose.mainClock.advanceTimeBy(500)
        assertTrue(exists("🏅 Нова нагорода: 🔥 3 дні поспіль"))
    }
}
