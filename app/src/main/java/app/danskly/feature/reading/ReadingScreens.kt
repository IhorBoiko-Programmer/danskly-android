package app.danskly.feature.reading

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.core.model.Level
import app.danskly.core.model.Settings
import app.danskly.core.navigation.Route
import app.danskly.core.text.TextTools
import app.danskly.feature.exercises.OptionButton
import app.danskly.feature.exercises.OptionState
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.Chip
import app.danskly.ui.components.DanishLine
import app.danskly.ui.components.Glass
import app.danskly.ui.components.GroupedList
import app.danskly.ui.components.LargeTitle
import app.danskly.ui.components.ListRow
import app.danskly.ui.components.PrimaryButton
import app.danskly.ui.components.SecondaryButton
import app.danskly.ui.components.SectionTitle
import app.danskly.ui.components.SpeakPair
import app.danskly.ui.components.Subtitle
import app.danskly.ui.theme.LocalPalette
import app.danskly.ui.theme.TileColors
import kotlin.math.roundToInt

@Composable
fun ReadingListScreen(graph: AppGraph) {
    val progress by graph.repository.progress.collectAsState()
    val texts = graph.repository.content.reading
    ScreenColumn {
        LargeTitle("Читання й слухання", danish = "Læsning og lytning")
        Subtitle("Короткі тексти з життя в Данії: читай або слухай і відповідай на питання")
        // The learner's level first, then the others.
        val mine = graph.repository.level
        val byLevel = texts.withIndex().groupBy { it.value.level }
        val levels = (listOf(mine) + Level.entries.filter { it != mine }).mapNotNull { l -> byLevel[l.number]?.let { l to it } }
        levels.forEach { (level, list) ->
            SectionTitle(if (level == mine) "${level.label} · твій рівень" else level.label)
            GroupedList(list) { (i, t) ->
                val score = progress.readingScores[i]?.let { " · ✓ $it/${t.questions.size}" }.orEmpty()
                ListRow(t.icon, t.title, t.kind + score, TileColors.reading.first, danish = t.titleDanish) { graph.navigator.open(Route.Reading(i)) }
            }
        }
    }
}

/** A text with comprehension questions; 🔊 reads it aloud (without the speakers' names in dialogues). */
@Composable
fun ReadingScreen(graph: AppGraph, index: Int) {
    val repo = graph.repository
    val text = repo.content.reading[index]
    val progress by repo.progress.collectAsState()
    val p = LocalPalette.current
    val spoken = remember(index) { TextTools.withoutSpeakerNames(text.danish) }
    var translated by remember { mutableStateOf(false) }
    var tapped by remember(index) { mutableStateOf<Tap?>(null) }
    var checked by remember { mutableStateOf(false) }
    val answers = remember { mutableStateMapOf<Int, Int>() }
    // Options are shuffled once per visit; option 0 in the data is always the right one.
    val order = remember(index) { text.questions.map { q -> q.options.indices.shuffled(graph.random) } }
    val score = text.questions.indices.count { answers[it] == 0 }

    ScreenColumn {
        LargeTitle(text.title)
        DanishLine(text.titleDanish, fontSize = 16.sp)
        Subtitle(text.kind)
        Text("👆 Натисни на слово, щоб побачити переклад", color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
        val size = progress.settings.readingSize
        TextSizeRow(size) { next -> graph.repository.updateSettings { it.copy(readingSize = next) } }
        Glass(Modifier.padding(vertical = 8.dp), padding = 16.dp) {
            if (translated) {
                Text(text.ukrainian, color = p.ink, fontSize = 16.sp * size, lineHeight = 24.sp * size, modifier = Modifier.testTag("reading-translation"))
            } else {
                TappableText(text.danish, tapped, onTap = { tapped = if (tapped == it) null else it }, scale = size) { tap ->
                    WordCard(graph, tap, spoken) { tapped = null }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
                SpeakPair(spoken)
                Text(
                    if (translated) "Показати данською" else "Показати переклад",
                    color = p.accent,
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .clickable(role = Role.Button) { translated = !translated }
                        .padding(6.dp)
                        .testTag("translate-toggle"),
                )
            }
        }
        SectionTitle("Питання", "Spørgsmål")
        text.questions.forEachIndexed { qi, q ->
            Column(Modifier.padding(bottom = 14.dp)) {
                Text("${qi + 1}. ${q.question}", fontWeight = FontWeight.SemiBold, color = p.ink)
                Text(q.hint, color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
                order[qi].forEach { oi ->
                    val state = when {
                        !checked -> if (answers[qi] == oi) OptionState.SELECTED else OptionState.OPEN
                        oi == 0 -> OptionState.RIGHT
                        answers[qi] == oi -> OptionState.WRONG
                        else -> OptionState.DIMMED
                    }
                    OptionButton(q.options[oi], state) { answers[qi] = oi }
                }
            }
        }
        if (checked) {
            Glass(padding = 16.dp) {
                Text("Результат: $score з ${text.questions.size}", fontWeight = FontWeight.Bold, color = if (score == text.questions.size) p.ok else p.bad)
                Text(if (score == text.questions.size) "Усе правильно!" else "Перечитай або переслухай текст і подивись, де відповідь.", color = p.ink)
            }
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton("Ще раз", Modifier.weight(1f)) {
                    answers.clear()
                    checked = false
                }
                PrimaryButton("Наступний текст", Modifier.weight(1f)) { graph.navigator.replace(Route.Reading((index + 1) % repo.content.reading.size)) }
            }
        } else {
            PrimaryButton("Перевірити відповіді", Modifier.fillMaxWidth(), enabled = answers.size == text.questions.size) {
                checked = true
                repo.saveReadingScore(index, text.questions.indices.count { answers[it] == 0 })
            }
        }
    }
}

/** Smaller and bigger text for the reading text, remembered for every text. */
@Composable
private fun TextSizeRow(size: Float, onChange: (Float) -> Unit) {
    val p = LocalPalette.current
    val sizes = Settings.READING_SIZES
    val at = sizes.indexOfFirst { it >= size - SIZE_EPSILON }.coerceAtLeast(0)
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Розмір тексту", color = p.muted, fontSize = 13.sp)
        Chip("A−", modifier = Modifier.testTag("text-smaller")) { onChange(sizes[(at - 1).coerceAtLeast(0)]) }
        Text("${(size * PERCENT).roundToInt()} %", color = p.ink, fontSize = 13.sp, modifier = Modifier.testTag("text-size"))
        Chip("A+", modifier = Modifier.testTag("text-bigger")) { onChange(sizes[(at + 1).coerceAtMost(sizes.lastIndex)]) }
    }
}

private const val SIZE_EPSILON = 0.01f
private const val PERCENT = 100
