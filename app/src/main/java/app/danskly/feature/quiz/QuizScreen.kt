package app.danskly.feature.quiz

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.core.exercise.PASS_PERCENT
import app.danskly.core.exercise.QuizGenerator
import app.danskly.core.exercise.QuizMode
import app.danskly.core.exercise.QuizRound
import app.danskly.core.exercise.asChoice
import app.danskly.core.learning.Skill
import app.danskly.core.learning.WordsSkill
import app.danskly.feature.exercises.OptionButton
import app.danskly.feature.exercises.OptionState
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.Glass
import app.danskly.ui.components.ICON_TINT
import app.danskly.ui.components.LargeTitle
import app.danskly.ui.components.LocalSpeaker
import app.danskly.ui.components.Note
import app.danskly.ui.components.PrimaryButton
import app.danskly.ui.components.ProgressLine
import app.danskly.ui.components.RowDivider
import app.danskly.ui.components.SecondaryButton
import app.danskly.ui.components.SectionTitle
import app.danskly.ui.components.SpeakButton
import app.danskly.ui.components.SpeakPair
import app.danskly.ui.components.Subtitle
import app.danskly.ui.theme.LocalPalette
import app.danskly.ui.theme.TileColors

/** How many words a topic test asks at most: a big topic gets 20 random ones, not all 80. */
const val QUIZ_LENGTH = 20

/**
 * The test of a topic: up to [QUIZ_LENGTH] random words, each once, in the mode the learner picks. With [PASS_PERCENT] or more
 * right the topic is done (its tile turns green) until a new word is added to it.
 */
@Composable
fun QuizScreen(graph: AppGraph, topic: String) {
    val repo = graph.repository
    if (repo.wordsIn(topic).size < 2) {
        ScreenColumn { Note("Для тесту потрібно щонайменше два слова в темі.") }
        return
    }
    val words = remember { repo.wordsIn(topic) }
    val generator = remember { QuizGenerator(words, graph.random) }
    var mode by remember { mutableStateOf(QuizMode.TRANSLATE) }
    var round by remember { mutableStateOf<QuizRound?>(null) }
    // At most [QUIZ_LENGTH] random words of the topic, each once.
    val count = minOf(QUIZ_LENGTH, words.size)
    val start = { round = generator.round(mode, count) }

    val current = round
    when {
        current == null -> QuizSetup(topic, count, generator.modes(), mode, onMode = { mode = it }, onStart = start)
        current.isFinished -> {
            LaunchedEffect(current) { if (current.passed) repo.passTopic(topic) }
            val progress by repo.progress.collectAsState()
            QuizResult(current, toLearn = words.count { !progress.isKnown(it) }, onAgain = start, onNew = { round = null })
        }
        else -> QuizQuestionView(
            current,
            onAnswer = { option ->
                val next = current.answer(option)
                val q = current.current
                repo.grade(q.word, option == q.answer, if (q.mode == QuizMode.LISTEN) WordsSkill.NO else WordsSkill.ALWAYS)
                repo.recordQuizAnswer(option == q.answer)
                if (q.mode == QuizMode.LISTEN) repo.recordSkill(Skill.LISTENING, option == q.answer)
                if (option != q.answer) repo.recordMistake(q.asChoice())
                round = next
            },
            onNext = { round = current.next() },
        )
    }
}

