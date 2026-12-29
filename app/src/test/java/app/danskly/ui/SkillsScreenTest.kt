package app.danskly.ui

import app.danskly.core.exercise.ExerciseType
import app.danskly.core.learning.Skill
import app.danskly.core.navigation.Route
import app.danskly.support.UiTest
import app.danskly.support.testGraph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** «Мої навички» on the progress page. */
class SkillsScreenTest : UiTest() {

    @Test
    fun beforeAnyAnswerItSaysWhatToDo() {
        launch(Route.Stats)
        assertTrue(exists("Пройди картки чи вправу — і тут з'явиться картина"))
        assertTrue(has("skill:WORDS"))
    }

    @Test
    fun barsAndTheWeakestSkillsLeadToPractice() {
        val g = testGraph()
        repeat(4) { g.repository.recordSkill(Skill.WORDS, true) }
        g.repository.recordSkill(Skill.READING, 1, 2)
        g.repository.recordSkill(Skill.SPEAKING, false)
        launch(Route.Stats, g)
        assertTrue(exists("100%"))
        assertTrue(exists("50%"))
        assertTrue(exists("З останніх відповідей у картках, вправах, тестах і текстах"))
        assertTrue(exists("Ще без результатів"))
        click("Письмо · Напиши слова данською")
        assertEquals(Route.Exercise(ExerciseType.WRITE), g.navigator.current)
    }
}
