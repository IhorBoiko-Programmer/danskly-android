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
        repo.finishDay()
        val now = Milestones.of(repo)
        assertEquals(Moment("🎉 Мету дня виконано!"), Milestones.celebrate(start, now))
        assertNull(Milestones.celebrate(now, now))
    }

    @Test
    fun aNewlyLearnedTopicComesFirst() {
        val start = Milestones.of(repo)
        repo.passTopic("Тіло")
        val now = Milestones.of(repo)
        assertFalse(now.goalReached)
        assertTrue("Тіло" in now.learnedTopics)
        // A passed topic is marked quietly, without confetti.
        assertEquals(Moment("Тему «Тіло» пройдено", quiet = true), Milestones.celebrate(start, now))
    }
}
