package app.danskly.feature.words

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.core.ai.AiException
import app.danskly.core.ai.AiTasks
import app.danskly.core.ai.ChatMessage
import app.danskly.core.ai.Role
import app.danskly.core.learning.FormRow
import app.danskly.core.learning.FormsKind
import app.danskly.core.learning.LevelPlan
import app.danskly.core.learning.WordFormsBuilder
import app.danskly.core.learning.WordLevels
import app.danskly.core.model.WordDetails
import app.danskly.core.text.TextTools
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.ExampleRow
import app.danskly.ui.components.Glass
import app.danskly.ui.components.LargeTitle
import app.danskly.ui.components.Note
import app.danskly.ui.components.RowDivider
import app.danskly.ui.components.SecondaryButton
import app.danskly.ui.components.SectionTitle
import app.danskly.ui.components.SpeakButton
import app.danskly.ui.components.SpeakPair
import app.danskly.ui.components.Thinking
import app.danskly.ui.theme.LocalPalette
import java.time.LocalDate
import kotlinx.coroutines.launch

/**
 * Everything about one word: all tenses or forms (from verified tables), when it is used,
 * example sentences with translations (from AI, cached) and examples from the grammar section.
 */
@Composable
fun WordDetailsScreen(graph: AppGraph, danish: String) {
    val repo = graph.repository
    val word = repo.findWord(danish) ?: return
    val progress by repo.progress.collectAsState()
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    // The learner's own (re)generated entry wins; otherwise the ready-made one shipped with the content.
    // Older entries (bundled or cached from the AI) may list every tense; only the four we teach are shown.
    val details = (progress.wordDetails[word.danish] ?: repo.content.details[word.danish])
        ?.let { it.copy(forms = WordFormsBuilder.trimVerbForms(it.forms), examples = WordFormsBuilder.trimVerbExamples(it.examples)) }
    val forms = graph.forms.formsOf(word)

    fun load() {
        loading = true
        error = null
        scope.launch {
            try {
                val reply = graph.ai.complete(listOf(ChatMessage(Role.USER, AiTasks.wordDetailsPrompt(word))), json = true)
                repo.cacheDetails(word, AiTasks.parseWordDetails(reply.text))
            } catch (e: AiException) {
                error = e.message
            }
            loading = false
        }
    }
    if (details == null && graph.isAiConfigured) LaunchedEffect(word.danish) { load() }

    ScreenColumn {
        LargeTitle(word.display)
        Row(Modifier.padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${word.ukrainian} · ${word.topic}", Modifier.weight(1f).padding(end = 8.dp), color = LocalPalette.current.muted)
            SpeakPair(word.display)
        }
        WordLevelPlan(remember(progress) { repo.levelPlan(word) })
        when {
            forms != null -> {
                SectionTitle(if (forms.kind == FormsKind.VERB) "Часи" else "Форми")
                FormTable(forms.rows)
            }
            details != null && details.forms.isNotEmpty() -> {
                SectionTitle("Форми")
                FormTable(details.forms.map { (label, form) -> FormRow(label, form, WordFormsBuilder.TENSE_HINTS[label]) })
            }
        }
        when {
            details != null -> AiDetails(details)
            loading -> Thinking("Готую пояснення й приклади", lines = 5)
            error != null -> Note(error.orEmpty())
            !graph.isAiConfigured -> Note("Приклади від ШІ з’являться, коли в Налаштуваннях буде вказано сервер ШІ.")
        }
        if (graph.isAiConfigured && !loading) {
            SecondaryButton(if (details != null) "Інші приклади" else "Спробувати ще раз", Modifier.fillMaxWidth().padding(top = 10.dp)) { load() }
        }
        // Grammar examples only for the word itself: a phrase without forms gets none, since its first word
        // (often «jeg» or «det») would match sentences that have nothing to do with it.
        val spellings = forms?.spellings ?: listOf(word.verbBase.trim()).filter { ' ' !in it }
        val local = graph.forms.examplesWith(spellings)
        if (local.isNotEmpty()) {
            SectionTitle("Приклади з граматики")
            Glass(padding = 12.dp) { local.forEach { ExampleRow(it.example.danish, it.example.ukrainian, tag = it.section) } }
        }
        SecondaryButton("Видалити це слово", Modifier.fillMaxWidth().padding(top = 16.dp), tint = LocalPalette.current.bad) { confirmDelete = true }
    }
    if (confirmDelete) {
        DeleteWordDialog(word, onDismiss = { confirmDelete = false }) {
            confirmDelete = false
            repo.deleteWord(word)
            graph.navigator.back()
        }
    }
}

/** The word's four levels: the ones it has, when the next can come, and how long the later ones take. */
@Composable
private fun WordLevelPlan(plan: LevelPlan) {
    val p = LocalPalette.current
    Glass(Modifier.padding(bottom = 4.dp).testTag("level-plan"), padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Рівень слова", color = p.ink, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("${plan.box} з ${WordLevels.MAX}", color = p.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        (1..WordLevels.MAX).forEach { level ->
            val has = level <= plan.box
            val next = level == plan.box + 1
            val line = when {
                has -> "Отримано"
                next && plan.nextDay == null -> "Після першої правильної відповіді"
                next -> "Можна отримати: ${dayText(plan.nextDay!!, plan.today)}"
                else -> "Ще через " + plural(LevelPlan.GAPS[level - 1], "день", "дні", "днів") + " після попередньої"
            }
            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(if (has) p.accent else Color.Transparent)
                        .border(2.dp, if (has || next) p.accent else p.line, CircleShape),
                )
                Column(Modifier.padding(start = 12.dp)) {
                    Text(plural(level, "крапка", "крапки", "крапок"), color = if (has || next) p.ink else p.muted, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(line, color = p.muted, fontSize = 13.sp)
                }
            }
        }
        if (plan.countedToday) {
            Text(
                "Сьогодні вже зараховано. Повторювати можна, але нова крапка з’явиться не раніше, ніж ${dayText(plan.nextDay!!, plan.today)}.",
                color = p.muted,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 14.dp).testTag("counted-today"),
            )
        }
    }
}

/** «сьогодні», «завтра» or «24 грудня». */
private fun dayText(day: LocalDate, today: LocalDate): String = when {
    !day.isAfter(today) -> "сьогодні"
    day == today.plusDays(1) -> "завтра"
    else -> TextTools.dayAndMonth(day)
}

@Composable
private fun FormTable(rows: List<FormRow>) {
    val p = LocalPalette.current
    Glass {
        rows.forEachIndexed { i, row ->
            if (i > 0) RowDivider()
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(row.label, color = p.muted, fontSize = 12.sp)
                    Text(row.form, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = p.ink)
                    row.hint?.let { Text(it, color = p.muted, fontSize = 13.sp) }
                }
                SpeakButton(WordFormsBuilder.spoken(row.form.removeSuffix(" …")))
            }
        }
    }
}

@Composable
private fun AiDetails(d: WordDetails) {
    val p = LocalPalette.current
    if (d.usage.isNotBlank()) {
        SectionTitle("Коли вживається")
        Glass(padding = 16.dp) { Text(d.usage, color = p.ink) }
    }
    SectionTitle("Приклади речень")
    Glass(padding = 12.dp) { d.examples.forEach { ExampleRow(it.danish, it.ukrainian, tag = it.label.ifBlank { null }) } }
    if (d.phrases.isNotEmpty()) {
        SectionTitle("Сталі вирази")
        Glass(padding = 12.dp) { d.phrases.forEach { ExampleRow(it.danish, it.ukrainian) } }
    }
}
