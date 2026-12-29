package app.danskly.ui

import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import app.danskly.AppGraph
import app.danskly.core.ai.AiErrorKind
import app.danskly.core.exercise.ExerciseType
import app.danskly.core.navigation.Route
import app.danskly.core.speech.Voice
import app.danskly.core.speech.VoiceSelector
import app.danskly.support.FakeAiClient
import app.danskly.support.FakeSpeaker
import app.danskly.support.UiTest
import app.danskly.support.testGraph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingScreensTest : UiTest() {

    private fun answerAll(correct: Boolean) {
        val text = graph.repository.content.reading[(graph.navigator.current as Route.Reading).index]
        text.questions.forEach { q ->
            val option = if (correct) q.options[0] else q.options[1]
            clickTag("option:$option")
        }
    }

    @Test
    fun listOpensTexts() {
        launch(Route.ReadingList)
        click("Лист від орендодавця")
        assertEquals(Route.Reading(1), graph.navigator.current)
    }

    @Test
    fun readTranslateAnswerAndScore() {
        launch(Route.Reading(1))
        assertTrue(exists("vandhanen", substring = true))
        click("Показати переклад")
        assertTrue(exists("Олено", substring = true))
        click("Показати данською")
        text("Перевірити відповіді").assertIsNotEnabled()
        answerAll(correct = true)
        click("Перевірити відповіді")
        assertTrue(exists("Результат: 3 з 3"))
        assertTrue(exists("Усе правильно!"))
        assertEquals(3, graph.repository.progress.value.readingScores[1])
        click("На головну")
        assertEquals(Route.Home, graph.navigator.current)
    }

    @Test
    fun textIsReadAloudWithoutSpeakerNames() {
        launch(Route.Reading(3))
        assertFalse(exists("🎧 Слухати"))
        tag("reading-text").assertExists()
        compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("Прослухати", substring = true))[0].performClick()
        assertTrue(speaker.last!!.startsWith("Lægehuset, det er Mette."))
        assertFalse(speaker.last!!.contains("Sekretær:"))
        answerAll(correct = false)
        click("Перевірити відповіді")
        assertTrue(exists("Результат: 0 з 3"))
        click("Наступний текст")
        assertEquals(Route.Reading(4), graph.navigator.current)
    }

    @Test
    fun lastTextWrapsToTheFirst() {
        val last = testGraph().repository.content.reading.lastIndex
        launch(Route.Reading(last))
        answerAll(correct = true)
        click("Перевірити відповіді")
        click("Наступна тема")
        assertEquals(Route.Reading(0), graph.navigator.current)
    }

    @Test
    fun conversationTopicsComeFirstInTheList() {
        launch(Route.ReadingList)
        assertTrue(exists("Теми для розмови"))
        tag("topics-note").assertExists()
        // The first of the two rows with this title: the text (the second one is its «Поговоримо»).
        compose.onAllNodesWithText("Діти й екрани")[0].performScrollTo().performClick()
        val i = graph.repository.content.reading.indexOfFirst { it.title == "Діти й екрани" }
        assertEquals(Route.Reading(i), graph.navigator.current)
    }

    @Test
    fun talkIsASectionOfReadingWithAScreenPerTopic() {
        launch(Route.ReadingList)
        tag("speak-note").assertExists()
        val texts = graph.repository.content.reading
        val i = texts.indexOfFirst { it.title == "Молодь і алкоголь" }
        // The second row with this title: the one in «Поговоримо».
        compose.onAllNodesWithText("Молодь і алкоголь")[1].performScrollTo().performClick()
        assertEquals(Route.TopicSpeak(i), graph.navigator.current)
        assertEquals("Поговоримо", titleOf(Route.TopicSpeak(i), graph))
        assertTrue(compose.onAllNodesWithText("Молодь і алкоголь").fetchSemanticsNodes().isNotEmpty())
        tag("talk:0").assertExists()
        assertTrue(exists(texts[i].talk[0].ukrainian))
        assertTrue(exists("Efter min mening …"))
        assertTrue(exists("Як висловити думку"))
        assertTrue(exists("Опиши картинки"))
    }

    @Test
    fun aTopicHasWordsQuestionsAndThingsToTalkAbout() {
        val texts = testGraph().repository.content.reading
        val i = texts.indexOfFirst { it.title == "Молодь і алкоголь" }
        launch(Route.Reading(i))
        assertTrue(exists("Слова до теми"))
        assertTrue(exists("en aldersgrænse"))
        assertTrue(exists("Питання до тексту"))
        // The talk is a section of its own, not part of the text.
        assertFalse(exists("Поговоримо"))
        assertFalse(has("talk:0"))
        answerAll(correct = true)
        click("Перевірити відповіді")
        assertFalse(has("talk:0"))
        assertTrue(exists("Результат: 3 з 3"))
        click("Наступна тема")
        assertEquals(Route.Reading(i + 1), graph.navigator.current)
    }

    @Test
    fun ordinaryTextsHaveNoTopicParts() {
        launch(Route.Reading(39))
        assertFalse(exists("Слова до теми"))
        answerAll(correct = true)
        click("Перевірити відповіді")
        assertFalse(exists("Поговоримо"))
        click("Наступний текст")
        assertEquals(Route.Reading(40), graph.navigator.current)
    }

    @Test
    fun scoresAppearInTheList() {
        val g = testGraph()
        g.repository.saveReadingScore(0, 2)
        launch(Route.ReadingList, g)
        assertTrue(exists("Оголошення · ✓ 2/3"))
    }

    @Test
    fun textsAreGroupedByLevelWithTheLearnersFirst() {
        launch(Route.ReadingList, testGraph(level = app.danskly.core.model.Level.ADVANCED))
        val sections = compose.onAllNodes(androidx.compose.ui.test.hasText("Рівень ", substring = true)).fetchSemanticsNodes()
            .mapNotNull { n -> n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.Text) { null }?.firstOrNull()?.text }
        assertEquals(listOf("Рівень 3 · B2+ · твій рівень", "Рівень 1 · A1–A2", "Рівень 2 · A2–B1"), sections)
        click("Як працює данська демократія")
        assertEquals(Route.Reading(22), graph.navigator.current)
    }
}

