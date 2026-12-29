package app.danskly.feature.reading

import android.app.Activity
import android.content.ActivityNotFoundException
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.R
import app.danskly.core.ai.AiException
import app.danskly.core.ai.AiTasks
import app.danskly.core.exam.OralExam
import app.danskly.core.model.KeyWord
import app.danskly.core.model.PictureTalk
import app.danskly.core.model.ReadingText
import app.danskly.core.model.TalkQuestion
import app.danskly.core.navigation.Route
import app.danskly.feature.exam.OralConversation
import app.danskly.feature.exam.Pictures
import app.danskly.feature.speaking.NO_RECOGNIZER
import app.danskly.feature.speaking.recognizeIntent
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.Glass
import app.danskly.ui.components.LargeTitle
import app.danskly.ui.components.ListRow
import app.danskly.ui.components.ListeningMic
import app.danskly.ui.components.Note
import app.danskly.ui.components.PrimaryButton
import app.danskly.ui.components.SecondaryButton
import app.danskly.ui.components.SectionTitle
import app.danskly.ui.components.SpeakPair
import app.danskly.ui.components.Subtitle
import app.danskly.ui.components.Thinking
import app.danskly.ui.theme.LocalPalette
import app.danskly.ui.theme.TileColors
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/** The topic's pictures, as the examiner shows them: the conversation starts with describing them. */
internal fun ReadingText.pictureTalk() = PictureTalk(icon, title, titleDanish, pictures, emptyList())

/** A talk about a conversation topic with the AI as examiner: the pictures first, then the topic's questions. */
@Composable
fun TopicTalkScreen(graph: AppGraph, index: Int) {
    val text = graph.repository.content.reading[index]
    var exam by remember(index) { mutableStateOf(OralExam.topic(text)) }
    if (graph.isAiConfigured) {
        OralConversation(graph, exam, text.pictureTalk(), onChange = { exam = it }, onOther = { graph.navigator.back() }, otherLabel = "До теми")
    } else {
        ScreenColumn {
            LargeTitle(text.title)
            Note(NO_AI, Modifier.padding(top = 10.dp))
        }
    }
}

/**
 * Describing a topic's two pictures, as the oral exam's conversation starts: the scenes, the learner's own
 * description by voice or typing, checked by the AI, and phrases for describing a picture.
 */
@Composable
fun TopicPicturesScreen(graph: AppGraph, index: Int) {
    val text = graph.repository.content.reading[index]
    val p = LocalPalette.current
    ScreenColumn {
        LargeTitle("Опиши картинки")
        Subtitle(text.title, Modifier.padding(top = 4.dp))
        Pictures(text.pictureTalk(), danish = false, peek = true)
        Glass(Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("describe"), padding = 14.dp) {
            Text("Твій опис", color = p.ink, fontWeight = FontWeight.Bold)
            Text(
                "Скажи данською, що на обох картинках, чим вони схожі й чим різні, і що ти про це думаєш",
                color = p.muted,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
            AnswerCheck(graph, "pictures", "$PICTURES_TASK " + text.pictures.mapIndexed { n, pic -> "Billede ${n + 1}: ${pic.danish}" }.joinToString(" "))
        }
        Phrases("Як описати картинку", PICTURE_PHRASES)
    }
}

/**
 * The key words of a topic: Danish, tap 🔊 to hear, Ukrainian under it, and under that its own button that adds
 * the word to the word topic it fits (e.g. «+ Транспорт»), to learn with cards and review — or where it is now.
 */
@Composable
internal fun TopicWords(graph: AppGraph, words: List<KeyWord>, level: Int) {
    val p = LocalPalette.current
    val repo = graph.repository
    // Read so the rows change as soon as a word is added.
    val progress by repo.progress.collectAsState()
    SectionTitle("Слова до теми")
    Glass(Modifier.fillMaxWidth().padding(bottom = 8.dp), padding = 14.dp) {
        words.forEachIndexed { i, w ->
            val there = progress.let { repo.dictionaryWord(w) }
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).testTag("topic-word:$i"), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(w.danish, color = p.ink, fontWeight = FontWeight.SemiBold)
                    Text(w.ukrainian, color = p.muted, fontSize = 13.sp)
                    if (there == null) {
                        Text(
                            "+ ${w.topic}",
                            color = p.accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, p.accent.copy(alpha = EDGE), RoundedCornerShape(12.dp))
                                .clickable(role = Role.Button, onClickLabel = "Додати в тему ${w.topic}") { repo.addKeyWord(w, level) }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag("add-word:$i"),
                        )
                    } else {
                        Text(
                            if (there.isCustom) "✓ У темі «${there.topic}»" else "✓ Уже є в словнику",
                            color = p.ok,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = 6.dp).testTag("word-added:$i"),
                        )
                    }
                }
                SpeakPair(w.danish)
            }
        }
        if (!repo.hasWords(words)) {
            SecondaryButton("⭐ Додати всі — кожне у свою тему", Modifier.fillMaxWidth().padding(top = 10.dp).testTag("add-topic-words")) {
                repo.addTopicWords(words, level)
            }
        }
    }
}

