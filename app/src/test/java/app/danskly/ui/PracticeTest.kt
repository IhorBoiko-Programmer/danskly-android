package app.danskly.ui

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import app.danskly.AppGraph
import app.danskly.core.exercise.ChoiceQuestion
import app.danskly.core.exercise.ExerciseGenerator
import app.danskly.core.exercise.ExerciseSession
import app.danskly.core.exercise.ExerciseType
import app.danskly.core.exercise.QuizGenerator
import app.danskly.core.exercise.QuizMode
import app.danskly.core.exercise.QuizRound
import app.danskly.core.exercise.TilesQuestion
import app.danskly.core.exercise.TypingQuestion
import app.danskly.core.learning.LearningRepository
import app.danskly.core.learning.know
import app.danskly.core.model.DailyTask
import app.danskly.core.model.Word
import app.danskly.core.navigation.Route
import app.danskly.support.FakeSpeaker
import app.danskly.support.UiTest
import app.danskly.support.testGraph
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizScreenTest : UiTest() {

    /** The same questions the screen will ask: same words, same seed as [testGraph]'s random. */
    private fun mirror(topic: String) = QuizGenerator(graph.repository.wordsIn(topic), Random(7))
        .mixed(minOf(app.danskly.feature.quiz.QUIZ_LENGTH, graph.repository.wordsIn(topic).size), graph.speaker.isAvailable.value)

    private fun start(topic: String, g: AppGraph = testGraph()): QuizRound {
        launch(Route.Quiz(topic), g)
        val round = mirror(topic)
        clickTag("start-test")
        return round
    }

    /** Answers right until the first question asked in [mode], and returns its index. */
    private fun goTo(round: QuizRound, mode: QuizMode): Int {
        val at = round.questions.indexOfFirst { it.mode == mode }
        repeat(at) { i ->
            clickTag("option:${round.questions[i].answer}")
            click("Далі")
        }
        return at
    }

    /** Answers the first [right] questions correctly and the rest wrongly, then opens the result. */
    private fun play(round: QuizRound, right: Int) {
        round.questions.forEachIndexed { i, q ->
            val option = if (i < right) q.answer else q.options.first { it != q.answer }
            clickTag("option:$option")
            click(if (i == round.size - 1) "Результат" else "Далі")
        }
    }

    @Test
    fun setupExplainsHowToPass() {
        launch(Route.Quiz("Тіло"))
        val n = graph.repository.wordsIn("Тіло").size
        assertTrue(exists(if (n >= 20) "Тіло · 20 випадкових слів теми" else "Тіло · $n питань, по одному на кожне слово"))
        assertTrue(exists("Потрібно 80% правильних відповідей"))
        assertFalse(exists("Питання бувають різні"))
    }

    @Test
    fun everyWordOfTheTopicIsAsked() {
        val round = start("Тіло")
        tag("quiz-counter").assertTextEquals("Питання 1 з ${round.size}")
        text("Далі").assertIsNotEnabled()
        clickTag("option:${round.current.answer}")
        assertTrue(exists("✓ 1"))
        assertTrue(speaker.spoken.isNotEmpty())
        click("Далі")
        tag("quiz-counter").assertTextEquals("Питання 2 з ${round.size}")
        assertEquals(1, graph.repository.progress.value.quizTotal)
        // Up to 20 different words of the topic.
        val words = graph.repository.wordsIn("Тіло")
        assertEquals(minOf(20, words.size), round.size)
        assertEquals(round.size, round.questions.map { it.word }.toSet().size)
        assertTrue(words.containsAll(round.questions.map { it.word }))
    }

    @Test
    fun passingTheTestAloneLeavesWordsToLearn() {
        launch(Route.Topic("Тіло"))
        graph.navigator.open(Route.Quiz("Тіло"))
        val round = mirror("Тіло")
        clickTag("start-test")
        play(round, right = round.size)
        assertTrue(exists("100%"))
        assertTrue(exists("✓ Тест складено!"))
        assertTrue(exists("Щоб пройти тему, вивчи в картках решту слів", substring = true))
        assertFalse(exists("Повтори ці слова"))
        assertTrue(graph.repository.isTopicPassed("Тіло"))
        assertFalse(graph.repository.isTopicDone("Тіло"))
        click("До теми")
        assertEquals(Route.Topic("Тіло"), graph.navigator.current)
    }

    @Test
    fun passingWithAllWordsLearnedMarksTheTopicDone() {
        val g = testGraph()
        g.repository.know(g.repository.wordsIn("Тіло"))
        val round = start("Тіло", g = g)
        play(round, right = round.size)
        assertTrue(exists("✓ Тему пройдено!"))
        assertFalse(exists("вивчи в картках", substring = true))
        assertTrue(graph.repository.isTopicDone("Тіло"))
    }

    @Test
    fun belowEightyPercentTheTopicStaysOpen() {
        val round = start("Тіло")
        play(round, right = round.size * 7 / 10)
        assertTrue(exists("Для проходження потрібно 80%", substring = true))
        assertTrue(exists("Повтори ці слова"))
        assertTrue(exists(round.questions.last().word.display))
        assertFalse(graph.repository.isTopicDone("Тіло"))
        click("Ще раз")
        tag("quiz-counter").assertTextEquals("Питання 1 з ${round.size}")
    }

    @Test
    fun theRingShowsThePercent() {
        val round = start("Тіло")
        val right = round.size * 6 / 10
        play(round, right = right)
        assertTrue(exists("${right * 100 / round.size}%"))
        assertTrue(exists("поріг 80%"))
    }

    @Test
    fun zeroScore() {
        val round = start("Тіло")
        play(round, right = 0)
        assertTrue(exists("0%"))
        tag("quiz-score").assertTextEquals("0 з ${round.size}")
    }

    @Test
    fun oneTestAsksEveryWay() {
        val round = start("Подорожі")
        assertEquals(QuizMode.entries.toSet(), round.questions.map { it.mode }.toSet())
        val ask = mapOf(QuizMode.TRANSLATE to "Що це означає?", QuizMode.REVERSE to "Як це данською?", QuizMode.ARTICLE to "en чи et?")
        tag("quiz-ask").assertTextEquals(ask.getValue(round.current.mode))
    }

    @Test
    fun listeningHidesTheWordUntilAnswered() {
        val round = start("Подорожі")
        val q = round.questions[goTo(round, QuizMode.LISTEN)]
        assertTrue(exists("Послухай і обери переклад"))
        assertEquals(q.word.display, speaker.last)
        clickTag("option:${q.answer}")
        assertTrue(exists(q.word.display))
    }

    @Test
    fun articleQuestionsAskEnOrEt() {
        val round = start("Подорожі")
        val q = round.questions[goTo(round, QuizMode.ARTICLE)]
        tag("quiz-ask").assertTextEquals("en чи et?")
        assertTrue(exists(q.prompt))
        assertTrue(exists("en"))
        assertTrue(exists("et"))
    }

    @Test
    fun withoutSpeechNothingIsAskedByEar() {
        val g = testGraph(speaker = FakeSpeaker(available = false))
        launch(Route.Quiz("Подорожі"), g)
        clickTag("start-test")
        val n = minOf(app.danskly.feature.quiz.QUIZ_LENGTH, g.repository.wordsIn("Подорожі").size)
        repeat(n) { i ->
            assertFalse(exists("Послухай і обери переклад"))
            compose.onAllNodes(tagStartsWith("option:"))[0].performClick()
            click(if (i == n - 1) "Результат" else "Далі")
        }
    }

    @Test
    fun tinyTopicExplainsWhyThereIsNoQuiz() {
        val g = testGraph()
        g.repository.addCustomWord(Word("ord-1", "слово", LearningRepository.MY_WORDS))
        launch(Route.Quiz(LearningRepository.MY_WORDS), g)
        assertTrue(exists("Для тесту потрібно щонайменше два слова в темі."))
    }
}

