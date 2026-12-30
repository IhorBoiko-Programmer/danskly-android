package app.danskly.core.text

import org.junit.Assert.assertEquals
import org.junit.Test

class TextToolsTest {

    @Test
    fun datesReadAsDayAndMonth() {
        assertEquals("24 грудня", TextTools.dayAndMonth(java.time.LocalDate.of(2026, 12, 24)))
        assertEquals("1 січня", TextTools.dayAndMonth(java.time.LocalDate.of(2027, 1, 1)))
    }

    @Test
    fun daysAreCountedInWords() {
        assertEquals(listOf("1 день", "3 дні", "5 днів", "11 днів", "12 днів", "21 день", "22 дні", "114 днів"), listOf(1, 3, 5, 11, 12, 21, 22, 114).map { TextTools.days(it) })
    }

    @Test
    fun meaningsComeApartAndApostrophesMatch() {
        assertEquals(listOf("ой", "гей"), TextTools.meaningList("ой, гей (вигук)"))
        assertEquals("Усе гаразд, нічого страшного.", TextTools.tidyMeaning("Усе гаразд; нічого страшного."))
        assertEquals("Що ти робиш? Чим займаєшся?", TextTools.tidyMeaning("Що ти робиш? / Чим займаєшся?"))
        assertEquals("неправильно, неправда", TextTools.tidyMeaning("неправильно / неправда"))
        assertEquals("пам’ятати, з’їсти", TextTools.tidyMeaning("пам'ятати, зʼїсти"))
        assertEquals(TextTools.normalize("пам’ять"), TextTools.normalize("пам’ять"))
        assertEquals(TextTools.normalize("пам’ять"), TextTools.normalize("памʼять"))
    }

    @Test
    fun theSentenceAWordWasMetInIsFoundAndCanBeAskedWithAGap() {
        val text = "Hej Anna.\nVi bor i Aarhus. Min nabo er en god beboer! Han går hjem."
        assertEquals("Min nabo er en god *beboer*!", TextTools.sentenceWith(text, "beboer"))
        // Any case, but only the whole word.
        assertEquals("*Vi* bor i Aarhus.", TextTools.sentenceWith(text, "vi"))
        assertEquals(null, TextTools.sentenceWith(text, "bo"))
        assertEquals("Han _____ hjem." to "går", TextTools.gap("Han *går* hjem."))
    }

    @Test
    fun meaningsAreListedWithCommas() {
        assertEquals("тонути, ковтати", TextTools.meanings("тонути; ковтати"))
        assertEquals("a, b, c", TextTools.meanings("a ;b;  c"))
        assertEquals("книга", TextTools.meanings("книга"))
    }

    @Test
    fun normalizeIgnoresCasePunctuationAndSpaces() {
        assertEquals("en bok", TextTools.normalize("  En   Bok. "))
        assertEquals("hvad hedder du", TextTools.normalize("«Hvad hedder du?»"))
    }

    @Test
    fun levenshteinCountsEdits() {
        assertEquals(0, TextTools.levenshtein("bog", "bog"))
        assertEquals(1, TextTools.levenshtein("bog", "bok"))
        assertEquals(1, TextTools.levenshtein("bog", "bogs"))
        assertEquals(3, TextTools.levenshtein("", "abc"))
        assertEquals(2, TextTools.levenshtein("bgo", "bog"))
    }

    @Test
    fun forSpeechCleansMarkup() {
        assertEquals("at bo, jeg bor", TextTools.forSpeech("at bo → jeg bo*r*"))
        assertEquals("at være, var, været", TextTools.forSpeech("at være – var – været"))
        assertEquals("Jeg tror at, Jeg tror", TextTools.forSpeech("Jeg tror at / Jeg tror"))
    }

    @Test
    fun removesSpeakerNames() {
        assertEquals("Hej.\nGoddag.", TextTools.withoutSpeakerNames("Sekretær: Hej.\nAhmad: Goddag."))
    }

    @Test
    fun splitsSentencesButKeepsAbbreviations() {
        assertEquals(listOf("Hej!", "Kan I komme i dag kl. 14.30?", "Ja."), TextTools.sentences("Hej! Kan I komme i dag kl. 14.30? Ja."))
        assertEquals(listOf("Ø. øl"), TextTools.sentences("Ø. øl"))
        assertEquals(listOf("a", "b"), TextTools.sentences("a\n\n b"))
    }

    @Test
    fun highlightsSplitMarkedParts() {
        assertEquals(
            listOf(TextSegment("Jeg ", false), TextSegment("bor", true), TextSegment(" her.", false)),
            TextTools.highlights("Jeg *bor* her."),
        )
        assertEquals(listOf(TextSegment("bog", false), TextSegment("en", true)), TextTools.highlights("bog*en*"))
    }
}
