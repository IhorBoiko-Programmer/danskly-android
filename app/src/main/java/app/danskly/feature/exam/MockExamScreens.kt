package app.danskly.feature.exam

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.core.exam.ExamPart
import app.danskly.core.exam.ExamSheet
import app.danskly.core.exam.SheetQuestion
import app.danskly.core.exam.clockText
import app.danskly.core.exam.gradeMessages
import app.danskly.core.exam.letter
import app.danskly.core.exam.reading1
import app.danskly.core.exam.reading2
import app.danskly.core.exam.wordCount
import app.danskly.core.model.ExamText
import app.danskly.core.model.ExamWriting
import app.danskly.core.model.GapText
import app.danskly.core.model.MockExam
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.Glass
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

/** A part of the practice written exam, with the real time limit. */
@Composable
fun MockExamScreen(graph: AppGraph, part: ExamPart) {
    val exam = graph.repository.content.mockExam ?: return
    if (part == ExamPart.WRITING) ExamWritingScreen(graph, exam) else ExamReadingScreen(graph, exam, part)
}

private val examColor: Color get() = TileColors.exam.first

/** Counts down once a second while [running]; calls [onTimeUp] at zero. */
@Composable
private fun Countdown(running: Boolean, left: Int, onTick: () -> Unit, onTimeUp: () -> Unit) {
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
private fun ClockBar(left: Int, info: String) {
    val p = LocalPalette.current
    Glass(Modifier.fillMaxWidth().padding(top = 8.dp), padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("⏱ ${clockText(left)}", color = if (left < WARN_SECONDS) p.bad else p.ink, fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.testTag("exam-clock"))
            Text(info, color = p.muted, fontSize = 14.sp, modifier = Modifier.padding(start = 12.dp))
        }
    }
}

