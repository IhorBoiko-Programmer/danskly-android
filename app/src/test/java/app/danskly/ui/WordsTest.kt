package app.danskly.ui

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import app.danskly.core.TestContent
import app.danskly.core.ai.AiErrorKind
import app.danskly.core.learning.LearningRepository
import app.danskly.core.learning.know
import app.danskly.core.learning.learnTopic
import app.danskly.core.model.Article
import app.danskly.core.model.Level
import app.danskly.core.model.Word
import app.danskly.core.navigation.Route
import app.danskly.feature.words.plural
import app.danskly.support.FakeAiClient
import app.danskly.support.UiTest
import app.danskly.support.testGraph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TopicsScreenTest : UiTest() {

    @Test
    fun listsTopicsAndOpensThem() {
        launch(Route.Topics)
        clickTag("action:Усі слова")
        assertEquals(Route.Topic(null), graph.navigator.current)
        clickTag("back")
        click("Подорожі")
        assertEquals(Route.Topic("Подорожі"), graph.navigator.current)
        clickTag("back")
        clickTag("action:Додати")
        assertEquals(Route.AddWord(null), graph.navigator.current)
        clickTag("back")
        assertFalse(exists("Корисні фрази"))
        click("Щоденні розмови")
        assertEquals(Route.Topic("Щоденні розмови"), graph.navigator.current)
    }

    @Test
    fun topicsAreGroupedIntoTilesWithProgress() {
        val g = testGraph(level = Level.BEGINNER)
        g.repository.know(listOf(g.repository.findWord("at gå")!!))
        launch(Route.Topics, g)
        assertTrue(exists("Дієслова"))
        assertTrue(exists("Службові слова"))
        val total = g.repository.wordsIn("Щоденні дії").size
        assertTrue(exists("1/$total"))
        clickTag("topic:Сполучники")
        assertEquals(Route.Topic("Сполучники"), graph.navigator.current)
    }

    @Test
    fun learnedTopicTurnsGreenUntilANewWordIsAdded() {
        val g = testGraph()
        val body = g.repository.wordsIn("Тіло")
        g.repository.learnTopic("Тіло")
        launch(Route.Topics, g)
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasTestTag("learned:Тіло"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(exists("✓ Пройдено"))

        g.repository.addCustomWord(Word("øjenvippe", "вія", "Тіло", null))
        compose.waitForIdle()
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasTestTag("learned:Тіло"), useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        assertTrue(exists("${body.size}/${body.size + 1}"))
    }

    @Test
    fun learnedTopTopicSaysSo() {
        val g = testGraph()
        val trem = Word("kuffertrem", "ремінь для валізи", LearningRepository.MY_WORDS, null)
        g.repository.addCustomWord(trem)
        g.repository.learnTopic(LearningRepository.MY_WORDS)
        launch(Route.Topics, g)
        assertTrue(exists("✓ пройдено"))
    }

    @Test
    fun topicScreenSaysWhatIsLeftBeforeTheTopicTurnsGreen() {
        val g = testGraph()
        val repo = g.repository
        launch(Route.Topic("Тіло"), g)
        assertTrue(exists("Щоб пройти тему: усі слова й тест на 80%"))
        repo.passTopic("Тіло")
        compose.waitForIdle()
        assertTrue(exists("Тест складено · залишилось вивчити: ${repo.wordsIn("Тіло").size}"))
        repo.addCustomWord(Word("øjenvippe", "вія", "Тіло", null))
        repo.know(repo.wordsIn("Тіло"))
        compose.waitForIdle()
        assertTrue(exists("Слова вивчено · залишився тест"))
        repo.passTopic("Тіло")
        compose.waitForIdle()
        assertTrue(exists("Тему пройдено"))
    }

    @Test
    fun ownTopicsAppearAboveTheGroups() {
        val g = testGraph()
        g.repository.addCustomWord(Word("kuffertrem", "ремінь для валізи", LearningRepository.MY_WORDS, null))
        launch(Route.Topics, g)
        click(LearningRepository.MY_WORDS)
        assertEquals(Route.Topic(LearningRepository.MY_WORDS), graph.navigator.current)
    }
}

class TopicScreenTest : UiTest() {

    @Test
    fun cardsWithNoWordsLeftSaySoInsteadOfCrashing() {
        // The robot found it: «Повторити важкі слова» after the last hard word was learned.
        launch(Route.Cards(app.danskly.core.learning.LearningRepository.HARD_WORDS))
        assertTrue(exists("Тут поки немає слів"))
    }

    @Test
    fun showsWordsAndActions() {
        launch(Route.Topic("Подорожі"), testGraph(level = Level.BEGINNER))
        assertTrue(has("topic-count"))
        assertTrue(exists("0 з", substring = true))
        compose.onNodeWithTag("word-list").performScrollToNode(hasTestTag("word:kuffert"))
        compose.onNodeWithTag("word:kuffert").assertExists()
        click("en kuffert")
        assertEquals(Route.WordDetails("kuffert"), graph.navigator.current)
        clickTag("back")
        // The list keeps its place; the buttons are at the top.
        compose.onNodeWithTag("word-list").performScrollToIndex(0)
        click("Картки")
        assertEquals(Route.Cards("Подорожі"), graph.navigator.current)
        clickTag("back")
        click("Тест")
        assertEquals(Route.Quiz("Подорожі"), graph.navigator.current)
        clickTag("back")
        click("Додати своє слово")
        assertEquals(Route.AddWord("Подорожі"), graph.navigator.current)
    }

    @Test
    fun wordsAreDeletedOnTheirOwnPageAfterAsking() {
        launch(Route.Topic("Подорожі"), testGraph(level = Level.BEGINNER))
        // No bins in the list, where a tap could hit one by chance.
        compose.onNodeWithTag("word-list").performScrollToNode(hasTestTag("word:tog"))
        assertFalse(has("delete:tog"))
        click("et tog")
        compose.onNodeWithText("Видалити це слово").performScrollTo().performClick()
        assertTrue(exists("Видалити «et tog»?"))
        assertTrue(exists("Повернути його можна в Налаштуваннях", substring = true))
        click("Скасувати")
        compose.onNodeWithText("Видалити це слово").performScrollTo().performClick()
        clickTag("confirm-delete")
        assertEquals(Route.Topic("Подорожі"), graph.navigator.current)
        assertFalse(has("word:tog"))
        assertEquals(setOf("tog"), graph.repository.progress.value.removedWords)
    }

    @Test
    fun myWordsTileSaysHowManyAreLearned() {
        val g = testGraph()
        launch(Route.Topics, g)
        assertTrue(exists("порожньо"))
        g.repository.addCustomWord(Word("ord-x", "слово", LearningRepository.MY_WORDS))
        compose.waitForIdle()
        assertTrue(exists("0 з 1"))
        clickTag("action:${LearningRepository.MY_WORDS}")
        assertEquals(Route.Topic(LearningRepository.MY_WORDS), graph.navigator.current)
    }

    @Test
    fun countsAgreeWithTheNumber() {
        assertEquals("1 слово", plural(1, "слово", "слова", "слів"))
        assertEquals("22 слова", plural(22, "слово", "слова", "слів"))
        assertEquals("12 слів", plural(12, "слово", "слова", "слів"))
        assertEquals("51 тема", plural(51, "тема", "теми", "тем"))
    }

    @Test
    fun partsOfSpeechLinkToTheirGrammarRules() {
        launch(Route.Topic("Прийменники"))
        click("Правила: Прийменники")
        val section = graph.repository.content.grammar.indexOfFirst { it.title == "Прийменники" }
        assertEquals(Route.GrammarSection(section), graph.navigator.current)
    }

    @Test
    fun otherTopicsHaveNoRulesButton() {
        launch(Route.Topic("Подорожі"))
        assertFalse(exists("Правила:", substring = true))
    }

    @Test
    fun speaksWordsAndMarksKnownOnes() {
        val g = testGraph(level = Level.BEGINNER)
        val w = g.repository.findWord("tog")!!
        g.repository.know(listOf(w))
        launch(Route.Topic("Подорожі"), g)
        compose.onNodeWithTag("word-list").performScrollToNode(hasTestTag("word:tog"))
        compose.onNode(androidx.compose.ui.test.hasContentDescription("Прослухати: et tog")).performClick()
        assertEquals("et tog", speaker.last)
    }

    @Test
    fun addsWordsWithAi() {
        launch(Route.Topic("Подорожі"))
        click("Підібрати слова й вирази")
        assertTrue(exists("Додано нових слів і виразів: 2"))
        assertNotNull(graph.repository.findWord("billetautomat"))
        // The new words show in the list at once, without leaving the topic.
        compose.onNodeWithTag("word-list").performScrollToNode(hasTestTag("word:billetautomat"))
        assertTrue(has("word:billetautomat"))
        compose.onNodeWithTag("word-list").performScrollToNode(androidx.compose.ui.test.hasText("Підібрати слова й вирази"))
        click("Підібрати слова й вирази")
        assertTrue(exists("Нового не знайшлося, спробуй ще раз."))
    }

    @Test
    fun aiErrorsAreShown() {
        launch(Route.Topic("Подорожі"), testGraph(ai = FakeAiClient(error = AiErrorKind.RATE_LIMITED)))
        click("Підібрати слова й вирази")
        assertTrue(exists(AiErrorKind.RATE_LIMITED.message))
    }

    @Test
    fun allWordsHasNoAiButtonAndNoServerHidesIt() {
        launch(Route.Topic(null))
        assertFalse(exists("Підібрати слова й вирази"))
        assertTrue(exists("Усі слова"))
    }

    @Test
    fun allWordsCanGoByHowOftenTheyAreUsed() {
        launch(Route.Topic(null))
        // By topics: no frequency tags.
        assertFalse(has("freq:ТОП-100"))
        clickTag("order:FREQUENT")
        tag("word-list").performScrollToIndex(1)
        tag("word:at være").assertExists()
        assertTrue(has("freq:ТОП-100"))
        clickTag("order:LEVEL")
        tag("word-list").performScrollToIndex(1)
        assertTrue(has("level:1"))
        clickTag("order:PD3")
        clickTag("order:TOPICS")
        tag("word-list").performScrollToIndex(1)
        assertFalse(has("freq:ТОП-100"))
    }

    @Test
    fun noAiButtonWithoutServer() {
        launch(Route.Topic("Подорожі"), testGraph(serverUrl = ""))
        assertFalse(exists("Підібрати слова й вирази"))
    }
}

class CardsScreenTest : UiTest() {

    /** A word of the learner's own has no ready example, so the card offers to make one. */
    private fun ownWord(g: app.danskly.AppGraph = testGraph()) = g.also {
        it.repository.addCustomWord(app.danskly.core.model.Word("en pude", "подушка", OWN))
        it.repository.addCustomWord(app.danskly.core.model.Word("et viskestykke", "рушник для посуду", OWN))
    }

    private val own = Route.Cards(OWN)

    private companion object {
        const val OWN = "Пробна тема"
    }

    @Test
    fun flipGradeSpeakAndExample() {
        launch(own, ownWord())
        assertTrue(exists("торкнись, щоб побачити данською"))
        // The learner's own word has no level pill.
        assertFalse(has("level:1") || has("level:2") || has("level:3"))
        compose.onNode(androidx.compose.ui.test.hasContentDescription("Рівень слова: 0 з 4")).assertExists()
        // The Danish word can't be heard before the card is turned.
        assertTrue(has("speak-hidden"))
        tag("speak-hidden").performClick()
        assertTrue(speaker.spoken.isEmpty())
        clickTag("flip-card")
        assertTrue(has("speak-shown"))
        // The own word has no example yet: one is made at once, with no button, and shown on the card.
        assertFalse(exists("Показати приклад"))
        assertTrue(exists("Jeg læser en bog."))
        assertTrue(has("card-example"))
        // Under the buttons: only the level dots — no line about the last answer, no hint, no count.
        assertFalse(exists("Нове слово", substring = true))
        click("✓ Знаю")
        assertEquals(1, graph.repository.progress.value.cards.size)
        assertFalse(exists("повтор завтра", substring = true))
        assertFalse(exists("Вивчено", substring = true))
        clickTag("flip-card")
        click("✗ Не знаю")
        assertEquals(2, graph.repository.todayLog().actions)
    }

    @Test
    fun theSameCardIsBackAfterItsDetailsUntilItIsAnswered() {
        launch(Route.Cards("Подорожі"))
        clickTag("flip-card")
        compose.waitForIdle()
        val (danish, flipped) = graph.openCards.getValue("Подорожі")
        assertTrue(flipped)
        click("Усі форми й приклади ›")
        assertEquals(Route.WordDetails(danish), graph.navigator.current)
        graph.navigator.back()
        compose.waitForIdle()
        // The same word, still turned over, so «Знаю» and «Не знаю» are ready.
        assertEquals(danish to true, graph.openCards.getValue("Подорожі"))
        text("✓ Знаю").assertIsEnabled()
        click("✓ Знаю")
        compose.waitForIdle()
        val (next, turned) = graph.openCards.getValue("Подорожі")
        assertTrue(next != danish)
        assertFalse(turned)
    }

    @Test
    fun aNewCardShowsItsWordAtOnceNotItsTranslation() {
        launch(Route.Cards("Подорожі"))
        clickTag("flip-card")
        compose.mainClock.autoAdvance = false
        click("✓ Знаю")
        compose.mainClock.advanceTimeByFrame()
        // On the very first frame of the new word: its front, never a glimpse of its back.
        val next = graph.repository.wordsIn("Подорожі").first { it.danish == graph.openCards.getValue("Подорожі").first }
        assertTrue(exists("торкнись, щоб побачити данською"))
        assertFalse(exists(next.display))
        compose.mainClock.autoAdvance = true
    }

    @Test
    fun aCardThatIsGoneIsReplaced() {
        val g = testGraph()
        g.openCards["Подорожі"] = "not a word" to true
        launch(Route.Cards("Подорожі"), g)
        val (danish, flipped) = graph.openCards.getValue("Подорожі")
        assertTrue(g.repository.wordsIn("Подорожі").any { it.danish == danish })
        assertFalse(flipped)
    }

    @Test
    fun aCardWithItsOwnExampleOffersNoOther() {
        launch(Route.Cards("Подорожі"))
        clickTag("flip-card")
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasTestTag("card-example"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        assertFalse(exists("Показати приклад"))
    }

    @Test
    fun shuffleToggle() {
        launch(Route.Cards("Подорожі"))
        val pool = graph.repository.wordsIn("Подорожі")
        // In order: the topic's first word first, with its level on the card.
        assertEquals(pool[0].danish, graph.openCards.getValue("Подорожі").first)
        assertTrue(has("level:${pool[0].level}"))
        clickTag("shuffle")
        assertTrue(graph.repository.progress.value.settings.shuffleCards)
        clickTag("shuffle")
        assertFalse(graph.repository.progress.value.settings.shuffleCards)
    }

    @Test
    fun ownWordsGetALevelFromTheAi() {
        launch(Route.Topic(OWN), ownWord())
        compose.waitForIdle()
        // The fake AI rates every word B2+: both own words now show the pill, and the list asks no more.
        assertEquals(listOf(3, 3), graph.repository.progress.value.customWords.map { it.level })
        assertTrue(has("level:3"))
        assertTrue(graph.repository.wordsWithoutLevel().isEmpty())
    }

    @Test
    fun withoutAnAnswerOwnWordsStayWithoutALevel() {
        launch(Route.Topic(OWN), ownWord(testGraph(ai = FakeAiClient(error = AiErrorKind.NETWORK))))
        compose.waitForIdle()
        assertFalse(has("level:3") || has("level:2") || has("level:1"))
        assertEquals(2, graph.repository.wordsWithoutLevel().size)
    }

    @Test
    fun allLearnedPopsUpASmallNote() {
        val g = testGraph()
        val words = g.repository.wordsIn("Подорожі")
        g.repository.know(words.drop(1))
        g.repository.know(listOf(words[0]), box = app.danskly.core.model.Progress.KNOWN_BOX - 1, dueAt = 0)
        launch(Route.Cards("Подорожі"), g)
        // One word is still to learn (the first card): no note yet.
        assertEquals(words[0].danish, graph.openCards.getValue("Подорожі").first)
        assertFalse(has("toast"))
        clickTag("flip-card")
        compose.mainClock.autoAdvance = false
        click("✓ Знаю")
        compose.mainClock.advanceTimeBy(500)
        assertTrue(has("toast"))
        assertTrue(exists("Усі картки вивчено!"))
        // It goes away by itself; the cards go on for repeating.
        compose.mainClock.advanceTimeBy(5_000)
        assertFalse(has("toast"))
        assertTrue(has("flip-card"))
    }

    @Test
    fun aLearnedTopicSaysSoOnOpening() {
        val g = testGraph()
        g.repository.know(g.repository.wordsIn("Подорожі"))
        compose.mainClock.autoAdvance = false
        launch(Route.Cards("Подорожі"), g)
        compose.mainClock.advanceTimeBy(500)
        assertTrue(exists("Усі картки вивчено!"))
    }

    @Test
    fun autoSpeakToggle() {
        launch(Route.Cards(null))
        // The front asks in Ukrainian: nothing is said until the card is turned.
        click("Автоозвучення", substring = true)
        assertTrue(speaker.spoken.isEmpty())
        click("Автоозвучення", substring = true)
        clickTag("flip-card")
        click("Автоозвучення", substring = true)
        assertTrue(graph.repository.progress.value.settings.autoSpeak)
        assertTrue(speaker.spoken.isNotEmpty())
        click("Автоозвучення", substring = true)
        assertFalse(graph.repository.progress.value.settings.autoSpeak)
    }

    @Test
    fun opensDetailsAndShowsExampleErrors() {
        launch(own, ownWord(testGraph(ai = FakeAiClient(error = AiErrorKind.NETWORK))))
        clickTag("flip-card")
        assertTrue(exists(AiErrorKind.NETWORK.message))
        click("Усі форми й приклади ›")
        assertTrue(graph.navigator.current is Route.WordDetails)
    }

    @Test
    fun noExampleButtonWithoutServer() {
        launch(own, ownWord(testGraph(serverUrl = "")))
        clickTag("flip-card")
        assertFalse(exists("Складаю приклад"))
        assertFalse(has("card-example"))
    }
}

class AddWordScreenTest : UiTest() {

    @Test
    fun addsANounWithDetectedArticleAndDanishLetters() {
        launch(Route.AddWord(null))
        compose.onNodeWithTag("field-danish").performTextInput("en skraldespand")
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.isSelected()).fetchSemanticsNodes().isNotEmpty())
        compose.onNodeWithTag("field-ukrainian").performTextInput("смітник")
        click("Зберегти слово")
        val w = graph.repository.findWord("skraldespand")!!
        assertEquals(Article.EN, w.article)
        assertEquals(Route.Topic(LearningRepository.MY_WORDS), graph.navigator.current)
    }

    @Test
    fun suggestsTheTopicAWordFitsUntilOneIsPicked() {
        launch(Route.AddWord(null))
        assertTrue(exists(LearningRepository.MY_WORDS))
        compose.onNodeWithTag("field-danish").performTextInput("sundhed")
        assertTrue(exists("Здоров’я"))
        assertTrue(exists("Пропоную тему за схожими словами — можна змінити"))
        compose.onNodeWithTag("field-ukrainian").performTextInput("здоров’я")
        click("Зберегти слово")
        assertEquals("Здоров’я", graph.repository.findWord("sundhed")!!.topic)
    }

    @Test
    fun aPickedTopicWinsOverTheSuggestion() {
        launch(Route.AddWord(null))
        clickTag("topic-picker")
        click("Одяг")
        compose.onNodeWithTag("field-danish").performTextInput("sundhed")
        assertTrue(exists("Одяг"))
        assertFalse(exists("Пропоную тему за схожими словами — можна змінити"))
    }

    @Test
    fun verbWithDanishLettersInTopicFromPicker() {
        launch(Route.AddWord(null))
        compose.onNodeWithTag("field-danish").performTextInput("st")
        click("ø")
        compose.onNodeWithTag("field-danish").performTextInput("vsuge")
        compose.onNodeWithTag("field-ukrainian").performTextInput("пилососити")
        click("Дієслово")
        clickTag("topic-picker")
        click("Дім і побут")
        click("Зберегти слово")
        assertEquals(listOf("at støvsuge" to "Дім і побут"), graph.repository.progress.value.customWords.map { it.danish to it.topic })
    }

    @Test
    fun returnsToTheTopicItCameFrom() {
        launch(Route.Topic("Подорожі"))
        click("Додати своє слово")
        compose.onNodeWithTag("field-danish").performTextInput("rygsæk")
        compose.onNodeWithTag("field-ukrainian").performTextInput("рюкзак")
        click("Зберегти слово")
        assertEquals(Route.Topic("Подорожі"), graph.navigator.current)
        assertEquals(2, graph.navigator.backStack.value.size)
    }

    @Test
    fun validatesAndDetectsDuplicates() {
        launch(Route.AddWord(null))
        click("Зберегти слово")
        assertTrue(exists("Заповни слово й переклад."))
        compose.onNodeWithTag("field-danish").performTextInput("bog")
        compose.onNodeWithTag("field-ukrainian").performTextInput("книга")
        click("Зберегти слово")
        assertTrue(exists("Таке слово вже є: en bog"))
        click("Відкрити «en bog» ›")
        assertEquals(Route.WordDetails("bog"), graph.navigator.current)
    }

    @Test
    fun replacingTextKeepsKindWhenNotDetectable() {
        launch(Route.AddWord("Подорожі"))
        compose.onNodeWithTag("field-danish").performTextReplacement("kuffertrem")
        click("Іменник et")
        compose.onNodeWithTag("field-ukrainian").performTextInput("ремінь для валізи")
        click("Зберегти слово")
        assertEquals(Article.ET, graph.repository.findWord("kuffertrem")!!.article)
        assertEquals("Подорожі", graph.repository.findWord("kuffertrem")!!.topic)
    }
}

