package app.danskly.feature.exercises

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.R
import app.danskly.core.ai.AiException
import app.danskly.core.ai.AiTasks
import app.danskly.core.ai.ChatMessage
import app.danskly.core.ai.Role as ChatRole
import app.danskly.core.exam.ExamLevel
import app.danskly.core.exercise.ChoiceQuestion
import app.danskly.core.exercise.ExerciseSession
import app.danskly.core.exercise.ExerciseType
import app.danskly.core.exercise.ListSource
import app.danskly.core.exercise.Question
import app.danskly.core.exercise.SessionState
import app.danskly.core.exercise.TilesQuestion
import app.danskly.core.exercise.TypingQuestion
import app.danskly.core.exercise.Verdict
import app.danskly.core.learning.Skills
import app.danskly.core.learning.WordsSkill
import app.danskly.core.model.DailyTask
import app.danskly.core.navigation.Route
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.Glass
import app.danskly.ui.components.GroupedList
import app.danskly.ui.components.LargeTitle
import app.danskly.ui.components.ListRow
import app.danskly.ui.components.LocalSpeaker
import app.danskly.ui.components.PrimaryButton
import app.danskly.ui.components.ProgressLine
import app.danskly.ui.components.ResultMark
import app.danskly.ui.components.RowDivider
import app.danskly.ui.components.SecondaryButton
import app.danskly.ui.components.SectionTitle
import app.danskly.ui.components.SpeakButton
import app.danskly.ui.components.SpeakPair
import app.danskly.ui.components.Subtitle
import app.danskly.ui.components.TypingDots
import app.danskly.ui.components.popIn
import app.danskly.ui.components.shakeOn
import app.danskly.ui.theme.LocalPalette
import app.danskly.ui.theme.TileColors

@Composable
fun ExercisesScreen(graph: AppGraph) {
    val types = remember { graph.exerciseGenerator().availableTypes() }
    val progress by graph.repository.progress.collectAsState()
    ScreenColumn {
        LargeTitle("Завдання", danish = "Opgaver")
        // Mistakes first: what is due today is the most useful thing to practise.
        val due = remember(progress) { graph.repository.dueMistakes().size }
        val kept = progress.mistakeLog.size
        GroupedList(listOf(0)) {
            val subtitle = if (kept == 0) "Тут збираються неправильні відповіді" else "На сьогодні: $due · усього: $kept"
            ListRow(R.drawable.ic_repeat, "Мої помилки", subtitle, TileColors.exercises.first) { graph.navigator.open(Route.Mistakes) }
        }
        SectionTitle("Іспит")
        GroupedList(ExamLevel.entries.map<ExamLevel, ExamLevel?> { it } + null) { level ->
            if (level == null) {
                ListRow(R.drawable.ic_flag, "Тест про Данію", "Medborgerskabsprøven: суспільство, культура й історія", TileColors.exam.first) {
                    graph.navigator.open(Route.Citizen)
                }
            } else {
                ListRow(R.drawable.ic_cap, "Іспит ${level.short}", "${level.cefr}: пробне читання й письмо, усна частина з ШІ", TileColors.exam.first) {
                    graph.navigator.open(Route.Exam(level))
                }
            }
        }
        SectionTitle("Вправи")
        GroupedList(types.withIndex().toList()) { (i, t) ->
            ListRow(t.iconRes(), t.title, t.subtitle, TileColors.exercises.first) { graph.navigator.open(Route.Exercise(t)) }
        }
        SectionTitle("Слухання й говоріння")
        GroupedList(LISTENING_ROWS) { row ->
            ListRow(row.icon, row.title, row.subtitle, TileColors.exercises.first) { graph.navigator.open(row.route) }
        }
    }
}

private class PracticeRow(@DrawableRes val icon: Int, val title: String, val subtitle: String, val route: Route)

