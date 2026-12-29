package app.danskly.ui

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import app.danskly.core.exercise.ExerciseType
import app.danskly.core.learning.finishDay
import app.danskly.core.learning.learnTopic
import app.danskly.core.model.DailyTask
import app.danskly.core.navigation.Route
import app.danskly.feature.home.greetingFor
import app.danskly.support.FakeAiClient
import app.danskly.support.UiTest
import app.danskly.support.testGraph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeScreenTest : UiTest() {

    @Test
    fun mistakesDueTodayAreAnExtraAfterTheFourTasks() {
        val clock = app.danskly.core.time.FixedClock(20_000 * app.danskly.core.time.FixedClock.DAY_MILLIS)
        val g = testGraph(clock = clock)
        g.repository.recordMistake(
            app.danskly.core.exercise.ChoiceQuestion("Встав слово", "Hun ___ tre sprog.", "Вона знає три мови.", listOf("kan", "ved"), "kan", "Hun kan tre sprog."),
        )
        clock.advanceDays(1)
        launch(g = g)
        assertTrue(has("session-extra"))
        assertTrue(has("step:Мої помилки"))
        assertTrue(exists("Завдання дня: 0 з 4"))
        // The four tasks keep the numbers 1–4; the extra has a plus.
        assertTrue(exists("4"))
        assertTrue(exists("+"))
    }

    @Test
    fun aQuietNoteWhenTheDailyGoalIsReached() {
        val g = testGraph()
        // Three of the four tasks: the goal is reached with the last one.
        listOf(DailyTask.REVIEW, DailyTask.RULE, DailyTask.EXERCISE).forEach { g.repository.markDone(it) }
        launch(g = g)
        assertFalse(has("toast"))
        compose.mainClock.autoAdvance = false
        g.repository.markDone(DailyTask.READING)
        compose.mainClock.advanceTimeBy(500)
        assertTrue(has("toast"))
        assertTrue(exists("Мету дня виконано"))
        clickTag("toast")
        compose.mainClock.advanceTimeBy(100)
        assertFalse(has("toast"))
    }

    @Test
    fun aPassedTopicGetsAQuietNoteThatGoesAwayByItself() {
        val g = testGraph()
        launch(g = g)
        compose.mainClock.autoAdvance = false
        g.repository.learnTopic("Тіло")
        compose.mainClock.advanceTimeBy(600)
        // No confetti over the screen: a small note at the top.
        assertTrue(has("toast"))
        assertTrue(exists("Тему «Тіло» пройдено"))
        compose.mainClock.advanceTimeBy(3000)
        assertFalse(has("toast"))
    }

    @Test
    fun theQuietNoteCanBeTappedAway() {
        val g = testGraph()
        launch(g = g)
        compose.mainClock.autoAdvance = false
        g.repository.learnTopic("Тіло")
        compose.mainClock.advanceTimeBy(600)
        clickTag("toast")
        compose.mainClock.advanceTimeBy(100)
        assertFalse(has("toast"))
    }

    @Test
    fun withAnimationsOffOnlyTheMessageShows() {
        android.provider.Settings.Global.putFloat(
            androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>().contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            0f,
        )
        val g = testGraph()
        launch(g = g)
        compose.mainClock.autoAdvance = false
        g.repository.learnTopic("Тіло")
        compose.mainClock.advanceTimeBy(500)
        assertTrue(exists("Тему «Тіло» пройдено"))
        // Screens switch without sliding too.
        graph.navigator.open(Route.Topics)
        compose.mainClock.advanceTimeBy(100)
        assertTrue(has("search-bar"))
    }


    @Test
    fun gettingStartedCardCanBeClosed() {
        launch()
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasTestTag("getting-started")).fetchSemanticsNodes().isNotEmpty())
        click("Зрозуміло")
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasTestTag("getting-started")).fetchSemanticsNodes().isEmpty())
        assertTrue(graph.repository.progress.value.settings.tipsSeen)
    }

    @Test
    fun wordOfTheDayOpensItsEntry() {
        launch()
        clickTag("word-of-day")
        assertEquals(Route.WordDetails(graph.repository.wordOfDay().danish), graph.navigator.current)
    }

    @Test
    fun reachedGoalIsCelebrated() {
        val g = testGraph()
        // Practice alone does not reach the goal: the four tasks of «Сьогодні» do.
        repeat(25) { g.repository.recordAction() }
        launch(g = g)
        assertFalse(exists("Мету дня виконано"))
        assertFalse(exists(" серія 1 дн."))
        assertTrue(exists("Завдання дня: 0 з 4"))
        assertTrue(exists("Крок за кроком — близько 15 хвилин"))
        g.repository.finishDay()
        compose.waitForIdle()
        assertTrue(exists("Мету дня виконано"))
        assertTrue(exists("Усі завдання зроблено — день іде в серію"))
        assertTrue(exists(" серія 1 дн."))
    }


    @Test
    fun everyTileOpensItsSection() {
        launch()
        val expected = listOf(
            "Сьогодні" to Route.Today,
            "Читання" to Route.ReadingList, "Граматика" to Route.Grammar, "Вимова" to Route.Pronunciation,
            "Письмо" to Route.WritingList, "Бліц" to Route.Quiz(null), "ШІ-тренер" to Route.Tutor,
        )
        for ((title, route) in expected) {
            clickTag("tile:$title")
            assertEquals(route, graph.navigator.current)
            // Sections of the tab bar have no «Назад»: the «Головна» tab goes back instead.
            if (graph.navigator.isTab(route)) {
                assertFalse(has("back"))
                clickTag("tab:Головна")
            } else {
                clickTag("back")
            }
            assertEquals(Route.Home, graph.navigator.current)
        }
    }

    @Test
    fun showsBrandGreetingAndDailyProgress() {
        launch()
        assertTrue(exists("Dansk", substring = true))
        assertTrue(exists("0 на повторення · 10 нових"))
        assertTrue(exists("Завдання дня: 0 з 4"))
        graph.repository.recordAction()
        graph.repository.grade(graph.repository.findWord("bog")!!, true)
        graph.repository.finishDay()
        compose.waitForIdle()
        assertTrue(exists("серія 1 дн.", substring = true))
        // Слова, Завдання and Прогрес live in the tab bar, not as tiles.
        assertFalse(has("tile:Слова"))
        assertTrue(has("tab:Слова"))
    }

    @Test
    fun saysWhenTodaysRevisionIsDone() {
        val g = testGraph()
        g.repository.newWordsToday().forEach { g.repository.grade(it, true) }
        launch(g = g)
        assertTrue(exists("На сьогодні все повторено"))
    }

    @Test
    fun settingsGearOpensSettingsAndHidesThere() {
        launch()
        clickTag("settings")
        assertEquals(Route.Settings, graph.navigator.current)
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasTestTag("settings")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun darkThemeAndSystemThemeBothRender() {
        launch(dark = true)
        tag("tile:Граматика").assertExists()
    }

    @Test
    fun greetingDependsOnTimeOfDay() {
        assertEquals("Godmorgen", greetingFor(7).first)
        assertEquals("Goddag", greetingFor(12).first)
        assertEquals("Godaften", greetingFor(20).first)
    }
}