class WordDetailsScreenTest : UiTest() {

    /** Most words ship with a ready entry; these tests drop them so the page asks the AI. */
    private fun aiGraph(ai: FakeAiClient = FakeAiClient.smart(), serverUrl: String = "https://danskly.test") =
        testGraph(ai = ai, serverUrl = serverUrl, content = TestContent.withoutDetails)

    @Test
    fun bundledEntryIsShownWithoutAskingTheAi() {
        launch(Route.WordDetails("senere"))
        assertTrue(exists("Коли вживається"))
        assertEquals(0, ai.requests.size)
    }

    @Test
    fun aPhraseHasNoGrammarExamplesForItsFirstWord() {
        // «Jeg skal ikke forstyrre mere» used to get every grammar sentence with «jeg».
        launch(Route.WordDetails("Jeg skal ikke forstyrre mere"))
        assertTrue(exists("Jeg skal ikke forstyrre mere", substring = true))
        assertFalse(exists("Приклади з граматики"))
    }

    @Test
    fun verbShowsAllTensesAiDetailsAndGrammarExamples() {
        launch(Route.WordDetails("at gå"), aiGraph())
        assertTrue(exists("Часи"))
        assertTrue(exists("er / var gået"))
        assertTrue(exists("Завершена дія з точним часом (i går, sidste år)."))
        assertTrue(exists("Вживається в подорожах."))
        assertTrue(exists("Приклади з граматики"))
        compose.onNode(androidx.compose.ui.test.hasContentDescription("Прослухати: er gået, var gået")).performScrollTo().performClick()
        assertEquals("er gået, var gået", speaker.last)
        val before = ai.requests.size
        click("Інші приклади")
        assertEquals(before + 1, ai.requests.size)
    }

