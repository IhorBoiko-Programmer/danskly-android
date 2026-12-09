package app.danskly.ui

import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.result.ActivityResult
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performTextInput
import app.danskly.core.learning.finishDay
import app.danskly.core.navigation.Route
import app.danskly.feature.photo.FIXED
import app.danskly.support.FakeAiClient
import app.danskly.support.FakeTextReader
import app.danskly.support.UiTest
import app.danskly.support.testGraph
import app.danskly.ui.components.hopAt
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The small animations: what shows while they play and where they end up. */
class MotionTest : UiTest() {


    private fun texts(tag: String) = compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes()
        .flatMap { it.config.getOrElse(SemanticsProperties.Text) { emptyList() } }.map { it.text }

    /** An AI that keeps every answer back until [release]. */
    private val slow = FakeAiClient.smart().apply { gate = CompletableDeferred() }

    private fun release() {
        slow.gate!!.complete(Unit)
        compose.waitForIdle()
    }

    @Test
    fun aDotHopsOnceAtTheStartOfItsLoopThenRests() {
        assertEquals(0f, hopAt(0f), 0.001f)
        assertEquals(1f, hopAt(0.2f), 0.001f)
        assertEquals(0f, hopAt(0.7f), 0.001f)
    }

    @Test
    fun theOldPageLeavesQuicklyAndTheNewOneSlidesIn() {
        launch()
        graph.navigator.switchTab(Route.Topics)
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        graph.navigator.open(Route.Topic("Подорожі"))
        compose.mainClock.advanceTimeBy(48)
        // A moment in, both pages are there: the old one fading out, the new one on its way.
        assertTrue(has("topic:Подорожі") && has("word-list"))
        compose.mainClock.advanceTimeBy(400)
        assertFalse(has("topic:Подорожі"))
        assertTrue(has("word-list"))
        // Back, and between the tab bar's sections, the same: the page before is gone once the move ends.
        graph.navigator.back()
        compose.mainClock.advanceTimeBy(400)
        assertFalse(has("word-list"))
        graph.navigator.switchTab(Route.Stats)
        compose.mainClock.advanceTimeBy(400)
        assertFalse(has("topic:Подорожі"))
        compose.mainClock.autoAdvance = true
    }

    @Test
    fun theStreakFlameShowsOnHomeAndInProgress() {
        val g = testGraph()
        launch(g = g)
        assertFalse(has("flame"))
        g.repository.finishDay()
        compose.waitForIdle()
        assertTrue(has("flame"))
        assertTrue(exists(" серія 1 дн."))
        graph.navigator.open(Route.Stats)
        compose.waitForIdle()
        assertTrue(has("flame"))
    }

    @Test
    fun progressNumbersCountUpFromZero() {
        val g = testGraph()
        repeat(3) { g.repository.recordQuizAnswer(true) }
        g.repository.recordQuizAnswer(false)
        launch(g = g)
        compose.mainClock.autoAdvance = false
        graph.navigator.open(Route.Stats)
        compose.mainClock.advanceTimeBy(150)
        assertFalse(exists("75%"))
        compose.mainClock.advanceTimeBy(2_000)
        assertTrue(exists("75%"))
    }