class SettingsThemeTest : UiTest() {
    @Test
    fun followsTheThemeFromSettings() {
        launch(dark = null)
        tag("tile:Граматика").assertExists()
    }
}

class TodayScreenTest : UiTest() {

    @Test
    fun listsFourDailyTasksAndOpensThem() {
        launch(Route.Today)
        assertTrue(exists("Повторити слова"))
        tag("goal-ring").assertExists()
        click("Вправа дня")
        assertEquals(Route.Exercise(ExerciseType.MIX), graph.navigator.current)
        clickTag("back")
        click("Текст дня")
        assertEquals(Route.Reading(graph.repository.textOfDay()), graph.navigator.current)
        clickTag("back")
        click("Правило дня")
        val (s, r) = graph.repository.ruleOfDay()
        assertEquals(Route.Rule(s, r), graph.navigator.current)
        assertTrue(DailyTask.RULE in graph.repository.todayLog().done)
        clickTag("back")
        // A done task shows a tick instead of its number.
        assertTrue(exists("✓"))
        assertFalse(exists("2"))
        click("Повторити слова")
        assertEquals(Route.Review, graph.navigator.current)
    }

    @Test
    fun noStreakYetShowsNoStreakLine() {
        launch(Route.Today)
        assertTrue(exists("Мета дня: усі 4 завдання"))
        assertTrue(exists("Залишилось: 4 · тоді день піде в серію"))
        assertFalse(exists(" дн.", substring = true))
    }