/** Each exercise's line icon. */
@DrawableRes
fun ExerciseType.iconRes(): Int = when (this) {
    ExerciseType.MIX -> R.drawable.ic_shuffle
    ExerciseType.GAP -> R.drawable.ic_gap
    ExerciseType.BUILD -> R.drawable.ic_blocks
    ExerciseType.WRITE -> R.drawable.ic_keyboard
    ExerciseType.VERB -> R.drawable.ic_section_grammar
    ExerciseType.NOUN -> R.drawable.ic_tag
    ExerciseType.DICTATION -> R.drawable.ic_section_reading
}

private val LISTENING_ROWS = listOf(
    PracticeRow(R.drawable.ic_ear, "Що ти почув?", "Слова, що звучать схоже: by, bi чи bo?", Route.Hear),
    PracticeRow(R.drawable.ic_section_reading, "Діалоги на слух", "Коротка розмова й три питання до неї", Route.Dialogues),
    PracticeRow(R.drawable.ic_hash, "Числа на слух", "Ціни, час, дати й телефони данською — пиши цифрами", Route.Numbers),
    PracticeRow(R.drawable.ic_speaker, "Повтори за диктором", "Скажи речення так само — побачиш, які слова зрозуміло", Route.Shadow),
    PracticeRow(R.drawable.ic_mic, "Говоримо вголос", "Скажи слово — телефон перевірить, чи тебе зрозуміло", Route.Speaking),
)

/** How an answer option looks: open to tap, picked (can still change), or graded. */
enum class OptionState { OPEN, SELECTED, RIGHT, WRONG, DIMMED }

/** An answer option. After answering it turns green (right), red (chosen wrong) or fades. */
@Composable
fun OptionButton(text: String, state: OptionState, tag: String = "option:$text", onClick: () -> Unit) {
    val p = LocalPalette.current
    val color = when (state) {
        OptionState.RIGHT -> p.ok
        OptionState.WRONG -> p.bad
        OptionState.SELECTED -> p.ink
        else -> p.line
    }
    val shape = RoundedCornerShape(14.dp)
    // A right answer gives a little bounce, a wrong one a shake ("no"), with a light buzz.
    val bounce = remember { Animatable(1f) }
    val shake = remember { Animatable(0f) }
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(state) {
        if (state == OptionState.RIGHT) {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            bounce.animateTo(BOUNCE, tween(BOUNCE_MS))
            bounce.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        } else if (state == OptionState.WRONG) {
            haptic.performHapticFeedback(HapticFeedbackType.Reject)
            shake.animateTo(0f, keyframes { durationMillis = SHAKE_MS; SHAKE at 60; -SHAKE at 140; SHAKE / 2 at 220; -SHAKE / 2 at 300 })
        }
    }
    Text(
        text,
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = bounce.value
                scaleY = bounce.value
                translationX = shake.value * density
            }
            .padding(vertical = 4.dp)
            .alpha(if (state == OptionState.DIMMED) 0.5f else 1f)
            .clip(shape)
            .background(p.glass)
            .border(1.5.dp, color, shape)
            .clickable(enabled = state == OptionState.OPEN || state == OptionState.SELECTED, role = Role.Button, onClick = onClick)
            .semantics { selected = state == OptionState.SELECTED }
            .padding(14.dp)
            .testTag(tag),
        color = if (state == OptionState.RIGHT || state == OptionState.WRONG) color else p.ink,
        fontWeight = FontWeight.SemiBold,
    )
}

/** A session of 10 exercises of one type, then a results screen. Wrong answers go to «Мої помилки». */
@Composable
fun ExerciseScreen(graph: AppGraph, type: ExerciseType) {
    ExerciseRun(graph, start = { ExerciseSession(type, graph.exerciseGenerator()) }, review = false, daily = true)
}

/**
 * Practice of one grammar rule: its own sentences (gaps to fill, sentences to build) and, when the AI is
 * set up, [AiTasks.RULE_TASKS] more gap tasks made for this rule, so there is more than two or three tasks.
 */
