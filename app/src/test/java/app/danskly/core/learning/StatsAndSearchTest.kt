package app.danskly.core.learning

import app.danskly.core.TestContent
import app.danskly.core.model.Progress
import app.danskly.core.progress.InMemoryProgressStore
import app.danskly.core.progress.ProgressCodec
import app.danskly.core.time.FixedClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsAndSearchTest {

    private val clock = FixedClock(20_000 * FixedClock.DAY_MILLIS)
    private val repo = LearningRepository(TestContent.content, InMemoryProgressStore(), clock)
    private val search = WordSearch({ repo.allWords }, WordFormsBuilder(repo.content))
    private fun word(da: String) = repo.findWord(da)!!

    @Test
    fun everyActionIsCountedPerDay() {
        repeat(3) { repo.recordAction() }
        clock.advanceDays(2)
        repo.recordAction()
        val week = repo.lastDays()
        assertEquals(7, week.size)
        assertEquals(clock.today(), week.last().first)
        assertEquals(listOf(0, 0, 0, 0, 3, 0, 1), week.map { it.second })
    }

    @Test
    fun onlyTheLastSixtyDaysAreKept() {
        repeat(70) {
            repo.recordAction()
            clock.advanceDays(1)
        }
        assertEquals(Progress.HISTORY_DAYS, repo.progress.value.history.size)
        assertEquals(clock.today().minusDays(1).toString(), repo.progress.value.history.keys.max())
    }

    @Test
    fun wrongAnswersMakeAWordHardUntilItIsLearned() {
        val bog = word("bog")
        val hus = word("hus")
        repo.grade(bog, false)
        repo.grade(hus, false)
        repo.grade(hus, false)
        repo.grade(bog, true)
        assertEquals(listOf(hus, bog), repo.hardWords())
        assertEquals(repo.hardWords(), repo.wordsIn(LearningRepository.HARD_WORDS))
        repo.know(listOf(hus))
        assertEquals(listOf(bog), repo.hardWords())
        assertEquals(mapOf("bog" to 1, "hus" to 2), ProgressCodec.decode(ProgressCodec.encode(repo.progress.value)).mistakes)
    }

    @Test
    fun searchFindsDanishFormsAndUkrainian() {
        assertEquals("bog", search.find("bøger").first().danish)
        assertEquals("bog", search.find("en bog").first().danish)
        assertEquals("at gå", search.find("gik").first().danish)
        assertTrue(search.find("книга").any { it.danish == "bog" })
        assertEquals("at bo", search.find("bo").first().danish)
        assertTrue(search.find("bo").drop(1).first().danish.startsWith("bo"))
        assertEquals("kuffert", search.find("kuffert").first().danish)
        assertTrue(search.find("b").isEmpty())
        assertTrue(search.find("qqqzz").isEmpty())
        assertEquals(3, search.find("en", limit = 3).size)
    }

    @Test
    fun searchCoversEveryLevelAndOwnWords() {
        repo.addCustomWord(app.danskly.core.model.Word("kuffertrem", "ремінь для валізи", LearningRepository.MY_WORDS))
        assertEquals("kuffertrem", search.find("ремінь для валізи").first().danish)
        val advanced = repo.content.words.first { it.level == 3 }
        assertTrue(search.find(advanced.danish).contains(advanced))
    }

    @Test
    fun wordOfTheDayIsAtTheLearnersLevelAndChangesDaily() {
        val first = repo.wordOfDay()
        assertEquals(repo.level.number, first.level)
        clock.advanceDays(1)
        assertTrue(repo.wordOfDay() != first)
        // Never a little word like «hov», «her» or «jeg», whatever the day.
        val little = repo.content.topics.filter { it.group == LearningRepository.LITTLE_WORDS }.map { it.name }.toSet()
        assertTrue(little.contains("Частки й вигуки"))
        repeat(60) {
            clock.advanceDays(1)
            assertFalse(repo.wordOfDay().topic in little)
        }
        val onlyTwo = TestContent.content.copy(words = TestContent.content.words.filter { it.level == 2 })
        val other = LearningRepository(onlyTwo, InMemoryProgressStore(), clock)
        other.updateSettings { it.copy(level = app.danskly.core.model.Level.BEGINNER) }
        assertEquals(2, other.wordOfDay().level)
    }
}
