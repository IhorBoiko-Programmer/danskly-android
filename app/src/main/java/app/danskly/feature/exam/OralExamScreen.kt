package app.danskly.feature.exam

import android.app.Activity
import android.content.ActivityNotFoundException
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.R
import app.danskly.core.ai.AiException
import app.danskly.core.exam.ExamLevel
import app.danskly.core.exam.OralExam
import app.danskly.core.exam.OralPart
import app.danskly.core.model.PictureTalk
import app.danskly.feature.speaking.NO_RECOGNIZER
import app.danskly.feature.speaking.recognizeIntent
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.Glass
import app.danskly.ui.components.GroupedList
import app.danskly.ui.components.LargeTitle
import app.danskly.ui.components.ListRow
import app.danskly.ui.components.ListeningMic
import app.danskly.ui.components.LocalSpeaker
import app.danskly.ui.components.Note
import app.danskly.ui.components.PrimaryButton
import app.danskly.ui.components.ReportAi
import app.danskly.ui.components.SecondaryButton
import app.danskly.ui.components.SectionTitle
import app.danskly.ui.components.SpeakButton
import app.danskly.ui.components.Subtitle
import app.danskly.ui.components.Thinking
import app.danskly.ui.components.TypingDots
import app.danskly.ui.theme.LocalPalette
import app.danskly.ui.theme.TileColors
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/** The oral exam with the AI as examiner: pick a part and a topic, then talk (by voice or typing). */
@Composable
fun OralExamScreen(graph: AppGraph, level: ExamLevel) {
    var exam by remember { mutableStateOf<OralExam?>(null) }
    var talk by remember { mutableStateOf<PictureTalk?>(null) }
    val current = exam
    if (current == null) {
        OralMenu(graph, level) { e, t ->
            exam = e
            talk = t
        }
    } else {
        OralConversation(graph, current, talk, onChange = { exam = it }, onOther = { exam = null })
    }
}

@Composable
private fun OralMenu(graph: AppGraph, level: ExamLevel, onStart: (OralExam, PictureTalk?) -> Unit) {
    val content = graph.repository.content
    val color = TileColors.exam.first
    val pd2 = level == ExamLevel.PD2
    ScreenColumn {
        LargeTitle("Усна частина · ${level.short}", danish = "Mundtlig prøve")
        Subtitle("Екзаменатор — ШІ. Говори в мікрофон або пиши, а наприкінці отримаєш відгук і орієнтовну оцінку.")
        if (!graph.isAiConfigured) Note("ШІ зараз недоступний, спробуй пізніше.", Modifier.padding(top = 10.dp))
        PartTitle(OralPart.PRESENTATION, level)
        GroupedList(if (pd2) content.pd2Topics else content.oralTopics) { t ->
            ListRow(R.drawable.ic_mic, t.title, t.ukrainian, color) { if (graph.isAiConfigured) onStart(OralExam.presentation(t, level), null) }
        }
        PartTitle(OralPart.PICTURES, level)
        GroupedList(content.pictureTalks) { t ->
            // In PD2 the learner talks about one picture.
            val shown = if (pd2) t.copy(pictures = t.pictures.take(1)) else t
            ListRow(R.drawable.ic_image, t.title, t.ukrainian, color) { if (graph.isAiConfigured) onStart(OralExam.pictures(t, level), shown) }
        }
        if (pd2) {
            PartTitle(OralPart.PAIR, level)
            GroupedList(content.pairTasks) { t ->
                ListRow(R.drawable.ic_chat, t.title, t.ukrainian, color) { if (graph.isAiConfigured) onStart(OralExam.pair(t), null) }
            }
        }
    }
}

@Composable
private fun PartTitle(part: OralPart, level: ExamLevel) {
    SectionTitle(part.title(level))
    Text(part.subtitle(level), color = LocalPalette.current.muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))
}

/** The talk with the AI examiner; [otherLabel] names the way out once it is over. Also used by reading's conversation topics. */
@Composable
internal fun OralConversation(
    graph: AppGraph,
    exam: OralExam,
    talk: PictureTalk?,
    onChange: (OralExam) -> Unit,
    onOther: () -> Unit,
    otherLabel: String = "Інша тема",
) {
    val p = LocalPalette.current
    val speaker = LocalSpeaker.current
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf("") }
    var listening by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var feedbackDone by remember { mutableStateOf(false) }
    // What the phone heard is added to the answer, so a long presentation can be said in several goes.
    val listen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        listening = false
        val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (result.resultCode == Activity.RESULT_OK && !heard.isNullOrBlank()) draft = listOf(draft.trim(), heard.trim()).filter { it.isNotEmpty() }.joinToString(" ")
    }

    fun askExaminer(from: OralExam) {
        error = null
        scope.launch {
            try {
                val reply = graph.ai.complete(from.examinerMessages()).text
                onChange(from.examinerSays(reply))
            } catch (e: AiException) {
                error = e.message
            }
        }
    }
    fun askFeedback(from: OralExam) {
        error = null
        feedback = null
        feedbackDone = false
        scope.launch {
            var failed = false
            graph.ai.stream(from.feedbackMessages())
                .catch { e ->
                    failed = true
                    error = (e as? AiException)?.message ?: e.message.orEmpty()
                }
                .collect { feedback = it }
            if (!failed) {
                feedbackDone = true
                graph.repository.recordAction()
            }
        }
    }
    fun send() {
        val next = exam.answer(draft)
        draft = ""
        onChange(next)
        if (next.isOver) askFeedback(next) else askExaminer(next)
    }

    // The examiner's words are read aloud as they come.
    val lastExaminer = exam.turns.lastOrNull { it.examiner }?.text
    LaunchedEffect(exam.turns.size) { if (exam.turns.last().examiner && lastExaminer != null) speaker.speak(lastExaminer) }

    ScreenColumn {
        LargeTitle(exam.title)
        Subtitle("${exam.part.title(exam.level)} · відповідь ${minOf(exam.answered + 1, exam.part.answers)} з ${exam.part.answers}")
        talk?.let { Pictures(it, danish = exam.isOver) }
        exam.turns.forEachIndexed { i, t -> Bubble(t.examiner, t.text, Modifier.testTag("turn:$i")) }
        when {
            exam.waitsForExaminer && error == null -> Bubble(true, null, Modifier, if (exam.part == OralPart.PAIR) "Партнер думає" else "Екзаменатор думає")
            error != null -> {
                Note(error.orEmpty(), Modifier.padding(top = 8.dp))
                SecondaryButton("Спробувати ще раз", Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    if (exam.isOver) askFeedback(exam) else askExaminer(exam)
                }
            }
            exam.isOver -> FeedbackCard(graph, feedback, feedbackDone)
            else -> Answer(draft, listening, note, onDraft = { draft = it }, onSpeak = {
                note = null
                listening = true
                try {
                    listen.launch(recognizeIntent("Говори данською"))
                } catch (e: ActivityNotFoundException) {
                    listening = false
                    note = NO_RECOGNIZER
                }
            }, onSend = { send() })
        }
        if (exam.isOver && feedbackDone) {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(otherLabel, Modifier.weight(1f), onClick = onOther)
                PrimaryButton("Ще раз", Modifier.weight(1f)) {
                    feedback = null
                    feedbackDone = false
                    onChange(exam.copy(turns = exam.turns.take(1)))
                }
            }
        }
    }
}

