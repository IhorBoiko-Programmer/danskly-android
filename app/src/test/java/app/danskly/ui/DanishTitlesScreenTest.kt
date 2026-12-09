package app.danskly.ui

import app.danskly.core.navigation.Route
import app.danskly.support.UiTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Danish names stand only under page titles (and on topic tiles); section headings, rows and home tiles stay quiet. */
class DanishTitlesScreenTest : UiTest() {

    @Test
    fun homeHasNoDanishLines() {
        launch()
        listOf("I dag", "Læsning", "Grammatik", "Udtale", "Skrivning", "Lynquiz", "AI-træner")
            .forEach { assertFalse(it, has("da:$it")) }
        click("Граматика")
        assertTrue(has("da:Grammatik"))
        assertFalse(has("da:Udsagnsord"))
        click("Типові помилки")
        assertTrue(has("da:Typiske fejl"))
        assertFalse(has("da:hvis eller om"))
    }

    @Test
    fun wordsKeepTopicNamesButNotGroups() {
        launch(Route.Topics)
        assertTrue(has("da:Ord"))
        assertFalse(has("da:Hverdagsliv"))
        assertTrue(has("da:Sundhed"))
        clickTag("topic:Здоров’я")
        assertTrue(has("da:Sundhed"))
    }

    @Test
    fun readingAndWritingTitlesOnly() {
        launch(Route.ReadingList)
        assertTrue(has("da:Læsning"))
        assertFalse(has("da:Besked fra sprogskolen"))
        graph.navigator.open(Route.Reading(0))
        compose.waitForIdle()
        assertTrue(has("da:Besked fra sprogskolen"))
        graph.navigator.open(Route.WritingList)
        compose.waitForIdle()
        assertTrue(has("da:Skrivning"))
        assertFalse(has("da:Formelt brev"))
    }

    @Test
    fun exercisesAndExam() {
        launch(Route.Exercises)
        assertTrue(has("da:Opgaver"))
        listOf("Mine fejl", "Prøve", "Øvelser", "Lidt af det hele", "Tal højt").forEach { assertFalse(it, has("da:$it")) }
        click("Іспит PD2")
        assertTrue(has("da:Prøve i Dansk 2"))
        listOf("Sådan foregår prøven", "Øveprøve", "Læsning 1", "Mundtlig prøve med AI").forEach { assertFalse(it, has("da:$it")) }
        graph.navigator.open(Route.Pronunciation)
        compose.waitForIdle()
        assertTrue(has("da:Udtale"))
    }
}