@Composable
fun RulePracticeScreen(graph: AppGraph, section: Int, rule: Int) {
    val r = graph.repository.content.grammar[section].rules[rule]
    val own = remember(section, rule) { graph.exerciseGenerator().forRule(r) }
    // null while the AI is still making tasks.
    var extra by remember(section, rule) { mutableStateOf(if (graph.isAiConfigured) null else emptyList<Question>()) }
    LaunchedEffect(section, rule) {
        if (extra == null) {
            extra = try {
                val prompt = AiTasks.rulePracticePrompt(r, graph.repository.level.cefr)
                val key = graph.repository.content.grammar[section].keyOf(r)
                AiTasks.parseRulePractice(graph.ai.complete(listOf(ChatMessage(ChatRole.USER, prompt)), json = true).text, r).map { it.copy(rule = key) }
            } catch (e: AiException) {
                emptyList()
            }
        }
    }
    val more = extra
    if (more == null) {
        ScreenColumn {
            LargeTitle(r.title)
            Column(Modifier.fillMaxWidth().padding(top = 32.dp).testTag("rule-loading"), horizontalAlignment = Alignment.CenterHorizontally) {
                TypingDots("ШІ готує завдання")
                Subtitle("ШІ готує ще завдання саме на це правило…", Modifier.padding(top = 12.dp), center = true)
            }
        }
        return
    }
    if (own.isEmpty() && more.isEmpty()) {
        // A rule of tables only, and the AI could not help: the usual gap exercise instead.
        ScreenColumn {
            LargeTitle(r.title)
            Subtitle("Для цього правила поки немає окремих завдань.", Modifier.padding(top = 8.dp))
            PrimaryButton("Потренуватися: встав слово", Modifier.fillMaxWidth().padding(top = 12.dp)) {
                graph.navigator.replace(Route.Exercise(ExerciseType.GAP))
            }
        }
        return
    }
    ExerciseRun(graph, start = {
        // The rule's own sentences first, then the AI's.
        val questions = own.shuffled(graph.random) + more
        ExerciseSession(ExerciseType.GAP, ListSource(questions), questions.size)
    }, review = false)
}

/**
 * Runs a session made by [start]. In a [review] of kept mistakes each answer moves the mistake on (or back);
 * otherwise a wrong answer is kept as a new mistake. [onAgain] replaces "start again" on the results screen.
 * Only a [daily] exercise, finished to its results, ticks «Вправа дня»: a rule's practice or the mistakes do not.
 */
@Composable
fun ExerciseRun(graph: AppGraph, start: () -> ExerciseSession, review: Boolean, onAgain: (() -> Unit)? = null, daily: Boolean = false) {
    val repo = graph.repository
    var session by remember { mutableStateOf(start()) }
    // ExerciseSession is plain Kotlin; the UI draws an immutable snapshot that is refreshed after every change.
    var state by remember { mutableStateOf(session.state()) }
    val p = LocalPalette.current
    // While the questions run, the session's «Далі» bar stays away; it comes with the results.
    val finished = state.isFinished
    DisposableEffect(finished) {
        graph.session.setBusy(!finished)
        onDispose { graph.session.setBusy(false) }
    }

    ScreenColumn {
        if (state.isFinished) {
            if (daily) LaunchedEffect(session) { repo.markDone(DailyTask.EXERCISE) }
            Results(state, againText = if (onAgain == null) "Ще раз" else "До списку", onAgain = onAgain ?: {
                session = start()
                state = session.state()
            }, onBack = { graph.navigator.back() }, onHome = { graph.navigator.home() })
            return@ScreenColumn
        }
        ProgressLine(state.index / state.length.toFloat(), p.accent, p.accent.copy(alpha = 0.6f))
        Subtitle("${state.index + 1} з ${state.length} · ${state.question.tag}", Modifier.padding(top = 6.dp), center = true)
        val record: (Verdict) -> Unit = { v ->
            val q = state.question
            if (q is TypingQuestion && q.word != null) repo.grade(q.word, v.correct, WordsSkill.NO) else repo.recordAction()
            repo.recordSkill(Skills.of(q), v.correct)
            q.rule?.let { repo.recordRule(it, v.correct) }
            if (review) repo.reviewMistake(q, v.correct) else if (!v.correct) repo.recordMistake(q)
            state = session.state()
        }
        // The last branch is `else`: an exhaustive `is` check would add a fallback branch that can never run.
        val exercise: @Composable () -> Unit = when (val q = state.question) {
            is ChoiceQuestion -> { { ChoiceExercise(q, state.verdict) { record(session.answerChoice(it)) } } }
            is TilesQuestion -> { { TilesExercise(q, state.verdict != null) { record(session.answerTiles(it)) } } }
            else -> { { TypingExercise(q as TypingQuestion, state.verdict != null) { record(session.answerTyped(it)) } } }
        }
        key(session, state.index) { exercise() }
        state.verdict?.let { v ->
            Feedback(v, state.question)
            PrimaryButton(if (state.isLast) "Результат" else "Далі", Modifier.fillMaxWidth().padding(top = 4.dp)) {
                session.next()
                state = session.state()
            }
        }
    }
}

