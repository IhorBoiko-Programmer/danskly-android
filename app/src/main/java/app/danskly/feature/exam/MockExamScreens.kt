package app.danskly.feature.exam

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.core.exam.ExamLevel
import app.danskly.core.exam.ExamSheet
import app.danskly.core.exam.SheetQuestion
import app.danskly.core.exam.clockText
import app.danskly.core.exam.gradeMessages
import app.danskly.core.exam.letter
import app.danskly.core.exam.minutesText
import app.danskly.core.exam.scoreKey
import app.danskly.core.exam.sheet
import app.danskly.core.exam.wordCount
import app.danskly.core.learning.Skill
import app.danskly.core.model.ExamText
import app.danskly.core.model.ExamWriting
import app.danskly.core.model.GapTask
import app.danskly.core.model.QuestionsTask
import app.danskly.core.model.ReadingPart
import app.danskly.core.model.WritingPart
import app.danskly.core.model.WritingSlot
import app.danskly.feature.words.plural
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.Glass
import app.danskly.ui.components.ICON_TINT
import app.danskly.ui.components.LargeTitle
import app.danskly.ui.components.Note
import app.danskly.ui.components.PrimaryButton
import app.danskly.ui.components.ReportAi
import app.danskly.ui.components.SecondaryButton
import app.danskly.ui.components.SectionTitle
import app.danskly.ui.components.Subtitle
import app.danskly.ui.components.Thinking
import app.danskly.ui.theme.LocalPalette
import app.danskly.ui.theme.TileColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/** A part of a practice written exam with the real time limit: a reading part by its index, or the writing part after them. */
@Composable
fun MockExamScreen(graph: AppGraph, level: ExamLevel, part: Int) {
    val exam = graph.repository.content.mockExams[level.key] ?: return
    if (part < exam.reading.size) ExamReadingScreen(graph, level, part, exam.reading[part]) else ExamWritingScreen(graph, level, exam.writing)
}

private val examColor: Color get() = TileColors.exam.first

/** Counts down once a second while [running]; calls [onTimeUp] at zero. */
@Composable
internal fun Countdown(running: Boolean, left: Int, onTick: () -> Unit, onTimeUp: () -> Unit) {
    LaunchedEffect(running) {
        if (running) {
            var l = left
            while (l > 0) {
                delay(SECOND_MS)
                l--
                onTick()
            }
            onTimeUp()
        }
    }
}

@Composable
internal fun ClockBar(left: Int, info: String) {
    val p = LocalPalette.current
    Glass(Modifier.fillMaxWidth().padding(top = 8.dp), padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(clockText(left), color = if (left < WARN_SECONDS) p.bad else p.ink, fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.testTag("exam-clock"))
            Text(info, color = p.muted, fontSize = 14.sp, modifier = Modifier.padding(start = 12.dp))
        }
    }
}