    @Test
    fun showsGoalReachedAndEmptyRevision() {
        val g = testGraph()
        repeat(20) { g.repository.recordAction() }
        g.repository.newWordsToday().forEach { g.repository.grade(it, true) }
        launch(Route.Today, g)
        // Practice alone is not the goal. Nothing to review counts as done; three tasks are still to go.
        assertFalse(exists("Мету дня виконано"))
        assertTrue(exists("1/4"))
        assertTrue(exists("Залишилось: 3 · тоді день піде в серію"))
        assertFalse(exists(" серія 1 дн."))
        g.repository.markDone(app.danskly.core.model.DailyTask.RULE)
        g.repository.markDone(app.danskly.core.model.DailyTask.EXERCISE)
        g.repository.markDone(app.danskly.core.model.DailyTask.READING)
        compose.waitForIdle()
        assertTrue(exists("Мету дня виконано"))
        assertTrue(exists("День зараховано в серію"))
        assertTrue(exists(" серія 1 дн."))
        assertTrue(exists("На сьогодні все повторено"))
    }
}

class ReviewScreenTest : UiTest() {
    private fun texts(tag: String) = compose.onAllNodes(androidx.compose.ui.test.hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes()
        .flatMap { it.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.Text) { emptyList() } }.map { it.text }

    @Test
    fun theReviewHasTheCardsChoicesAndAChangeMovesTheWordToTheEnd() {
        val g = app.danskly.support.testGraph()
        g.repository.setNewWordsPerDay(5)
        launch(Route.Review, g)
        val words = g.repository.todaysReview()
        assertTrue(exists(words[0].ukrainian))
        // Writing instead: the word just seen goes to the end, the next one is asked.
        clickTag("mode:write")
        assertTrue(g.repository.progress.value.settings.recallCards)
        assertEquals(listOf(words[1].ukrainian), texts("recall-prompt"))
        // The same way again changes nothing; the other direction moves on too.
        clickTag("mode:write")
        assertEquals(listOf(words[1].ukrainian), texts("recall-prompt"))
        clickTag("direction")
        assertTrue(g.repository.progress.value.settings.cardsFromDanish)
        assertEquals(listOf(words[2].display), texts("recall-prompt"))
        // «Важко»: the word comes again at the end, the count stays.
        tag("recall-input").performTextInput(app.danskly.core.text.TextTools.meaningList(words[2].ukrainian).first())
        clickTag("recall-check")
        clickTag("recall:HARD")
        assertTrue(exists("0 з 5", substring = true))
        assertEquals(listOf(words[3].display), texts("recall-prompt"))
    }

    @Test
    fun withRecallCardsTheReviewAsksForEachWord() {
        val g = app.danskly.support.testGraph(recallCards = true)
        g.repository.setNewWordsPerDay(5)
        launch(Route.Review, g)
        val words = g.repository.todaysReview()
        assertEquals(5, words.size)
        tag("recall-input").performTextInput(words[0].display)
        clickTag("recall-check")
        clickTag("recall:EASY")
        assertTrue(exists("1 з 5", substring = true))
        repeat(4) {
            clickTag("recall-reveal")
            clickTag("recall-next")
        }
        assertTrue(exists("Готово!"))
    }

    @Test
    fun goesThroughNewWordsUntilDone() {
        launch(Route.Review)
        assertTrue(exists("0 з 10 · нове слово"))
        tag("flip-card").assertExists()
        text("✓ Знаю").assertIsNotEnabled()
        // «Не знаю» moves on to the next word; the word comes back in a later review.
        clickTag("flip-card")
        click("✗ Не знаю")
        assertTrue(exists("1 з 10", substring = true))
        assertEquals(1, graph.repository.progress.value.mistakes.size)
        repeat(9) {
            clickTag("flip-card")
            click("✓ Знаю")
        }
        assertTrue(exists("Готово!"))
        assertTrue(DailyTask.REVIEW in graph.repository.todayLog().done)
        click("Зробити вправу дня")
        assertEquals(Route.Exercise(ExerciseType.MIX), graph.navigator.current)
    }

