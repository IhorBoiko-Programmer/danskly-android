package app.danskly.core.content

import app.danskly.core.TestContent
import app.danskly.core.model.Article
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks the real bundled content, so broken data never ships. */
class ContentParserTest {

    private val content = TestContent.content

    @Test
    fun loadsEverything() {
        assertEquals(52, content.topics.size)
        assertTrue(content.words.size >= 1100)
        assertEquals(12, content.grammar.size)
        assertTrue(content.ruleCount >= 150)
        // Every rule has a level.
        assertTrue(content.grammar.flatMap { it.rules }.all { it.level in 1..3 })
        // The tables of «Граматика».
        val verbs = content.tables.verbs
        assertTrue(verbs.size >= 100)
        assertEquals(verbs.size, verbs.map { it.infinitive }.toSet().size)
        assertTrue(verbs.all { it.ukrainian.isNotBlank() && it.auxiliary in setOf("har", "er", "har/er") })
        verbs.first { it.infinitive == "gå" }.let { assertEquals(listOf("går", "gik", "gået", "er"), listOf(it.present, it.past, it.participle, it.auxiliary)) }
        val adjectives = content.tables.adjectives
        assertEquals("bedre", adjectives.first { it.base == "god" }.comparative)
        assertTrue(adjectives.first { it.base == "god" }.irregular)
        assertTrue(adjectives.count { it.irregular } >= 10)
        assertEquals(15, content.writingTasks.size)
        assertEquals(setOf(1, 2, 3), content.writingTasks.map { it.level }.toSet())
        assertTrue(content.writingTasks.all { it.icon != "📝" && it.sample.length > 100 })
        assertEquals(12, content.writingPhrases.size)
        assertEquals(56, content.reading.size)
        // Meanings are listed with commas, in the dictionary and the verb table alike.
        assertTrue(content.words.none { ';' in it.ukrainian })
        assertTrue(content.tables.verbs.none { ';' in it.ukrainian })
        val topics = content.reading.filter { it.isTopic }
        assertEquals(16, topics.size)
        topics.forEach { t ->
            assertEquals(t.title, 6, t.words.size)
            assertEquals(t.title, 5, t.talk.size)
            assertTrue(t.title, t.talk.all { "?" in it.danish && it.ukrainian.isNotBlank() })
            assertTrue(t.title, t.talk.all { it.answer.danish.split(" ").size >= 25 && it.answer.ukrainian.isNotBlank() })
            assertEquals(t.title, 2, t.pictures.size)
            assertTrue(t.title, t.words.all { w -> content.topics.any { it.name == w.topic } })
        }
        assertTrue(content.reading.filterNot { it.isTopic }.all { it.words.isEmpty() && it.pictures.isEmpty() })
        assertEquals(setOf(1, 2, 3), content.reading.map { it.level }.toSet())
        content.reading.forEach { t -> assertTrue(t.title, t.questions.size == 3 && t.questions.all { it.options.size == 3 }) }
        assertTrue(content.verbs.size >= 130)
        assertTrue(content.nouns.isNotEmpty())
        assertTrue(content.adjectives.isNotEmpty())
        assertEquals(29, content.alphabet.size)
        assertEquals(18, content.sounds.size)
        assertEquals(11, ContentFiles.ALL.size)
    }

    @Test
    fun listeningHasSoundAlikeWordsSentencesAndDialogues() {
        val l = content.listening
        assertTrue(l.pairs.size >= 25)
        l.pairs.forEach { group -> assertTrue(group.size in 2..3 && group.map { it.danish }.toSet().size == group.size) }
        assertTrue(l.shadow.size >= 20)
        assertEquals(setOf(1, 2, 3), l.shadow.map { it.level }.toSet())
        assertTrue(l.dialogues.size >= 20)
        assertEquals(setOf(1, 2, 3), l.dialogues.map { it.level }.toSet())
        l.dialogues.forEach { d ->
            assertTrue(d.title, d.lines.size >= 4 && d.lines.all { it.who in setOf("A", "B") && it.ukrainian.isNotBlank() })
            assertTrue(d.title, d.questions.size == 3 && d.questions.all { it.options.size == 3 && it.answer in 0..2 })
        }
    }

    @Test
    fun usefulPhrasesHaveAtLeastTenAtEveryLevel() {
        val phrases = content.topics.filter { it.group == "Корисні вирази" }
        assertEquals(listOf("Листи й повідомлення", "Щоденні розмови", "Телефон і запис", "Думка й аргументи", "Прохання й проблеми", "Сталі фрази"), phrases.map { it.name })
        for (t in phrases) for (level in 1..3) {
            assertTrue("${t.name} $level", content.words.count { it.topic == t.name && it.level == level } >= 10)
        }
    }

