package app.danskly.ui

import android.net.Uri
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.performTextInput
import app.danskly.core.ai.AiErrorKind
import app.danskly.core.learning.LearningRepository
import app.danskly.core.navigation.Route
import app.danskly.feature.photo.CANNOT_READ
import app.danskly.feature.photo.FIXED
import app.danskly.feature.photo.NOTHING_BACK
import app.danskly.feature.photo.NO_APP
import app.danskly.feature.photo.NO_TEXT
import app.danskly.support.FakeAiClient
import app.danskly.support.FakeTextReader
import app.danskly.support.UiTest
import app.danskly.support.testGraph
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoWordsTest : UiTest() {

    private val reader: FakeTextReader get() = graph.textReader as FakeTextReader

    private fun hasTag(tag: String) = compose.onAllNodes(androidx.compose.ui.test.hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun aTextOfKnownWordsOnlyHasNothingToPick() {
        launch(Route.PhotoWords)
        tag("photo-text").performTextInput("mandag")
        compose.waitForIdle()
        assertTrue(hasTag("known:mandag"))
        assertFalse(hasTag("select-all"))
        assertTrue(exists("Уже в словнику · 1"))
    }

    @Test
    fun wordsSectionOpensTheScreen() {
        launch(Route.Topics)
        clickTag("action:З фото")
        assertEquals(Route.PhotoWords, graph.navigator.current)
        assertTrue(exists("Сфотографуй лист", substring = true))
    }

    @Test
    fun photoFromTheCameraBecomesWordsToPickTranslateAndAdd() {
        launch(Route.PhotoWords)
        activityResults.result = true
        clickTag("source:camera")
        assertTrue(reader.images.single().startsWith("content://"))
        assertTrue(hasTag("pick:beboere"))
        assertTrue(hasTag("known:mandag"))

        clickTag("pick:beboere")
        clickTag("pick:ulejligheden")
        clickTag("pick:beklager")
        tag("pick:beboere").assertIsSelected()
        // «Вибрати всі» picks every new word; «Зняти вибір» clears them.
        clickTag("select-all")
        assertTrue(exists("Зняти вибір"))
        clickTag("select-all")
        assertTrue(exists("Вибрати всі"))
        clickTag("pick:beboere")
        clickTag("pick:ulejligheden")
        clickTag("pick:beklager")
        assertTrue(exists("✓ beboere"))
        assertTrue(exists("Уже в словнику", substring = true))
        click("✨ Перекласти вибрані (3)")
        val prompt = ai.requests.last().last().content
        assertTrue(prompt.contains("beboere, beklager, ulejligheden"))
        assertTrue(exists("мешканець"))

        clickTag("remove:ulejlighed")
        assertFalse(exists("незручність"))
        assertTrue(hasTag("topic:beboer"))
        click("Додати слова (2)")
        assertTrue(exists("Додано слів: 1 · Уже були в словнику: 1"))
        assertNotNull(graph.repository.findWord("beboer"))
        click("Відкрити «Мої слова» ›")
        assertEquals(Route.Topic(LearningRepository.MY_WORDS), graph.navigator.current)
    }

    @Test
    fun aPickedWordCanBeUnpicked() {
        launch(Route.PhotoWords)
        tag("photo-text").performTextInput("Jeg elsker kanelsnegle")
        clickTag("pick:kanelsnegle")
        assertTrue(exists("✨ Перекласти вибрані (1)"))
        clickTag("pick:kanelsnegle")
        text("Вибери слова, щоб перекласти").assertIsNotEnabled()
    }

    @Test
    fun knownWordOpensItsPage() {
        launch(Route.PhotoWords)
        tag("photo-text").performTextInput("Vi ses på mandag")
        clickTag("known:mandag")
        assertEquals(Route.WordDetails("mandag"), graph.navigator.current)
    }

    @Test
    fun photoFromTheGallery() {
        launch(Route.PhotoWords)
        activityResults.result = Uri.parse("content://media/photo/1")
        clickTag("source:gallery")
        assertEquals(listOf("content://media/photo/1"), reader.images)
        assertTrue(hasTag("pick:beboere"))
    }

    @Test
    fun cancelledCameraOrGalleryChangesNothing() {
        launch(Route.PhotoWords)
        activityResults.result = false
        clickTag("source:camera")
        activityResults.result = null
        clickTag("source:gallery")
        assertTrue(reader.images.isEmpty())
        assertEquals(2, activityResults.inputs.size)
    }

    @Test
    fun phoneWithoutACameraApp() {
        launch(Route.PhotoWords)
        activityResults.noApp = true
        clickTag("source:camera")
        assertTrue(exists(NO_APP))
    }

    @Test
    fun unreadableOrEmptyPhotos() {
        launch(Route.PhotoWords, testGraph(textReader = FakeTextReader(error = IOException("blurry"))))
        activityResults.result = true
        clickTag("source:camera")
        assertTrue(exists("$CANNOT_READ\n(blurry)"))
        reader.error = null
        reader.text = "  "
        clickTag("source:camera")
        assertTrue(exists(NO_TEXT))
    }

    @Test
    fun withoutAServerWordsCannotBeTranslated() {
        launch(Route.PhotoWords, testGraph(serverUrl = ""))
        tag("photo-text").performTextInput("kanelsnegle")
        clickTag("pick:kanelsnegle")
        assertTrue(exists("Щоб перекласти слова, вкажи сервер ШІ в Налаштуваннях."))
        text("✨ Перекласти вибрані (1)").assertIsNotEnabled()
    }

    @Test
    fun aiErrorsAndEmptyAnswersAreShown() {
        val fake = FakeAiClient(error = AiErrorKind.UNAVAILABLE)
        launch(Route.PhotoWords, testGraph(ai = fake))
        tag("photo-text").performTextInput("kanelsnegle")
        clickTag("pick:kanelsnegle")
        click("✨ Перекласти вибрані (1)")
        assertTrue(exists(AiErrorKind.UNAVAILABLE.message))
        fake.error = null
        fake.reply = { "[]" }
        click("✨ Перекласти вибрані (1)")
        assertTrue(exists(NOTHING_BACK))
    }

    @Test
    fun aiFixesWhatTheRecognizerMisread() {
        val misread = FakeTextReader.SAMPLE.replace("æ", "ae").replace("å", "a")
        launch(Route.PhotoWords, testGraph(textReader = FakeTextReader(text = misread)))
        activityResults.result = true
        clickTag("source:camera")
        assertTrue(exists(FIXED))
        assertTrue(ai.requests.last().last().content.contains("Kaere beboere!\nPa mandag"))
        assertTrue(hasTag("pick:ulejligheden"))
        assertTrue(hasTag("pick:kære"))
    }

    @Test
    fun anAiAnswerThatIsNoCorrectionIsIgnored() {
        launch(Route.PhotoWords, testGraph(ai = FakeAiClient(reply = { "   " }), textReader = FakeTextReader(text = "Bornene leger")))
        activityResults.result = true
        clickTag("source:camera")
        assertTrue(exists("Bornene leger"))
        assertFalse(exists(FIXED))
    }

    @Test
    fun withoutAiTheDictionaryStillFixesDanishLetters() {
        val reader = FakeTextReader(text = "Bornene leger")
        launch(Route.PhotoWords, testGraph(ai = FakeAiClient(error = AiErrorKind.UNAVAILABLE), textReader = reader))
        activityResults.result = true
        clickTag("source:camera")
        assertTrue(exists("Bornene leger"))
        assertFalse(exists(FIXED))
        assertTrue(hasTag("known:børnene"))
    }

    @Test
    fun withoutAServerTheRecognizedTextIsKept() {
        launch(Route.PhotoWords, testGraph(serverUrl = "", textReader = FakeTextReader(text = "Bornene leger")))
        activityResults.result = true
        clickTag("source:camera")
        assertTrue(exists("Bornene leger"))
        assertTrue(ai.requests.isEmpty())
    }
}