class BlitzScreenTest : UiTest() {

    private fun texts(tag: String) = compose.onAllNodes(androidx.compose.ui.test.hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes()
        .flatMap { it.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.Text) { emptyList() } }.map { it.text }

    /** The options on screen, read from their tags. */
    private fun options(): List<String> = compose.onAllNodes(tagStartsWith("option:")).fetchSemanticsNodes()
        .map { it.config[androidx.compose.ui.semantics.SemanticsProperties.TestTag].removePrefix("option:") }

    private fun answer(right: Boolean) {
        val prompt = texts("blitz-prompt").single()
        val words = graph.repository.words
        val correct = options().first { o -> words.any { (it.display == prompt && it.ukrainian == o) || (it.ukrainian == prompt && it.display == o) } }
        clickTag("option:" + if (right) correct else options().first { it != correct })
        compose.mainClock.advanceTimeBy(600)
    }

    @Test
    fun theGamesTileOpensBlitz() {
        launch()
        clickTag("tile:Ігри")
        click("Бліц")
        assertEquals(Route.Quiz(null), graph.navigator.current)
        assertTrue(exists("Рекорду поки немає"))
    }

    @Test
    fun threeMistakesEndTheGameAndSetARecord() {
        launch(Route.Quiz(null))
        compose.mainClock.autoAdvance = false
        click("Старт")
        compose.mainClock.advanceTimeBy(100)
        answer(right = true)
        assertEquals(listOf("✓ 1"), texts("blitz-score"))
        repeat(3) { answer(right = false) }
        assertTrue(exists("Життя закінчились"))
        assertEquals(listOf("1"), texts("blitz-result"))
        assertTrue(exists("Новий рекорд!"))
        assertEquals(1, graph.repository.progress.value.blitzBest)
        click("Ще раз")
        compose.mainClock.advanceTimeBy(100)
        assertTrue(exists("Твій рекорд: 1"))
    }

