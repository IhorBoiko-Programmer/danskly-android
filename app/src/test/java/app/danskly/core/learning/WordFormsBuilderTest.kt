package app.danskly.core.learning

import app.danskly.core.TestContent
import app.danskly.core.model.Article
import app.danskly.core.model.VerbEntry
import app.danskly.core.model.Word
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WordFormsBuilderTest {

    private val builder = WordFormsBuilder(TestContent.content)
    private fun forms(word: Word) = builder.formsOf(word)!!.rows.associate { it.label to it.form }

    @Test
    fun conjugatesIrregularMotionVerb() {
        val f = forms(Word("at gå", "йти", "T"))
        assertEquals("at gå", f["Інфінітив"])
        assertEquals("går", f["Теперішній"])
        assertEquals("gik", f["Минулий"])
        assertEquals("er / var gået", f["Førnutid / førdatid"])
        // Only the four tenses a learner needs.
        assertEquals(4, f.size)
        assertEquals(FormsKind.VERB, builder.formsOf(Word("at gå", "йти", "T"))!!.kind)
    }

    @Test
    fun handlesMixedAuxiliaryReflexiveDeponentAndModalVerbs() {
        assertEquals("har/er / havde/var rejst", forms(Word("at rejse", "", "T"))["Førnutid / førdatid"])
        val reflexive = forms(Word("at glæde sig", "", "T"))
        assertEquals("glæder sig", reflexive["Теперішній"])
        assertEquals("har / havde glædet sig", reflexive["Førnutid / førdatid"])
        val deponent = forms(Word("at synes", "", "T"))
        assertEquals("syntes", deponent["Минулий"])
        assertEquals("har / havde syntes", deponent["Førnutid / førdatid"])
    }

    @Test
    fun everyTenseHasAHint() {
        builder.conjugate(TestContent.content.verbs.getValue("spise")).forEach { assertTrue(it.label, it.hint != null) }
    }

    @Test
    fun imperativeRules() {
        assertEquals("spis", builder.imperative("spise"))
        assertEquals("kom", builder.imperative("komme"))
        assertEquals("gå", builder.imperative("gå"))
        assertEquals("se", builder.imperative("se"))
        assertEquals("bo", builder.imperative("bo"))
        assertEquals("sov", builder.imperative("sove"))
        assertEquals("tag", builder.imperative("tage"))
        assertEquals("ee", builder.imperative("eee"))
    }

    @Test
    fun nounAndAdjectiveTables() {
        val noun = builder.formsOf(Word("barn", "дитина", "T", Article.ET))!!
        assertEquals(FormsKind.NOUN, noun.kind)
        assertEquals(listOf("et barn", "barnet", "børn", "børnene"), noun.rows.map { it.form })
        val adj = builder.formsOf(Word("god", "добрий", "T"))!!
        assertEquals(FormsKind.ADJECTIVE, adj.kind)
        assertEquals("et godt …", adj.rows[1].form)
        assertEquals("bedst", adj.rows[4].form)
    }

    @Test
    fun returnsNullWhenNothingIsKnown() {
        assertNull(builder.formsOf(Word("at støvsuge", "", "T")))
        assertNull(builder.formsOf(Word("at stå op", "", "T")))
        assertNull(builder.formsOf(Word("barn", "", "T")))
        assertNull(builder.formsOf(Word("måske", "", "T")))
    }

    @Test
    fun findsGrammarExamplesWithTheWord() {
        val gaa = builder.formsOf(Word("at gå", "", "T"))!!
        val found = builder.examplesWith(gaa.spellings)
        assertTrue(found.isNotEmpty())
        assertTrue(found.all { !it.example.danish.contains('*') && it.example.danish.contains(' ') })
        assertTrue(builder.examplesWith(listOf("x")).isEmpty())
        assertEquals(2, builder.examplesWith(listOf("jeg"), limit = 2).size)
    }

    @Test
    fun customVerbEntryWithErAuxiliary() {
        val rows = builder.conjugate(VerbEntry("vågne", "vågner", "vågnede", "vågnet", "er")).associate { it.label to it.form }
        assertEquals("er / var vågnet", rows["Førnutid / førdatid"])
    }

    @Test
    fun oldEntriesAreCutToFourTenses() {
        val old = listOf(
            "Інфінітив" to "at smage til", "Теперішній" to "smager til", "Минулий" to "smagte til",
            "Перфект" to "har smagt til", "Плюсквамперфект" to "havde smagt til", "Майбутній" to "vil smage til",
            "Умовний" to "ville smage til", "Наказовий" to "smag til!", "Пасив" to "smages til",
        )
        assertEquals(
            listOf("Інфінітив" to "at smage til", "Теперішній" to "smager til", "Минулий" to "smagte til", "Førnutid / førdatid" to "har / havde smagt til"),
            WordFormsBuilder.trimVerbForms(old),
        )
        // Different endings stay whole; a lone perfect or an already joined line stays; nouns pass through.
        assertEquals("Førnutid / førdatid" to "har set", WordFormsBuilder.trimVerbForms(listOf("Інфінітив" to "at se", "Перфект" to "har set")).last())
        assertEquals("har / havde set", WordFormsBuilder.trimVerbForms(listOf("Інфінітив" to "at se", "Førnutid / førdatid" to "har / havde set", "Плюсквамперфект" to "havde set")).last().second)
        assertEquals(listOf("Інфінітив" to "at se"), WordFormsBuilder.trimVerbForms(listOf("Інфінітив" to "at se", "Пасив" to "ses")))
        val noun = listOf("Однина" to "en bog", "Множина" to "bøger")
        assertEquals(noun, WordFormsBuilder.trimVerbForms(noun))
        assertEquals("har x / havde y", WordFormsBuilder.trimVerbForms(listOf("Інфінітив" to "at x", "Перфект" to "har x", "Плюсквамперфект" to "havde y")).last().second)
        assertEquals("har / havde", WordFormsBuilder.trimVerbForms(listOf("Інфінітив" to "at x", "Перфект" to "har", "Плюсквамперфект" to "havde")).last().second)
    }

    @Test
    fun oldExampleLabelsFollow() {
        val ex = listOf(
            app.danskly.core.model.LabeledExample("Майбутній", "a", "b"),
            app.danskly.core.model.LabeledExample("Плюсквамперфект", "c", "d"),
            app.danskly.core.model.LabeledExample("Перфект", "e", "f"),
            app.danskly.core.model.LabeledExample("Робота", "g", "h"),
        )
        assertEquals(listOf("Førnutid / førdatid", "Førnutid / førdatid", "Робота"), WordFormsBuilder.trimVerbExamples(ex).map { it.label })
    }

    @Test
    fun joinedLinesAreReadInFull() {
        assertEquals("har spist, havde spist", WordFormsBuilder.spoken("har / havde spist"))
        assertEquals("har/er rejst, havde/var rejst", WordFormsBuilder.spoken("har/er / havde/var rejst"))
        assertEquals("gik", WordFormsBuilder.spoken("gik"))
        assertEquals("har / havde", WordFormsBuilder.spoken("har / havde"))
        assertEquals("a / b / c", WordFormsBuilder.spoken("a / b / c"))
    }
}