    @Test
    fun aiFormsAreUsedWhenNoTableExists() {
        launch(Route.WordDetails("kuffert"), aiGraph())
        assertTrue(exists("kufferter"))
        assertFalse(exists("підготував ШІ", substring = true))
        assertTrue(exists("pakke kufferten"))
    }

    @Test
    fun nounAndAdjectiveTables() {
        launch(Route.WordDetails("barn"))
        assertTrue(exists("børnene"))
        clickTag("back")
        graph.navigator.open(Route.WordDetails("god"))
        compose.waitForIdle()
        assertTrue(exists("bedst"))
    }

    @Test
    fun errorsAndRetry() {
        val fake = FakeAiClient(error = AiErrorKind.UNAVAILABLE)
        launch(Route.WordDetails("senere"), aiGraph(ai = fake))
        assertTrue(exists(AiErrorKind.UNAVAILABLE.message))
        fake.error = null
        fake.reply = { FakeAiClient.DETAILS_JSON.replace("\"phrases\":[{\"da\":\"pakke kufferten\",\"uk\":\"пакувати валізу\"}]", "\"phrases\":[]").replace("\"usage\":\"Вживається в подорожах.\"", "\"usage\":\"\"") }
        click("Спробувати ще раз")
        assertTrue(exists("Min kuffert er tung."))
        assertFalse(exists("Сталі вирази"))
        assertFalse(exists("Коли вживається"))
    }

