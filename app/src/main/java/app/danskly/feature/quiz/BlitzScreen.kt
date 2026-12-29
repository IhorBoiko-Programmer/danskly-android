package app.danskly.feature.quiz

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.R
import app.danskly.core.exercise.BlitzState
import app.danskly.core.exercise.QuizGenerator
import app.danskly.core.learning.WordsSkill
import app.danskly.feature.exercises.OptionButton
import app.danskly.feature.exercises.OptionState
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.LargeTitle
import app.danskly.ui.components.PrimaryButton
import app.danskly.ui.components.ProgressLine
import app.danskly.ui.components.ResultMark
import app.danskly.ui.components.Subtitle
import app.danskly.ui.components.beatOn
import app.danskly.ui.components.shakeOn
import app.danskly.ui.theme.LocalPalette
import kotlinx.coroutines.delay

/** Where a Бліц game is: the rules, playing, or the result. */
private enum class BlitzStage { RULES, PLAYING, OVER }

/**
 * Бліц: as many words as possible in a minute, with three lives. Words of the learner's level,
 * translated one way or the other; the next word comes on its own right after an answer.
 */
@Composable
fun BlitzScreen(graph: AppGraph) {
    val repo = graph.repository
    val p = LocalPalette.current
    val generator = remember { QuizGenerator(repo.words, graph.random) }
    var stage by remember { mutableStateOf(BlitzStage.RULES) }
    var game by remember { mutableStateOf(BlitzState(generator.blitzQuestion())) }
    var secondsLeft by remember { mutableIntStateOf(BlitzState.SECONDS) }
    var record by remember { mutableStateOf(false) }

    fun finish() {
        stage = BlitzStage.OVER
        record = repo.saveBlitz(game.score)
    }

    // The clock: one tick a second while playing.
    LaunchedEffect(stage) {
        while (stage == BlitzStage.PLAYING && secondsLeft > 0) {
            delay(TICK_MS)
            secondsLeft--
        }
        if (stage == BlitzStage.PLAYING) finish()
    }
    // After an answer: a short look at right/wrong, then the next word (or the end).
    LaunchedEffect(game.chosen) {
        if (game.chosen != null) {
            delay(SHOW_ANSWER_MS)
            if (game.isOver) finish() else game = game.next(generator.blitzQuestion())
        }
    }

    ScreenColumn {
        // if/else rather than `when`: no generated fallback branch that could never run.
        if (stage == BlitzStage.RULES) {
            LargeTitle("Бліц", danish = "Lynquiz")
            Subtitle("Хвилина і три життя. Помилка забирає одне.")
            Text(
                if (repo.progress.value.blitzBest > 0) "Твій рекорд: ${repo.progress.value.blitzBest}" else "Рекорду ще немає — постав перший!",
                Modifier.padding(top = 12.dp),
                color = p.ink,
                fontWeight = FontWeight.SemiBold,
            )
            PrimaryButton("Старт", Modifier.fillMaxWidth().padding(top = 20.dp)) {
                game = BlitzState(generator.blitzQuestion())
                secondsLeft = BlitzState.SECONDS
                stage = BlitzStage.PLAYING
            }
        } else if (stage == BlitzStage.PLAYING) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // The last seconds: the clock turns red and beats with every tick.
                val hurry = secondsLeft <= HURRY_SECONDS
                Box(Modifier.weight(1f)) {
                    Text(
                        "$secondsLeft с",
                        Modifier.beatOn(secondsLeft, hurry).testTag("blitz-time"),
                        color = if (hurry) p.bad else p.ink,
                        fontWeight = FontWeight.Bold,
                    )
                }
                // A life just lost shows as a broken heart while the answer is on screen, and the hearts shake.
                Text(
                    game.hearts,
                    Modifier.padding(end = 12.dp).shakeOn(game.lives).testTag("blitz-lives"),
                    color = p.bad,
                    fontSize = 20.sp,
                )
                Text("✓ ${game.score}", color = p.accent, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("blitz-score"))
            }
            ProgressLine(secondsLeft / BlitzState.SECONDS.toFloat(), p.accent, p.accent.copy(alpha = 0.6f), Modifier.padding(top = 6.dp, bottom = 16.dp))
            Text(game.question.prompt, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, color = p.ink, modifier = Modifier.padding(bottom = 14.dp).testTag("blitz-prompt"))
            game.question.options.forEach { option ->
                val state = when {
                    game.chosen == null -> OptionState.OPEN
                    option == game.question.answer -> OptionState.RIGHT
                    option == game.chosen -> OptionState.WRONG
                    else -> OptionState.DIMMED
                }
                OptionButton(option, state) {
                    val right = option == game.question.answer
                    repo.grade(game.question.word, right, WordsSkill.ALWAYS)
                    repo.recordQuizAnswer(right)
                    game = game.answer(option)
                }
            }
        } else {
            ResultMark(if (record) R.drawable.ic_trophy else R.drawable.ic_section_blitz, Modifier.padding(top = 12.dp, bottom = 12.dp))
            Text(if (game.isOver) "Життя закінчились" else "Час вийшов!", color = p.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text(
                "${game.score}",
                fontSize = 56.sp,
                fontWeight = FontWeight.Bold,
                color = p.accent,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().testTag("blitz-result"),
            )
            Text(
                if (record) "Новий рекорд!" else "Рекорд: ${repo.progress.value.blitzBest}",
                color = if (record) p.ok else p.muted,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            PrimaryButton("Ще раз", Modifier.fillMaxWidth().padding(top = 20.dp)) { stage = BlitzStage.RULES }
        }
    }
}

private const val TICK_MS = 1000L
private const val HURRY_SECONDS = 10
private const val SHOW_ANSWER_MS = 450L
