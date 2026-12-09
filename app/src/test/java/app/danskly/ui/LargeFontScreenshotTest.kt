package app.danskly.ui

import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onNodeWithTag
import app.danskly.core.exercise.ExerciseType
import app.danskly.core.navigation.Route
import app.danskly.support.UiTest
import app.danskly.support.testGraph
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The busiest screens with the phone's font set to large (130%), the way many learners use it.
 * Text must wrap or grow its box, never overlap. Images land in app/screenshots/large/.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(fontScale = 1.3f)
class LargeFontScreenshotTest : UiTest() {

    private fun shoot(name: String, route: Route?, prepare: () -> Unit = {}) {
        launch(route, testGraph())
        prepare()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("screenshots/large/$name.png")
    }

    @Test fun onboarding() {
        launch(g = testGraph(onboarded = false))
        clickTag("choice:Іспит Prøve i Dansk")
        click("Далі")
        compose.onRoot().captureRoboImage("screenshots/large/00c_onboarding_level.png")
    }

    @Test fun home() = shoot("01_home", null)
    @Test fun today() = shoot("02_today", Route.Today)
    @Test fun topics() = shoot("04_topics", Route.Topics)
    @Test fun topic() = shoot("05_topic", Route.Topic("Подорожі"))
    @Test fun quiz() = shoot("09_quiz", Route.Quiz("Подорожі"))
    @Test fun quizQuestion() = shoot("09b_quiz_question", Route.Quiz("Подорожі")) { clickTag("start-test") }
    @Test fun gap() = shoot("11_ex_gap", Route.Exercise(ExerciseType.GAP))
    @Test fun photoWords() = shoot("08b_photo_words", Route.PhotoWords) {
        activityResults.result = true
        clickTag("source:camera")
        clickTag("pick:beboere")
    }
    /** The longest phrase: the Danish and the translation must share the row, not squeeze each other. */
    @Test fun longPhrase() {
        launch(Route.Topic("Думка й аргументи"), testGraph(level = app.danskly.core.model.Level.ADVANCED))
        compose.onNodeWithTag("word-list").performScrollToNode(androidx.compose.ui.test.hasTestTag("word:På den ene side… på den anden side…"))
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("screenshots/large/05c_long_phrase.png")
    }
    @Test fun pronunciationRules() = shoot("19b_pronunciation_rules", Route.Pronunciation) {
        compose.onNodeWithText("Літера y").performScrollTo()
    }
    @Test fun speaking() = shoot("19d_speaking", Route.Speaking) {
        activityResults.answer = { input ->
            val said = (input as android.content.Intent).getStringExtra(android.speech.RecognizerIntent.EXTRA_PROMPT)!!
            androidx.activity.result.ActivityResult(
                android.app.Activity.RESULT_OK,
                android.content.Intent().putStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS, arrayListOf(said)),
            )
        }
        click("🎤 Сказати")
    }
    @Test fun stats() {
        val g = app.danskly.support.testGraph()
        val words = g.repository.words.take(6)
        words.take(3).forEach { g.repository.grade(it, false) }
        repeat(26) { g.repository.recordAction() }
        g.repository.recordQuizAnswer(true)
        launch(Route.Stats, g)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("screenshots/large/24_stats.png")
    }
    @Test fun search() = shoot("25_search", Route.Search) {
        compose.onNodeWithTag("search-field").performTextInput("bog")
    }
    @Test fun settings() = shoot("23_settings", Route.Settings)
}