    @Test
    fun theClockEndsTheGame() {
        launch(Route.Quiz(null))
        compose.mainClock.autoAdvance = false
        click("Старт")
        compose.mainClock.advanceTimeBy(100)
        assertEquals(listOf("60 с"), texts("blitz-time"))
        compose.mainClock.advanceTimeBy(61_000)
        assertTrue(exists("Час вийшов!"))
        assertTrue(exists("Рекорд: 0"))
    }
}

class ExercisesScreenTest : UiTest() {

    @Test
    fun listsAllTypesAndOpensOne() {
        launch(Route.Exercises)
        ExerciseType.entries.forEach { assertTrue(it.title, exists(it.title)) }
        click("Встав слово")
        assertEquals(Route.Exercise(ExerciseType.GAP), graph.navigator.current)
    }

    @Test
    fun dictationHiddenWithoutSpeech() {
        launch(Route.Exercises, testGraph(speaker = FakeSpeaker(available = false)))
        assertFalse(exists(ExerciseType.DICTATION.title))
    }
}

class ExerciseSessionScreenTest : UiTest() {

    /**
     * A mirror of the session shown on screen. The app and the mirror use the same random seed,
     * so the mirror always knows the current question and its answer.
     */
    private lateinit var mirror: ExerciseSession

    private fun start(type: ExerciseType, g: AppGraph = testGraph()) {
        launch(Route.Exercise(type), g)
        val repo = g.repository
        mirror = ExerciseSession(type, ExerciseGenerator(repo.content, { repo.words }, { repo.progress.value.boxOf(it) >= 1 }, Random(7), g.speaker.isAvailable.value))
    }

    private fun answerChoice(correct: Boolean) {
        val q = mirror.question as ChoiceQuestion
        val option = if (correct) q.answer else q.options.first { it != q.answer }
        clickTag("option:$option")
        mirror.answerChoice(option)
    }

    private fun next() {
        click(if (mirror.isLast) "Результат" else "Далі")
        mirror.next()
    }

    @Test
    fun theSessionsNextStepWaitsForTheResults() {
        val g = testGraph()
        g.session.start()
        start(ExerciseType.GAP, g)
        // Mid-exercise: no «Далі: …» to leave by.
        assertFalse(has("session-next"))
        assertTrue(g.session.busy.value)
        repeat(10) {
            answerChoice(correct = true)
            assertFalse(has("session-next"))
            next()
        }
        tag("score").assertExists()
        assertFalse(g.session.busy.value)
        assertTrue(has("session-next"))
        clickTag("back")
        assertFalse(g.session.busy.value)
    }

