package app.danskly.core.learning

import app.danskly.core.TestContent
import app.danskly.core.exam.ExamLevel
import app.danskly.core.exam.scoreKey
import app.danskly.core.exercise.ChoiceQuestion
import app.danskly.core.progress.InMemoryProgressStore
import app.danskly.core.time.FixedClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreakAndBadgesTest {

    private val clock = FixedClock(20_000 * FixedClock.DAY_MILLIS)
    private val repo = LearningRepository(TestContent.content, InMemoryProgressStore(), clock)
    private val p get() = repo.progress.value

    private fun days(n: Int) = repeat(n) {
        repo.finishDay()
        clock.advanceDays(1)
    }

    private fun badge(id: String) = Badges.of(repo).single { it.id == id }

    @Test
    fun aWeekInARowEarnsAFreezeThatSavesAMissedDay() {
        assertEquals(0, repo.currentStreak())
        days(6)
        assertEquals(0, p.freezes)
        days(1)
        assertEquals(7, p.streak)
        assertEquals(1, p.freezes)
        // Yesterday counts: the streak still stands today.
        assertEquals(7, repo.currentStreak())
        assertEquals(0, repo.daysToFreeze())
        // One day missed: the freeze will cover it.
        clock.advanceDays(1)
        assertEquals(7, repo.currentStreak())
        assertEquals(1, repo.daysToFreeze())
        assertFalse(repo.freezeSavedToday())
        repo.finishDay()
        assertEquals(8, p.streak)
        assertEquals(0, p.freezes)
        assertTrue(repo.freezeSavedToday())
        assertEquals(8, p.bestStreak)
        clock.advanceDays(1)
        assertFalse(repo.freezeSavedToday())
    }

    @Test
    fun tooManyMissedDaysLoseTheStreak() {
        days(7)
        clock.advanceDays(2)
        // Two days missed and only one freeze.
        assertEquals(0, repo.currentStreak())
        assertEquals(0, repo.daysToFreeze())
        repo.finishDay()
        assertEquals(1, p.streak)
        assertEquals(1, p.freezes)
        assertEquals(7, p.bestStreak)
    }

    @Test
    fun freezesAreCappedAtTwo() {
        days(28)
        assertEquals(LearningRepository.MAX_FREEZES, p.freezes)
        // Two freezes cover two missed days at once.
        clock.advanceDays(2)
        assertEquals(28, repo.currentStreak())
        assertEquals(2, repo.daysToFreeze())
        repo.finishDay()
        assertEquals(29, p.streak)
        assertEquals(0, p.freezes)
    }

    @Test
    fun badgesFollowProgress() {
        val all = Badges.of(repo)
        assertEquals(all.size, all.map { it.id }.toSet().size)
        assertTrue(all.none { it.earned })
        days(3)
        assertTrue(badge("streak3").earned)
        assertEquals(3, badge("streak7").value)
        repo.passTopic("Тіло")
        assertTrue(badge("topics1").earned)
        repo.saveBlitz(12)
        assertTrue(badge("blitz10").earned)
        repo.saveExamScore(scoreKey(ExamLevel.PD3, 0), 15)
        repo.saveExamScore(scoreKey(ExamLevel.PD3, 0), 9)
        assertEquals(15, p.examBest["pd3:0"])
        assertTrue(badge("exam").earned && badge("exam:pd3:0").earned)
        assertEquals("PD3 · Читання 1 без помилок", badge("exam:pd3:0").title)
        assertFalse(badge("exam:pd3:1").earned)
        repo.saveExamScore(scoreKey(ExamLevel.PD3, 1), 16)
        assertTrue(badge("exam:pd3:1").earned)
        // PD2: 8 + 6 questions in reading 1.
        assertEquals(14, badge("exam:pd2:0").target)
        repeat(5) { repo.saveReadingScore(it, 3) }
        assertTrue(badge("reading5").earned)
        repo.words.take(50).forEach { w -> repeat(3) { repo.grade(w, true) } }
        assertTrue(badge("words50").earned)
    }

    @Test
    fun aFixedMistakeIsCounted() {
        val q = ChoiceQuestion("Встав слово", "Hun ___ tre sprog.", "Вона знає три мови.", listOf("kan", "ved"), "kan", "Hun kan tre sprog.")
        repo.recordMistake(q)
        repeat(3) { repo.reviewMistake(q, true) }
        assertEquals(1, p.mistakesFixed)
        assertEquals(1, badge("fixed10").value)
    }

    @Test
    fun aNewBadgeIsCelebrated() {
        days(2)
        val before = Milestones.of(repo)
        repo.finishDay()
        val now = Milestones.of(repo)
        assertEquals(Moment("Нова нагорода: 🔥 3 дні поспіль", emoji = "🏅"), Milestones.celebrate(before, now))
    }
}

class WidgetTextTest {

    private val clock = FixedClock(20_000 * FixedClock.DAY_MILLIS)
    private val repo = LearningRepository(TestContent.content, InMemoryProgressStore(), clock)

    @Test
    fun linesForAFreshLearnerAndAfterAWeek() {
        val fresh = WidgetText.of(repo)
        assertEquals("🔥 Почни серію", fresh.streak)
        assertEquals("Завдання дня: 0 з 4", fresh.goal)
        assertEquals("Слово дня: ${repo.wordOfDay().danish}", fresh.next)
        repeat(7) {
            repo.grade(repo.words[it], true)
            repo.finishDay()
            clock.advanceDays(1)
        }
        val week = WidgetText.of(repo)
        assertEquals("🔥 7 дн.  🧊 1", week.streak)
        assertTrue(week.next.startsWith("Повторити слів: "))
        assertEquals("Завдання дня: 0 з 4", WidgetText.of(repo).goal)
        repo.finishDay()
        assertEquals("Мету дня виконано ✓", WidgetText.of(repo).goal)
    }
}
