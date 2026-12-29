package app.danskly.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.result.ActivityResult
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.performTextInput
import app.danskly.core.learning.know
import app.danskly.core.navigation.Route
import app.danskly.support.UiTest
import app.danskly.support.testGraph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecallCardTest : UiTest() {
    private fun texts(tag: String) = compose.onAllNodes(androidx.compose.ui.test.hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes()
        .flatMap { it.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.Text) { emptyList() } }.map { it.text }

    private fun heard(text: String) = ActivityResult(Activity.RESULT_OK, Intent().putStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS, arrayListOf(text)))

    @Test
    fun aCardAsksForTheWordAndRightAnswersSayHowEasily() {
        val g = testGraph(recallCards = true)
        val pool = g.repository.wordsIn("Подорожі")
        launch(Route.Cards("Подорожі"), g)
        val first = pool[0]
        assertEquals(listOf(first.ukrainian), texts("recall-prompt"))
        assertTrue(exists("Напиши данською"))
        // Nothing typed: nothing to check; then the right word.
        tag("recall-check").assertIsNotEnabled()
        tag("recall-input").performTextInput(first.display)
        clickTag("recall-check")
        assertEquals(listOf("Правильно"), texts("recall-verdict"))
        assertEquals(first.display, speaker.last)
        // Each button says when the word comes back.
        assertTrue(exists("Важко"))
        assertTrue(exists("завтра"))
        clickTag("recall:GOOD")
        assertEquals(1, g.repository.progress.value.boxOf(first))
        // The next card: a wrong answer shows the right one and keeps the word unlearned.
        val second = pool[1]
        assertEquals(listOf(second.ukrainian), texts("recall-prompt"))
        tag("recall-input").performTextInput("noget andet")
        clickTag("recall-check")
        assertEquals(listOf("Правильна відповідь"), texts("recall-verdict"))
        clickTag("recall-next")
        assertEquals(1, g.repository.progress.value.mistakes[second.danish])
        // «Не пам'ятаю» does the same.
        clickTag("recall-reveal")
        assertTrue(exists(pool[2].display))
        clickTag("recall-next")
        assertEquals(0, g.repository.progress.value.boxOf(pool[2]))
    }

    @Test
    fun whenAWordComesBackIsSaidInWords() {
        assertEquals(listOf("ще сьогодні", "завтра", "через 3 дні", "через 7 днів", "через 21 день"), listOf(0, 1, 3, 7, 21).map { app.danskly.feature.words.whenBack(it) })
    }

    @Test
    fun aWordFromATextIsAskedInItsSentence() {
        val g = testGraph(recallCards = true)
        val first = g.repository.wordsIn("Подорожі")[0]
        g.repository.saveContext(first, "I går så vi *formen* på stationen.")
        launch(Route.Cards("Подорожі"), g)
        assertEquals(listOf("I går så vi _____ på stationen."), texts("recall-cloze"))
        // The form the text had is right too; then the whole sentence again.
        tag("recall-input").performTextInput("formen")
        clickTag("recall-check")
        assertEquals(listOf("Правильно"), texts("recall-verdict"))
        assertEquals(listOf("I går så vi formen på stationen."), texts("card-example"))
        // Deleting a word of one's own forgets its sentence.
        val own = (g.repository.addCustomWord(app.danskly.core.model.Word("skraldespand", "смітник", "Мої слова")) as app.danskly.core.learning.AddWordResult.Added).word
        g.repository.saveContext(own, "Hvor er *skraldespanden*?")
        g.repository.deleteCustomWord(own)
        assertFalse("skraldespand" in g.repository.progress.value.contexts)
    }

    @Test
    fun theWordCanBeSaidOrTypedWithDanishLettersAndAForgottenArticleIsForgiven() {
        val g = testGraph(recallCards = true)
        val word = g.repository.wordsIn("Подорожі")[0]
        launch(Route.Cards("Подорожі"), g)
        activityResults.result = heard(word.verbBase)
        clickTag("recall-speak")
        assertEquals(listOf("Правильно"), texts("recall-verdict"))
        clickTag("recall:EASY")
        // No speech recognition on the phone: a note, and typing still works.
        activityResults.noApp = true
        clickTag("recall-speak")
        assertTrue(exists("На телефоні немає розпізнавання", substring = true))
        // «Не пам’ятаю» shows the word.
        clickTag("recall-reveal")
        assertEquals(listOf("Правильна відповідь"), texts("recall-verdict"))
    }

    @Test
    fun cardsCanBeTurnedOverInstead() {
        val g = testGraph(recallCards = true)
        launch(Route.Cards("Подорожі"), g)
        compose.waitForIdle()
        val asked = g.openCards.getValue("Подорожі").first
        clickTag("mode:flip")
        compose.waitForIdle()
        // Another word the other way, so the one just seen cannot be peeked at.
        assertTrue(g.openCards.getValue("Подорожі").first != asked)
        assertFalse(g.repository.progress.value.settings.recallCards)
        // The same way again changes nothing.
        val shown = g.openCards.getValue("Подорожі").first
        clickTag("mode:flip")
        compose.waitForIdle()
        assertEquals(shown, g.openCards.getValue("Подорожі").first)
        assertTrue(has("flip-card"))
        assertFalse(has("recall-card"))
        clickTag("mode:write")
        assertTrue(has("recall-card"))
        assertTrue(g.repository.progress.value.settings.recallCards)
    }

    @Test
    fun aWordsPageShowsItsLevelsAndWhenTheNextCanCome() {
        val g = testGraph()
        val bog = g.repository.findWord("bog")!!
        launch(Route.WordDetails("bog"), g)
        assertEquals(listOf("Нове"), texts("level-name"))
        // Just the names of the stages.
        assertTrue(exists("Знайоме"))
        assertTrue(exists("Вивчене"))
        assertFalse(exists("після попереднього", substring = true))
        compose.runOnUiThread { g.repository.grade(bog, true) }
        compose.waitForIdle()
        // Counted today: the next level tomorrow at the earliest.
        assertEquals(listOf("Знайоме"), texts("level-name"))
        assertTrue(exists("відкриється завтра", substring = true))
        assertTrue(has("counted-today"))
        compose.runOnUiThread { g.repository.know(listOf(bog), box = 3, dueAt = g.repository.progress.value.cards.getValue("bog").dueAt + 2 * app.danskly.core.time.FixedClock.DAY_MILLIS) }
        compose.waitForIdle()
        assertFalse(exists("відкриється завтра", substring = true))
        assertFalse(has("counted-today"))
    }

    @Test
    fun aLevelCountedTodayAfterAWaitSaysTheDateOfTheNext() {
        val clock = app.danskly.core.time.FixedClock(20_000 * app.danskly.core.time.FixedClock.DAY_MILLIS)
        val g = testGraph(clock = clock)
        val hus = g.repository.findWord("hus")!!
        g.repository.grade(hus, true)
        clock.advanceDays(1)
        g.repository.grade(hus, true)
        launch(Route.WordDetails("hus"), g)
        assertEquals(listOf("Запам’ятовується"), texts("level-name"))
        val date = app.danskly.core.text.TextTools.dayAndMonth(clock.today().plusDays(3))
        assertEquals(listOf("Сьогодні вже зараховано. Наступний етап відкриється $date."), texts("counted-today"))
    }

    @Test
    fun cardsCanAskTheOtherWayFromDanish() {
        val g = testGraph(recallCards = true)
        launch(Route.Cards("Подорожі"), g)
        compose.waitForIdle()
        val asked = g.openCards.getValue("Подорожі").first
        assertTrue(exists("Українська"))
        clickTag("direction")
        compose.waitForIdle()
        assertTrue(g.repository.progress.value.settings.cardsFromDanish)
        // A new word, shown in Danish (and it can be heard); any one of its meanings is right.
        val word = g.repository.wordsIn("Подорожі").first { it.danish == g.openCards.getValue("Подорожі").first }
        assertTrue(word.danish != asked)
        assertEquals(listOf(word.display), texts("recall-prompt"))
        assertTrue(exists("Напиши українською"))
        tag("recall-input").performTextInput(app.danskly.core.text.TextTools.meaningList(word.ukrainian).last())
        clickTag("recall-check")
        assertEquals(listOf("Правильно"), texts("recall-verdict"))
        clickTag("recall:GOOD")
        // Said in Ukrainian; «Не пам’ятаю» shows the whole translation.
        activityResults.result = heard("щось зовсім інше")
        clickTag("recall-speak")
        assertEquals(listOf("Правильна відповідь"), texts("recall-verdict"))
        clickTag("recall-next")
        clickTag("recall-reveal")
        assertEquals(listOf("Правильна відповідь"), texts("recall-verdict"))
        // Turned cards go the same way: Danish on the front, heard at once.
        clickTag("mode:flip")
        val shown = g.repository.wordsIn("Подорожі").first { it.danish == g.openCards.getValue("Подорожі").first }
        assertTrue(exists(shown.display))
        assertTrue(exists("торкнись, щоб побачити переклад"))
        assertTrue(has("speak-shown"))
        click("Автоозвучення")
        assertTrue(speaker.spoken.isNotEmpty())
        clickTag("flip-card")
        assertTrue(exists(shown.ukrainian))
        // And back to Ukrainian first.
        clickTag("direction")
        assertFalse(g.repository.progress.value.settings.cardsFromDanish)
        assertTrue(exists("торкнись, щоб побачити данською"))
    }

    @Test
    fun theDailyReviewAsksTheChosenWayToo() {
        val g = testGraph()
        g.repository.updateSettings { it.copy(cardsFromDanish = true, autoSpeak = true) }
        launch(Route.Review, g)
        val first = g.repository.todaysReview().first()
        assertTrue(exists(first.display))
        assertTrue(speaker.spoken.isNotEmpty())
        clickTag("flip-card")
        assertTrue(exists(first.ukrainian))
    }
}