/**
 * «Поговоримо» about a reading topic, its own screen in «Читання»: as at the oral exam, a way to the pictures to
 * describe, then the examiner's questions, each with a sample answer and a check of the learner's own spoken
 * answer, and at the end a talk with the AI examiner.
 */
@Composable
fun TopicSpeakScreen(graph: AppGraph, index: Int) {
    val text = graph.repository.content.reading[index]
    ScreenColumn {
        LargeTitle("Поговоримо", danish = "Lad os tale")
        Subtitle(text.title, Modifier.padding(top = 4.dp))
        TalkAbout(graph, index, text)
    }
}

@Composable
private fun TalkAbout(graph: AppGraph, index: Int, text: ReadingText) {
    val p = LocalPalette.current
    Text(
        "Відповідай уголос, 3–4 речення: твоя думка → чому → приклад → а що скажуть інші",
        color = p.muted,
        fontSize = 13.sp,
        modifier = Modifier.padding(bottom = 8.dp),
    )
    // Describing the pictures is an exercise of its own, on its own screen.
    Glass(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp), padding = 4.dp) {
        ListRow(R.drawable.ic_image, "Опиши картинки", "Дві картинки до теми — опиши їх данською", TileColors.reading.first) {
            graph.navigator.open(Route.TopicPictures(index))
        }
    }
    SubTitle("Питання екзаменатора")
    text.talk.forEachIndexed { i, q -> TalkCard(graph, i, q) }
    Phrases("Як висловити думку", OPINION_PHRASES)
    PrimaryButton("🎙 Поговорити з ШІ-екзаменатором", Modifier.fillMaxWidth().padding(top = 12.dp).testTag("talk-with-ai")) {
        graph.navigator.open(Route.TopicTalk(index))
    }
}

@Composable
private fun SubTitle(text: String) {
    Text(text, color = LocalPalette.current.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
}

/** A tinted block inside a card: a sample answer or the AI's check, set apart from the question. */
@Composable
private fun Tinted(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(LocalPalette.current.accent.copy(alpha = TINT))
            .padding(12.dp),
    ) { content() }
}

@Composable
private fun TalkCard(graph: AppGraph, i: Int, q: TalkQuestion) {
    val p = LocalPalette.current
    var sample by remember(q) { mutableStateOf(false) }
    var mine by remember(q) { mutableStateOf(false) }
    Glass(Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("talk:$i"), padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(q.danish, color = p.ink, fontWeight = FontWeight.SemiBold)
                Text(q.ukrainian, color = p.muted, fontSize = 13.sp)
            }
            SpeakPair(q.danish)
        }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            LinkText("Приклад відповіді ${if (sample) "▴" else "▾"}", "sample:$i") { sample = !sample }
            LinkText("🎤 Моя відповідь ${if (mine) "▴" else "▾"}", "mine:$i") { mine = !mine }
        }
        if (sample) {
            Tinted(Modifier.testTag("sample-answer:$i")) {
                Text(q.answer.danish, color = p.ink, fontSize = 15.sp, lineHeight = 22.sp)
                Text(q.answer.ukrainian, color = p.muted, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 6.dp))
                Row(Modifier.padding(top = 8.dp)) { SpeakPair(q.answer.danish) }
            }
        }
        if (mine) AnswerCheck(graph, "$i", q.danish)
    }
}

@Composable
private fun LinkText(text: String, tag: String, onClick: () -> Unit) {
    Text(
        text,
        color = LocalPalette.current.accent,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick).padding(vertical = 4.dp).testTag(tag),
    )
}

