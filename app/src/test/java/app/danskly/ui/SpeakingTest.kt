package app.danskly.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.result.ActivityResult
import app.danskly.core.navigation.Route
import app.danskly.core.speech.SpeakingCheck
import app.danskly.core.speech.Spoken
import app.danskly.feature.speaking.DANISH
import app.danskly.feature.speaking.NO_RECOGNIZER
import app.danskly.feature.speaking.feedback
import app.danskly.support.UiTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeakingTest : UiTest() {

    private fun heard(vararg guesses: String, code: Int = Activity.RESULT_OK) =
        ActivityResult(code, Intent().putStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS, arrayListOf(*guesses)))

    /** The recognizer "hears" exactly the word shown. */
    private fun sayItRight() {
        activityResults.answer = { input -> heard((input as Intent).getStringExtra(RecognizerIntent.EXTRA_PROMPT)!!) }
    }

    @Test
    fun opensFromExercisesAndPronunciation() {
        launch(Route.Exercises)
        click("Говоримо вголос")
        assertEquals(Route.Speaking, graph.navigator.current)
        graph.navigator.open(Route.Pronunciation)
        compose.waitForIdle()
        click("🎤 Говоримо вголос: перевір свою вимову")
        assertEquals(Route.Speaking, graph.navigator.current)
    }

    @Test
    fun tenWordsSaidRightThenAnotherRound() {
        launch(Route.Speaking)
        sayItRight()
        repeat(10) { i ->
            assertTrue(exists("${i + 1} з 10", substring = true))
            click("🎤 Сказати")
            assertTrue(exists("✓ Чудово!", substring = true))
            click(if (i < 9) "Далі ›" else "Підсумок ›")
        }
        assertTrue(exists("Без помилок вимовлено 10 з 10", substring = true))
        assertEquals(10, graph.repository.todayLog().actions)
        val intent = activityResults.inputs.first() as Intent
        assertEquals(RecognizerIntent.ACTION_RECOGNIZE_SPEECH, intent.action)
        assertEquals(DANISH, intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE))
        click("Ще 10 слів")
        assertTrue(exists("1 з 10", substring = true))
    }

    @Test
    fun aSecondTryAfterAMistakeDoesNotCountTwice() {
        launch(Route.Speaking)
        activityResults.result = heard("noget helt andet")
        click("🎤 Сказати")
        assertTrue(exists("Не зовсім. Почуто: «noget helt andet»", substring = true))
        sayItRight()
        click("🎤 Сказати")
        assertTrue(exists("✓ Чудово!", substring = true))
        assertEquals(1, graph.repository.todayLog().actions)
    }

    @Test
    fun cancelledOrSilentListening() {
        launch(Route.Speaking)
        activityResults.result = heard("hej", code = Activity.RESULT_CANCELED)
        click("🎤 Сказати")
        assertFalse(exists("Почуто", substring = true))
        activityResults.result = ActivityResult(Activity.RESULT_OK, null)
        click("🎤 Сказати")
        assertTrue(exists("Нічого не почуто", substring = true))
    }

    @Test
    fun phoneWithoutSpeechRecognition() {
        launch(Route.Speaking)
        activityResults.noApp = true
        click("🎤 Сказати")
        assertTrue(exists(NO_RECOGNIZER))
    }

    @Test
    fun feedbackForEveryResult() {
        assertTrue(feedback(SpeakingCheck(Spoken.CLOSE, "bogen")).startsWith("Майже! Почуто: «bogen»"))
        assertTrue(feedback(SpeakingCheck(Spoken.WRONG, "")).startsWith("Нічого не почуто"))
    }
}