@Composable
private fun QuizSetup(
    topic: String,
    questions: Int,
    modes: List<QuizMode>,
    mode: QuizMode,
    onMode: (QuizMode) -> Unit,
    onStart: () -> Unit,
) {
    val p = LocalPalette.current
    ScreenColumn {
        LargeTitle("Тест теми", danish = "Emnetest")
        Subtitle("$topic · $questions ${if (questions == QUIZ_LENGTH) "випадкових слів теми" else "питань, по одному на кожне слово"}")
        Text(
            "Склади тест на $PASS_PERCENT% і вивчи всі слова в картках — і тему буде пройдено ✓",
            color = p.ok,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 4.dp),
        )
        SectionTitle("Формат тесту")
        // Even cards, two by two, each saying what the learner will do, instead of a wrapping row of chips.
        modes.chunked(2).forEach { row ->
            Row(Modifier.padding(bottom = 10.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { m -> ModeCard(m, m == mode) { onMode(m) } }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        PrimaryButton("Почати тест", Modifier.fillMaxWidth().padding(top = 20.dp).testTag("start-test"), onClick = onStart)
    }
}

private const val FULL_TURN = 360f
private const val START_ANGLE = -90f
private const val PERCENT = 100f

private val QuizMode.icon get() = when (this) {
    QuizMode.TRANSLATE -> "📖"
    QuizMode.REVERSE -> "✍️"
    QuizMode.LISTEN -> "🎧"
    QuizMode.ARTICLE -> "🔤"
}

private val QuizMode.hint get() = when (this) {
    QuizMode.TRANSLATE -> "Бачиш данське слово — обираєш переклад"
    QuizMode.REVERSE -> "Бачиш українське — згадуєш данське"
    QuizMode.LISTEN -> "Чуєш слово — обираєш переклад"
    QuizMode.ARTICLE -> "Вгадуєш рід іменника"
}

/** One way to be asked: an icon, the name and what you will do; the chosen one gets an accent outline and tint. */
@Composable
private fun RowScope.ModeCard(mode: QuizMode, selected: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(shape)
            .background(if (selected) p.accent.copy(alpha = ICON_TINT) else p.glass)
            .border(if (selected) 2.dp else 1.dp, if (selected) p.accent else p.line, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(14.dp),
    ) {
        Text(mode.icon, fontSize = 22.sp)
        Text(mode.label, Modifier.padding(top = 6.dp), color = if (selected) p.accent else p.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Text(mode.hint, color = p.muted, fontSize = 12.sp, lineHeight = 16.sp)
    }
}

@Composable
private fun QuizQuestionView(round: QuizRound, onAnswer: (String) -> Unit, onNext: () -> Unit) {
    val p = LocalPalette.current
    val speaker = LocalSpeaker.current
    val question = round.current
    val chosen = round.chosen

    if (question.mode == QuizMode.LISTEN && chosen == null) LaunchedEffect(round.index) { speaker.speak(question.word.display) }

    ScreenColumn {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Питання ${round.index + 1} з ${round.size}", color = p.muted, modifier = Modifier.weight(1f).testTag("quiz-counter"))
            Text("✓ ${round.correct}", color = p.ok, fontWeight = FontWeight.SemiBold)
        }
        ProgressLine((round.index + 1f) / round.size, TileColors.quiz.first, TileColors.quiz.second, Modifier.padding(top = 6.dp, bottom = 16.dp))
        if (question.mode == QuizMode.LISTEN) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 14.dp)) {
                SpeakPair(question.word.display, big = true)
                Text(
                    if (chosen == null) "Послухай і обери переклад" else question.word.display,
                    Modifier.padding(start = 14.dp),
                    fontSize = if (chosen == null) 16.sp else 22.sp,
                    fontWeight = if (chosen == null) FontWeight.Normal else FontWeight.Bold,
                    color = if (chosen == null) p.muted else p.ink,
                )
            }
        } else {
            Text(question.prompt, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, color = p.ink, modifier = Modifier.padding(bottom = 14.dp))
        }
        question.options.forEach { option ->
            val state = when {
                chosen == null -> OptionState.OPEN
                option == question.answer -> OptionState.RIGHT
                option == chosen -> OptionState.WRONG
                else -> OptionState.DIMMED
            }
            OptionButton(option, state) {
                onAnswer(option)
                speaker.speak(question.word.display)
            }
        }
        PrimaryButton(if (round.isLast) "Результат" else "Далі", Modifier.fillMaxWidth().padding(top = 8.dp), enabled = chosen != null, onClick = onNext)
    }
}

@Composable
private fun QuizResult(round: QuizRound, toLearn: Int, onAgain: () -> Unit, onNew: () -> Unit) {
    val p = LocalPalette.current
    val good = if (round.passed) p.ok else p.accent
    ScreenColumn {
        // A ring that fills to the score, the score inside, and a bar that shows how far the pass mark is.
        Glass(Modifier.padding(top = 8.dp), radius = 24.dp, padding = 20.dp) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(150.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = Stroke(12.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(p.line, 0f, FULL_TURN, false, style = stroke)
                    drawArc(good, START_ANGLE, FULL_TURN * round.percent / PERCENT, false, style = stroke)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${round.percent}%", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = p.ink)
                    Text("правильно", fontSize = 13.sp, color = p.muted)
                }
            }
            Text(
                "${round.correct} з ${round.size}",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = p.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).testTag("quiz-score"),
            )
            Text(
                when {
                    !round.passed -> "Для проходження потрібно $PASS_PERCENT%. Повтори слова й спробуй ще раз."
                    toLearn == 0 -> "✓ Тему пройдено!"
                    else -> "✓ Тест складено!"
                },
                Modifier.fillMaxWidth().padding(top = 6.dp).testTag("topic-result"),
                color = if (round.passed) p.ok else p.muted,
                fontWeight = if (round.passed) FontWeight.Bold else FontWeight.Normal,
                fontSize = if (round.passed) 18.sp else 14.sp,
                textAlign = TextAlign.Center,
            )
            // The bar to the pass mark: filled to the score, with a thin line where 80% is.
            BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 16.dp).height(8.dp).clip(RoundedCornerShape(50)).background(p.line)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(round.percent / PERCENT).clip(RoundedCornerShape(50)).background(good))
                Box(Modifier.offset(x = maxWidth * (PASS_PERCENT / PERCENT)).fillMaxHeight().width(2.dp).background(p.ink))
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text("0%", Modifier.weight(1f), color = p.muted, fontSize = 11.sp)
                Text("поріг $PASS_PERCENT%", color = p.muted, fontSize = 11.sp)
                Text("100%", Modifier.weight(1f), color = p.muted, fontSize = 11.sp, textAlign = TextAlign.End)
            }
        }
        // The topic turns green only when its words are learned too.
        if (round.passed && toLearn > 0) Subtitle("Щоб пройти тему, вивчи в картках решту слів: $toLearn", center = true)
        if (round.mistakes.isNotEmpty()) {
            SectionTitle("Повтори ці слова")
            Glass {
                round.mistakes.distinct().forEachIndexed { i, q ->
                    if (i > 0) RowDivider()
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(q.word.display, fontWeight = FontWeight.SemiBold, color = p.ink)
                            Text(q.word.ukrainian, color = p.muted, fontSize = 14.sp)
                        }
                        SpeakButton(q.word.display)
                    }
                }
            }
        }
        Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("Змінити режим", Modifier.weight(1f), onClick = onNew)
            PrimaryButton("Ще раз", Modifier.weight(1f), onClick = onAgain)
        }
    }
}