/** The learner says (or types) an answer to [question]; the AI gives a better version, the mistakes and a phrase to add. [i] keys its test tags. */
@Composable
private fun AnswerCheck(graph: AppGraph, i: String, question: String) {
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf("") }
    var listening by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    // What the phone heard is added to the answer, so a longer answer can be said in several goes.
    val listen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        listening = false
        val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (result.resultCode == Activity.RESULT_OK && !heard.isNullOrBlank()) draft = listOf(draft.trim(), heard.trim()).filter { it.isNotEmpty() }.joinToString(" ")
    }
    fun check() {
        error = null
        feedback = null
        checking = true
        scope.launch {
            graph.ai.stream(AiTasks.answerCheck(question, draft))
                .catch { e -> error = (e as? AiException)?.message ?: e.message.orEmpty() }
                .collect { feedback = it }
            checking = false
            if (error == null) graph.repository.recordAction()
        }
    }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        if (!graph.isAiConfigured) {
            Note(NO_AI)
        } else {
            if (listening) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    ListeningMic(TileColors.reading.first)
                    Text("Слухаю… говори данською", color = p.muted, fontSize = 14.sp)
                }
            }
            OutlinedTextField(
                shape = RoundedCornerShape(16.dp),
                value = draft,
                onValueChange = { draft = it },
                label = { Text("Твоя відповідь") },
                placeholder = { Text("Натисни 🎤 і говори, або пиши тут…") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth().testTag("my-answer:$i"),
            )
            note?.let { Note(it, Modifier.padding(top = 6.dp)) }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton("🎤 Говорити", Modifier.weight(1f).testTag("speak-answer:$i"), enabled = !listening && !checking) {
                    note = null
                    listening = true
                    try {
                        listen.launch(recognizeIntent("Говори данською"))
                    } catch (e: ActivityNotFoundException) {
                        listening = false
                        note = NO_RECOGNIZER
                    }
                }
                PrimaryButton("Перевірити", Modifier.weight(1f).testTag("check-answer:$i"), enabled = draft.isNotBlank() && !listening && !checking) { check() }
            }
            val shown = feedback
            when {
                error != null -> Note(error.orEmpty(), Modifier.padding(top = 8.dp).testTag("answer-error:$i"))
                !shown.isNullOrEmpty() -> Tinted(Modifier.testTag("answer-feedback:$i")) {
                    Text("Відгук ШІ", color = p.ink, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp))
                    Text(shown, color = p.ink, fontSize = 15.sp, lineHeight = 22.sp)
                }
                checking -> Thinking("Перевіряю відповідь", Modifier.padding(top = 8.dp), lines = 3)
            }
        }
    }
}

@Composable
private fun Phrases(title: String, phrases: List<Pair<String, String>>) {
    val p = LocalPalette.current
    Glass(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp), padding = 14.dp) {
        Text(title, color = p.ink, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp))
        phrases.forEach { (da, uk) ->
            Column(Modifier.padding(vertical = 5.dp)) {
                Text(da, color = p.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(uk, color = p.muted, fontSize = 13.sp)
            }
        }
    }
}

private const val TINT = 0.07f
private const val EDGE = 0.5f

/** What the examiner says at the start of the conversation; the AI also gets what the pictures show. */
private const val PICTURES_TASK = "Se på billederne, og fortæl, hvad du ser."

private const val NO_AI = "Щоб говорити з ШІ й перевіряти відповіді, вкажи сервер ШІ в Налаштуваннях."

/** How to describe the exam's pictures. */
private val PICTURE_PHRASES = listOf(
    "På billedet kan jeg se …" to "На картинці я бачу …",
    "Til venstre / til højre …" to "Ліворуч / праворуч …",
    "I forgrunden / i baggrunden …" to "На передньому / задньому плані …",
    "Det ligner …" to "Схоже на …",
    "Jeg tror, at de …" to "Я думаю, що вони …",
    "Billederne viser to forskellige sider af …" to "Картинки показують дві різні сторони …",
)

/** Ways to give an opinion and weigh both sides, the core of the conversation. */
private val OPINION_PHRASES = listOf(
    "Jeg synes, at …" to "Я вважаю, що …",
    "Efter min mening …" to "На мою думку …",
    "På den ene side … på den anden side …" to "З одного боку … з іншого боку …",
    "Det er en fordel, at …" to "Перевага в тому, що …",
    "Det er en ulempe, at …" to "Недолік у тому, що …",
    "For eksempel …" to "Наприклад …",
    "Jeg er enig / uenig, fordi …" to "Я згоден / не згоден, бо …",
    "I mit hjemland …" to "У моїй країні …",
)
