package app.danskly.core.learning

import app.danskly.core.TestContent
import app.danskly.core.model.Topic
import app.danskly.core.model.Word
import app.danskly.core.progress.InMemoryProgressStore
import app.danskly.core.time.FixedClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TopicGuessTest {

    private val content = TestContent.content
    private val guess = TopicGuess({ content.topics }, { content.words })

    @Test
    fun aWordNamedLikeATopicGoesThere() {
        assertEquals("Здоров’я", guess.guess("sundhed", "здоров’я"))
        assertEquals("Подорожі", guess.guess("rejser", ""))
    }

    @Test
    fun compoundsFollowTheWordTheyAreMadeOf() {
        assertEquals("Здоров’я", guess.guess("en tandlæge", "стоматолог"))
    }

    @Test
    fun aWordWithNothingInCommonHasNoTopic() {
        assertNull(guess.guess("xyzq", "щось"))
        assertNull(guess.guess("en", "так"))
        assertNull(guess.guess("Hvor ligger gaten?", "Де вихід на посадку?"))
    }

    @Test
    fun ukrainianMeaningsCountToo() {
        val g = TopicGuess(
            { listOf(Topic("Тварини", "🐾"), Topic(LearningRepository.MY_WORDS, "⭐")) },
            {
                listOf(
                    Word("en hund", "собака", "Тварини"),
                    Word("en kat", "кішка й собака", "Тварини"),
                    Word("en hvalp", "цуценя собаки", "Тварини"),
                    Word("en snor", "повідок для собаки", "Речі"),
                    Word("en kurv", "кошик для собаки", "Речі"),
                    Word("en tusch", "собака-маркер", LearningRepository.MY_WORDS),
                )
            },
        )
        assertEquals("Тварини", g.guess("en vovse", "собаки"))
        assertNull(g.guess("en vovse", "пес"))
        // Two topics with the same score: no guess.
        val tie = TopicGuess({ emptyList() }, { (1..3).flatMap { listOf(Word("a$it", "собака", "A"), Word("b$it", "собака", "B")) } })
        assertNull(tie.guess("en vovse", "собака"))
    }

    @Test
    fun theRepositoryFallsBackToMyWords() {
        val repo = LearningRepository(TestContent.content, InMemoryProgressStore(), FixedClock(20_000 * FixedClock.DAY_MILLIS))
        assertEquals("Здоров’я", repo.suggestTopic("sundhed", ""))
        assertEquals(LearningRepository.MY_WORDS, repo.suggestTopic("xyzq", ""))
    }
}