    @Test
    fun gapSessionToResultsAndAgain() {
        start(ExerciseType.GAP)
        repeat(10) { i ->
            assertTrue(exists((mirror.question as ChoiceQuestion).prompt))
            answerChoice(correct = i != 0)
            if (i == 0) {
                assertTrue(exists("Не зовсім."))
                assertTrue(exists("Правильна відповідь:", substring = true))
            } else {
                assertTrue(exists("Правильно!"))
            }
            next()
        }
        tag("score").assertExists()
        assertTrue(exists("9/10"))
        assertTrue(exists("Чудовий результат!"))
        assertTrue(exists("Помилки"))
        assertTrue(DailyTask.EXERCISE in graph.repository.todayLog().done)
        click("Ще раз")
        assertTrue(exists("1 з 10", substring = true))
    }

    @Test
    fun perfectSessionListsNoMistakes() {
        start(ExerciseType.GAP)
        repeat(10) {
            answerChoice(correct = true)
            next()
        }
        assertTrue(exists("10/10"))
        assertFalse(exists("Помилки"))
        // Straight back to the home screen, whatever was opened before.
        click("На головну")
        assertEquals(Route.Home, graph.navigator.current)
        assertFalse(graph.navigator.canGoBack)
    }

    @Test
    fun poorResultAndBackToList() {
        start(ExerciseType.NOUN)
        repeat(10) {
            answerChoice(correct = false)
            next()
        }
        assertTrue(exists("Повтори правила й спробуй ще раз."))
        click("До завдань")
        assertEquals(Route.Home, graph.navigator.current)
    }

    @Test
    fun goodButNotGreatResult() {
        start(ExerciseType.VERB)
        repeat(10) { i ->
            answerChoice(correct = i % 3 != 0)
            next()
        }
        assertTrue(exists("Непогано, ще трохи практики."))
    }

    @Test
    fun tilesExercise() {
        start(ExerciseType.BUILD)
        text("Перевірити").assertIsNotEnabled()
        clickTag("bank:0")
        clickTag("picked:0")
        val q = mirror.question as TilesQuestion
        val used = mutableSetOf<Int>()
        q.answer.forEach { token ->
            val index = q.tiles.indices.first { q.tiles[it] == token && it !in used }
            used += index
            clickTag("bank:$index")
        }
        click("Перевірити")
        assertTrue(exists("Правильно!"))
    }

    @Test
    fun typingAndEnter() {
        start(ExerciseType.WRITE)
        // Nothing typed: nothing to check.
        compose.onNode(androidx.compose.ui.test.hasText("Перевірити") and androidx.compose.ui.test.hasClickAction()).assertIsNotEnabled()
        tag("answer-field").performTextInput("x")
        tag("answer-field").performImeAction()
        compose.waitForIdle()
        assertTrue(exists("Не зовсім."))
    }

    @Test
    fun typingCorrectAnswerGradesTheWord() {
        start(ExerciseType.WRITE)
        val q = mirror.question as TypingQuestion
        assertTrue(exists(q.prompt))
        tag("answer-field").performTextInput(q.accepted.first())
        click("Перевірити")
        assertTrue(exists("Правильно!"))
        assertTrue(q.word!!.danish in graph.repository.progress.value.cards)
    }

    @Test
    fun forgivenMistakeShowsANote() {
        start(ExerciseType.WRITE)
        val q = mirror.question as TypingQuestion
        tag("answer-field").performTextInput(q.alternatives.first())
        click("Перевірити")
        assertTrue(exists("Правильно!"))
        assertTrue(exists("Не забудь артикль", substring = true) || exists("Повна форма", substring = true) || q.alternatives.first() == q.accepted.first())
    }

    @Test
    fun dictationSpeaksAndHidesTheWord() {
        start(ExerciseType.DICTATION)
        val q = mirror.question as TypingQuestion
        assertEquals(q.audio, speaker.last)
        click("Перевірити")
        tag("answer-field").performTextInput("noget helt forkert")
        click("Перевірити")
        assertTrue(exists("Не зовсім."))
    }

    @Test
    fun mixSessionRuns() {
        start(ExerciseType.MIX)
        assertTrue(exists("1 з 10", substring = true))
    }
}
