package app.danskly.ui

import androidx.compose.ui.test.performScrollTo
import app.danskly.core.TestContent
import app.danskly.core.ai.AiErrorKind
import app.danskly.core.learning.LearningRepository
import app.danskly.core.learning.WordLookup
import app.danskly.core.navigation.Route
import app.danskly.support.FakeAiClient
import app.danskly.support.UiTest
import app.danskly.support.testGraph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tapping a word in a reading text: its translation, its page, and new words for «Мої слова». */
class ReadingWordsTest : UiTest() {

    /** The tag of the first word in text [index] that the dictionary does (or does not) know. */
    private fun wordTag(index: Int, known: Boolean, exact: Boolean = true): Pair<String, String> {
        val text = graph.repository.content.reading[index].danish
        text.split('\n').forEachIndexed { li, line ->
            WordLookup.pieces(line).forEachIndexed { pi, piece ->
                val word = piece.word ?: return@forEachIndexed
                val r = graph.lookup.lookUp(word)
                val ok = if (known) r != null && r.sure == exact else r == null
                if (ok) return "w:$li:$pi" to word
            }
        }
        error("no such word in text $index")
    }

    private fun tapWord(tag: String) {
        tag(tag).performScrollTo()
        clickTag(tag)
    }

    @Test
    fun aKnownWordShowsItsTranslationAndOpensItsPage() {
        launch(Route.Reading(0))
        assertTrue(exists("Натисни на слово"))
        assertTrue(exists("і побачиш переклад"))
        val (tag, word) = wordTag(0, known = true)
        tapWord(tag)
        val found = graph.lookup.find(word)!!
        assertTrue(exists(found.ukrainian))
        click("Сторінка слова ›")
        assertEquals(Route.WordDetails(found.danish), graph.navigator.current)
    }

    @Test
    fun aKnownWordCardShowsTheDictionaryFormAndCloses() {
        launch(Route.Reading(0))
        val (tag, word) = wordTag(0, known = true)
        tapWord(tag)
        val w = graph.lookup.find(word)!!
        val shown = if (w.danish.equals(word, true) || w.verbBase.equals(word, true)) w.display else "$word → ${w.display}"
        assertTrue(exists(shown))
        assertFalse(exists("Мабуть, це форма цього слова"))
        clickTag("close-card")
        assertFalse(hasCard())
    }

    @Test
    fun aGuessFromTheEndingSaysItMayBeWrong() {
        val texts = TestContent.content.reading
        val probe = testGraph()
        // The first text with a word that is only guessed from its ending.
        val (index, tag) = texts.indices.firstNotNullOf { i ->
            texts[i].danish.split('\n').withIndex().firstNotNullOfOrNull { (li, line) ->
                WordLookup.pieces(line).withIndex().firstOrNull { (_, p) -> p.word?.let { probe.lookup.lookUp(it)?.sure } == false }?.let { "w:$li:${it.index}" }
            }?.let { i to it }
        }
        launch(Route.Reading(index))
        tapWord(tag)
        assertTrue(exists("Мабуть, це форма цього слова"))
    }

    @Test
    fun tappingTheSameWordAgainClosesTheCard() {
        launch(Route.Reading(0))
        val (tag, _) = wordTag(0, known = true)
        tapWord(tag)
        assertTrue(hasCard())
        tapWord(tag)
        assertFalse(hasCard())
    }

    private fun hasCard() = compose.onAllNodes(androidx.compose.ui.test.hasTestTag("word-card")).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun anUnknownWordIsTranslatedByTheAiAndAddedToMyWords() {
        launch(Route.Reading(0))
        val (tag, word) = wordTag(0, known = false)
        tapWord(tag)
        assertTrue(exists("Цього слова немає в словнику"))
        click("✨ Перекласти з ШІ")
        val prompt = ai.requests.last().last().content
        assertTrue(prompt.contains(word))
        assertTrue(exists("мешканець"))
        click("➕ Додати в «${LearningRepository.MY_WORDS}»")
        assertTrue(exists("Додано в «${LearningRepository.MY_WORDS}» ✓"))
        assertNotNull(graph.repository.findWord("beboer"))
        assertFalse(exists("➕ Додати в «${LearningRepository.MY_WORDS}»"))
        // The sentence it was met in is kept for its card, the word marked.
        assertTrue(graph.repository.progress.value.contexts.getValue("beboer").lowercase().contains("*${word.lowercase()}*"))
    }

