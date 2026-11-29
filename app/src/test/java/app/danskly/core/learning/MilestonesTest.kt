package app.danskly.core.learning

import app.danskly.core.TestContent
import app.danskly.core.progress.InMemoryProgressStore
import app.danskly.core.time.FixedClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MilestonesTest {

    private val repo = LearningRepository(TestContent.content, InMemoryProgressStore(), FixedClock(20_000 * FixedClock.DAY_MILLIS))

    @Test
    fun reachingTheGoalIsCelebratedOnce() {
        val start = Milestones.of(repo)
        assertFalse(start.goalReached)
        repeat(LearningRepository.DAILY_GOAL) { repo.recordAction() }
        val now = Milestones.of(repo)
        assertEquals("🎉 Мету дня виконано!", Milestones.celebrate(start, now))
        assertNull(Milestones.celebrate(now, now))
    }

    @Test
    fun aNewlyLearnedTopicComesFirst() {
        val start = Milestones.of(repo)
        repo.wordsIn("Тіло").forEach { w -> repeat(3) { repo.grade(w, true) } }
        val now = Milestones.of(repo)
        assertTrue(now.goalReached)
        assertTrue("Тіло" in now.learnedTopics)
        assertEquals("🏆 Тему «Тіло» вивчено!", Milestones.celebrate(start, now))
    }
}