    @Test
    fun theMicSpreadsRingsWhileThePhoneListens() {
        launch(Route.Speaking)
        activityResults.answer = { input -> ActivityResult(android.app.Activity.RESULT_OK, Intent().putStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS, arrayListOf((input as Intent).getStringExtra(RecognizerIntent.EXTRA_PROMPT)!!))) }
        activityResults.hold = true
        click("🎤 Сказати")
        assertTrue(has("listening"))
        assertTrue(exists("Слухаю… говори данською"))
        assertFalse(exists("🎤 Сказати"))
        activityResults.finish()
        compose.waitForIdle()
        assertFalse(has("listening"))
        assertTrue(exists("✓ Чудово!", substring = true))
        assertTrue(exists("🎤 Сказати"))
    }

    @Test
    fun blitzShowsTheLostLifeAsABrokenHeartAndHurriesAtTheEnd() {
        launch(Route.Quiz(null))
        compose.mainClock.autoAdvance = false
        click("Старт")
        compose.mainClock.advanceTimeBy(100)
        val words = graph.repository.words
        val prompt = texts("blitz-prompt").single()
        val options = compose.onAllNodes(tagStartsWith("option:")).fetchSemanticsNodes().map { it.config[SemanticsProperties.TestTag].removePrefix("option:") }
        val wrong = options.first { o -> words.none { (it.display == prompt && it.ukrainian == o) || (it.ukrainian == prompt && it.display == o) } }
        clickTag("option:$wrong")
        compose.mainClock.advanceTimeBy(100)
        assertEquals(listOf("❤️❤️💔"), texts("blitz-lives"))
        compose.mainClock.advanceTimeBy(600)
        assertEquals(listOf("❤️❤️🤍"), texts("blitz-lives"))
        // 50.8 s after the start: ten seconds left, the clock is in a hurry now.
        compose.mainClock.advanceTimeBy(50_000)
        assertEquals(listOf("⏱ 10 с"), texts("blitz-time"))
    }

    @Test
    fun tutorTypesDotsUntilTheAnswerComes() {
        launch(Route.Tutor, testGraph(ai = slow))
        click("Розмова: подорожі")
        assertTrue(has("typing"))
        compose.onNode(hasContentDescription("ШІ-тренер пише"), useUnmergedTree = true).assertExists()
        release()
        assertFalse(has("typing"))
    }

    @Test
    fun newWordsAndExamplesShowDotsWhileTheAiThinks() {
        launch(Route.Topic("Подорожі"), testGraph(ai = slow))
        click("Підібрати слова й вирази")
        assertTrue(exists("Підбираю слова й вирази"))
        release()
        assertFalse(exists("Підбираю слова й вирази"))
        assertTrue(exists("Додано нових слів і виразів: 2"))

        slow.gate = CompletableDeferred()
        graph.repository.addCustomWord(app.danskly.core.model.Word("en pude", "подушка", "Пробна тема"))
        graph.navigator.open(Route.Cards("Пробна тема"))
        compose.waitForIdle()
        clickTag("flip-card")
        click("Показати приклад")
        assertTrue(exists("Складаю приклад"))
        release()
        assertTrue(exists("Jeg læser en bog."))
    }

    @Test
    fun writingShowsDotsWhileTranslatingAndChecking() {
        launch(Route.Writing(0), testGraph(ai = slow))
        click("Приклад відповіді")
        click("Переклад")
        assertTrue(exists("Перекладаю"))
        release()
        assertFalse(exists("Перекладаю"))
        assertTrue(exists("Шановні слухачі курсів"))

        slow.gate = CompletableDeferred()
        tag("draft").performTextInput("Kære Anne, jeg kan desværre ikke komme til prøven.")
        click("Перевірити мій текст")
        assertTrue(exists("Перевіряю текст"))
        release()
        assertFalse(exists("Перевіряю текст"))
        assertTrue(exists("Hej! Jeg er din dansklærer."))
    }

    @Test
    fun photoWordsShowDotsWhileFixingAndTranslating() {
        val misread = FakeTextReader.SAMPLE.replace("æ", "ae").replace("å", "a")
        launch(Route.PhotoWords, testGraph(ai = slow, textReader = FakeTextReader(text = misread)))
        activityResults.result = true
        clickTag("source:camera")
        assertTrue(exists("Виправляю помилки розпізнавання"))
        release()
        assertTrue(exists(FIXED))

        slow.gate = CompletableDeferred()
        clickTag("pick:beboere")
        click("✨ Перекласти вибрані (1)")
        assertTrue(exists("Перекладаю слова"))
        release()
        assertFalse(exists("Перекладаю слова"))
        assertTrue(exists("мешканець"))
    }
}