@Composable
private fun ExamReadingScreen(graph: AppGraph, level: ExamLevel, index: Int, part: ReadingPart) {
    val questions = remember { part.sheet() }
    var started by remember { mutableStateOf(false) }
    var left by remember { mutableIntStateOf(part.minutes * 60) }
    var sheet by remember { mutableStateOf(ExamSheet()) }
    var handedIn by remember { mutableStateOf(false) }
    var timeUp by remember { mutableStateOf(false) }

    fun handIn(late: Boolean) {
        timeUp = late
        handedIn = true
        graph.repository.saveExamScore(scoreKey(level, index), sheet.score(questions))
        graph.repository.recordSkill(Skill.READING, sheet.score(questions), questions.size)
    }
    Countdown(started && !handedIn, left, onTick = { left-- }, onTimeUp = { handIn(true) })

    ScreenColumn {
        LargeTitle("${part.title} · ${level.short}", danish = "Læsning ${index + 1}")
        if (!started) {
            Subtitle(part.rules)
            Note("Як на іспиті: без словника. Тексти й цифри вигадані для тренування.", Modifier.padding(top = 10.dp))
            PrimaryButton("Почати · ${minutesText(part.minutes)}", Modifier.fillMaxWidth().padding(top = 16.dp)) { started = true }
        } else {
            if (handedIn) {
                ResultCard(sheet.score(questions), questions.size, timeUp, "exam-result")
            } else {
                ClockBar(left, "відповіді: ${questions.size - sheet.unanswered(questions)} з ${questions.size}")
            }
            val pick: (String, Int) -> Unit = { key, i -> sheet = sheet.pick(key, i) }
            part.tasks.forEachIndexed { t, task ->
                val keyed = task.questions.indices.map { i -> SheetQuestion("t$t:$i", task.questions[i]) }
                if (task is GapTask) GapTaskView(task, keyed, sheet, handedIn, pick) else QuestionsTaskView(task as QuestionsTask, keyed, sheet, handedIn, pick)
            }
            if (!handedIn) {
                PrimaryButton("Здати роботу", Modifier.fillMaxWidth().padding(top = 16.dp)) { handIn(false) }
            } else {
                // Handing in happens at the bottom of a long page: the score is shown there too.
                ResultCard(sheet.score(questions), questions.size, timeUp, "exam-result-end")
                PrimaryButton("Ще раз", Modifier.fillMaxWidth().padding(top = 16.dp)) {
                    sheet = ExamSheet()
                    left = part.minutes * 60
                    handedIn = false
                    timeUp = false
                    started = false
                }
            }
        }
    }
}

