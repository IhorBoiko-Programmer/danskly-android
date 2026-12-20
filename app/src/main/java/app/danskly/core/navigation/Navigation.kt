package app.danskly.core.navigation

import app.danskly.core.exam.ExamLevel
import app.danskly.core.exercise.ExerciseType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Every screen in the app. Adding a feature means adding a route here and a screen for it. */
sealed interface Route {
    data object Home : Route
    data object Today : Route
    data object Review : Route
    data object Topics : Route
    data class Topic(val name: String?) : Route
    data class Cards(val topic: String?) : Route
    data class WordDetails(val danish: String) : Route
    data class AddWord(val topic: String?) : Route
    data object PhotoWords : Route
    data object Speaking : Route
    data object Numbers : Route
    /** «Що ти почув?»: words that sound alike. */
    data object Hear : Route
    /** «Повтори за диктором». */
    data object Shadow : Route
    data object Dialogues : Route
    data class Dialogue(val index: Int) : Route
    data object Mistakes : Route
    data class Exam(val level: ExamLevel) : Route
    data class Oral(val level: ExamLevel) : Route
    /** «Medborgerskabsprøven»: about the test, practice and the mock test. */
    data object Citizen : Route
    /** Practice of a topic, or the timed mock test when [topic] is null. */
    data class CitizenTest(val topic: String?) : Route
    /** A part of a practice exam: a reading part by its index, or the writing part after them. */
    data class MockExam(val level: ExamLevel, val part: Int) : Route
    data object Search : Route
    data object Stats : Route
    data class Quiz(val topic: String?) : Route
    data object Exercises : Route

    /** The «Ігри» tab. */
    data object Games : Route

    /** One game of the «Ігри» tab. */
    data class Game(val kind: app.danskly.core.games.GameKind) : Route
    data class Exercise(val type: ExerciseType) : Route
    /** Practice of one grammar rule with its own sentences. */
    data class RulePractice(val section: Int, val rule: Int) : Route
    data object ReadingList : Route
    data class Reading(val index: Int) : Route

    /** «Поговоримо» about the conversation topic at [index] in reading. */
    data class TopicSpeak(val index: Int) : Route

    /** Describing the pictures of the conversation topic at [index] in reading. */
    data class TopicPictures(val index: Int) : Route

    /** A talk with the AI examiner about the conversation topic at [index] in reading. */
    data class TopicTalk(val index: Int) : Route
    data object Grammar : Route

    /** The table of irregular verbs. */
    data object VerbTable : Route

    /** The table of the comparison of adjectives. */
    data object ComparisonTable : Route
    data class GrammarSection(val index: Int) : Route
    data class Rule(val section: Int, val rule: Int) : Route
    data object Pronunciation : Route
    data object WritingList : Route
    data class Writing(val index: Int) : Route
    data object Tutor : Route
    data object Settings : Route
}

/** The sections in the bottom tab bar, in order. */
val TABS: List<Route> = listOf(Route.Home, Route.Topics, Route.Exercises, Route.Games, Route.Stats)

/** A simple back stack. The UI shows whatever is on top. */
class Navigator(start: Route = Route.Home) {
    private val stack = MutableStateFlow(listOf(start))
    val backStack: StateFlow<List<Route>> = stack.asStateFlow()

    val current: Route get() = stack.value.last()
    val canGoBack: Boolean get() = stack.value.size > 1

    fun open(route: Route) {
        stack.value = stack.value + route
    }

    /** Replaces the top screen, e.g. "next text" without growing the stack. */
    fun replace(route: Route) {
        stack.value = stack.value.dropLast(1) + route
    }

    /** Opens a tab of the bottom bar: the home screen with that section on top (or just home). */
    fun switchTab(tab: Route) {
        val home = stack.value.first()
        stack.value = if (tab == home) listOf(home) else listOf(home, tab)
    }

    /** True when [route] is a section of the bottom tab bar, shown as its own root without «Назад». */
    fun isTab(route: Route): Boolean = route in TABS

    /** Back to the home screen, closing everything opened on top of it. */
    fun home() {
        stack.value = listOf(stack.value.first())
    }

    /** Returns false when already on the first screen (the system should then close the app). */
    fun back(): Boolean {
        if (!canGoBack) return false
        stack.value = stack.value.dropLast(1)
        return true
    }
}