class GrammarScreensTest : UiTest() {

    @Test
    fun sectionsAndRules() {
        launch(Route.Grammar)
        click("Дієслова")
        assertEquals(Route.GrammarSection(2), graph.navigator.current)
        assertTrue(exists("Теперішній час"))
        compose.onAllNodes(hasContentDescription("Прослухати:", substring = true))[0].performClick()
        assertTrue(speaker.spoken.isNotEmpty())
        // Highlight marks are removed before speaking (the real speaker speaks these utterances).
        assertFalse(VoiceSelector.utterances(speaker.last!!).any { it.contains("*") })
    }

    @Test
    fun rulesShowTheirLevel() {
        launch(Route.GrammarSection(2))
        // «Теперішній час» is level 1, «Пасив» level 3: each card has its pill.
        assertTrue(has("level:1"))
        assertTrue(has("level:3"))
    }

    @Test
    fun verbTableSpeaksAndSearches() {
        launch(Route.Grammar)
        click("Неправильні дієслова")
        assertEquals(Route.VerbTable, graph.navigator.current)
        assertTrue(exists("går · gik · er\u00A0gået"))
        compose.onNode(hasContentDescription("Прослухати: at gå,", substring = true)).performScrollTo().performClick()
        assertEquals("at gå, går, gik, er gået", speaker.last)
        tag("table-search").performTextInput("знати")
        compose.waitForIdle()
        assertTrue(has("verb:vide"))
        assertFalse(has("verb:gå"))
        tag("table-search").performTextReplacement("qqq")
        compose.waitForIdle()
        assertTrue(has("table-empty"))
    }

    @Test
    fun comparisonTablePutsIrregularFirst() {
        launch(Route.Grammar)
        click("Ступені порівняння")
        assertEquals(Route.ComparisonTable, graph.navigator.current)
        assertTrue(exists("god – bedre – bedst"))
        assertTrue(exists("Неправильні"))
        compose.onNode(hasContentDescription("Прослухати: god,", substring = true)).performScrollTo().performClick()
        assertEquals("god, bedre, bedst", speaker.last)
        tag("table-search").performTextInput("billig")
        compose.waitForIdle()
        assertFalse(exists("Неправильні"))
        assertTrue(exists("Інші"))
        tag("table-search").performTextReplacement("god")
        compose.waitForIdle()
        assertFalse(exists("Інші"))
        tag("table-search").performTextReplacement("qqq")
        compose.waitForIdle()
        assertTrue(has("table-empty"))
    }
}

