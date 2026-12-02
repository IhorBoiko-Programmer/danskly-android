package app.danskly.ui

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import app.danskly.core.exercise.ExerciseType
import app.danskly.core.learning.finishDay
import app.danskly.core.model.DailyTask
import app.danskly.core.navigation.Route
import app.danskly.feature.home.greetingFor
import app.danskly.support.UiTest
import app.danskly.support.testGraph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeScreenTest : UiTest() {

    private fun celebrating() = compose.onAllNodes(androidx.compose.ui.test.hasTestTag("celebration")).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun confettiWhenTheDailyGoalIsReached() {
        val g = testGraph()
        repeat(app.danskly.core.learning.LearningRepository.DAILY_GOAL - 1) { g.repository.recordAction() }
        launch(g = g)
        assertFalse(celebrating())
        compose.mainClock.autoAdvance = false
        g.repository.recordAction()
        compose.mainClock.advanceTimeBy(500)
        assertTrue(celebrating())
        assertTrue(exists("🎉 Мету дня виконано!"))
        clickTag("celebration")
        compose.mainClock.advanceTimeBy(100)
        assertFalse(celebrating())
    }

    @Test
    fun confettiForALearnedTopicGoesAwayByItself() {
        val g = testGraph()
        launch(g = g)
        g.repository.passTopic("Тіло")
        compose.waitForIdle()
        assertFalse(celebrating())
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
        g.repository.passTopic("Тіло")
        compose.mainClock.advanceTimeBy(500)
        assertTrue(exists("🏆 Тему «Тіло» пройдено!"))
        // Screens switch without sliding too.
        graph.navigator.open(Route.Topics)
        compose.mainClock.advanceTimeBy(100)
        assertTrue(exists("Пошук слова"))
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
        repeat(app.danskly.core.learning.LearningRepository.DAILY_GOAL) { g.repository.recordAction() }
        launch(g = g)
        assertTrue(exists("🎉 Мету дня виконано!"))
        // The goal alone does not grow the streak: the day's tasks do.
        assertFalse(exists(" серія 1 дн."))
        assertTrue(exists("Завдання дня: 0 з 4"))
        g.repository.finishDay()
        compose.waitForIdle()
        assertTrue(exists("✅ Завдання дня виконано"))
        assertTrue(exists(" серія 1 дн."))
    }


    @Test
    fun everyTileOpensItsSection() {
        launch()
        val expected = listOf(
            "Сьогодні" to Route.Today, "Слова" to Route.Topics, "Завдання" to Route.Exercises,
            "Читання й слухання" to Route.ReadingList, "Граматика" to Route.Grammar, "Вимова" to Route.Pronunciation,
            "Письмо" to Route.WritingList, "Бліц" to Route.Quiz(null), "ШІ-тренер" to Route.Tutor,
        )
        for ((title, route) in expected) {
            clickTag("tile:$title")
            assertEquals(route, graph.navigator.current)
            clickTag("back")
            assertEquals(Route.Home, graph.navigator.current)
        }
    }

    @Test
    fun showsBrandGreetingAndDailyProgress() {
        launch()
        assertTrue(exists("Dansk", substring = true))
        assertTrue(exists("0 на повторення · 10 нових"))
        assertTrue(exists("0 з 20 дій"))
        graph.repository.recordAction()
        graph.repository.grade(graph.repository.findWord("bog")!!, true)
        graph.repository.finishDay()
        compose.waitForIdle()
        assertTrue(exists("серія 1 дн.", substring = true))
        assertTrue(exists("Вивчено 0"))
    }

    @Test
    fun saysWhenTodaysRevisionIsDone() {
        val g = testGraph()
        g.repository.newWordsToday().forEach { g.repository.grade(it, true) }
        launch(g = g)
        assertTrue(exists("Повторення на сьогодні виконано"))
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
        tag("tile:Слова").assertExists()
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
        tag("tile:Слова").assertExists()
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
        assertTrue(exists("✅"))
        click("Повторити слова")
        assertEquals(Route.Review, graph.navigator.current)
    }

    @Test
    fun noStreakYetShowsNoStreakLine() {
        launch(Route.Today)
        assertTrue(exists("дій до денної мети"))
        assertFalse(exists("серія", substring = true))
    }

    @Test
    fun showsGoalReachedAndEmptyRevision() {
        val g = testGraph()
        repeat(20) { g.repository.recordAction() }
        g.repository.newWordsToday().forEach { g.repository.grade(it, true) }
        launch(Route.Today, g)
        assertTrue(exists("Денну мету виконано!", substring = true))
        // Nothing to review counts as done; three tasks are still to go before the day joins the streak.
        assertTrue(exists("🔥 Виконай усі завдання дня, щоб продовжити серію. Залишилось: 3 з 4."))
        assertFalse(exists(" серія 1 дн."))
        g.repository.markDone(app.danskly.core.model.DailyTask.RULE)
        g.repository.markDone(app.danskly.core.model.DailyTask.EXERCISE)
        g.repository.markDone(app.danskly.core.model.DailyTask.READING)
        compose.waitForIdle()
        assertTrue(exists("🔥 Усі завдання дня виконано — день зараховано в серію!"))
        assertTrue(exists(" серія 1 дн."))
        assertTrue(exists("На сьогодні все повторено"))
    }
}

class ReviewScreenTest : UiTest() {

    @Test
    fun goesThroughNewWordsUntilDone() {
        launch(Route.Review)
        assertTrue(exists("0 з 10 · нове слово"))
        tag("flip-card").assertExists()
        text("✓ Знаю").assertIsNotEnabled()
        clickTag("flip-card")
        click("🔁 Ще раз")
        assertTrue(exists("0 з 10", substring = true))
        repeat(10) {
            clickTag("flip-card")
            click("✓ Знаю")
        }
        assertTrue(exists("Готово!"))
        assertTrue(DailyTask.REVIEW in graph.repository.todayLog().done)
        click("Зробити вправу дня")
        assertEquals(Route.Exercise(ExerciseType.MIX), graph.navigator.current)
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
    fun showsRuleWithExamplesAndLinks() {
        launch(Route.Rule(2, 0))
        val rule = graph.repository.content.grammar[2].rules[0]
        assertTrue(exists(rule.title))
        compose.onNodeWithTag("title").assertTextEquals("Правило")
        click("Потренуватися: встав слово")
        assertEquals(Route.Exercise(ExerciseType.GAP), graph.navigator.current)
        clickTag("back")
        click("Усі правила розділу", substring = true)
        assertEquals(Route.GrammarSection(2), graph.navigator.current)
    }
}