@Composable
private fun ChoiceExercise(q: ChoiceQuestion, verdict: Verdict?, onAnswer: (String) -> Unit) {
    val p = LocalPalette.current
    var chosen by remember { mutableStateOf<String?>(null) }
    Text(q.prompt, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, color = p.ink, modifier = Modifier.padding(vertical = 8.dp))
    q.hint?.let { Text(it, color = p.muted, modifier = Modifier.padding(bottom = 10.dp)) }
    q.options.forEach { option ->
        val state = when {
            verdict == null -> OptionState.OPEN
            option == q.answer -> OptionState.RIGHT
            option == chosen -> OptionState.WRONG
            else -> OptionState.DIMMED
        }
        OptionButton(option, state) {
            chosen = option
            onAnswer(option)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TilesExercise(q: TilesQuestion, answered: Boolean, onAnswer: (List<String>) -> Unit) {
    val p = LocalPalette.current
    val picked = remember { mutableStateListOf<Int>() }
    Text("Склади речення данською", color = p.muted)
    Text(q.prompt, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, color = p.ink, modifier = Modifier.padding(vertical = 8.dp))
    FlowRow(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 8.dp).testTag("tile-slot"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        picked.toList().forEachIndexed { pos, index -> WordTile(q.tiles[index], enabled = !answered, tag = "picked:$pos") { picked.removeAt(pos) } }
    }
    RowDivider()
    FlowRow(Modifier.fillMaxWidth().padding(vertical = 12.dp).testTag("tile-bank"), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        q.tiles.forEachIndexed { index, tile ->
            val used = index in picked
            WordTile(tile, enabled = !answered && !used, faded = used, tag = "bank:$index") { picked.add(index) }
        }
    }
    PrimaryButton("Перевірити", Modifier.fillMaxWidth(), enabled = picked.isNotEmpty() && !answered) { onAnswer(picked.map { q.tiles[it] }) }
}

@Composable
private fun WordTile(text: String, enabled: Boolean, faded: Boolean = false, tag: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(12.dp)
    Text(
        text,
        Modifier
            .alpha(if (faded) 0.25f else 1f)
            .clip(shape)
            .background(p.glass)
            .border(1.dp, p.line, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(tag),
        fontWeight = FontWeight.SemiBold,
        color = p.ink,
    )
}

@Composable
private fun TypingExercise(q: TypingQuestion, answered: Boolean, onAnswer: (String) -> Unit) {
    val p = LocalPalette.current
    val speaker = LocalSpeaker.current
    var value by remember { mutableStateOf(TextFieldValue("")) }
    if (q.audio != null) {
        LaunchedEffect(q) { speaker.speak(q.audio) }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 10.dp)) {
            SpeakPair(q.audio, big = true)
            Text(q.prompt, color = p.muted, modifier = Modifier.padding(start = 14.dp))
        }
    } else {
        Text(q.prompt, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, color = p.ink, modifier = Modifier.padding(vertical = 8.dp))
        q.hint?.let { Text(it, color = p.muted) }
    }
    val submit = { if (value.text.isNotBlank() && !answered) onAnswer(value.text) }
    OutlinedTextField(
        shape = RoundedCornerShape(16.dp),
        value = value,
        onValueChange = { value = it },
        enabled = !answered,
        singleLine = true,
        placeholder = { Text("Напиши данською", color = p.muted) },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { submit() }),
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp).testTag("answer-field"),
    )
    PrimaryButton("Перевірити", Modifier.fillMaxWidth().padding(top = 12.dp), enabled = value.text.isNotBlank() && !answered) { submit() }
}