    @Test
    fun comingBackGoesOnWithTheSameList() {
        launch(Route.Review)
        val first = graph.repository.todaysReview()
        repeat(3) {
            clickTag("flip-card")
            click("✓ Знаю")
        }
        graph.navigator.back()
        compose.waitForIdle()
        graph.navigator.open(Route.Review)
        compose.waitForIdle()
        // Not «0 з …» with other words: the 4th word of the same list is next.
        assertTrue(exists("3 з 10", substring = true))
        assertEquals(first, graph.repository.todaysReview())
        assertTrue(exists(first[3].ukrainian))
    }

    @Test
    fun opensWordDetailsFromTheBackOfTheCard() {
        launch(Route.Review)
        clickTag("flip-card")
        click("Усі форми й приклади ›")
        assertTrue(graph.navigator.current is Route.WordDetails)
    }

    @Test
    fun autoSpeaksAndShowsDueWords() {
        val g = testGraph()
        g.repository.updateSettings { it.copy(autoSpeak = true) }
        val w = g.repository.findWord("bog")!!
        g.repository.grade(w, false)
        launch(Route.Review, g)
        assertTrue(speaker.spoken.isEmpty())
        clickTag("flip-card")
        assertTrue(speaker.spoken.isNotEmpty())
        assertFalse(exists("0 з 11 · нове слово"))
    }

    @Test
    fun nothingToReview() {
        val g = testGraph()
        g.repository.newWordsToday().forEach { g.repository.grade(it, true) }
        launch(Route.Review, g)
        assertTrue(exists("Усе повторено"))
        assertFalse(DailyTask.REVIEW in graph.repository.todayLog().done)
    }
}

class RuleScreenTest : UiTest() {

    @Test
    fun aRulesLevelGrowsWithPracticeAndWeakRulesShowInProgress() {
        launch(Route.Rule(0, 1))
        val grammar = graph.repository.content.grammar
        val key = grammar[0].keyOf(grammar[0].rules[1])
        compose.onNode(androidx.compose.ui.test.hasContentDescription("Рівень правила: 0 з 4")).assertExists()
        graph.repository.recordRule(key, true)
        compose.onNode(androidx.compose.ui.test.hasContentDescription("Рівень правила: 1 з 4")).assertExists()
        // Mostly wrong lately: a weak spot in «Мій прогрес», one tap from its practice.
        repeat(3) { graph.repository.recordRule(key, false) }
        graph.navigator.open(Route.Stats)
        assertTrue(exists("Слабкі місця"))
        assertTrue(exists("25%"))
        compose.onNodeWithTag("weak-rule:0").performScrollTo().performClick()
        assertEquals(Route.RulePractice(0, 1), graph.navigator.current)
    }

    @Test
    fun showsRuleWithExamplesAndLinks() {
        launch(Route.Rule(2, 0))
        val rule = graph.repository.content.grammar[2].rules[0]
        assertTrue(exists(rule.title))
        compose.onNodeWithTag("title").assertTextEquals("Правило")
        click("Потренувати це правило")
        assertEquals(Route.RulePractice(2, 0), graph.navigator.current)
        clickTag("back")
        click("Усі правила розділу", substring = true)
        assertEquals(Route.GrammarSection(2), graph.navigator.current)
    }

    @Test
    fun practisesTheRuleWithItsOwnSentencesAndTheAis() {
        launch(Route.RulePractice(0, 0))
        val rule = graph.repository.content.grammar[0].rules[0]
        val own = graph.exerciseGenerator().forRule(rule).size
        // Its own tasks and the AI's two good ones (the one without a gap is dropped).
        assertTrue(exists("1 з ${own + 2}", substring = true))
        assertEquals("Тренування правила", titleOf(Route.RulePractice(0, 0), graph))
    }

    @Test
    fun aRulesPracticeHasNoNextStepBarUntilItsResults() {
        val g = testGraph(serverUrl = "")
        g.repository.markDone(app.danskly.core.model.DailyTask.REVIEW)
        g.repository.markDone(app.danskly.core.model.DailyTask.RULE)
        g.session.start()
        launch(Route.RulePractice(0, 0), g)
        assertTrue(exists("1 з", substring = true))
        assertFalse(exists("Далі: Вправа дня  ›"))
        assertFalse(has("session-next"))
    }