class PronunciationScreenTest : UiTest() {

    @Test
    fun lettersAndSoundsSpeak() {
        launch(Route.Pronunciation)
        assertTrue(exists("Слухай літери й звуки, а потім перевір себе вголос"))
        clickTag("letter:Ø")
        assertEquals("Ø⏸øl", speaker.last)
        compose.onAllNodes(hasContentDescription("Повільно: hund"))[0].performScrollTo().performClick()
        assertEquals("hund" to true, speaker.spoken.last())
    }

    @Test
    fun explainsMissingVoiceOrSpeech() {
        launch(Route.Pronunciation, testGraph(speaker = FakeSpeaker(emptyList())))
        assertTrue(exists("Данського голосу не знайдено", substring = true))
    }

    @Test
    fun explainsWhenSpeechIsUnavailable() {
        launch(Route.Pronunciation, testGraph(speaker = FakeSpeaker(emptyList(), available = false)))
        assertTrue(exists("не працює синтез мовлення", substring = true))
    }
}

class WritingScreensTest : UiTest() {

    @Test
    fun listOpensTasks() {
        launch(Route.WritingList)
        click("Скарга")
        assertEquals(Route.Writing(3), graph.navigator.current)
    }

    @Test
    fun sampleTranslationPhrasesAndAiCheck() {
        launch(Route.Writing(0))
        click("Приклад відповіді")
        tag("sample").assertExists()
        click("Переклад")
        assertTrue(exists("Шановні слухачі курсів"))
        click("Сховати приклад відповіді")
        assertTrue(exists("Готові фрази для листа"))
        click("Перевірити мій текст")
        assertTrue(exists("Спочатку напиши текст."))
        tag("draft").performTextInput("Kære Anne, jeg kan desværre ikke komme til prøven.")
        click("Перевірити мій текст")
        assertTrue(exists("Hej! Jeg er din dansklærer."))
    }

    @Test
    fun aiErrorsAreShown() {
        launch(Route.Writing(0), testGraph(ai = FakeAiClient(error = AiErrorKind.ACCESS_CODE)))
        click("Приклад відповіді")
        click("Переклад")
        tag("translation").assertExists()
        tag("draft").performTextInput("Kære Anne, jeg kan desværre ikke komme til prøven.")
        click("Перевірити мій текст")
        assertTrue(exists(AiErrorKind.ACCESS_CODE.message))
    }

    @Test
    fun withoutServerTheCheckIsExplained() {
        launch(Route.Writing(1), testGraph(serverUrl = ""))
        click("Приклад відповіді")
        assertFalse(exists("Переклад"))
        assertTrue(exists("Перевірка тексту запрацює", substring = true))
    }

    @Test
    fun unknownTaskIconsFallBack() {
        launch(Route.WritingList)
        assertTrue(exists("Пропозиція"))
    }
}

class TutorScreenTest : UiTest() {

    @Test
    fun startersAndMessagesStream() {
        val g = testGraph(ai = FakeAiClient.smart().apply { streamParts = listOf("Hej! ", "Hvordan ", "går det?") })
        launch(Route.Tutor, g)
        click("Розмова: подорожі")
        assertTrue(exists("Hej! Hvordan går det?"))
        assertTrue(ai.requests.last().first().content.startsWith("Ти — доброзичливий"))
        // The starters step aside once the chat begins.
        assertFalse(exists("Вправа на переклад"))
        tag("chat-input").performTextInput("Jeg vil rejse til Aarhus.")
        clickTag("send")
        tag("message:3").assertExists()
        clickTag("send")
        assertEquals(4, compose.onAllNodes(tagStartsWith("message:")).fetchSemanticsNodes().size)
        clickTag("new-chat")
        assertEquals(0, compose.onAllNodes(tagStartsWith("message:")).fetchSemanticsNodes().size)
        assertTrue(exists("Вправа на переклад"))
    }