/**
 * The exam's two pictures. The app has no photos, so a picture is a scene: an emoji and what it shows, in
 * Ukrainian. Saying it in Danish is the learner's job; the Danish description is the sample, shown when [danish]
 * (after the talk) or on a tap when [peek] (in practice).
 */
@Composable
internal fun Pictures(talk: PictureTalk, danish: Boolean, peek: Boolean = false) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        talk.pictures.forEachIndexed { i, pic ->
            var shown by remember(pic) { mutableStateOf(false) }
            Glass(Modifier.weight(1f).fillMaxHeight().testTag("picture:$i"), padding = 12.dp) {
                // A fixed box for the emoji, so the texts of both pictures start at the same height.
                Box(Modifier.fillMaxWidth().height(64.dp), contentAlignment = Alignment.Center) { Text(pic.emoji, fontSize = 48.sp, textAlign = TextAlign.Center) }
                Text("Картинка ${i + 1}", color = p.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
                Text(pic.ukrainian, color = p.ink, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 2.dp))
                if (danish || shown) {
                    Text(pic.danish, color = p.accent, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 8.dp).testTag("picture-da:$i"))
                }
                if (peek && !danish) {
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (shown) "Сховати ▴" else "Як данською ▾",
                        color = p.accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 8.dp).clickable(role = Role.Button) { shown = !shown }.padding(vertical = 4.dp).testTag("peek:$i"),
                    )
                }
            }
        }
    }
}

/** A line of the conversation; an examiner bubble without [text] shows typing dots. */
@Composable
private fun Bubble(examiner: Boolean, text: String?, modifier: Modifier, thinking: String = "") {
    val p = LocalPalette.current
    // The same bubbles as the tutor's: the examiner on glass, mine in the accent colour.
    val shape = if (examiner) RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp) else RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = if (examiner) Arrangement.Start else Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier
                .widthIn(max = 300.dp)
                .clip(shape)
                .background(if (examiner) p.glass else p.fill)
                .border(1.dp, if (examiner) p.line else p.fill, shape)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            if (text == null) TypingDots(thinking) else Text(text, color = if (examiner) p.ink else Color.White, fontSize = 16.sp, lineHeight = 22.sp)
        }
        if (examiner && text != null) Box(Modifier.padding(start = 6.dp)) { SpeakButton(text) }
    }
}

@Composable
private fun Answer(
    draft: String,
    listening: Boolean,
    note: String?,
    onDraft: (String) -> Unit,
    onSpeak: () -> Unit,
    onSend: () -> Unit,
) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        if (listening) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                ListeningMic(p.accent)
                Text("Слухаю… говори данською", color = p.muted, fontSize = 14.sp)
            }
        }
        OutlinedTextField(
            shape = RoundedCornerShape(16.dp),
            value = draft,
            onValueChange = onDraft,
            label = { Text("Твоя відповідь") },
            placeholder = { Text("Говори або пиши тут…") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("oral-answer"),
        )
        note?.let { Note(it, Modifier.padding(top = 6.dp)) }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("Говорити", Modifier.weight(1f), enabled = !listening, onClick = onSpeak)
            PrimaryButton("Відповісти", Modifier.weight(1f), enabled = draft.isNotBlank() && !listening, onClick = onSend)
        }
    }
}

@Composable
private fun FeedbackCard(graph: AppGraph, feedback: String?, done: Boolean) {
    val p = LocalPalette.current
    Glass(Modifier.fillMaxWidth().padding(top = 12.dp).testTag("oral-feedback"), padding = 16.dp) {
        Text("Відгук екзаменатора", color = p.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        if (feedback.isNullOrEmpty()) {
            Thinking("Оцінюю відповіді", Modifier.padding(top = 8.dp), lines = 4)
        } else {
            Text(feedback, color = p.ink, lineHeight = 22.sp, modifier = Modifier.padding(top = 8.dp))
            if (done) ReportAi(feedback, graph.ai)
        }
    }
}
