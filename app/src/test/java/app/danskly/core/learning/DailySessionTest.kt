package app.danskly.core.learning

import app.danskly.core.TestContent
import app.danskly.core.exercise.ChoiceQuestion
import app.danskly.core.exercise.ExerciseType
import app.danskly.core.model.DailyTask
import app.danskly.core.navigation.Navigator
import app.danskly.core.navigation.Route
import app.danskly.core.progress.InMemoryProgressStore
import app.danskly.core.time.FixedClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DailySessionTest {

    private val clock = FixedClock(20_000 * FixedClock.DAY_MILLIS)
    private val repo = LearningRepository(TestContent.content, InMemoryProgressStore(), clock)
    private val nav = Navigator()
    private val session = DailySession(repo, nav)

    @Test
    fun theStepsFollowTheDayAndStartOpensTheFirst() {
        assertEquals(listOf("Повторити слова", "Правило дня", "Вправа дня", "Текст дня"), session.steps().map { it.title })
        assertTrue(session.steps().first().subtitle.contains("нових"))
        assertFalse(session.active.value)
        session.start()
        assertTrue(session.active.value)
        assertEquals(Route.Review, nav.current)
    }

    @Test
    fun advanceGoesStepByStepThenHome() {
        session.start()
        repo.markDone(DailyTask.REVIEW)
        session.advance()
        assertTrue(nav.current is Route.Rule)
        assertEquals(2, nav.backStack.value.size)
        repo.markDone(DailyTask.RULE)
        session.advance()
        assertEquals(Route.Exercise(ExerciseType.MIX), nav.current)
        repo.markDone(DailyTask.EXERCISE)
        repo.markDone(DailyTask.READING)
        assertNull(session.next())
        session.advance()
        assertEquals(Route.Home, nav.current)
        assertFalse(session.active.value)
        // Nothing left: «Продовжити» does nothing.
        session.start()
        assertEquals(Route.Home, nav.current)
        assertFalse(session.active.value)
    }

    @Test
    fun mistakesDueTodayAreAStep() {
        repo.recordMistake(ChoiceQuestion("Встав слово", "Hun ___ tre sprog.", "Вона знає три мови.", listOf("kan", "ved"), "kan", "Hun kan tre sprog."))
        clock.advanceDays(1)
        val mistakes = session.steps().last()
        assertEquals(5, session.steps().size)
        assertEquals("Мої помилки", mistakes.title)
        assertEquals("Сьогодні повертається: 1", mistakes.subtitle)
        assertEquals(Route.Mistakes, mistakes.route)
    }
}