@Composable
private fun Feedback(v: Verdict, q: Question) {
    val p = LocalPalette.current
    val speaker = LocalSpeaker.current
    LaunchedEffect(v) { if (!(q is TypingQuestion && q.audio != null)) speaker.speak(q.speak) }
    val color = if (v.correct) p.ok else p.bad
    val shape = RoundedCornerShape(16.dp)
    // Typed and built answers get the same reaction as the options: a buzz, and the card pops in when right
    // or shakes when wrong. The options buzz and move themselves.
    val haptic = LocalHapticFeedback.current
    val reacts = q !is ChoiceQuestion
    LaunchedEffect(v) { if (reacts) haptic.performHapticFeedback(if (v.correct) HapticFeedbackType.Confirm else HapticFeedbackType.Reject) }
    val motion = if (!reacts) Modifier else if (v.correct) Modifier.popIn() else Modifier.shakeOn(1, from = 0)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .then(motion)
            .clip(shape)
            .background(p.glass)
            .border(1.5.dp, color, shape)
            .padding(14.dp)
            .testTag("feedback"),
    ) {
        Text(if (v.correct) "Правильно!" else "Не зовсім.", color = color, fontWeight = FontWeight.Bold)
        v.note?.let { Text(it, color = p.ink, modifier = Modifier.padding(top = 6.dp)) }
        if (!v.correct) Text("Правильна відповідь: ${v.correctAnswer}", color = p.ink, modifier = Modifier.padding(top = 6.dp))
        q.explanation?.takeIf { it != v.correctAnswer }?.let { Text(it, color = p.muted, modifier = Modifier.padding(top = 6.dp)) }
        Row(Modifier.padding(top = 10.dp)) { SpeakPair(q.speak) }
    }
}

@Composable
private fun Results(session: SessionState, againText: String, onAgain: () -> Unit, onBack: () -> Unit, onHome: () -> Unit) {
    val p = LocalPalette.current
    val percent = session.score * 100 / session.length
    val (icon, text) = when {
        percent >= 80 -> R.drawable.ic_trophy to "Чудовий результат!"
        percent >= 50 -> R.drawable.ic_target to "Непогано, ще трохи практики."
        else -> R.drawable.ic_section_words to "Повтори правила й спробуй ще раз."
    }
    ResultMark(icon, Modifier.padding(top = 24.dp, bottom = 8.dp))
    Text("${session.score}/${session.length}", Modifier.fillMaxWidth().testTag("score"), fontSize = 52.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, color = p.ink)
    Subtitle(text, center = true)
    if (session.mistakes.isNotEmpty()) {
        SectionTitle("Помилки")
        Glass(padding = 12.dp) {
            session.mistakes.forEach { m ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(m.question, color = p.muted, fontSize = 14.sp)
                        Text(m.correctAnswer, color = p.ink, fontWeight = FontWeight.SemiBold)
                    }
                    SpeakButton(m.correctAnswer)
                }
            }
        }
    }
    Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SecondaryButton("До завдань", Modifier.weight(1f), onClick = onBack)
        PrimaryButton(againText, Modifier.weight(1f), onClick = onAgain)
    }
    SecondaryButton("🏠 На головну", Modifier.fillMaxWidth().padding(top = 10.dp), onClick = onHome)
}

private const val BOUNCE = 1.05f
private const val BOUNCE_MS = 120
private const val SHAKE = 10f
private const val SHAKE_MS = 380
