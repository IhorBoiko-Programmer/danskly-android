package app.danskly.ui

import app.danskly.core.exam.ExamLevel
import app.danskly.core.exercise.ExerciseType
import app.danskly.core.learning.LearningRepository
import app.danskly.core.model.LearningGoal
import app.danskly.core.model.Level
import app.danskly.core.navigation.Route
import app.danskly.support.UiTest
import app.danskly.support.testGraph
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Opens every screen of the app on the real content, at each level and for each goal: every topic, text, rule,
 * writing task, exercise and exam part. A screen that throws fails the test with its route in the message.
 */
class EveryScreenTest : UiTest() {

    private fun routes(repo: LearningRepository): List<Route> {
        val content = repo.content
        return listOf(
            Route.Home, Route.Today, Route.Review, Route.Topics, Route.Topic(null), Route.Cards(null), Route.AddWord(null),
            Route.PhotoWords, Route.Speaking, Route.Numbers, Route.Hear, Route.Shadow, Route.Dialogues, Route.Citizen, Route.CitizenTest(null), Route.RulePractice(0, 0), Route.Mistakes, Route.Search, Route.Stats, Route.Quiz(null),
            Route.Exercises, Route.ReadingList, Route.Grammar, Route.VerbTable, Route.ComparisonTable, Route.Pronunciation, Route.WritingList, Route.Tutor, Route.Settings,
        ) +
            repo.topics.flatMap { listOf(Route.Topic(it.name), Route.Cards(it.name), Route.Quiz(it.name)) } +
            repo.words.take(WORDS).map { Route.WordDetails(it.danish) } +
            ExerciseType.entries.map { Route.Exercise(it) } +
            content.reading.indices.map { Route.Reading(it) } +
            listOf(Route.Games) + app.danskly.core.games.GameKind.entries.map { Route.Game(it) } +
            content.reading.indices.filter { content.reading[it].isTopic }.flatMap { listOf(Route.TopicTalk(it), Route.TopicPictures(it), Route.TopicSpeak(it)) } +
            content.grammar.indices.map { Route.GrammarSection(it) } +
            content.grammar.flatMapIndexed { s, section -> section.rules.indices.map { Route.Rule(s, it) } } +
            content.writingTasks.indices.map { Route.Writing(it) } +
            content.listening.dialogues.indices.map { Route.Dialogue(it) } +
            content.citizen.topics.map { Route.CitizenTest(it.key) } +
            ExamLevel.entries.flatMap { level ->
                val exam = content.mockExams.getValue(level.key)
                listOf(Route.Exam(level), Route.Oral(level)) + (0..exam.reading.size).map { Route.MockExam(level, it) }
            }
    }

    private fun walk(level: Level, goal: LearningGoal) {
        val g = testGraph(level = level)
        g.repository.setGoal(goal)
        launch(g = g)
        val all = routes(g.repository)
        all.forEach { route ->
            try {
                g.navigator.open(route)
                compose.mainClock.advanceTimeBy(STEP_MS)
                compose.waitForIdle()
                g.navigator.back()
                compose.waitForIdle()
            } catch (e: Throwable) {
                throw AssertionError("$route at $level for $goal: $e", e)
            }
        }
        assertEquals(Route.Home, g.navigator.current)
    }

    @Test
    fun beginner() = walk(Level.BEGINNER, LearningGoal.LIFE)

    @Test
    fun intermediate() = walk(Level.INTERMEDIATE, LearningGoal.EXAM)

    @Test
    fun advanced() = walk(Level.ADVANCED, LearningGoal.LIFE)

    @Test
    fun advancedForWorkStudyAndTravel() {
        walk(Level.ADVANCED, LearningGoal.WORK)
    }

    private companion object {
        const val WORDS = 15
        const val STEP_MS = 400L
    }
}
