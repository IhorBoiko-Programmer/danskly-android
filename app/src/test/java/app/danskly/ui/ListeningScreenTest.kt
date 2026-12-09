package app.danskly.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.result.ActivityResult
import app.danskly.core.exercise.ShadowCheck
import app.danskly.core.exercise.ShadowWord
import app.danskly.core.navigation.Route
import app.danskly.feature.listening.shadowFeedback
import app.danskly.feature.speaking.NO_RECOGNIZER
import app.danskly.support.UiTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListeningScreenTest : UiTest() {

    private val listening get() = graph.repository.content.listening

    private fun heard(vararg guesses: String, code: Int = Activity.RESULT_OK) =
        ActivityResult(code, Intent().putStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS, arrayListOf(*guesses)))

    @Test
    fun opensFromExercises() {
        launch(Route.Exercises)
        click("Що ти почув?")
        assertEquals(Route.Hear, graph.navigator.current)
        graph.navigator.back()
        compose.waitForIdle()
        click("Повтори за диктором")
        assertEquals(Route.Shadow, graph.navigator.current)
        graph.navigator.back()
        compose.waitForIdle()
        click("Діалоги на слух")
        assertEquals(Route.Dialogues, graph.navigator.current)
        assertTrue(exists("Середній · A2–B1 · твій рівень"))
        assertTrue(exists("Початківець · A1–A2"))
        click(listening.dialogues[1].ukrainian)
        assertEquals(Route.Dialogue(1), graph.navigator.current)
        assertEquals(listening.dialogues[1].ukrainian, titleOf(Route.Dialogue(1), graph))
        assertEquals("Діалог", titleOf(Route.Dialogue(99), graph))
        assertEquals("Що ти почув?", titleOf(Route.Hear, graph))
        assertEquals("Повтори за диктором", titleOf(Route.Shadow, graph))
        assertEquals("Діалоги на слух", titleOf(Route.Dialogues, graph))
    }

    @Test
    fun hearTenWordsRightAndWrong() {
        launch(Route.Hear)
        repeat(10) { i ->
            assertTrue(exists("${i + 1} з 10"))
            val said = speaker.last!!
            val group = listening.pairs.first { g -> g.any { it.danish == said } }
            val pick = if (i < 8) said else group.first { it.danish != said }.danish
            clickTag("option:$pick")
            assertTrue(has("hear-words"))
            assertTrue(exists(" — ${group.first().ukrainian}"))
            click(if (i < 9) "Далі ›" else "Підсумок ›")
        }
        assertTrue(exists("8 з 10"))
        assertTrue(exists("Вухо звикає до данських звуків — так і тримай!"))
        assertEquals(10, graph.repository.todayLog().actions)
        click("Ще раз")
        assertTrue(exists("1 з 10"))
    }

    @Test
    fun hearAWeakRound() {
        launch(Route.Hear)
        repeat(10) { i ->
            val said = speaker.last!!
            val other = listening.pairs.first { g -> g.any { it.danish == said } }.first { it.danish != said }.danish
            clickTag("option:$other")
            click(if (i < 9) "Далі ›" else "Підсумок ›")
        }
        assertTrue(exists("0 з 10"))
        assertTrue(exists("Слухай повільно", substring = true))
    }

    @Test
    fun shadowEightSentences() {
        launch(Route.Shadow)
        activityResults.answer = { input -> heard((input as Intent).getStringExtra(RecognizerIntent.EXTRA_PROMPT)!!) }
        repeat(8) { i ->
            assertTrue(exists("${i + 1} з 8"))
            click("🎤 Повторити")
            assertTrue(has("shadow-words"))
            assertTrue(exists("✓ Чудово! Зрозуміло все речення."))
            if (i == 0) {
                // Trying again is practice: it does not count twice.
                click("🎤 Ще раз")
                assertEquals(1, graph.repository.todayLog().actions)
            }
            click(if (i < 7) "Далі ›" else "Підсумок ›")
        }
        assertTrue(exists("8 з 8"))
        assertTrue(exists("Звучиш як справжній данець!"))
        click("Ще 8 речень")
        assertTrue(exists("1 з 8"))
    }

    @Test
    fun shadowMistakesCancelAndNoRecognizer() {
        launch(Route.Shadow)
        activityResults.result = heard("noget helt andet")
        click("🎤 Повторити")
        assertTrue(exists("Зрозуміло", substring = true))
        click("Далі ›")
        activityResults.result = heard("hej", code = Activity.RESULT_CANCELED)
        click("🎤 Повторити")
        assertFalse(has("shadow-result"))
        activityResults.noApp = true
        click("🎤 Повторити")
        assertTrue(exists(NO_RECOGNIZER))
        // While the recognizer is open, the screen shows that it listens.
        activityResults.noApp = false
        activityResults.hold = true
        activityResults.result = heard("x", code = Activity.RESULT_CANCELED)
        click("🎤 Повторити")
        assertTrue(exists("Слухаю… повторюй данською"))
        activityResults.finish()
        compose.waitForIdle()
        activityResults.hold = false
        repeat(6) {
            activityResults.noApp = false
            activityResults.result = heard("x")
            click("🎤 Повторити")
            click(if (it < 6) "Далі ›" else "Підсумок ›")
        }
        click("🎤 Повторити")
        click("Підсумок ›")
        assertTrue(exists("0 з 8"))
        assertTrue(exists("Слухай речення кілька разів", substring = true))
    }

    @Test
    fun shadowFeedbackLines() {
        assertTrue(shadowFeedback(ShadowCheck(listOf(ShadowWord("a", false)), "")).startsWith("Нічого не почуто"))
        val close = ShadowCheck(listOf(ShadowWord("a", true), ShadowWord("b", true), ShadowWord("c", false)), "a b")
        assertEquals("Майже! Зрозуміло 66%. Червоні слова послухай ще раз.", shadowFeedback(close))
    }

    @Test
    fun aDialogueOpensItsTextAfterTheAnswers() {
        launch(Route.Dialogue(0))
        val d = listening.dialogues[0]
        clickTag("play-dialogue")
        assertEquals(d.lines.joinToString(" ") { it.danish } to false, speaker.spoken.last())
        click("🐢  Повільно")
        assertTrue(speaker.spoken.last().second)
        assertTrue(exists("з'явиться, коли відповіси", substring = true))
        assertFalse(has("dialogue-text"))
        d.questions.forEach { q -> clickTag("option:${q.options[q.answer]}") }
        assertTrue(exists("✓ Усе правильно — 3 з 3!"))
        assertTrue(has("dialogue-text"))
        assertTrue(exists("${d.lines[0].who}: ${d.lines[0].danish}"))
        assertTrue(exists(d.lines[0].ukrainian))
        assertEquals(1, graph.repository.todayLog().actions)
        click("Наступний діалог  ›")
        assertEquals(Route.Dialogue(1), graph.navigator.current)
    }

    @Test
    fun theLastDialogueWithMistakesGoesBackToTheList() {
        launch(Route.Dialogues)
        val last = listening.dialogues.lastIndex
        click(listening.dialogues[last].ukrainian)
        listening.dialogues[last].questions.forEach { q -> clickTag("option:${q.options[(q.answer + 1) % q.options.size]}") }
        assertTrue(exists("Правильно 0 з 3", substring = true))
        click("До списку діалогів")
        assertEquals(Route.Dialogues, graph.navigator.current)
    }

    @Test
    fun anUnknownDialogue() {
        launch(Route.Dialogue(99))
        assertTrue(exists("Діалог не знайдено."))
    }
}
