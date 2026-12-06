package app.danskly.feature.photo

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import app.danskly.AppGraph
import app.danskly.core.ai.AiException
import app.danskly.core.ai.AiTasks
import app.danskly.core.ai.ChatMessage
import app.danskly.core.ai.Role as ChatRole
import app.danskly.core.learning.AddWordResult
import app.danskly.core.learning.LearningRepository
import app.danskly.core.model.Word
import app.danskly.core.navigation.Route
import app.danskly.core.photo.PhotoText
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.Chip
import app.danskly.ui.components.Glass
import app.danskly.ui.components.LargeTitle
import app.danskly.ui.components.Note
import app.danskly.ui.components.PrimaryButton
import app.danskly.ui.components.SecondaryButton
import app.danskly.ui.components.SectionTitle
import app.danskly.ui.components.Subtitle
import app.danskly.ui.components.Thinking
import app.danskly.ui.theme.LocalPalette
import java.io.File
import kotlinx.coroutines.launch

/**
 * "Слова з фото": take or pick a photo of a Danish text (or paste one), tap the new words,
 * let the AI give their dictionary form and translation, and add them to «Мої слова».
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhotoWordsScreen(graph: AppGraph) {
    val repo = graph.repository
    val p = LocalPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var status by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var proposals by remember { mutableStateOf<List<Word>>(emptyList()) }
    var added by remember { mutableIntStateOf(0) }
    var into by remember { mutableStateOf<List<String>>(emptyList()) }
    var photoUri by remember { mutableStateOf<Uri?>(null) }
    val photo = remember { PhotoText(repo.allWords, graph.forms) }
    val found = remember(text, repo.allWords.size) { photo.find(text) }

    /** Lets the AI fix the recognizer's mistakes (ø read as o, b as d…); keeps the raw text if that fails. */
    suspend fun fixWithAi(recognized: String): String? {
        status = FIXING
        return try {
            val reply = graph.ai.complete(listOf(ChatMessage(ChatRole.USER, AiTasks.ocrFixPrompt(recognized))))
            text = PhotoText.acceptFix(recognized, reply.text)
            if (text != recognized) FIXED else null
        } catch (e: AiException) {
            null
        }
    }

    fun read(image: String) {
        busy = true
        status = READING
        scope.launch {
            status = try {
                val recognized = graph.textReader.read(image).trim()
                if (recognized.isEmpty()) {
                    NO_TEXT
                } else {
                    text = recognized
                    selected = emptySet()
                    proposals = emptyList()
                    if (graph.isAiConfigured) fixWithAi(recognized) else null
                }
            } catch (e: Exception) {
                "$CANNOT_READ\n(${e.message ?: e.javaClass.simpleName})"
            }
            busy = false
        }
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) read(photoUri.toString()) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) read(uri.toString()) }
    fun start(open: () -> Unit) = try {
        open()
    } catch (e: ActivityNotFoundException) {
        status = NO_APP
    }

    ScreenColumn {
        LargeTitle("Слова з фото", danish = "Ord fra et foto")
        Subtitle("Сфотографуй лист, оголошення чи сторінку підручника, а потім вибери слова для свого словника.")
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton("📷 Камера", Modifier.weight(1f), enabled = !busy) {
                start {
                    val uri = newPhotoUri(context)
                    photoUri = uri
                    camera.launch(uri)
                }
            }
            SecondaryButton("🖼️ Галерея", Modifier.weight(1f), enabled = !busy) {
                start { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            }
        }
        // While the phone or the AI is still working: the step and typing dots.
        status?.let { if (it == READING || it == FIXING) Thinking(it.removeSuffix("…"), Modifier.padding(top = 10.dp)) else Note(it, Modifier.padding(top = 10.dp)) }
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("Текст") },
            placeholder = { Text("…або встав сюди будь-який данський текст") },
            minLines = 3,
            maxLines = 8,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).testTag("photo-text"),
        )
        if (found.isNotEmpty()) {
            SectionTitle("Слова в тексті", "Ord i teksten")
            Text("Натисни на нові слова, щоб вибрати їх. ✓ — слово вже є в словнику: натисни, щоб відкрити.", color = p.muted, fontSize = 13.sp, lineHeight = 17.sp)
            FlowRow(
                Modifier.fillMaxWidth().padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                found.forEach { w ->
                    val known = w.known
                    if (known != null) {
                        Chip("✓ ${w.text}", modifier = Modifier.testTag("known:${w.text}")) { graph.navigator.open(Route.WordDetails(known.danish)) }
                    } else {
                        Chip(w.text, selected = w.text in selected, modifier = Modifier.testTag("pick:${w.text}")) {
                            selected = if (w.text in selected) selected - w.text else selected + w.text
                        }
                    }
                }
            }
            val chosen = found.filter { it.known == null && it.text in selected }.map { it.text }
            if (!graph.isAiConfigured) Note("Щоб перекласти слова, вкажи сервер ШІ в Налаштуваннях.")
            PrimaryButton(
                if (chosen.isEmpty()) "Вибери слова, щоб перекласти" else "✨ Перекласти вибрані (${chosen.size})",
                Modifier.fillMaxWidth(),
                enabled = chosen.isNotEmpty() && !busy && graph.isAiConfigured,
            ) {
                busy = true
                message = TRANSLATING
                added = 0
                scope.launch {
                    message = try {
                        val topics = repo.wordTopics()
                        val reply = graph.ai.complete(listOf(ChatMessage(ChatRole.USER, AiTasks.photoWordsPrompt(chosen, text, topics))), json = true)
                        // Each word goes to the topic it fits, or to «Мої слова».
                        proposals = AiTasks.parseNewWords(reply.text, LearningRepository.MY_WORDS, topics).map {
                            if (it.topic != LearningRepository.MY_WORDS) it else it.copy(topic = repo.suggestTopic(it.danish, it.ukrainian))
                        }
                        if (proposals.isEmpty()) NOTHING_BACK else null
                    } catch (e: AiException) {
                        e.message
                    }
                    busy = false
                }
            }
        }
        if (proposals.isNotEmpty()) {
            SectionTitle("Перевір переклад", "Tjek oversættelsen")
            Glass(Modifier.fillMaxWidth(), padding = 4.dp) {
                proposals.forEach { w ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(w.display, fontWeight = FontWeight.SemiBold, color = p.ink)
                            Text(w.ukrainian, color = p.muted, fontSize = 14.sp)
                            Text("→ ${w.topic}", color = p.accent, fontSize = 13.sp, modifier = Modifier.testTag("topic:${w.danish}"))
                        }
                        Text(
                            "✕",
                            Modifier.clip(CircleShape).clickable(onClickLabel = "Прибрати") { proposals = proposals - w }.padding(12.dp).testTag("remove:${w.danish}"),
                            color = p.muted,
                        )
                    }
                }
            }
            PrimaryButton("Додати слова (${proposals.size})", Modifier.fillMaxWidth().padding(top = 10.dp)) {
                val results = proposals.map { repo.addCustomWord(it) }
                into = results.filterIsInstance<AddWordResult.Added>().map { it.word.topic }.distinct()
                added = results.count { it is AddWordResult.Added }
                val already = results.size - added
                message = listOfNotNull("Додано слів: $added".takeIf { added > 0 }, "Уже були в словнику: $already".takeIf { already > 0 }).joinToString(" · ")
                proposals = emptyList()
                selected = emptySet()
            }
        }
        message?.let { if (it == TRANSLATING) Thinking(it.removeSuffix("…"), Modifier.padding(top = 10.dp)) else Note(it, Modifier.padding(top = 10.dp)) }
        // A way into each topic the new words went to.
        if (added > 0) {
            into.forEach { t ->
                SecondaryButton("Відкрити «$t» ›", Modifier.fillMaxWidth().padding(top = 8.dp)) { graph.navigator.open(Route.Topic(t)) }
            }
        }
    }
}

/** A fresh file the camera app writes the photo into, shared through the app's FileProvider. */
private fun newPhotoUri(context: Context): Uri {
    val file = File(File(context.cacheDir, "photos").apply { mkdirs() }, "photo.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
}

const val READING = "Читаю текст з фото…"
const val NO_TEXT = "На фото не знайшлося тексту. Спробуй сфотографувати ближче."
const val CANNOT_READ = "Не вдалося прочитати фото."
const val NO_APP = "На телефоні немає програми для фото."
const val TRANSLATING = "Перекладаю слова…"
const val FIXING = "Виправляю помилки розпізнавання…"
const val FIXED = "ШІ виправив помилки розпізнавання. Перевір текст і за потреби виправ."
const val NOTHING_BACK = "ШІ не повернув жодного слова, спробуй ще раз."
