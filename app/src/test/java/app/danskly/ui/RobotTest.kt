package app.danskly.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import app.danskly.core.exam.ExamLevel
import app.danskly.core.exercise.ExerciseType
import app.danskly.core.navigation.Route
import app.danskly.support.UiTest
import app.danskly.support.testGraph
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A pretend learner who taps everything: opens every screen, types into every field and presses every button
 * (and a few more on the screen it leads to). Any crash fails the test; each new screen it reaches is saved as a
 * picture under build/robot for a human to look through.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h820dp-xxhdpi")
class RobotTest(private val name: String, private val route: Route) : UiTest() {

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun routes(): List<Array<Any>> {
            val c = app.danskly.core.TestContent.content
            val topic = c.topics.first().name
            val routes = listOf(
                Route.Home, Route.Today, Route.Review, Route.Topics, Route.Topic(topic), Route.Topic("Сполучники"), Route.Topic(null),
                Route.Cards(topic), Route.WordDetails(c.words.first { it.danish.startsWith("at ") }.danish),
                Route.WordDetails(c.words.first { it.danish.startsWith("en ") }.danish), Route.AddWord(null), Route.AddWord(topic),
                Route.PhotoWords, Route.Speaking, Route.Numbers, Route.Hear, Route.Shadow, Route.Dialogues, Route.Dialogue(0), Route.Citizen, Route.CitizenTest(null), Route.CitizenTest("history"), Route.Mistakes, Route.Search, Route.Stats, Route.Quiz(topic),
                Route.Exercises, Route.ReadingList, Route.Reading(0), Route.Reading(c.reading.lastIndex), Route.TopicTalk(c.reading.lastIndex), Route.TopicPictures(c.reading.lastIndex), Route.TopicSpeak(c.reading.lastIndex), Route.Games, Route.Game(app.danskly.core.games.GameKind.ORDLE), Route.Game(app.danskly.core.games.GameKind.PAIRS), Route.Game(app.danskly.core.games.GameKind.LETTERS), Route.Game(app.danskly.core.games.GameKind.TRUE_FALSE), Route.Game(app.danskly.core.games.GameKind.ARTICLES), Route.Grammar, Route.VerbTable, Route.ComparisonTable,
                Route.GrammarSection(0), Route.Rule(0, 0), Route.RulePractice(0, 0), Route.Cards(app.danskly.core.learning.LearningRepository.HARD_WORDS), Route.Pronunciation, Route.WritingList, Route.Writing(0), Route.Tutor, Route.Settings,
            ) + ExerciseType.entries.map { Route.Exercise(it) } +
                ExamLevel.entries.flatMap { l -> listOf(Route.Exam(l), Route.Oral(l)) + (0..2).map { Route.MockExam(l, it) } }
            return routes.map { r -> arrayOf(r.toString().replace(Regex("[^A-Za-z0-9]+"), "_").trim('_'), r) }
        }
    }

    private val log = StringBuilder()
    private val seen = mutableSetOf<String>()

    private fun SemanticsNode.label(): String =
        (config.getOrNull(SemanticsProperties.Text)?.joinToString(" ")?.takeIf { it.isNotBlank() }
            ?: config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ")
            ?: config.getOrNull(SemanticsProperties.TestTag) ?: "?").take(50)

    private fun settle() = compose.mainClock.advanceTimeBy(700)

    private fun clickables() = compose.onAllNodes(hasClickAction())

    /** Saves a picture of each screen the first time the robot reaches it. */
    private fun snap() {
        val where = graph.navigator.current.toString()
        if (seen.add(where) && seen.size <= 8) {
            compose.onRoot().captureRoboImage("build/robot/$name/${seen.size}.png")
        }
    }

    private fun back() {
        graph.navigator.home()
        if (route != Route.Home) graph.navigator.open(route)
        settle()
    }

    private fun tap(i: Int): Boolean {
        val nodes = clickables().fetchSemanticsNodes()
        if (i >= nodes.size) return false
        val node = nodes[i]
        if (node.config.getOrNull(SemanticsProperties.Disabled) != null) return true
        log.append("  ").append(node.label()).append(" → ")
        clickables()[i].performSemanticsAction(SemanticsActions.OnClick)
        settle()
        log.append(graph.navigator.current).append('\n')
        return true
    }

    @Test
    fun tapEverything() {
        // Slow, so it runs only in its own workflow (ROBOT=1), not on every push.
        org.junit.Assume.assumeTrue(System.getenv("ROBOT") != null)
        compose.mainClock.autoAdvance = false
        activityResults.cancel = true
        val g = testGraph()
        // A learner with a bit of history: some words seen, one wrong, a custom word.
        g.repository.content.words.take(15).forEachIndexed { i, w -> g.repository.grade(w, i % 3 != 0) }
        launch(route, g)
        settle()
        snap()
        // Type into every field first, like a learner filling in the form.
        val fields = compose.onAllNodes(hasSetTextAction())
        repeat(fields.fetchSemanticsNodes().size) { fields[it].performTextInput("hej med dig") }
        settle()
        var i = 0
        while (i < MAX_TAPS) {
            log.append(route).append(" #").append(i).append('\n')
            if (!tap(i)) break
            snap()
            // A few more taps on wherever that led, then back to the screen under test.
            repeat(DEPTH) { tap((i * 7 + it * 3) % (clickables().fetchSemanticsNodes().size.coerceAtLeast(1))) }
            snap()
            back()
            i++
        }
        println(log)
        assertTrue(i > 0 || clickables().fetchSemanticsNodes().isEmpty())
    }
}

private const val MAX_TAPS = 35
private const val DEPTH = 2
