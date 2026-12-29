package app.danskly.feature.photo

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import app.danskly.AppGraph
import app.danskly.R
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
import app.danskly.ui.components.Glass
import app.danskly.ui.components.LargeTitle
import app.danskly.ui.components.Note
import app.danskly.ui.components.PrimaryButton
import app.danskly.ui.components.SecondaryButton
import app.danskly.ui.components.SectionTitle
import app.danskly.ui.components.Subtitle
import app.danskly.ui.components.Thinking
import app.danskly.ui.components.tileEdge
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
        Row(Modifier.padding(top = 14.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SourceTile(R.drawable.ic_camera, "Камера", "Сфотографувати текст", "source:camera", !busy, Modifier.weight(1f)) {
                start {
                    val uri = newPhotoUri(context)
                    photoUri = uri
                    camera.launch(uri)
                }
            }
            SourceTile(R.drawable.ic_image, "Галерея", "Вибрати готове фото", "source:gallery", !busy, Modifier.weight(1f)) {
                start { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            }
        }
        // While the phone or the AI is still working: the step and typing dots.
        status?.let { if (it == READING || it == FIXING) Thinking(it.removeSuffix("…"), Modifier.padding(top = 10.dp)) else Note(it, Modifier.padding(top = 10.dp)) }
        OutlinedTextField(
            shape = RoundedCornerShape(16.dp),
            value = text,
            onValueChange = { text = it },
            label = { Text("Текст") },
            placeholder = { Text("…або встав сюди будь-який данський текст") },
            minLines = 3,
            maxLines = 8,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).testTag("photo-text"),
        )
        if (found.isNotEmpty()) {
            val fresh = found.filter { it.known == null }
            val inDictionary = found.filter { it.known != null }
            if (fresh.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().padding(top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Нові слова · ${fresh.size}", Modifier.weight(1f), color = p.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    val all = fresh.all { it.text in selected }
                    Text(
                        if (all) "Зняти вибір" else "Вибрати всі",
                        Modifier.clip(RoundedCornerShape(8.dp)).clickable { selected = if (all) emptySet() else fresh.map { it.text }.toSet() }.padding(6.dp).testTag("select-all"),
                        color = p.accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text("Торкнись слів, які хочеш вивчити — ШІ перекладе їх і додасть у теми.", color = p.muted, fontSize = 13.sp, lineHeight = 17.sp)
                FlowRow(
                    Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    fresh.forEach { w ->
                        WordChip(w.text, picked = w.text in selected, tag = "pick:${w.text}") {
                            selected = if (w.text in selected) selected - w.text else selected + w.text
                        }
                    }
                }
            }
            val chosen = found.filter { it.known == null && it.text in selected }.map { it.text }
            if (!graph.isAiConfigured) Note("Щоб перекласти слова, вкажи сервер ШІ в Налаштуваннях.")
            PrimaryButton(
                if (chosen.isEmpty()) "Вибери слова, щоб перекласти" else "Перекласти вибрані (${chosen.size})",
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
            if (inDictionary.isNotEmpty()) {
                Text("Уже в словнику · ${inDictionary.size}", color = p.muted, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 20.dp))
                FlowRow(
                    Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    inDictionary.forEach { w ->
                        val known = w.known!!
                        WordChip(w.text, picked = false, quiet = true, tag = "known:${w.text}") { graph.navigator.open(Route.WordDetails(known.danish)) }
                    }
                }
            }
        }
        if (proposals.isNotEmpty()) {
            SectionTitle("Перевір переклад")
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

/** Camera or gallery: a big emoji, a name and a line about it, all centred. */
@Composable
private fun SourceTile(@DrawableRes icon: Int, title: String, about: String, tag: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .fillMaxHeight()
            .alpha(if (enabled) 1f else 0.5f)
            .clip(shape)
            .background(p.glass)
            .border(1.dp, tileEdge(), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = 18.dp, horizontal = 10.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(52.dp).clip(CircleShape).background(p.accent.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = null, tint = p.accent, modifier = Modifier.size(26.dp))
        }
        Text(title, color = p.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
        Text(about, color = p.muted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 2.dp))
    }
}

/** A word of the text: picked ones get an accent outline and a tick; words already in the dictionary are quieter. */
@Composable
private fun WordChip(text: String, picked: Boolean, tag: String, quiet: Boolean = false, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(50)
    Text(
        if (picked) "✓ $text" else text,
        Modifier
            .clip(shape)
            .background(p.glass)
            .border(if (picked) 1.5.dp else 1.dp, if (picked) p.accent else p.line, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { selected = picked }
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag(tag),
        color = when {
            picked -> p.accent
            quiet -> p.muted
            else -> p.ink
        },
        fontSize = if (quiet) 14.sp else 15.sp,
        fontWeight = if (picked) FontWeight.SemiBold else FontWeight.Normal,
    )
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
