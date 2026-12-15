package app.danskly.feature.reading

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.core.model.Example
import app.danskly.core.model.Level
import app.danskly.core.model.Settings
import app.danskly.core.navigation.Route
import app.danskly.core.text.TextTools
import app.danskly.feature.exercises.OptionButton
import app.danskly.feature.exercises.OptionState
import app.danskly.ui.ScreenColumn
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
        LargeTitle("Читання", danish = "Læsning")
        Subtitle("Короткі тексти з життя в Данії: читай, слухай за бажанням і відповідай на питання")
        // Conversation topics for the oral exam come first: a text, its words and questions to talk about.
        val (topics, others) = texts.withIndex().partition { it.value.isTopic }
        if (topics.isNotEmpty()) {
            SectionTitle("Теми для розмови · ПД3")
            Text(
                "Як на усному іспиті: прочитай текст, вивчи слова й відповідай уголос на питання — з аргументами за і проти",
                color = LocalPalette.current.muted,
                fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 8.dp).testTag("topics-note"),
            )
            GroupedList(topics) { (i, t) ->
                val score = progress.readingScores[i]?.let { " · ✓ $it/${t.questions.size}" }.orEmpty()
                ListRow(t.icon, t.title, t.titleDanish + score, TileColors.reading.first) { graph.navigator.open(Route.Reading(i)) }
            }
        }
        // The learner's level first, then the others.
        val mine = graph.repository.level
        val byLevel = others.groupBy { it.value.level }
        val levels = (listOf(mine) + Level.entries.filter { it != mine }).mapNotNull { l -> byLevel[l.number]?.let { l to it } }
        levels.forEach { (level, list) ->
            SectionTitle(if (level == mine) "${level.label} · твій рівень" else level.label)
            GroupedList(list) { (i, t) ->
                val score = progress.readingScores[i]?.let { " · ✓ $it/${t.questions.size}" }.orEmpty()
                ListRow(t.icon, t.title, t.kind + score, TileColors.reading.first) { graph.navigator.open(Route.Reading(i)) }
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
        val size = progress.settings.readingSize
        ReadingToolbar(size) { next -> graph.repository.updateSettings { it.copy(readingSize = next) } }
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
        if (text.words.isNotEmpty()) TopicWords(text.words)
        SectionTitle(if (text.isTopic) "Питання до тексту" else "Питання")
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
            if (text.isTopic) TalkAbout(text.talk)
            Glass(Modifier.padding(top = if (text.isTopic) 12.dp else 0.dp), padding = 16.dp) {
                Text("Результат: $score з ${text.questions.size}", fontWeight = FontWeight.Bold, color = if (score == text.questions.size) p.ok else p.bad)
                Text(if (score == text.questions.size) "Усе правильно!" else "Перечитай або переслухай текст і подивись, де відповідь.", color = p.ink)
            }
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton("На головну", Modifier.weight(1f)) { graph.navigator.home() }
                PrimaryButton(if (text.isTopic) "Наступна тема" else "Наступний текст", Modifier.weight(1f)) { graph.navigator.replace(Route.Reading((index + 1) % repo.content.reading.size)) }
            }
        } else {
            PrimaryButton("Перевірити відповіді", Modifier.fillMaxWidth(), enabled = answers.size == text.questions.size) {
                checked = true
                repo.saveReadingScore(index, text.questions.indices.count { answers[it] == 0 })
            }
        }
    }
}

/** The key words of a topic: Danish, tap 🔊 to hear, Ukrainian under it. */
@Composable
private fun TopicWords(words: List<Example>) {
    val p = LocalPalette.current
    SectionTitle("Слова до теми")
    Glass(Modifier.fillMaxWidth().padding(bottom = 8.dp), padding = 14.dp) {
        words.forEachIndexed { i, w ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).testTag("topic-word:$i"), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(w.danish, color = p.ink, fontWeight = FontWeight.SemiBold)
                    Text(w.ukrainian, color = p.muted, fontSize = 13.sp)
                }
                SpeakPair(w.danish)
            }
        }
    }
}

/**
 * After the questions on the text: what an examiner could ask next. The learner answers aloud,
 * with an opinion, a reason, an example and the other side.
 */
@Composable
private fun TalkAbout(talk: List<Example>) {
    val p = LocalPalette.current
    SectionTitle("Поговоримо")
    Text(
        "Відповідай уголос, 3–4 речення: твоя думка → чому → приклад → а що скажуть інші",
        color = p.muted,
        fontSize = 13.sp,
        modifier = Modifier.padding(bottom = 8.dp),
    )
    talk.forEachIndexed { i, q ->
        Glass(Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("talk:$i"), padding = 14.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(q.danish, color = p.ink, fontWeight = FontWeight.SemiBold)
                    Text(q.ukrainian, color = p.muted, fontSize = 13.sp)
                }
                SpeakPair(q.danish)
            }
        }
    }
    Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
        Text("Корисні вирази", color = p.ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 6.dp))
        OPINION_PHRASES.forEach { (da, uk) ->
            Text(buildString { append(da); append(" — "); append(uk) }, color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp))
        }
    }
}

/** Ways to give an opinion and weigh both sides, the core of the PD3 conversation. */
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

/**
 * One frosted bar above the text: the hint to tap a word on the left, and the text size on the right —
 * a small and a big "A" around the current size, like the controls in a reading app.
 */
@Composable
private fun ReadingToolbar(size: Float, onChange: (Float) -> Unit) {
    val p = LocalPalette.current
    val sizes = Settings.READING_SIZES
    val at = sizes.indexOfFirst { it >= size - SIZE_EPSILON }.coerceAtLeast(0)
    Glass(Modifier.fillMaxWidth().padding(top = 10.dp), padding = 10.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(p.accent.copy(alpha = HINT_ALPHA)), contentAlignment = Alignment.Center) {
                Text("👆", fontSize = 18.sp)
            }
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text("Натисни на слово", color = p.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("і побачиш переклад", color = p.muted, fontSize = 12.sp)
            }
            // The size control: [ A | 100 % | A ] in one rounded pill.
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(p.ink.copy(alpha = PILL_ALPHA)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SizeButton("A", 13.sp, "Менший текст", at > 0, Modifier.testTag("text-smaller")) { onChange(sizes[at - 1]) }
                Text("${(size * PERCENT).roundToInt()}%", color = p.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(42.dp).testTag("text-size"), textAlign = TextAlign.Center)
                SizeButton("A", 20.sp, "Більший текст", at < sizes.lastIndex, Modifier.testTag("text-bigger")) { onChange(sizes[at + 1]) }
            }
        }
    }
}

@Composable
private fun SizeButton(letter: String, fontSize: TextUnit, label: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClickLabel = label, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Text(letter, color = if (enabled) p.accent else p.muted.copy(alpha = DISABLED_ALPHA), fontSize = fontSize, fontWeight = FontWeight.Bold)
    }
}

private const val SIZE_EPSILON = 0.01f
private const val PERCENT = 100
private const val HINT_ALPHA = 0.16f
private const val PILL_ALPHA = 0.07f
private const val DISABLED_ALPHA = 0.5f