@Composable
private fun ExamReadingScreen(graph: AppGraph, exam: MockExam, part: ExamPart) {
    val p = LocalPalette.current
    val questions = remember { if (part == ExamPart.READING1) exam.reading1() else exam.reading2() }
    var started by remember { mutableStateOf(false) }
    var left by remember { mutableIntStateOf(part.minutes * 60) }
    var sheet by remember { mutableStateOf(ExamSheet()) }
    var handedIn by remember { mutableStateOf(false) }
    var timeUp by remember { mutableStateOf(false) }

    fun handIn(late: Boolean) {
        timeUp = late
        handedIn = true
        graph.repository.saveExamScore(part.name, sheet.score(questions))
    }
    Countdown(started && !handedIn, left, onTick = { left-- }, onTimeUp = { handIn(true) })

    ScreenColumn {
        LargeTitle("${part.title} · пробний іспит")
        if (!started) {
            Subtitle(if (part == ExamPart.READING1) READING1_RULES else READING2_RULES)
            Note("Як на іспиті: без словника. Тексти й цифри вигадані для тренування.", Modifier.padding(top = 10.dp))
            PrimaryButton("Почати · ${part.minutes} хв", Modifier.fillMaxWidth().padding(top = 16.dp), fill = examColor) { started = true }
        } else {
            if (handedIn) {
                ResultCard(sheet.score(questions), questions.size, timeUp, "exam-result")
            } else {
                ClockBar(left, "відповіді: ${questions.size - sheet.unanswered(questions)} з ${questions.size}")
            }
            val pick: (String, Int) -> Unit = { key, i -> sheet = sheet.pick(key, i) }
            if (part == ExamPart.READING1) Reading1(exam, questions, sheet, handedIn, pick) else Reading2(exam, questions, sheet, handedIn, pick)
            if (!handedIn) {
                PrimaryButton("Здати роботу", Modifier.fillMaxWidth().padding(top = 16.dp), fill = examColor) { handIn(false) }
            } else {
                // Handing in happens at the bottom of a long page: the score is shown there too.
                ResultCard(sheet.score(questions), questions.size, timeUp, "exam-result-end")
                PrimaryButton("Ще раз", Modifier.fillMaxWidth().padding(top = 16.dp), fill = examColor) {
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
        if (timeUp) Text("⏰ Час вийшов — роботу здано автоматично.", color = p.bad, fontSize = 14.sp)
        Text("Результат: $score з $total (${score * 100 / total} %)", color = p.ink, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Text("Нижче — правильні відповіді й переклад. Перечитай тексти, де помилився.", color = p.muted, fontSize = 14.sp)
    }
}

@Composable
private fun Reading1(exam: MockExam, questions: List<SheetQuestion>, sheet: ExamSheet, handedIn: Boolean, onPick: (String, Int) -> Unit) {
    val p = LocalPalette.current
    SectionTitle("Tekster · ${exam.booklet}")
    exam.texts.forEach { BookletText(it, handedIn) }
    SectionTitle("I hvilken tekst kan man læse …")
    questions.forEachIndexed { i, q ->
        Glass(Modifier.fillMaxWidth().padding(vertical = 4.dp), padding = 12.dp) {
            Text("${i + 1}. ${q.question.danish}", color = p.ink, fontSize = 16.sp)
            if (handedIn) Text(q.question.ukrainian, color = p.muted, fontSize = 13.sp)
            Options(q, q.question.options, sheet, handedIn, onPick)
        }
    }
}

@Composable
private fun Reading2(exam: MockExam, questions: List<SheetQuestion>, sheet: ExamSheet, handedIn: Boolean, onPick: (String, Int) -> Unit) {
    val p = LocalPalette.current
    val byKey = questions.associateBy { it.key }

    SectionTitle("Opgave 1 · Spørgsmål til teksten")
    BookletText(exam.article, handedIn)
    exam.articleQuestions.indices.forEach { i ->
        val q = byKey.getValue("mc:$i")
        Glass(Modifier.fillMaxWidth().padding(vertical = 4.dp), padding = 12.dp) {
            Text("${i + 1}. ${q.question.danish}", color = p.ink, fontSize = 16.sp)
            if (handedIn) Text(q.question.ukrainian, color = p.muted, fontSize = 13.sp)
            q.question.options.forEachIndexed { o, text -> OptionLine(q, o, "${letter(o)}) $text", sheet, handedIn, onPick) }
        }
    }

    SectionTitle("Opgave 2 · Manglende afsnit")
    Text("Vælg det afsnit (A–G), der passer ind i hvert hul. To afsnit passer ikke.", color = p.muted, fontSize = 14.sp)
    GapStory(exam.paragraphs, handedIn) { i ->
        val q = byKey.getValue("par:$i")
        Column(
            Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(12.dp)).border(1.5.dp, examColor.copy(alpha = 0.5f), RoundedCornerShape(12.dp)).padding(10.dp),
        ) {
            Text("Hul ${i + 1}", color = examColor, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            sheet.picked(q.key)?.let { Text(exam.paragraphOptions[it].danish, color = p.muted, fontStyle = FontStyle.Italic, fontSize = 14.sp) }
            Options(q, q.question.options.indices.map { letter(it) }, sheet, handedIn, onPick)
        }
    }
    Text("Afsnit", color = p.ink, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
    exam.paragraphOptions.forEachIndexed { i, par ->
        Glass(Modifier.fillMaxWidth().padding(vertical = 4.dp), padding = 12.dp) {
            Text("${letter(i)}. ${par.danish}", color = p.ink, fontSize = 15.sp, lineHeight = 21.sp)
            if (handedIn) Text(par.ukrainian, color = p.muted, fontSize = 13.sp)
        }
    }

    SectionTitle("Opgave 3 · Manglende ord")
    Text("Vælg det ord, der passer ind i hvert hul.", color = p.muted, fontSize = 14.sp)
    val words = exam.words
    Glass(Modifier.fillMaxWidth().padding(vertical = 6.dp), padding = 14.dp) {
        Text(words.title, color = p.ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        val filled = buildString {
            words.parts.forEachIndexed { i, part ->
                append(part)
                if (i < words.gaps.size) append("(${i + 1}) ${sheet.picked("gap:$i")?.let { words.gaps[i].options[it] } ?: "______"}")
            }
        }
        Text(filled, color = p.ink, fontSize = 16.sp, lineHeight = 24.sp, modifier = Modifier.padding(top = 6.dp).testTag("gap-text"))
        if (handedIn) Text(words.ukrainian, color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
    }
    words.gaps.indices.forEach { i ->
        val q = byKey.getValue("gap:$i")
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${i + 1}.", color = p.ink, fontWeight = FontWeight.Bold, modifier = Modifier.width(28.dp))
            Options(q, q.question.options, sheet, handedIn, onPick)
        }
    }
}

/** The text of [gaps] with a box for each gap, drawn by [gap]. */
@Composable
private fun GapStory(gaps: GapText, handedIn: Boolean, gap: @Composable (Int) -> Unit) {
    val p = LocalPalette.current
    Glass(Modifier.fillMaxWidth().padding(vertical = 6.dp), padding = 14.dp) {
        Text(gaps.title, color = p.ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        gaps.parts.forEachIndexed { i, part ->
            if (part.isNotEmpty()) Text(part, color = p.ink, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.padding(top = 6.dp))
            if (i < gaps.gaps.size) gap(i)
        }
        if (handedIn) Text(gaps.ukrainian, color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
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
    val border = if (handedIn && right) p.ok else if (handedIn && picked) p.bad else if (picked) examColor else p.line
    val shape = RoundedCornerShape(12.dp)
    Text(
        mark + label,
        modifier
            .clip(shape)
            .background(if (picked) examColor.copy(alpha = 0.16f) else p.glass)
            .border(1.5.dp, border, shape)
            .clickable(enabled = !handedIn, role = Role.Button) { onPick(q.key, i) }
            .testTag("opt:${q.key}:$i")
            .padding(horizontal = 12.dp, vertical = 8.dp),
        color = p.ink,
        fontSize = 15.sp,
    )
}

@Composable
private fun ExamWritingScreen(graph: AppGraph, exam: MockExam) {
    val p = LocalPalette.current
    var started by remember { mutableStateOf(false) }
    var left by remember { mutableIntStateOf(ExamPart.WRITING.minutes * 60) }
    var email by remember { mutableStateOf("") }
    var essay by remember { mutableStateOf("") }
    var choice by remember { mutableStateOf(exam.taskA) }
    Countdown(started, left, onTick = { left-- }, onTimeUp = {})

    ScreenColumn {
        LargeTitle("Письмо · пробний іспит")
        if (!started) {
            Subtitle(WRITING_RULES)
            Note("Тексти завдань і цифри вигадані для тренування. Оцінка ШІ — лише орієнтир.", Modifier.padding(top = 10.dp))
            PrimaryButton("Почати · 2,5 год", Modifier.fillMaxWidth().padding(top = 16.dp), fill = examColor) { started = true }
        } else {
            ClockBar(left, if (left == 0) "час вийшов" else "на обидві частини")
            if (!graph.isAiConfigured) Note("Щоб отримати оцінку від ШІ, вкажи сервер ШІ в Налаштуваннях.", Modifier.padding(top = 8.dp))

            SectionTitle(exam.email.title)
            TaskCard(exam.email)
            AnswerField(email, "exam-email", 0) { email = it }
            Grade(graph, "email", exam.email, email)

            SectionTitle("Delprøve 2 · Vælg opgave A eller B")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(Triple(exam.taskA, "A", "Opgave A · diagram"), Triple(exam.taskB, "B", "Opgave B · udsagn")).forEach { (task, key, label) ->
                    val chosen = choice == task
                    SecondaryButton(if (chosen) "● $label" else label, Modifier.weight(1f).testTag("task:$key"), tint = if (chosen) examColor else p.muted) { choice = task }
                }
            }
            TaskCard(choice)
            AnswerField(essay, "exam-essay", choice.minWords) { essay = it }
            Grade(graph, "essay", choice, essay)
        }
    }
}

@Composable
private fun TaskCard(task: ExamWriting) {
    val p = LocalPalette.current
    Glass(Modifier.fillMaxWidth().padding(vertical = 6.dp), padding = 14.dp) {
        Text(task.title, color = examColor, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text(task.danish, color = p.ink, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.padding(top = 6.dp))
        if (task.chart.isNotEmpty()) Chart(task.chart)
        task.statements.forEachIndexed { i, s ->
            Text("${i + 1}. «${s.danish}»", color = p.ink, fontSize = 15.sp, modifier = Modifier.padding(top = 8.dp))
            Text(s.ukrainian, color = p.muted, fontSize = 13.sp)
        }
        Text(task.ukrainian, color = p.muted, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 10.dp))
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
        value = text,
        onValueChange = onChange,
        label = { Text("Твій текст данською") },
        minLines = 6,
        modifier = Modifier.fillMaxWidth().testTag(tag),
    )
    val words = wordCount(text)
    val short = minWords > 0 && words < minWords
    Text(
        if (minWords > 0) "$words слів · мінімум $minWords" else "$words слів",
        color = if (short) p.bad else p.muted,
        fontSize = 13.sp,
        modifier = Modifier.padding(top = 4.dp).testTag("$tag-words"),
    )
}

/** «Оцінити з ШІ» and the examiner's feedback, streamed as it is written. */
@Composable
private fun Grade(graph: AppGraph, name: String, task: ExamWriting, text: String) {
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    var busy by remember(task) { mutableStateOf(false) }
    var feedback by remember(task) { mutableStateOf<String?>(null) }
    var done by remember(task) { mutableStateOf(false) }
    var error by remember(task) { mutableStateOf<String?>(null) }
    SecondaryButton(
        if (feedback == null) "✨ Оцінити з ШІ" else "✨ Оцінити ще раз",
        Modifier.fillMaxWidth().padding(top = 8.dp).testTag("grade:$name"),
        enabled = text.isNotBlank() && !busy && graph.isAiConfigured,
        tint = examColor,
    ) {
        busy = true
        error = null
        feedback = null
        done = false
        scope.launch {
            var failed = false
            graph.ai.stream(gradeMessages(task, text.trim()))
                .catch { e ->
                    failed = true
                    error = e.message.orEmpty()
                }
                .collect { feedback = it }
            busy = false
            if (!failed) {
                done = true
                graph.repository.recordAction()
            }
        }
    }
    if (busy && feedback == null) Thinking("Екзаменатор читає", Modifier.padding(top = 8.dp))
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

private const val READING1_RULES =
    "Збірка з 8 коротких текстів і 15 питань. Для кожного питання знайди текст (A–H), де про це сказано. " +
        "Не читай усе підряд: переглядай заголовки й шукай ключові слова."
private const val READING2_RULES =
    "Три завдання: 3 питання до статті (з 3 варіантів), 5 пропущених абзаців (з 7 — два зайві) і 8 пропущених слів (з 4 варіантів)."
private const val WRITING_RULES =
    "Частина 1 — відповідь на лист. Частина 2 — обери завдання A (діаграма) або B (твердження) і напиши щонайменше 200 слів. " +
        "На іспиті можна користуватися словником. Коли допишеш — ШІ оцінить текст за данською шкалою."