    @Test
    fun withoutServerExplainsWhereExamplesComeFrom() {
        launch(Route.WordDetails("senere"), aiGraph(serverUrl = ""))
        assertTrue(exists("Приклади від ШІ з’являться, коли в Налаштуваннях буде вказано сервер ШІ."))
    }

    @Test
    fun customWordsCanBeDeleted() {
        val g = testGraph()
        g.repository.addCustomWord(Word("ord-x", "слово", LearningRepository.MY_WORDS))
        launch(Route.WordDetails("ord-x"), g)
        click("Видалити це слово")
        assertTrue(exists("назавжди", substring = true))
        clickTag("confirm-delete")
        assertNull(graph.repository.findWord("ord-x"))
        assertEquals(Route.Home, graph.navigator.current)
    }

    @Test
    fun builtInWordsCanBeDeletedToo() {
        launch(Route.WordDetails("bog"))
        click("Видалити це слово")
        click("Скасувати")
        assertEquals(Route.WordDetails("bog"), graph.navigator.current)
        click("Видалити це слово")
        clickTag("confirm-delete")
        assertTrue("bog" in graph.repository.progress.value.removedWords)
        assertEquals(Route.Home, graph.navigator.current)
    }

    @Test
    fun missingWordShowsNothing() {
        launch(Route.WordDetails("findes-ikke"))
        compose.onNodeWithTag("title").assertExists()
    }

    @Test
    fun loadingStateIsShownWhileWaiting() {
        val slow = object : app.danskly.core.ai.AiClient by FakeAiClient.smart() {
            override suspend fun complete(messages: List<app.danskly.core.ai.ChatMessage>, json: Boolean): app.danskly.core.ai.AiReply {
                kotlinx.coroutines.awaitCancellation()
            }
        }
        val g = aiGraph()
        launch(Route.WordDetails("senere"), app.danskly.AppGraph(g.repository, g.speaker, slow, "https://x", g.navigator, g.random))
        assertTrue(exists("Готую пояснення й приклади"))
    }
}
