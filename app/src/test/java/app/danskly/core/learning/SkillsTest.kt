package app.danskly.core.learning

import app.danskly.core.TestContent
import app.danskly.core.exercise.ChoiceQuestion
import app.danskly.core.exercise.TypingQuestion
import app.danskly.core.progress.InMemoryProgressStore
import app.danskly.core.progress.ProgressCodec
import app.danskly.core.time.FixedClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SkillsTest {

    private val repo = LearningRepository(TestContent.content, InMemoryProgressStore(), FixedClock(20_000 * FixedClock.DAY_MILLIS))
    private fun score(s: Skill) = Skills.scores(repo.progress.value).single { it.skill == s }

    @Test
    fun questionsMapToSkills() {
        assertEquals(Skill.LISTENING, Skills.of(TypingQuestion("Диктант", "", null, listOf("hus"), speak = "hus", audio = "hus")))
        assertEquals(Skill.WRITING, Skills.of(TypingQuestion("Напиши", "дім", null, listOf("hus"), speak = "hus")))
        assertEquals(Skill.GRAMMAR, Skills.of(ChoiceQuestion("Встав слово", "a", "b", listOf("x", "y"), "x", "x")))
    }

    @Test
    fun onlyRecentAnswersCount() {
        val long = (1..50).fold("") { log, i -> Skills.add(log, i > 10) }
        assertEquals(Skills.RECENT, long.length)
        assertEquals("1".repeat(40), long)
    }

    @Test
    fun testsAlwaysCountAndOtherSkillsNever() {
        val (a, b) = repo.content.words.take(2)
        repo.grade(a, true, WordsSkill.ALWAYS)
        assertEquals(1, score(Skill.WORDS).answers)
        repo.grade(b, false, WordsSkill.NO)
        repo.grade(b, false, WordsSkill.NO)
        assertEquals(1, score(Skill.WORDS).answers)
        assertEquals(100, score(Skill.WORDS).percent)
    }

    @Test
    fun scoresOverallAndWeakest() {
        assertNull(score(Skill.WORDS).percent)
        assertNull(Skills.overall(Skills.scores(repo.progress.value)))
        val w = repo.content.words.first()
        // Meeting a new word does not count, even with «Не знаю»; after that every answer does.
        repo.grade(w, false)
        assertNull(score(Skill.WORDS).percent)
        repo.grade(w, true)
        repo.grade(w, false)
        assertEquals(50, score(Skill.WORDS).percent)
        assertEquals(2, score(Skill.WORDS).answers)
        repo.saveReadingScore(0, repo.content.reading[0].questions.size)
        assertEquals(100, score(Skill.READING).percent)
        repo.recordSkill(Skill.SPEAKING, false)
        assertEquals(50, Skills.overall(Skills.scores(repo.progress.value)))
        // Never tried first, then the lowest.
        val weakest = Skills.weakest(Skills.scores(repo.progress.value), count = 6)
        assertEquals(listOf(Skill.WRITING, Skill.GRAMMAR, Skill.LISTENING, Skill.SPEAKING, Skill.WORDS, Skill.READING), weakest.map { it.skill })
        // Kept with the rest of the progress.
        val back = ProgressCodec.decode(ProgressCodec.encode(repo.progress.value))
        assertEquals(repo.progress.value.skillLog, back.skillLog)
    }
}
