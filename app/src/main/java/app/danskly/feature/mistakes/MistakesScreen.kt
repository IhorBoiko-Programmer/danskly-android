package app.danskly.feature.mistakes

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.danskly.AppGraph
import app.danskly.MistakeRun
import app.danskly.R
import app.danskly.core.exercise.ExerciseSession
import app.danskly.core.exercise.ExerciseType
import app.danskly.core.exercise.ListSource
import app.danskly.core.exercise.Question
import app.danskly.core.learning.LearningRepository
import app.danskly.core.text.TextTools
import app.danskly.feature.exercises.ExerciseRun
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.EmptyState
import app.danskly.ui.components.GroupedList
import app.danskly.ui.components.LargeTitle
import app.danskly.ui.components.ListRow
import app.danskly.ui.components.PrimaryButton
import app.danskly.ui.components.SecondaryButton
import app.danskly.ui.components.SectionTitle
import app.danskly.ui.components.Subtitle
import app.danskly.ui.theme.TileColors

/**
 * «Мої помилки»: questions answered wrong in exercises and topic tests come back after 1, 3 and 7 days.
 * All of them in one go: the ones due today, or all on request; a review left in the middle goes on later.
 */
@Composable
fun MistakesScreen(graph: AppGraph) {
    val repo = graph.repository
    val progress by repo.progress.collectAsState()
    var open by remember { mutableStateOf<ExerciseSession?>(null) }
    val run = open
    if (run != null) {
        ExerciseRun(graph, start = { run }, review = true, onAgain = {
            graph.mistakeRun = null
            open = null
        })
        return
    }
    val all = progress.mistakeLog
    val due = repo.dueMistakes()
    val color = TileColors.exercises.first
    ScreenColumn {
        LargeTitle("Мої помилки", danish = "Mine fejl")
        Subtitle("Помилки повертаються через 1, 3 і 7 днів.")
        if (all.isEmpty()) {
            EmptyState(R.drawable.ic_target, "Поки що помилок немає", "Вони з’являться тут після вправ і тестів тем.")
        } else {
            // A review left in the middle goes on from the same question.
            val saved = graph.mistakeRun?.takeIf { !it.session.isFinished }
            fun label(all: Boolean, fresh: String) = saved?.takeIf { it.all == all }?.session?.state()
                ?.let { "Продовжити: ${it.index + 1} з ${it.length}" } ?: fresh
            fun begin(all: Boolean, questions: List<Question>) {
                open = saved?.takeIf { it.all == all }?.session
                    ?: ExerciseSession(ExerciseType.MIX, ListSource(questions), questions.size, distinct = false).also { graph.mistakeRun = MistakeRun(all, it) }
            }
            PrimaryButton(
                if (due.isEmpty()) "На сьогодні все повторено ✓" else label(all = false, "Повторити на сьогодні (${due.size})"),
                Modifier.fillMaxWidth().padding(top = 12.dp).testTag("mistakes-today"),
                enabled = due.isNotEmpty(),
            ) { begin(all = false, due.map { it.question }) }
            if (due.size < all.size) {
                SecondaryButton(label(all = true, "Повторити всі зараз (${all.size})"), Modifier.fillMaxWidth().padding(top = 10.dp).testTag("mistakes-all")) {
                    begin(all = true, all.sortedBy { it.due }.map { it.question })
                }
            }
            SectionTitle("Усі помилки · ${all.size}")
            // A row opens just that question; the dots show how far it has come (●●○ = two right answers).
            GroupedList(all.sortedBy { it.due }.take(SHOWN)) { m ->
                val days = repo.daysUntil(m)
                val whenText = if (days == 0L) "сьогодні" else "через ${TextTools.days(days.toInt())}"
                val dots = "●".repeat(m.step) + "○".repeat(LearningRepository.REVIEW_DAYS.size - m.step)
                ListRow(R.drawable.ic_repeat, ExerciseSession.titleOf(m.question), "${m.question.tag} · $whenText · $dots", color) {
                    open = ExerciseSession(ExerciseType.MIX, ListSource(listOf(m.question)), 1)
                }
            }
        }
    }
}

private const val SHOWN = 30