    @Test
    fun aWordThatFitsATopicIsOfferedThere() {
        launch(Route.Reading(0), testGraph(ai = FakeAiClient(reply = { """["en hospitalsseng|лікарняне ліжко"]""" })))
        val (tag, _) = wordTag(0, known = false)
        tapWord(tag)
        click("✨ Перекласти з ШІ")
        assertTrue(exists("Або в «${LearningRepository.MY_WORDS}»"))
        click("➕ Додати в «Здоров’я»")
        assertTrue(exists("Додано в «Здоров’я» ✓"))
        assertEquals("Здоров’я", graph.repository.findWord("hospitalsseng")!!.topic)
    }

    @Test
    fun theAiNamesTheTopicForANewWord() {
        val fake = FakeAiClient(reply = { """["en plast|пластик|Дім і побут"]""" })
        launch(Route.Reading(0), testGraph(ai = fake))
        val (tag, _) = wordTag(0, known = false)
        tapWord(tag)
        click("✨ Перекласти з ШІ")
        assertTrue(fake.requests.last().last().content.contains("Дім і побут"))
        click("➕ Додати в «Дім і побут»")
        assertEquals("Дім і побут", graph.repository.findWord("plast")!!.topic)
    }

    @Test
    fun aFittingWordCanStillGoToMyWords() {
        launch(Route.Reading(0), testGraph(ai = FakeAiClient(reply = { """["en hospitalsseng|лікарняне ліжко"]""" })))
        val (tag, _) = wordTag(0, known = false)
        tapWord(tag)
        click("✨ Перекласти з ШІ")
        click("Або в «${LearningRepository.MY_WORDS}»")
        assertEquals(LearningRepository.MY_WORDS, graph.repository.findWord("hospitalsseng")!!.topic)
    }

    @Test
    fun aWordAlreadyInTheDictionaryIsNotAddedTwice() {
        launch(Route.Reading(0), testGraph(ai = FakeAiClient(reply = { """["en bog|книга"]""" })))
        val (tag, _) = wordTag(0, known = false)
        tapWord(tag)
        click("✨ Перекласти з ШІ")
        click("➕ Додати в «${LearningRepository.MY_WORDS}»")
        assertTrue(exists("Це слово вже є в словнику: en bog"))
    }

    @Test
    fun aiErrorsCanBeRetriedAndEmptyAnswersAreShown() {
        val fake = FakeAiClient(error = AiErrorKind.UNAVAILABLE)
        launch(Route.Reading(0), testGraph(ai = fake))
        val (tag, _) = wordTag(0, known = false)
        tapWord(tag)
        click("✨ Перекласти з ШІ")
        assertTrue(exists(AiErrorKind.UNAVAILABLE.message))
        fake.error = null
        fake.reply = { "[]" }
        click("✨ Спробувати ще раз")
        assertTrue(exists(app.danskly.feature.reading.NOTHING_FOUND))
    }

    @Test
    fun withoutAServerUnknownWordsSayWhereToSetIt() {
        launch(Route.Reading(0), testGraph(serverUrl = ""))
        val (tag, _) = wordTag(0, known = false)
        tapWord(tag)
        assertTrue(exists("Щоб перекласти незнайоме слово, вкажи сервер ШІ в Налаштуваннях."))
    }

    @Test
    fun theTranslationHidesTheTappableText() {
        launch(Route.Reading(0))
        clickTag("translate-toggle")
        tag("reading-translation").assertExists()
        assertFalse(compose.onAllNodes(androidx.compose.ui.test.hasTestTag("reading-text")).fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun dialogueSpeakersAreNotTappable() {
        val i = TestContent.content.reading.indexOfFirst { t -> t.danish.lines().any { WordLookup.pieces(it).firstOrNull()?.isSpeaker == true } }
        launch(Route.Reading(i))
        val line = TestContent.content.reading[i].danish.split('\n').indexOfFirst { WordLookup.pieces(it).firstOrNull()?.isSpeaker == true }
        tag("w:$line:0").performScrollTo()
        clickTag("w:$line:0")
        assertFalse(hasCard())
    }
}
