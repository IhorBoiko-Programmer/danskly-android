package app.danskly.core.learning

import app.danskly.core.exercise.ExerciseType
import app.danskly.core.model.DailyTask
import app.danskly.core.navigation.Navigator
import app.danskly.core.navigation.Route
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** One step of today's session: a daily task (or the mistakes due today) and where it is done. */
data class SessionStep(val task: DailyTask?, val title: String, val subtitle: String, val route: Route, val done: Boolean)

/**
 * Today's tasks as one session behind a single «Продовжити» button: each step opens in turn, and after a step
 * the learner is offered the next one, until the day is done.
 */
class DailySession(private val repo: LearningRepository, private val navigator: Navigator) {
    private val running = MutableStateFlow(false)

    /** True while the learner goes through the steps from the home screen. */
    val active: StateFlow<Boolean> = running.asStateFlow()

    private val drilling = MutableStateFlow(false)

    /**
     * True while an exercise is under way (a rule's practice, say): the «Далі» bar waits for its results,
     * so it never invites the learner to leave in the middle.
     */
    val busy: StateFlow<Boolean> = drilling.asStateFlow()

    fun setBusy(value: Boolean) {
        drilling.value = value
    }

    fun steps(): List<SessionStep> {
        val left = repo.tasksLeft()
        val (due, fresh) = repo.reviewCounts()
        val (section, rule) = repo.ruleOfDay()
        val text = repo.textOfDay()
        val mistakes = repo.dueMistakes().size
        return listOfNotNull(
            SessionStep(
                DailyTask.REVIEW, "Повторити слова",
                if (due + fresh > 0) "$due на повторення · $fresh нових" else "На сьогодні все повторено",
                Route.Review, DailyTask.REVIEW !in left,
            ),
            SessionStep(DailyTask.RULE, "Правило дня", repo.content.grammar[section].rules[rule].title, Route.Rule(section, rule), DailyTask.RULE !in left),
            SessionStep(DailyTask.EXERCISE, "Вправа дня", "10 завдань різних типів", Route.Exercise(ExerciseType.MIX), DailyTask.EXERCISE !in left),
            SessionStep(DailyTask.READING, "Текст дня", repo.content.reading[text].title, Route.Reading(text), DailyTask.READING !in left),
            // Not one of the four daily tasks: an extra step after them, as under «Ще на сьогодні».
            mistakes.takeIf { it > 0 }?.let { SessionStep(null, "Мої помилки", "Сьогодні повертається: $it", Route.Mistakes, false) },
        )
    }

    /** The first step not done yet, or null when the day is complete. */
    fun next(): SessionStep? = steps().firstOrNull { !it.done }

    /** «Продовжити»: opens the next step and keeps the session going. */
    fun start() {
        val step = next() ?: return
        running.value = true
        navigator.open(step.route)
    }

    /** The current step is finished: go on to the next one, or back home when there is none. */
    fun advance() {
        val step = next()
        if (step == null) {
            stop()
            navigator.home()
        } else {
            navigator.replace(step.route)
        }
    }

    fun stop() {
        running.value = false
    }
}
