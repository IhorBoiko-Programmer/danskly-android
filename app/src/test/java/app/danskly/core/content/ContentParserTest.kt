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
        assertEquals(47, content.topics.size)
        assertTrue(content.words.size >= 1100)
        assertEquals(12, content.grammar.size)
        assertTrue(content.ruleCount >= 110)
        assertEquals(15, content.writingTasks.size)
        assertEquals(setOf(1, 2, 3), content.writingTasks.map { it.level }.toSet())
        assertTrue(content.writingTasks.all { it.icon != "📝" && it.sample.length > 100 })
        assertEquals(12, content.writingPhrases.size)
        assertEquals(23, content.reading.size)
        assertEquals(setOf(1, 2, 3), content.reading.map { it.level }.toSet())
        content.reading.forEach { t -> assertTrue(t.title, t.questions.size == 3 && t.questions.all { it.options.size == 3 }) }
        assertTrue(content.verbs.size >= 130)
        assertTrue(content.nouns.isNotEmpty())
        assertTrue(content.adjectives.isNotEmpty())
        assertEquals(29, content.alphabet.size)
        assertEquals(18, content.sounds.size)
        assertEquals(7, ContentFiles.ALL.size)
    }

    @Test
    fun usefulPhrasesHaveTenAtEveryLevelWithExamples() {
        val phrases = content.topics.filter { it.group == "Корисні вирази" }
        assertEquals(listOf("Листи й повідомлення", "Щоденні розмови", "Телефон і запис", "Думка й аргументи", "Прохання й проблеми"), phrases.map { it.name })
        for (t in phrases) for (level in 1..3) {
            assertEquals("${t.name} $level", 10, content.words.count { it.topic == t.name && it.level == level })
        }
    }

    @Test
    fun topicsAreSmallAndGrouped() {
        assertEquals(listOf("Корисні фрази"), content.topics.filter { it.group.isEmpty() }.map { it.name })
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
}
