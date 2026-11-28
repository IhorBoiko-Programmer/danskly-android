package app.danskly.ui

import android.net.Uri
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.performTextInput
import app.danskly.core.ai.AiErrorKind
import app.danskly.core.learning.LearningRepository
import app.danskly.core.navigation.Route
import app.danskly.feature.photo.CANNOT_READ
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
    fun homeTileOpensTheScreen() {
        launch()
        clickTag("tile:Слова з фото")
        assertEquals(Route.PhotoWords, graph.navigator.current)
        assertTrue(exists("Сфотографуй лист", substring = true))
    }

    @Test
    fun photoFromTheCameraBecomesWordsToPickTranslateAndAdd() {
        launch(Route.PhotoWords)
        activityResults.result = true
        click("📷 Сфотографувати")
        assertTrue(reader.images.single().startsWith("content://"))
        assertTrue(hasTag("pick:beboere"))
        assertTrue(hasTag("known:mandag"))

        clickTag("pick:beboere")
        clickTag("pick:ulejligheden")
        clickTag("pick:beklager")
        tag("pick:beboere").assertIsSelected()
        click("✨ Перекласти вибрані (3)")
        val prompt = ai.requests.last().last().content
        assertTrue(prompt.contains("beboere, beklager, ulejligheden"))
        assertTrue(exists("мешканець"))

        clickTag("remove:ulejlighed")
        assertFalse(exists("незручність"))
        click("Додати в «Мої слова» (2)")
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
        click("🖼️ З галереї")
        assertEquals(listOf("content://media/photo/1"), reader.images)
        assertTrue(hasTag("pick:beboere"))
    }

    @Test
    fun cancelledCameraOrGalleryChangesNothing() {
        launch(Route.PhotoWords)
        activityResults.result = false
        click("📷 Сфотографувати")
        activityResults.result = null
        click("🖼️ З галереї")
        assertTrue(reader.images.isEmpty())
        assertEquals(2, activityResults.inputs.size)
    }

    @Test
    fun phoneWithoutACameraApp() {
        launch(Route.PhotoWords)
        activityResults.noApp = true
        click("📷 Сфотографувати")
        assertTrue(exists(NO_APP))
    }

    @Test
    fun unreadableOrEmptyPhotos() {
        launch(Route.PhotoWords, testGraph(textReader = FakeTextReader(error = IOException("blurry"))))
        activityResults.result = true
        click("📷 Сфотографувати")
        assertTrue(exists(CANNOT_READ))
        reader.error = null
        reader.text = "  "
        click("📷 Сфотографувати")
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
}
