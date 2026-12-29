package app.danskly.ui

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
        assertTrue(exists("Пропущено: 1 день. Виконай сьогодні всі завдання, і заморозка збереже серію."))
        assertTrue(exists(" серія: 7 днів · заморозки: 1"))
        graph.repository.finishDay()
        compose.waitForIdle()
        assertTrue(exists("Заморозка зберегла твою серію. Нова з’являється за кожні 7 днів поспіль."))
        assertTrue(exists(" серія: 8 днів"))
    }

    @Test
    fun aLostStreakIsNotShown() {
        launch(Route.Today, weekThenSkip(3))
        assertFalse(has("freeze-note"))
        assertFalse(exists(" серія: 7 днів", substring = true))
        graph.navigator.back()
        compose.waitForIdle()
        assertFalse(exists(" серія: 7 днів", substring = true))
    }

    @Test
    fun statsShowFreezesAndBadges() {
        launch(Route.Stats, weekThenSkip(0))
        assertTrue(exists("Заморозки: 1 з ${LearningRepository.MAX_FREEZES}", substring = true))
        assertTrue(exists("рекорд: 7 днів", substring = true))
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
        // A quiet note with a medal, no confetti.
        assertTrue(exists("Нова нагорода: 🔥 3 дні поспіль"))
        assertTrue(exists("🏅"))
        assertTrue(has("toast"))
    }
}
