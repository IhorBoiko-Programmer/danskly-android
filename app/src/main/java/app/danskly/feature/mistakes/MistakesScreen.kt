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
import androidx.compose.ui.unit.dp
import app.danskly.AppGraph
import app.danskly.core.exercise.ExerciseSession
import app.danskly.core.exercise.ExerciseType
import app.danskly.core.exercise.ListSource
import app.danskly.core.exercise.Question
import app.danskly.core.learning.LearningRepository
import app.danskly.feature.exercises.ExerciseRun
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.GroupedList
import app.danskly.ui.components.LargeTitle
import app.danskly.ui.components.ListRow
import app.danskly.ui.components.Note
import app.danskly.ui.components.PrimaryButton
import app.danskly.ui.components.SecondaryButton
import app.danskly.ui.components.SectionTitle
import app.danskly.ui.components.Subtitle
import app.danskly.ui.theme.TileColors

/**
 * «Мої помилки»: questions answered wrong in exercises and topic tests come back after 1, 3 and 7 days.
 * Up to ten at a time; the ones due today first, or all of them on request.
 */
@Composable
fun MistakesScreen(graph: AppGraph) {
    val repo = graph.repository
    val progress by repo.progress.collectAsState()
    var running by remember { mutableStateOf<List<Question>?>(null) }
    val questions = running
    if (questions != null) {
        ExerciseRun(
            graph,
            start = { ExerciseSession(ExerciseType.MIX, ListSource(questions), minOf(ExerciseSession.DEFAULT_LENGTH, questions.size)) },
            review = true,
            onAgain = { running = null },
        )
        return
    }
    val all = progress.mistakeLog
    val due = repo.dueMistakes()
    val color = TileColors.exercises.first
    ScreenColumn {
        LargeTitle("Мої помилки", danish = "Mine fejl")
        Subtitle("Неправильні відповіді з вправ і тестів повертаються через 1, 3 і 7 днів. Три правильні відповіді поспіль — і помилка зникає.")
        if (all.isEmpty()) {
            Note("Поки що помилок немає 🎉 Вони з’являться тут після вправ і тестів тем.", Modifier.padding(top = 12.dp))
        } else {
            PrimaryButton(
                if (due.isEmpty()) "На сьогодні все повторено ✓" else "Повторити на сьогодні (${due.size})",
                Modifier.fillMaxWidth().padding(top = 12.dp),
                enabled = due.isNotEmpty(),
                fill = color,
            ) { running = due.map { it.question } }
            if (due.size < all.size) {
                SecondaryButton("Повторити всі зараз (${all.size})", Modifier.fillMaxWidth().padding(top = 10.dp), tint = color) {
                    running = all.sortedBy { it.due }.map { it.question }
                }
            }
            SectionTitle("Усі помилки · ${all.size}", "Alle fejl")
            // A row opens just that question; the dots show how far it has come (●●○ = two right answers).
            GroupedList(all.sortedBy { it.due }.take(SHOWN)) { m ->
                val days = repo.daysUntil(m)
                val whenText = if (days == 0L) "сьогодні" else "через $days дн."
                val dots = "●".repeat(m.step) + "○".repeat(LearningRepository.REVIEW_DAYS.size - m.step)
                ListRow("🔁", ExerciseSession.titleOf(m.question), "${m.question.tag} · $whenText · $dots", color) { running = listOf(m.question) }
            }
        }
    }
}

private const val SHOWN = 30
