package app.danskly.core.learning

import app.danskly.core.TestContent
import app.danskly.core.model.Article
import app.danskly.core.model.Word
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WordLookupTest {

    private val content = TestContent.content
    private val custom = mutableListOf<Word>()
    private val lookup = WordLookup({ content.words + custom }, WordFormsBuilder(content), content.details)

    @Test
    fun findsBaseFormsAndInflectedForms() {
        assertEquals("bog", lookup.find("bøger")?.danish)
        assertEquals("bog", lookup.find("Bogen,")?.danish)
        assertEquals("at gå", lookup.find("gik")?.danish)
        assertEquals("at gå", lookup.find("gået")?.danish)
        assertEquals("kommune", lookup.find("kommunen.")?.danish)
        assertEquals("at kunne", lookup.find("kan")?.danish)
        assertEquals("at skulle", lookup.find("skal")?.danish)
        assertEquals("kontor", lookup.find("kontoret")?.danish)
        assertEquals("at øve sig", lookup.find("øve")?.danish)
        assertEquals("december", lookup.find("december")?.danish)
        assertEquals("klokke", lookup.find("klokken")?.danish)
    }

    @Test
    fun formsMissingFromTheTablesAreFoundByTheirEnding() {
        assertEquals(LookupResult(lookup.find("rejse")!!, sure = false), lookup.lookUp("rejsens"))
        assertEquals("stor", lookup.find("største")?.danish)
        assertEquals(false, lookup.lookUp("største")?.sure)
        assertEquals(true, lookup.lookUp("kontoret")?.sure)
        // Too little left after the ending: no guess.
        assertNull(lookup.find("ise"))
    }

    @Test
    fun shortEverydayWordsAreInTheDictionary() {
        for (w in listOf("jeg", "du", "det", "på", "i", "ikke", "at", "mig", "hende", "vores", "som", "mange")) {
            assertEquals(w, lookup.find(w)?.danish)
        }
        // Plural pronouns are words of their own now, with their own explanations.
        assertEquals("mine", lookup.find("mine")?.danish)
        assertEquals("andre", lookup.find("andre")?.danish)
    }

    @Test
    fun unknownWordsAndEmptyTokensFindNothing() {
        assertNull(lookup.find("xyzzy"))
        assertNull(lookup.find("..."))
    }

    @Test
    fun aWordTheLearnerAddsIsFoundAfterwards() {
        assertNull(lookup.find("kanelsnegle"))
        custom += Word("kanelsnegl", "булочка з корицею", LearningRepository.MY_WORDS, Article.EN, isCustom = true)
        assertEquals("kanelsnegl", lookup.find("kanelsnegl")?.danish)
    }

    @Test
    fun formsWithHelpersAndAlternativesGiveSingleWords() {
        assertEquals(listOf("spist"), WordLookup.spellingsIn("har spist"))
        assertEquals(listOf("bog", "bøger"), WordLookup.spellingsIn("en bog / bøger"))
        assertEquals(listOf("moderne"), WordLookup.spellingsIn("mere moderne"))
        assertEquals(listOf("spis"), WordLookup.spellingsIn("spis!"))
        assertTrue(WordLookup.spellingsIn("не вживається").isEmpty())
        assertTrue(WordLookup.spellingsIn("—").isEmpty())
    }

    @Test
    fun aLineSplitsIntoTappableWordsSpeakersAndNumbers() {
        val pieces = WordLookup.pieces("Anna:  Jeg købte 2 bøger, ikke?")
        assertEquals(listOf("Anna:", "Jeg", "købte", "2", "bøger,", "ikke?"), pieces.map { it.text })
        assertEquals(listOf(null, "Jeg", "købte", null, "bøger", "ikke"), pieces.map { it.word })
        assertTrue(pieces.first().isSpeaker)
        assertEquals(listOf(false, false, false, false, false), pieces.drop(1).map { it.isSpeaker })
        // A name with a colon later in the line is just a word.
        assertEquals("Anna", WordLookup.pieces("Sig hej til Anna:").last().word)
        assertTrue(WordLookup.pieces("").isEmpty())
        assertEquals(listOf<String?>(null), WordLookup.pieces("–").map { it.word })
    }

    @Test
    fun almostEveryWordInTheReadingTextsIsFound() {
        val words = content.reading.flatMap { t -> t.danish.split('\n').flatMap { WordLookup.pieces(it) } }.mapNotNull { it.word }
        val found = words.count { lookup.find(it) != null }
        // Names, rare words and some forms are not in the dictionary, but most words are.
        assertTrue("found $found of ${words.size}", found * 100 / words.size >= 85)
    }
}