    @Test
    fun withoutTheAiOnlyTheRulesOwnSentences() {
        val g = testGraph(serverUrl = "")
        launch(Route.RulePractice(0, 0), g)
        val own = g.exerciseGenerator().forRule(g.repository.content.grammar[0].rules[0]).size
        assertTrue(exists("1 з $own", substring = true))
    }

    @Test
    fun whileTheAiWorksAndWhenItFails() {
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        val ai = FakeAiClient.smart().apply { this.gate = gate }
        val g = testGraph(ai = ai)
        launch(Route.RulePractice(0, 0), g)
        assertTrue(has("rule-loading"))
        ai.error = app.danskly.core.ai.AiErrorKind.NETWORK
        gate.complete(Unit)
        compose.waitForIdle()
        val own = g.exerciseGenerator().forRule(g.repository.content.grammar[0].rules[0]).size
        assertTrue(exists("1 з $own", substring = true))
    }

    @Test
    fun aRuleOfTablesWithoutTheAiFallsBackToGaps() {
        val g = testGraph(serverUrl = "")
        val (s, r) = g.repository.content.grammar.withIndex().flatMap { (si, sec) -> sec.rules.indices.map { si to it } }
            .first { (si, ri) -> g.exerciseGenerator().forRule(g.repository.content.grammar[si].rules[ri]).isEmpty() }
        launch(Route.RulePractice(s, r), g)
        assertTrue(exists("Для цього правила поки немає окремих завдань."))
        click("Потренуватися: встав слово")
        assertEquals(Route.Exercise(ExerciseType.GAP), g.navigator.current)
    }
}

class TabBarTest : UiTest() {

    @Test
    fun theTabBarSwitchesSectionsOnTheirRoots() {
        launch(Route.Topics)
        assertTrue(has("tab-bar"))
        assertFalse(has("back"))
        // «Сьогодні» is the big card on the home screen, not a tab.
        assertFalse(has("tab:Сьогодні"))
        clickTag("tab:Слова")
        assertEquals(listOf(Route.Home, Route.Topics), graph.navigator.backStack.value)
        clickTag("tab:Завдання")
        assertEquals(Route.Exercises, graph.navigator.current)
        clickTag("tab:Прогрес")
        assertEquals(Route.Stats, graph.navigator.current)
        // Deeper screens keep «Назад» and have no tab bar.
        graph.navigator.open(Route.Settings)
        compose.waitForIdle()
        assertTrue(has("back"))
        assertFalse(has("tab-bar"))
        clickTag("back")
        clickTag("tab:Головна")
        assertEquals(listOf(Route.Home), graph.navigator.backStack.value)
        assertTrue(has("tab-bar"))
    }

    @Test
    fun theSmallTitleShowsOnceTheLargeOneScrollsAway() {
        launch(Route.Grammar)
        val small = compose.onNodeWithTag("title")
        small.assertTextEquals("Граматика")
        compose.onNodeWithText("Сполучники").performScrollTo()
        compose.waitForIdle()
        small.assertTextEquals("Граматика")
    }

    @Test
    fun oneButtonLeadsThroughTheDay() {
        launch()
        assertTrue(has("step:Повторити слова"))
        assertTrue(exists("Почати"))
        clickTag("session-start")
        assertEquals(Route.Review, graph.navigator.current)
        // Still on the step: no «Далі» yet.
        assertFalse(has("session-next"))
        graph.repository.markDone(app.danskly.core.model.DailyTask.REVIEW)
        compose.waitForIdle()
        assertTrue(exists("Далі: Правило дня  ›"))
        clickTag("session-next")
        assertTrue(graph.navigator.current is Route.Rule)
        graph.repository.finishDay()
        compose.waitForIdle()
        assertTrue(exists("Сесію завершено · На головну"))
        clickTag("session-next")
        assertEquals(Route.Home, graph.navigator.current)
        assertFalse(graph.session.active.value)
        assertTrue(exists("Мету дня виконано"))
        assertFalse(has("session-start"))
    }

    @Test
    fun continueOnceAStepIsDoneAndHomeEndsTheSession() {
        val g = testGraph()
        g.repository.markDone(app.danskly.core.model.DailyTask.RULE)
        launch(g = g)
        assertTrue(exists("Продовжити"))
        clickTag("session-start")
        assertTrue(g.session.active.value)
        clickTag("back")
        assertEquals(Route.Home, g.navigator.current)
        assertFalse(g.session.active.value)
    }
}
