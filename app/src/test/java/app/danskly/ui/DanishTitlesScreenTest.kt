package app.danskly.ui

import androidx.compose.ui.test.hasTestTag
import app.danskly.core.navigation.Route
import app.danskly.support.UiTest
import org.junit.Assert.assertTrue
import org.junit.Test

/** Danish names under the Ukrainian headings. */
class DanishTitlesScreenTest : UiTest() {

    private fun has(tag: String) = compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun homeTilesAndMainScreens() {
        launch()
        listOf("I dag", "Ord", "Opgaver", "Læsning og lytning", "Grammatik", "Udtale", "Skrivning", "Lynquiz", "AI-træner", "Mine fremskridt")
            .forEach { assertTrue(it, has("da:$it")) }
        click("Граматика")
        assertTrue(has("da:Grammatik"))
        assertTrue(has("da:Udsagnsord"))
        click("Типові помилки")
        assertTrue(has("da:Typiske fejl"))
        assertTrue(has("da:hvis eller om"))
    }

    @Test
    fun wordsTopicsAndGroups() {
        launch(Route.Topics)
        assertTrue(has("da:Ord"))
        assertTrue(has("da:Hverdagsliv"))
        assertTrue(has("da:Sundhed"))
        clickTag("topic:Здоров’я")
        assertTrue(has("da:Sundhed"))
    }

    @Test
    fun readingAndWriting() {
        launch(Route.ReadingList)
        assertTrue(has("da:Læsning og lytning"))
        assertTrue(has("da:Besked fra sprogskolen"))
        graph.navigator.open(Route.WritingList)
        compose.waitForIdle()
        assertTrue(has("da:Skrivning"))
        assertTrue(has("da:Formelt brev"))
    }

    @Test
    fun exercisesAndPronunciation() {
        launch(Route.Exercises)
        listOf("Opgaver", "Mine fejl", "Prøve", "Prøve i Dansk 2", "Øvelser", "Lidt af det hele", "Diktat", "Lytning og tale", "Tal på dansk", "Tal højt")
            .forEach { assertTrue(it, has("da:$it")) }
        click("Іспит PD2")
        listOf("Sådan foregår prøven", "Øveprøve", "Læsning 1", "Skriftlig fremstilling", "Mundtlig prøve med AI").forEach { assertTrue(it, has("da:$it")) }
        graph.navigator.open(Route.Pronunciation)
        compose.waitForIdle()
        assertTrue(has("da:Udtale"))
    }
}
