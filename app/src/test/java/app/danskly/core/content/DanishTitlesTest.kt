package app.danskly.core.content

import app.danskly.core.TestContent
import app.danskly.core.learning.LearningRepository
import app.danskly.core.progress.InMemoryProgressStore
import app.danskly.core.time.FixedClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every heading has its Danish name, shown under the Ukrainian one. */
class DanishTitlesTest {

    private val content = TestContent.content

    @Test
    fun everyHeadingHasADanishName() {
        content.grammar.forEach { s ->
            assertTrue(s.title, s.danish.isNotBlank())
            s.rules.forEach { assertTrue(it.title, it.danish.isNotBlank()) }
        }
        content.topics.forEach { assertTrue(it.name, it.danish.isNotBlank() && it.groupDanish.isNotBlank()) }
        content.reading.forEach { assertTrue(it.title, it.titleDanish.isNotBlank()) }
        content.writingTasks.forEach { assertTrue(it.title, it.titleDanish.isNotBlank()) }
        assertEquals("Udsagnsord", content.grammar.single { it.title == "Дієслова" }.danish)
        assertEquals("Sundhed", content.topics.single { it.name == "Здоров’я" }.danish)
    }

    @Test
    fun topicGroupsCarryTheirDanishName() {
        val repo = LearningRepository(content, InMemoryProgressStore(), FixedClock(0))
        assertEquals("Hverdagsliv", repo.topicGroups.single { it.name == "Щоденне життя" }.danish)
        repo.topicGroups.forEach { assertTrue(it.name, it.danish.isNotBlank()) }
    }
}