    @Test
    fun partsOfSpeechHaveTheirOwnTopicsWithExplanations() {
        val small = content.topics.filter { it.group == "Службові слова" }
        assertEquals(
            listOf("Особові й присвійні", "Вказівні й неозначені", "Питальні й відносні слова", "Прийменники", "Місце й напрямок", "Сполучники", "Прислівники", "Частки й вигуки"),
            small.map { it.name },
        )
        assertEquals("Præpositioner", small.first { it.name == "Прийменники" }.danish)
        // Every grammar link points at a real section, and every word here is explained with examples.
        val sections = content.grammar.map { it.title }
        assertTrue(small.filter { it.grammar.isNotEmpty() }.all { it.grammar in sections })
        assertEquals("Прийменники", small.first { it.name == "Прийменники" }.grammar)
        for (t in small) {
            val words = content.words.filter { it.topic == t.name }
            assertTrue(t.name, words.size >= 20)
            words.forEach { w -> assertTrue(w.danish, (content.details[w.danish]?.examples?.size ?: 0) >= 3) }
        }
        assertTrue(listOf("over", "på", "langs", "efter").all { d -> content.words.first { it.danish == d }.topic == "Прийменники" })
    }

    @Test
    fun topicsAreSmallAndGrouped() {
        assertTrue(content.topics.none { it.group.isEmpty() })
        assertEquals(10, content.topics.map { it.group }.filter { it.isNotEmpty() }.distinct().size)
        val sizes = content.topics.associate { t -> t.name to content.words.count { it.topic == t.name } }
        assertTrue("every topic has words: $sizes", sizes.values.all { it > 0 })
        // At one level a subtopic stays short enough to learn in a few days.
        for (level in 1..3) {
            val atLevel = content.topics.associate { t -> t.name to content.words.count { it.topic == t.name && it.level == level } }
            assertTrue("level $level subtopics stay small: $atLevel", atLevel.values.all { it <= 40 })
        }
    }

    @Test
    fun everyWordHasALevelAndEveryLevelHasWords() {
        val byLevel = content.words.groupBy { it.level }
        assertEquals(setOf(1, 2, 3), byLevel.keys)
        assertTrue("levels: ${byLevel.mapValues { it.value.size }}", byLevel.values.all { it.size >= 50 })
    }

    @Test
    fun wordsAreClean() {
        val names = content.topics.map { it.name }.toSet()
        assertEquals("duplicate words", content.words.size, content.words.map { it.danish }.toSet().size)
        assertTrue(content.words.all { it.topic in names && it.danish.isNotBlank() && it.ukrainian.isNotBlank() })
        val bog = content.words.first { it.danish == "bog" }
        assertEquals(Article.EN, bog.article)
        assertEquals("en bog", bog.display)
    }

    @Test
    fun verbsCarryAtAndNounsTheirArticle() {
        // Verb topics hold only verbs written with at; a verb never has en or et.
        val verbTopics = content.topics.filter { it.group == "Дієслова" }.map { it.name }.toSet()
        val notVerbs = content.words.filter { it.topic in verbTopics && !it.isVerb }
        assertTrue(notVerbs.map { it.danish }.toString(), notVerbs.isEmpty())
        assertTrue(content.words.none { it.isVerb && it.article != null })
        // Mass nouns keep their gender too: vandet, smørret, risen.
        mapOf("vand" to Article.ET, "smør" to Article.ET, "ris" to Article.EN, "idé" to Article.EN).forEach { (da, article) ->
            assertEquals(da, article, content.words.first { it.danish == da }.article)
        }
    }

    @Test
    fun everyExampleHasATranslation() {
        content.grammar.flatMap { it.rules }.flatMap { it.examples }.forEach { assertTrue(it.danish, it.ukrainian.isNotBlank()) }
        content.sounds.flatMap { it.examples }.forEach { assertTrue(it.ukrainian.isNotBlank()) }
    }

    @Test
    fun readingQuestionsHaveThreeOptions() {
        content.reading.forEach { text -> text.questions.forEach { assertEquals(3, it.options.size) } }
    }

    @Test
    fun formTablesAreConsistent() {
        assertTrue(content.verbs.values.all { it.auxiliary in setOf("har", "er", "har/er") })
        assertEquals("gik", content.verbs.getValue("gå").past)
        assertEquals("børn", content.nouns.getValue("barn").plural)
        assertEquals("bedre", content.adjectives.getValue("god").comparative)
    }

    @Test
    fun conjunctionsHoldNoPlainAdverbs() {
        // Words that are only adverbs (desuden, derfor…) belong in «Прислівники», not in «Сполучники».
        val adverbs = content.words.filter { it.topic == "Сполучники" && content.details[it.display]?.partOfSpeech == "прислівник" }
        assertTrue(adverbs.map { it.danish }.toString(), adverbs.isEmpty())
        assertTrue(content.words.filter { it.topic == "Прислівники" }.map { it.danish }.containsAll(listOf("desuden", "derfor", "ellers", "dog")))
    }

    @Test
    fun verbEntriesKeepOnlyFourTenses() {
        val labels = content.details.values.filter { d -> d.forms.any { it.first == "Інфінітив" } }.flatMap { it.forms.map { f -> f.first } + it.examples.map { e -> e.label } }.toSet()
        listOf("Плюсквамперфект", "Майбутній", "Умовний", "Наказовий", "Пасив", "Перфект").forEach { assertTrue(it, it !in labels) }
        assertTrue("Førnutid / førdatid" in labels)
    }
}
