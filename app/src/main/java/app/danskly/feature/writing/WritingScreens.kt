package app.danskly.feature.writing

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.R
import app.danskly.core.ai.AiException
import app.danskly.core.ai.AiTasks
import app.danskly.core.ai.ChatMessage
import app.danskly.core.ai.Role
import app.danskly.core.model.Level
import app.danskly.core.navigation.Route
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.DanishLine
import app.danskly.ui.components.Glass
import app.danskly.ui.components.GroupedList
import app.danskly.ui.components.LargeTitle
import app.danskly.ui.components.ListRow
import app.danskly.ui.components.Note
import app.danskly.ui.components.PrimaryButton
import app.danskly.ui.components.ReportAi
import app.danskly.ui.components.SecondaryButton
import app.danskly.ui.components.SectionTitle
import app.danskly.ui.components.SpeakPair
import app.danskly.ui.components.Subtitle
import app.danskly.ui.components.Thinking
import app.danskly.ui.theme.LocalPalette
import app.danskly.ui.theme.TileColors
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch


@Composable
fun WritingListScreen(graph: AppGraph) {
    val tasks = graph.repository.content.writingTasks
    ScreenColumn {
        LargeTitle("Письмо", danish = "Skrivning")
        Subtitle("Обери завдання: прочитай умову, напиши свій текст і отримай перевірку")
        // The learner's level first, then the others.
        val mine = graph.repository.level
        val byLevel = tasks.withIndex().groupBy { it.value.level }
        val levels = (listOf(mine) + Level.entries.filter { it != mine }).mapNotNull { l -> byLevel[l.number]?.let { l to it } }
        levels.forEach { (level, list) ->
            SectionTitle(if (level == mine) "${level.label} · твій рівень" else level.label)
            GroupedList(list) { (i, t) ->
                ListRow(R.drawable.ic_section_writing, t.title, t.task.substringBefore(". ").take(SUBTITLE_LENGTH) + "…", TileColors.writing.first) {
                    graph.navigator.open(Route.Writing(i))
                }
            }
        }
    }
}

/** A writing task with a model answer, useful phrases and AI feedback on the learner's text. */
@Composable
fun WritingScreen(graph: AppGraph, index: Int) {
    val content = graph.repository.content
    val task = content.writingTasks[index]
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    var draft by rememberSaveable(index) { mutableStateOf("") }
    var showSample by remember { mutableStateOf(false) }
    var translation by remember { mutableStateOf<String?>(null) }
    var translating by remember { mutableStateOf(false) }
    var review by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var reviewIsAi by remember { mutableStateOf(false) }

    ScreenColumn {
        LargeTitle(task.title)
        DanishLine(task.titleDanish, Modifier.padding(bottom = 6.dp), fontSize = 16.sp)
        Note("Завдання. ${task.task}")
        SecondaryButton(if (showSample) "Сховати приклад відповіді" else "Приклад відповіді", Modifier.fillMaxWidth().padding(vertical = 6.dp)) { showSample = !showSample }
        if (showSample) {
            Glass(padding = 16.dp) {
                Text(task.sample, color = p.ink, modifier = Modifier.testTag("sample"))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp)) {
                    SpeakPair(task.sample)
                    if (graph.isAiConfigured) {
                        SecondaryButton("Переклад", Modifier.padding(start = 12.dp), enabled = !translating) {
                            translation = null
                            translating = true
                            scope.launch {
                                translation = try {
                                    graph.ai.complete(listOf(ChatMessage(Role.USER, AiTasks.translatePrompt(task.sample)))).text
                                } catch (e: AiException) {
                                    e.message
                                }
                                translating = false
                            }
                        }
                    }
                }
                if (translating) Thinking("Перекладаю", Modifier.padding(top = 10.dp))
                translation?.let { Text(it, color = p.muted, modifier = Modifier.padding(top = 10.dp).testTag("translation")) }
                Text(task.tips, color = p.ink, modifier = Modifier.padding(top = 10.dp))
            }
        }
        SectionTitle("Готові фрази для листа")
        Glass(padding = 16.dp) { content.writingPhrases.forEach { Text(it, color = p.ink, modifier = Modifier.padding(vertical = 3.dp)) } }
        SectionTitle("Твій текст")
        OutlinedTextField(
            shape = RoundedCornerShape(16.dp),
            value = draft,
            onValueChange = { draft = it },
            placeholder = { Text("Напиши свій текст данською…") },
            modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp).testTag("draft"),
        )
        when {
            !graph.isAiConfigured -> Note("Перевірка тексту запрацює, коли в Налаштуваннях буде вказано сервер ШІ.")
            else -> PrimaryButton("Перевірити мій текст", Modifier.fillMaxWidth().padding(top = 10.dp), enabled = !busy) {
                if (draft.trim().length < MIN_TEXT) {
                    review = "Спочатку напиши текст."
                    reviewIsAi = false
                    return@PrimaryButton
                }
                busy = true
                review = null
                reviewIsAi = false
                scope.launch {
                    graph.ai.stream(listOf(ChatMessage(Role.USER, AiTasks.checkWritingPrompt(task, draft))))
                        .catch { e -> review = (e as? AiException)?.message ?: e.message }
                        .collect {
                            review = it
                            reviewIsAi = true
                        }
                    busy = false
                }
            }
        }
        // Dots until the first words of the AI's review arrive.
        if (busy && review == null) Thinking("Перевіряю текст", lines = 4, modifier = Modifier.padding(top = 12.dp))
        review?.let {
            Glass(Modifier.padding(top = 12.dp), padding = 16.dp) {
                Text(it, color = p.ink, fontWeight = FontWeight.Normal, modifier = Modifier.testTag("review"))
                if (reviewIsAi && !busy) ReportAi(it, graph.ai)
            }
        }
    }
}

private const val MIN_TEXT = 20
private const val SUBTITLE_LENGTH = 60