    @Test
    fun earlierChatsCanBeContinuedAndDeleted() {
        val g = testGraph(ai = FakeAiClient.smart().apply { streamParts = listOf("Hej! ", "Hvordan ", "går det?") })
        launch(Route.Tutor, g)
        assertFalse(exists("Продовжити розмову"))
        click("Розмова: подорожі")
        assertTrue(exists("Hej! Hvordan går det?"))
        clickTag("new-chat")
        // The chat is kept: its first message names it, and it opens where it stopped.
        assertTrue(exists("Продовжити розмову"))
        val chat = g.repository.progress.value.chats.single()
        assertTrue(exists("2 повідомлення"))
        click(chat.title.replaceFirstChar { it.uppercase() })
        assertEquals(2, compose.onAllNodes(tagStartsWith("message:")).fetchSemanticsNodes().size)
        // Going on adds to the same chat instead of a new one.
        tag("chat-input").performTextInput("Godt, tak!")
        clickTag("send")
        assertEquals(1, g.repository.progress.value.chats.size)
        assertEquals(4, g.repository.progress.value.chats.single().messages.size)
        clickTag("delete-chat")
        assertTrue(g.repository.progress.value.chats.isEmpty())
        assertFalse(exists("Продовжити розмову"))
    }

    @Test
    fun manyChatsShowTheLatestFirst() {
        val g = testGraph()
        repeat(5) { g.repository.saveChat(it + 1L, listOf(app.danskly.core.ai.ChatMessage(app.danskly.core.ai.Role.USER, "Chat $it"))) }
        launch(Route.Tutor, g)
        assertTrue(exists("Chat 4"))
        assertFalse(exists("Chat 0"))
        clickTag("all-chats")
        assertTrue(exists("Chat 0"))
        assertFalse(has("all-chats"))
    }

    @Test
    fun errorsAppearAsAMessage() {
        launch(Route.Tutor, testGraph(ai = FakeAiClient(error = AiErrorKind.UNAVAILABLE)))
        click("Вправа на переклад")
        assertTrue(exists(AiErrorKind.UNAVAILABLE.message))
    }

    @Test
    fun unconfiguredServerExplains() {
        launch(Route.Tutor, testGraph(serverUrl = ""))
        assertTrue(exists("ШІ-тренер запрацює", substring = true))
    }

    @Test
    fun nonAiErrorsAreShownToo() {
        val broken = object : app.danskly.core.ai.AiClient by FakeAiClient() {
            override fun stream(messages: List<app.danskly.core.ai.ChatMessage>) = kotlinx.coroutines.flow.flow<String> { throw IllegalStateException("boom") }
        }
        val g = testGraph()
        launch(Route.Tutor, AppGraph(g.repository, g.speaker, broken, "https://x", g.navigator, g.random))
        click("Пояснити правило")
        assertTrue(exists("boom"))
    }
}

class TitlesTest : UiTest() {

    @Test
    fun everyRouteHasATitle() {
        launch()
        val routes = listOf(
            Route.Home to "", Route.Today to "Сьогодні", Route.Review to "Повторення", Route.Topics to "Слова",
            Route.Topic("Подорожі") to "Подорожі", Route.Topic(null) to "Усі слова", Route.Cards("Подорожі") to "Подорожі",
            Route.Cards(null) to "Усі слова", Route.WordDetails("bog") to "en bog", Route.WordDetails("xyz") to "xyz",
            Route.AddWord(null) to "Нове слово", Route.Quiz(null) to "Бліц", Route.Exercises to "Завдання",
            Route.Exercise(ExerciseType.GAP) to "Встав слово", Route.ReadingList to "Читання", Route.Reading(0) to "Оголошення",
            Route.Grammar to "Граматика", Route.VerbTable to "Неправильні дієслова", Route.ComparisonTable to "Ступені порівняння", Route.GrammarSection(0) to "Іменники", Route.Rule(0, 0) to "Правило",
            Route.Pronunciation to "Вимова", Route.WritingList to "Письмо", Route.Writing(3) to "Скарга",
            Route.Tutor to "ШІ-тренер", Route.Settings to "Налаштування",
        )
        routes.forEach { (route, title) -> assertEquals(route.toString(), title, titleOf(route, graph)) }
    }

    @Test
    fun voicesListedForGraphs() {
        assertTrue(testGraph().speaker.voices.value.contains(Voice("Sara", "da-DK")))
    }
}