@Composable
private fun ResultCard(score: Int, total: Int, timeUp: Boolean, tag: String) {
    val p = LocalPalette.current
    Glass(Modifier.fillMaxWidth().padding(top = 8.dp).testTag(tag), padding = 16.dp) {
        if (timeUp) Text("Час вийшов, роботу здано автоматично.", color = p.bad, fontSize = 14.sp)
        Text("Результат: $score з $total (${score * 100 / total} %)", color = p.ink, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Text("Нижче правильні відповіді й переклад. Перечитай тексти, де були помилки.", color = p.muted, fontSize = 14.sp)
    }
}

/** Questions on texts: picking a text by its letter, or each question with options of its own. */
@Composable
private fun QuestionsTaskView(task: QuestionsTask, questions: List<SheetQuestion>, sheet: ExamSheet, handedIn: Boolean, onPick: (String, Int) -> Unit) {
    val p = LocalPalette.current
    SectionTitle(task.title)
    task.texts.forEach { BookletText(it, handedIn) }
    Text(task.instruction, color = p.ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.padding(top = 10.dp))
    val ids = task.texts.map { it.id }
    questions.forEachIndexed { i, q ->
        Glass(Modifier.fillMaxWidth().padding(vertical = 4.dp), padding = 12.dp) {
            Text("${i + 1}. ${q.question.danish}", color = p.ink, fontSize = 16.sp)
            if (handedIn) Text(q.question.ukrainian, color = p.muted, fontSize = 13.sp)
            // Letters side by side; longer answers each on its own line.
            if (q.question.options == ids) {
                Options(q, ids, sheet, handedIn, onPick)
            } else {
                q.question.options.forEachIndexed { o, text -> OptionLine(q, o, "${letter(o)}) $text", sheet, handedIn, onPick) }
            }
        }
    }
}

/**
 * A text with gaps. Sentences and paragraphs from a bank are picked by letter in a box in the text;
 * words (from a bank or each gap's own) are filled into the text and picked below it.
 */
@Composable
private fun GapTaskView(task: GapTask, questions: List<SheetQuestion>, sheet: ExamSheet, handedIn: Boolean, onPick: (String, Int) -> Unit) {
    val p = LocalPalette.current
    val gaps = task.text
    SectionTitle(task.title)
    Text(task.instruction, color = p.muted, fontSize = 14.sp)
    if (task.bank.any { it.danish.length > LONG_OPTION }) {
        Glass(Modifier.fillMaxWidth().padding(vertical = 6.dp), padding = 14.dp) {
            Text(gaps.title, color = p.ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            gaps.parts.forEachIndexed { i, part ->
                if (part.isNotEmpty()) Text(part, color = p.ink, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.padding(top = 6.dp))
                if (i < questions.size) {
                    val q = questions[i]
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(12.dp)).border(1.5.dp, examColor.copy(alpha = 0.5f), RoundedCornerShape(12.dp)).padding(10.dp),
                    ) {
                        Text("Hul ${i + 1}", color = examColor, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        sheet.picked(q.key)?.let { Text(task.bank[it].danish, color = p.muted, fontStyle = FontStyle.Italic, fontSize = 14.sp) }
                        Options(q, task.bank.indices.map { letter(it) }, sheet, handedIn, onPick)
                    }
                }
            }
            if (handedIn) Text(gaps.ukrainian, color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        }
        task.bank.forEachIndexed { i, item ->
            Glass(Modifier.fillMaxWidth().padding(vertical = 4.dp), padding = 12.dp) {
                Text("${letter(i)}. ${item.danish}", color = p.ink, fontSize = 15.sp, lineHeight = 21.sp)
                if (handedIn) Text(item.ukrainian, color = p.muted, fontSize = 13.sp)
            }
        }
    } else {
        if (task.bank.isNotEmpty()) Text("Ord: ${task.bank.joinToString(" · ") { it.danish }}", color = p.ink, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
        Glass(Modifier.fillMaxWidth().padding(vertical = 6.dp), padding = 14.dp) {
            Text(gaps.title, color = p.ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            val filled = buildString {
                gaps.parts.forEachIndexed { i, part ->
                    append(part)
                    if (i < questions.size) append("(${i + 1}) ${sheet.picked(questions[i].key)?.let { questions[i].question.options[it] } ?: "______"}")
                }
            }
            Text(filled, color = p.ink, fontSize = 16.sp, lineHeight = 24.sp, modifier = Modifier.padding(top = 6.dp).testTag("gap-text"))
            if (handedIn) Text(gaps.ukrainian, color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        }
        questions.forEachIndexed { i, q ->
            // The number stays level with the first line of options, even when they wrap onto a second line.
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.Top) {
                Text("${i + 1}.", color = p.ink, fontWeight = FontWeight.Bold, modifier = Modifier.width(28.dp).padding(top = 14.dp))
                Options(q, q.question.options, sheet, handedIn, onPick)
            }
        }
    }
}

@Composable
private fun BookletText(text: ExamText, handedIn: Boolean) {
    val p = LocalPalette.current
    Glass(Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("text:${text.id}"), padding = 14.dp) {
        Text("${text.id} · ${text.title}", color = examColor, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(text.danish, color = p.ink, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.padding(top = 6.dp))
        if (handedIn) Text(text.ukrainian, color = p.muted, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

/** Short options side by side (letters or single words). After handing in: ✓ on the right one, ✗ on a wrong pick. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Options(q: SheetQuestion, labels: List<String>, sheet: ExamSheet, handedIn: Boolean, onPick: (String, Int) -> Unit) {
    FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        labels.forEachIndexed { i, label -> OptionPill(q, i, label, sheet, handedIn, onPick, Modifier) }
    }
}

/** A long option on its own line. */
@Composable
private fun OptionLine(q: SheetQuestion, i: Int, label: String, sheet: ExamSheet, handedIn: Boolean, onPick: (String, Int) -> Unit) {
    OptionPill(q, i, label, sheet, handedIn, onPick, Modifier.fillMaxWidth().padding(top = 6.dp))
}

@Composable
private fun OptionPill(q: SheetQuestion, i: Int, label: String, sheet: ExamSheet, handedIn: Boolean, onPick: (String, Int) -> Unit, modifier: Modifier) {
    val p = LocalPalette.current
    val picked = sheet.picked(q.key) == i
    val right = q.question.answer == i
    val mark = if (handedIn && right) "✓ " else if (handedIn && picked) "✗ " else ""
    val border = if (handedIn && right) p.ok else if (handedIn && picked) p.bad else if (picked) p.ink else p.line
    val shape = RoundedCornerShape(12.dp)
    Text(
        mark + label,
        modifier
            .clip(shape)
            .background(p.glass)
            .border(1.5.dp, border, shape)
            .clickable(enabled = !handedIn, role = Role.Button) { onPick(q.key, i) }
            .testTag("opt:${q.key}:$i")
            .padding(horizontal = 12.dp, vertical = 8.dp),
        color = p.ink,
        fontSize = 15.sp,
    )
}

@Composable
private fun ExamWritingScreen(graph: AppGraph, level: ExamLevel, writing: WritingPart) {
    var started by remember { mutableStateOf(false) }
    var left by remember { mutableIntStateOf(writing.minutes * 60) }
    // Kept here, per slot: which task (A or B) is chosen and what has been written.
    val chosen = remember { List(writing.slots.size) { mutableIntStateOf(0) } }
    val texts = remember { mutableStateListOf(*Array(writing.slots.size) { "" }) }
    Countdown(started, left, onTick = { left-- }, onTimeUp = {})

    ScreenColumn {
        LargeTitle("Письмо · ${level.short}", danish = "Skriftlig fremstilling")
        if (!started) {
            Subtitle(writing.rules)
            Note("Тексти завдань і цифри вигадані для тренування. Оцінка ШІ — лише орієнтир.", Modifier.padding(top = 10.dp))
            PrimaryButton("Почати · ${minutesText(writing.minutes)}", Modifier.fillMaxWidth().padding(top = 16.dp)) { started = true }
        } else {
            ClockBar(left, if (left == 0) "час вийшов" else "на всі частини")
            if (!graph.isAiConfigured) Note("ШІ зараз недоступний, спробуй пізніше.", Modifier.padding(top = 8.dp))
            writing.slots.forEachIndexed { i, slot ->
                Slot(graph, level, i, slot, chosen[i].intValue, texts[i], left == 0, onChoose = { chosen[i].intValue = it }, onText = { texts[i] = it })
            }
        }
    }
}

/** One writing task, or a choice of A or B, with its own text and AI grade. */
@Composable
private fun Slot(graph: AppGraph, level: ExamLevel, index: Int, slot: WritingSlot, chosen: Int, text: String, timeUp: Boolean, onChoose: (Int) -> Unit, onText: (String) -> Unit) {
    val p = LocalPalette.current
    val task = slot.choices[chosen]
    // As on the real exam the task is in Danish only; the translation shows once the text is graded or time is up.
    var graded by remember(task) { mutableStateOf(false) }
    SectionTitle(slot.title)
    if (slot.choices.size > 1) {
        // Two even cards: the letter on top, the subject under it; the chosen one gets an outline and tint.
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            slot.choices.forEachIndexed { c, choice ->
                val selected = c == chosen
                val shape = RoundedCornerShape(16.dp)
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(shape)
                        .background(if (selected) examColor.copy(alpha = ICON_TINT) else p.glass)
                        .border(if (selected) 2.dp else 1.dp, if (selected) examColor else p.line, shape)
                        .selectable(selected = selected, role = Role.RadioButton) { onChoose(c) }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("task:$index:${letter(c)}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Opgave ${letter(c)}", color = if (selected) examColor else p.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(choice.short, color = p.muted, fontSize = 14.sp, textAlign = TextAlign.Center)
                }
            }
        }
    }
    TaskCard(task, translated = graded || timeUp)
    AnswerField(text, "exam-text:$index", task.minWords, onText)
    Grade(graph, level, "$index", task, text) { graded = true }
}

@Composable
private fun TaskCard(task: ExamWriting, translated: Boolean) {
    val p = LocalPalette.current
    Glass(Modifier.fillMaxWidth().padding(vertical = 6.dp), padding = 14.dp) {
        Text(task.title, color = examColor, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text(task.danish, color = p.ink, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.padding(top = 6.dp))
        if (task.chart.isNotEmpty()) Chart(task.chart)
        task.statements.forEachIndexed { i, s ->
            Text("${i + 1}. «${s.danish}»", color = p.ink, fontSize = 15.sp, modifier = Modifier.padding(top = 8.dp))
            if (translated) Text(s.ukrainian, color = p.muted, fontSize = 13.sp)
        }
        if (translated) Text(task.ukrainian, color = p.muted, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 10.dp).testTag("task-translation"))
    }
}

/** A plain bar chart for task A. */
@Composable
private fun Chart(rows: List<Pair<String, Int>>) {
    val p = LocalPalette.current
    val max = rows.maxOf { it.second }
    Column(Modifier.fillMaxWidth().padding(top = 10.dp).testTag("chart")) {
        rows.forEach { (label, value) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = p.ink, fontSize = 14.sp, modifier = Modifier.width(96.dp))
                Box(Modifier.weight(1f)) {
                    Box(Modifier.fillMaxWidth(value / max.toFloat()).height(18.dp).clip(RoundedCornerShape(6.dp)).background(examColor))
                }
                Text("$value %", color = p.ink, fontSize = 14.sp, modifier = Modifier.padding(start = 8.dp).width(44.dp))
            }
        }
    }
}

@Composable
private fun AnswerField(text: String, tag: String, minWords: Int, onChange: (String) -> Unit) {
    val p = LocalPalette.current
    OutlinedTextField(
        shape = RoundedCornerShape(16.dp),
        value = text,
        onValueChange = onChange,
        label = { Text("Твій текст данською") },
        minLines = 6,
        modifier = Modifier.fillMaxWidth().testTag(tag),
    )
    val words = wordCount(text)
    val short = minWords > 0 && words < minWords
    Text(
        if (minWords > 0) "${plural(words, "слово", "слова", "слів")} · мінімум $minWords" else plural(words, "слово", "слова", "слів"),
        color = if (short) p.bad else p.muted,
        fontSize = 13.sp,
        modifier = Modifier.padding(top = 4.dp).testTag("$tag-words"),
    )
}

/** «Оцінити з ШІ» and the examiner's feedback, streamed as it is written. */
@Composable
private fun Grade(graph: AppGraph, level: ExamLevel, name: String, task: ExamWriting, text: String, onGraded: () -> Unit) {
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    var busy by remember(task) { mutableStateOf(false) }
    var feedback by remember(task) { mutableStateOf<String?>(null) }
    var done by remember(task) { mutableStateOf(false) }
    var error by remember(task) { mutableStateOf<String?>(null) }
    SecondaryButton(
        if (feedback == null) "Оцінити з ШІ" else "Оцінити ще раз",
        Modifier.fillMaxWidth().padding(top = 8.dp).testTag("grade:$name"),
        enabled = text.isNotBlank() && !busy && graph.isAiConfigured,
    ) {
        busy = true
        error = null
        feedback = null
        done = false
        scope.launch {
            var failed = false
            graph.ai.stream(gradeMessages(level, task, text.trim()))
                .catch { e ->
                    failed = true
                    error = e.message.orEmpty()
                }
                .collect { feedback = it }
            busy = false
            if (!failed) {
                done = true
                onGraded()
                graph.repository.recordAction()
            }
        }
    }
    if (busy && feedback == null) Thinking("Екзаменатор читає", lines = 4, modifier = Modifier.padding(top = 8.dp))
    error?.let { Note(it, Modifier.padding(top = 8.dp)) }
    feedback?.let {
        Glass(Modifier.fillMaxWidth().padding(top = 8.dp).testTag("feedback:$name"), padding = 14.dp) {
            Text("Відгук екзаменатора", color = p.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(it, color = p.ink, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.padding(top = 6.dp))
            if (done) ReportAi(it, graph.ai)
        }
    }
}

private const val SECOND_MS = 1_000L
private const val WARN_SECONDS = 5 * 60

/** Bank entries longer than this are sentences or paragraphs, picked by letter. */
private const val LONG_OPTION = 30
