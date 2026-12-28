package app.danskly.feature.words

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.R
import app.danskly.core.ai.AiException
import app.danskly.core.ai.AiTasks
import app.danskly.core.ai.ChatMessage
import app.danskly.core.ai.Role as ChatRole
import app.danskly.core.exercise.PASS_PERCENT
import app.danskly.core.learning.AddWordResult
import app.danskly.core.learning.CustomWordFactory
import app.danskly.core.learning.LearningRepository
import app.danskly.core.learning.NewWordResult
import app.danskly.core.learning.WordFrequency
import app.danskly.core.learning.WordKind
import app.danskly.core.learning.WordLevels
import app.danskly.core.learning.WordOrder
import app.danskly.core.learning.WordSearch
import app.danskly.core.model.LabeledExample
import app.danskly.core.model.Level
import app.danskly.core.model.Progress
import app.danskly.core.model.Topic
import app.danskly.core.model.Word
import app.danskly.core.navigation.Route
import app.danskly.feature.today.FlipCard
import app.danskly.feature.today.HiddenUntil
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.Chip
import app.danskly.ui.components.DanishLine
import app.danskly.ui.components.EmptyState
import app.danskly.ui.components.Glass
import app.danskly.ui.components.ICON_TINT
import app.danskly.ui.components.LargeTitle
import app.danskly.ui.components.LocalSpeaker
import app.danskly.ui.components.Note
import app.danskly.ui.components.PrimaryButton
import app.danskly.ui.components.QuietToast
import app.danskly.ui.components.RowDivider
import app.danskly.ui.components.SecondaryButton
import app.danskly.ui.components.SectionTitle
import app.danskly.ui.components.SpeakButton
import app.danskly.ui.components.SpeakPair
import app.danskly.ui.components.Subtitle
import app.danskly.ui.components.Thinking
import app.danskly.ui.components.TrackTitle
import app.danskly.ui.components.WholeWordsText
import app.danskly.ui.components.iconBrush
import app.danskly.ui.components.rememberKeptList
import app.danskly.ui.components.tileEdge
import app.danskly.ui.theme.LocalPalette
import app.danskly.ui.theme.TileColors
import kotlinx.coroutines.launch

@Composable
fun TopicsScreen(graph: AppGraph) {
    val repo = graph.repository
    val progress by repo.progress.collectAsState()
    ScreenColumn {
        LargeTitle("Слова", danish = "Ord")
        Subtitle("${plural(repo.words.size, "слово", "слова", "слів")} · ${plural(repo.topics.size, "тема", "теми", "тем")}")
        // A search bar on top, then the four ways in as one even row of tiles, instead of a long list.
        SearchBar { graph.navigator.open(Route.Search) }
        // «Мої слова» is always the fourth tile, even before the first word of one's own.
        val mine = LearningRepository.MY_WORDS
        val myWords = repo.wordsIn(mine)
        Row(Modifier.padding(top = 12.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val c = TileColors.list
            ActionTile(R.drawable.ic_add, "Додати", "своє слово", c[0]) { graph.navigator.open(Route.AddWord(null)) }
            ActionTile(R.drawable.ic_camera, "З фото", "нові слова", c[1]) { graph.navigator.open(Route.PhotoWords) }
            ActionTile(R.drawable.ic_list, "Усі слова", "${repo.words.size}", c[2]) { graph.navigator.open(Route.Topic(null)) }
            val note = when {
                myWords.isEmpty() -> "порожньо"
                progress.isTopicDone(mine, myWords) -> "✓ пройдено"
                else -> "${myWords.count { progress.isKnown(it) }} з ${myWords.size}"
            }
            ActionTile(R.drawable.ic_star, mine, note, c[3]) { graph.navigator.open(Route.Topic(mine)) }
        }
        val goal = progress.settings.goal
        if (goal != null && repo.recommendedTopics.isNotEmpty()) {
            SectionTitle("Для тебе · ${goal.emoji} ${goal.title}")
            TopicGrid(repo.recommendedTopics, { topicColor(repo, it.name) }) { topic, color ->
                TopicTile(topic, repo.wordsIn(topic.name), progress, color) { graph.navigator.open(Route.Topic(topic.name)) }
            }
        }
        repo.topicGroups.forEachIndexed { g, group ->
            SectionTitle(group.name)
            TopicGrid(group.topics, { groupColor(g) }) { topic, color ->
                TopicTile(topic, repo.wordsIn(topic.name), progress, color) { graph.navigator.open(Route.Topic(topic.name)) }
            }
        }
    }
}

/** «1 слово», «3 слова», «12 слів». */
fun plural(n: Int, one: String, few: String, many: String): String = "$n " + when {
    n % 10 == 1 && n % 100 != 11 -> one
    n % 10 in 2..4 && n % 100 !in 12..14 -> few
    else -> many
}

/**
 * How far the learner is in a topic («12 з 49», all levels together), as a number and a bar, and how many of
 * its words are of each level, easier ones first in the list below.
 */
@Composable
private fun TopicCount(known: Int, words: List<Word>) {
    val p = LocalPalette.current
    val total = words.size
    Glass(Modifier.padding(top = 4.dp, bottom = 12.dp).testTag("topic-count"), padding = 16.dp) {
        // Everything centred: the count, the bar and the levels under it.
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$known з $total", color = p.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Box(Modifier.padding(top = 12.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(p.line)) {
                if (total > 0) Box(Modifier.fillMaxHeight().fillMaxWidth(known / total.toFloat()).clip(RoundedCornerShape(50)).background(p.accent))
            }
            val levels = words.filter { it.hasLevel }.groupingBy { it.level }.eachCount().toSortedMap()
            if (levels.size > 1) {
                Row(Modifier.padding(top = 14.dp).testTag("topic-levels"), verticalAlignment = Alignment.CenterVertically) {
                    levels.entries.forEachIndexed { i, (level, count) ->
                        if (i > 0) Spacer(Modifier.width(14.dp))
                        LevelPill(level)
                        Text("$count", Modifier.padding(start = 6.dp), color = p.muted, fontSize = 13.sp)
                    }
                }
                Text("Легші слова — першими", Modifier.padding(top = 8.dp), color = p.muted, fontSize = 12.sp)
            }
        }
    }
}

/** A word's level as a small outlined pill: green for the easiest, amber, orange for the hardest. */
@Composable
internal fun LevelPill(level: Int) {
    val color = levelColor(level)
    Text(
        Level.of(level).cefr,
        Modifier
            .clip(RoundedCornerShape(50))
            .border(1.dp, color.copy(alpha = PILL_EDGE), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .testTag("level:$level"),
        color = color,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
    )
}

/** Two ways to learn with cards, side by side: «Писати» or «Відкривати». */
@Composable
private fun CardMode(write: Boolean, modifier: Modifier, onChange: (Boolean) -> Unit) {
    val p = LocalPalette.current
    val haptic = LocalHapticFeedback.current
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(p.glass)
            .border(1.dp, p.line, RoundedCornerShape(50))
            .padding(4.dp),
    ) {
        listOf(true to "Писати", false to "Відкривати").forEach { (mode, label) ->
            val on = mode == write
            Text(
                label,
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (on) p.accent else Color.Transparent)
                    .clickable(role = Role.Tab) {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onChange(mode)
                    }
                    .semantics { selected = on }
                    .padding(vertical = 10.dp)
                    .testTag(if (mode) "mode:write" else "mode:flip"),
                color = if (on) Color.White else p.muted,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** «Українська → Данська» under the mode switch; a tap turns the cards the other way. */
@Composable
private fun Direction(fromDanish: Boolean, onSwap: () -> Unit) {
    val p = LocalPalette.current
    val (from, to) = if (fromDanish) "Данська" to "Українська" else "Українська" to "Данська"
    Box(Modifier.fillMaxWidth().padding(bottom = 12.dp), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .clip(RoundedCornerShape(50))
                .clickable(onClickLabel = "Змінити напрямок", role = Role.Button, onClick = onSwap)
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .testTag("direction"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(from, color = p.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text("  ⇄  ", color = p.accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(to, color = p.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** A round button with two crossing arrows: cards in a random order, lit while on. */
@Composable
private fun ShuffleButton(on: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    val haptic = LocalHapticFeedback.current
    val tint = if (on) p.accent else p.muted
    Box(
        Modifier
            .padding(start = 10.dp)
            .size(48.dp)
            .clip(CircleShape)
            .background(if (on) p.accent.copy(alpha = PILL_FILL) else p.glass)
            .border(1.dp, if (on) p.accent else p.line, CircleShape)
            .clickable(role = Role.Switch) {
                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onClick()
            }
            .semantics {
                contentDescription = "Вперемішку"
                selected = on
            }
            .testTag("shuffle"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(20.dp)) {
            val w = size.width
            val sw = w * SHUFFLE_STROKE
            fun arrow(from: Offset, to: Offset) {
                drawLine(tint, from, to, strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, to, Offset(to.x - w * 0.2f, to.y), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, to, Offset(to.x, to.y + if (to.y < from.y) w * 0.2f else -w * 0.2f), strokeWidth = sw, cap = StrokeCap.Round)
            }
            arrow(Offset(w * 0.1f, w * 0.85f), Offset(w * 0.88f, w * 0.12f))
            arrow(Offset(w * 0.1f, w * 0.15f), Offset(w * 0.88f, w * 0.88f))
        }
    }
}

private const val SHUFFLE_STROKE = 0.1f

/** «ТОП-100» / «ТОП-1000» as a quiet pill in the theme's colour, beside the level. */
@Composable
private fun FrequencyPill(text: String) {
    val p = LocalPalette.current
    Text(
        text,
        Modifier
            .padding(end = 6.dp)
            .clip(RoundedCornerShape(50))
            .background(p.accent.copy(alpha = PILL_FILL))
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .testTag("freq:$text"),
        color = p.accent,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun levelColor(level: Int): Color = when (level) {
    1 -> LocalPalette.current.ok
    2 -> Color(0xFFD99A00)
    else -> Color(0xFFEF6C3A)
}

private const val PILL_EDGE = 0.6f
private const val PILL_FILL = 0.14f

/** A glass pill that opens the search, like the search field of a store app. */
@Composable
private fun SearchBar(onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .padding(top = 4.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(p.glass)
            .border(1.dp, p.line, shape)
            .clickable(onClickLabel = "Пошук слова", role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp)
            .testTag("search-bar"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_search), contentDescription = null, tint = p.muted, modifier = Modifier.size(20.dp))
        Text("Пошук данською чи українською", Modifier.padding(start = 10.dp), color = p.muted, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** One of the four ways into the words: a line icon in a soft circle, a short name and one small line under it. */
@Composable
private fun RowScope.ActionTile(@DrawableRes icon: Int, title: String, note: String, color: Color, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(shape)
            .background(p.glass)
            .border(1.dp, tileEdge(), shape)
            .clickable(onClickLabel = title, role = Role.Button, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp)
            .testTag("action:$title"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(color.copy(alpha = ICON_TINT)), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        }
        // With large fonts a name wraps or gets a little smaller, but never loses letters at the edge.
        WholeWordsText(title, 13.sp, p.ink, Modifier.fillMaxWidth().padding(top = 8.dp), fontWeight = FontWeight.SemiBold)
        WholeWordsText(note, 11.sp, p.muted, Modifier.fillMaxWidth())
    }
}


/** One row of a card of actions: a line icon in a soft rounded square, a name with a short line under it, and a chevron. */
@Composable
private fun ActionRow(@DrawableRes icon: Int, title: String, note: String, color: Color, tag: String, enabled: Boolean = true, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClickLabel = title, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .graphicsLayer { alpha = if (enabled) 1f else DISABLED_ROW }
            .testTag("topic-action:$tag"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = ICON_TINT)), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, color = p.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 21.sp)
            Text(note, color = p.muted, fontSize = 13.sp, lineHeight = 17.sp)
        }
        Text("›", color = p.muted, fontSize = 22.sp)
    }
}

@Composable
private fun InsetDivider() = Box(Modifier.padding(start = 66.dp).fillMaxWidth().height(1.dp).background(LocalPalette.current.line))

private const val DISABLED_ROW = 0.5f

/** One colour per group of topics, so the topics of a group (and their cards) belong together. */
fun groupColor(group: Int): Color = TileColors.list[group % TileColors.list.size]

/** The colour of [topic]'s group; the learner's own topics are blue like «Слова». */
fun topicColor(repo: LearningRepository, topic: String?): Color {
    val group = repo.topicGroups.indexOfFirst { g -> g.topics.any { it.name == topic } }
    return if (group >= 0) groupColor(group) else TileColors.words.first
}

/** Topics as square tiles, three in a row. */
@Composable
private fun TopicGrid(topics: List<Topic>, colorOf: (Topic) -> Color, tile: @Composable RowScope.(Topic, Color) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        topics.chunked(TOPICS_PER_ROW).forEach { row ->
            // Tiles in a row share the tallest tile's height, so large fonts never push text out.
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { topic -> tile(topic, colorOf(topic)) }
                repeat(TOPICS_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun RowScope.TopicTile(topic: Topic, words: List<Word>, progress: Progress, color: Color, onClick: () -> Unit) {
    val p = LocalPalette.current
    val nameScale = minOf(1f, MAX_NAME_SCALE / LocalDensity.current.fontScale)
    val shape = RoundedCornerShape(18.dp)
    // An outline in the theme's colour, like every tile; once the test is passed it turns green (and thicker).
    val learned = progress.isTopicDone(topic.name, words)
    val outline by animateColorAsState(if (learned) p.ok else tileEdge(), tween(OUTLINE_MS), label = "outline")
    val width by animateDpAsState(if (learned) 2.dp else 1.dp, tween(OUTLINE_MS), label = "width")
    Column(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .heightIn(min = 112.dp)
            .clip(shape)
            .background(p.glass)
            .border(width, outline, shape)
            .clickable(onClickLabel = topic.name, role = Role.Button, onClick = onClick)
            .semantics { if (learned) stateDescription = "Тему вивчено" }
            .padding(8.dp)
            .testTag("topic:${topic.name}"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The icons line up across a row, the names start on one line right under them and the counts line up at the bottom.
        Box(Modifier.size(60.dp).clip(RoundedCornerShape(16.dp)).background(iconBrush(color)), contentAlignment = Alignment.Center) {
            Text(topic.icon, fontSize = 30.sp)
        }
        Column(Modifier.weight(1f).padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            // Large phone fonts grow the names only a little, and a word too long for the tile shrinks instead of breaking.
            WholeWordsText(topic.name, 13.sp * nameScale, p.ink, fontWeight = FontWeight.SemiBold)
            if (topic.danish.isNotEmpty()) {
                WholeWordsText(topic.danish, 11.sp * nameScale, p.accent, Modifier.testTag("da:${topic.danish}"), fontStyle = FontStyle.Italic)
            }
        }
        Text(
            if (learned) "✓ Пройдено" else "${words.count { progress.isKnown(it) }}/${words.size}",
            Modifier.padding(top = 6.dp).then(if (learned) Modifier.testTag("learned:${topic.name}") else Modifier),
            color = if (learned) p.ok else p.muted,
            fontSize = 11.sp,
            fontWeight = if (learned) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

private const val TOPICS_PER_ROW = 3
private const val OUTLINE_MS = 700
private const val MAX_NAME_SCALE = 1.1f

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TopicScreen(graph: AppGraph, topic: String?) {
    val repo = graph.repository
    val progress by repo.progress.collectAsState()
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    // Read here, not only inside the list, so words added or deleted show up at once.
    val words = remember(progress) { repo.wordsIn(topic) }
    var toDelete by remember { mutableStateOf<Word?>(null) }
    var order by rememberSaveable { mutableStateOf(WordOrder.TOPICS) }
    val shown = remember(words, order) { WordFrequency.order(words, order) }
    // The learner's own words get their level from the AI, a batch at a time; without a server they simply have none.
    val unleveled = remember(progress) { repo.wordsWithoutLevel().map { it.danish } }
    if (unleveled.isNotEmpty() && graph.isAiConfigured) {
        LaunchedEffect(unleveled) {
            try {
                val reply = graph.ai.complete(listOf(ChatMessage(ChatRole.USER, AiTasks.levelsPrompt(repo.wordsWithoutLevel()))), json = true)
                repo.setLevels(AiTasks.parseLevels(reply.text))
            } catch (ignored: AiException) {
                // No level this time; the next visit asks again.
            }
        }
    }

    val list = rememberKeptList()
    // The large title is the first item: once it has scrolled away, the top bar shows the small one.
    TrackTitle { list.firstVisibleItemIndex > 0 }
    LazyColumn(Modifier.fillMaxSize().navigationBarsPadding().testTag("word-list"), state = list, contentPadding = PaddingValues(16.dp)) {
        item {
            LargeTitle(topic ?: "Усі слова")
            DanishLine(
                when (topic) {
                    null -> "Alle ord"
                    LearningRepository.MY_WORDS -> "Mine ord"
                    else -> repo.topics.firstOrNull { it.name == topic }?.danish.orEmpty()
                },
                fontSize = 16.sp,
            )
            TopicCount(words.count { progress.isKnown(it) }, words)
            // An empty topic has nothing to learn or test yet: the note below says how to fill it.
            if (words.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                    PrimaryButton("Картки", Modifier.weight(1f)) { graph.navigator.open(Route.Cards(topic)) }
                    SecondaryButton("Тест", Modifier.weight(1f)) { graph.navigator.open(Route.Quiz(topic)) }
                }
            }
            if (topic != null && words.isNotEmpty()) {
                val done = progress.isTopicDone(topic, words)
                val left = words.count { !progress.isKnown(it) }
                Text(
                    when {
                        done -> "✓ Тему пройдено: усі слова вивчено, тест складено"
                        progress.hasPassed(topic, words) -> "Тест складено ✓ Залишилось вивчити в картках: $left — і тему пройдено"
                        left == 0 -> "Усі слова вивчено ✓ Склади тест на $PASS_PERCENT% — і тему пройдено"
                        else -> "Вивчи всі слова в картках і склади тест на $PASS_PERCENT% — і тему буде пройдено ✓"
                    },
                    Modifier.fillMaxWidth().padding(bottom = 10.dp).testTag("topic-test-status"),
                    color = if (done) p.ok else p.muted,
                    textAlign = TextAlign.Center,
                    fontSize = 13.sp,
                    fontWeight = if (done) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
            // Parts of speech link to the grammar rules that explain them. All the extra ways in sit together in
            // one card of rows, like a settings list, instead of a stack of look-alike buttons.
            val rules = repo.content.grammar.indexOfFirst { it.title == repo.topics.firstOrNull { t -> t.name == topic }?.grammar }
            val c = TileColors.list
            Glass(Modifier.padding(bottom = 10.dp)) {
                if (rules >= 0) {
                    ActionRow(R.drawable.ic_section_grammar, "Правила: ${repo.content.grammar[rules].title}", "Коротко й з прикладами", c[1], "rules") {
                        graph.navigator.open(Route.GrammarSection(rules))
                    }
                    InsetDivider()
                }
                ActionRow(R.drawable.ic_add, "Додати своє слово", "Слово чи вираз у цю тему", c[0], "add") { graph.navigator.open(Route.AddWord(topic)) }
                if (topic != null && graph.isAiConfigured) {
                    InsetDivider()
                    ActionRow(R.drawable.ic_section_tutor, "Підібрати слова й вирази", "ШІ додасть нові до теми", c[3], "ai", enabled = !loading) {
                        loading = true
                        message = null
                        scope.launch {
                            message = try {
                                val group = repo.topics.firstOrNull { it.name == topic }?.group.orEmpty()
                                val reply = graph.ai.complete(listOf(ChatMessage(ChatRole.USER, AiTasks.newWordsPrompt(topic, words, group))), json = true)
                                // In a part-of-speech topic a stray sentence is dropped, so «Сполучники» get only conjunctions.
                                val fresh = AiTasks.parseNewWords(reply.text, topic).filterNot { AiTasks.wordsOnly(group) && AiTasks.isPhrase(it.danish) }
                                val added = fresh.count { repo.addCustomWord(it) is AddWordResult.Added }
                                if (added > 0) "Додано нових слів і виразів: $added" else "Нового не знайшлося, спробуй ще раз."
                            } catch (e: AiException) {
                                e.message
                            }
                            loading = false
                        }
                    }
                }
            }
            if (loading) Thinking("Підбираю слова й вирази", Modifier.padding(bottom = 10.dp))
            message?.let { Note(it) }
            // All the words can also go by how often they are used.
            if (topic == null) {
                FlowRow(
                    Modifier.fillMaxWidth().padding(bottom = 12.dp).testTag("word-order"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WordOrder.entries.forEach { o -> Chip(o.title, selected = order == o, modifier = Modifier.testTag("order:${o.name}")) { order = o } }
                }
            }
        }
        if (words.isEmpty()) item { EmptyState("📝", "Тут поки порожньо", "Додай слова через «Додати своє слово» — вони з’являться тут.") }
        items(shown, key = { it.danish }) { word ->
            val tag = if (order == WordOrder.TOPICS) null else WordFrequency.tag(word)
            WordRow(word, progress, tag, onDelete = { toDelete = word }) { graph.navigator.open(Route.WordDetails(word.danish)) }
            RowDivider()
        }
    }
    toDelete?.let { word ->
        DeleteWordDialog(word, onDismiss = { toDelete = null }) {
            repo.deleteWord(word)
            toDelete = null
        }
    }
}

/** Asks before a word leaves the lists; a built-in word can be brought back in Settings, the learner's own cannot. */
@Composable
internal fun DeleteWordDialog(word: Word, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val p = LocalPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Видалити «${word.display}»?") },
        text = {
            Text(
                if (word.isCustom) {
                    "Це твоє слово — його буде видалено назавжди разом із прогресом."
                } else {
                    "Слово зникне зі списків, карток і повторень. Повернути його можна в Налаштуваннях."
                },
            )
        },
        confirmButton = { TextButton(onClick = onConfirm, modifier = Modifier.testTag("confirm-delete")) { Text("Видалити", color = p.bad) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Скасувати") } },
    )
}

@Composable
private fun WordRow(word: Word, progress: Progress, tag: String?, onDelete: (() -> Unit)? = null, onOpen: () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(p.glass)
            .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
            .testTag("word:${word.danish}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .weight(1f)
                .clickable(onClickLabel = word.display, role = Role.Button, onClick = onOpen)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The translation goes under the word, so a long phrase and a long translation each get the full width.
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(word.display, fontWeight = FontWeight.SemiBold, color = if (progress.isKnown(word)) p.ok else p.ink)
                Text(word.ukrainian, color = p.muted, fontSize = 14.sp, lineHeight = 18.sp)
            }
        }
        // How often it is used, when the list goes by that; then the level of a built-in word (own words have none).
        tag?.let { FrequencyPill(it) }
        if (word.hasLevel) LevelPill(word.level)
        Spacer(Modifier.width(6.dp))
        SpeakButton(word.display)
        onDelete?.let { DeleteButton(word, it) }
    }
}

/** A quiet bin next to the listen button: deleting is there when needed but does not draw the eye. */
@Composable
private fun DeleteButton(word: Word, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier
            .padding(start = 4.dp)
            .size(36.dp)
            .clip(CircleShape)
            .clickable(onClickLabel = "Видалити", role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Видалити: ${word.display}" }
            .testTag("delete:${word.danish}"),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(R.drawable.ic_delete), contentDescription = null, tint = p.muted, modifier = Modifier.size(20.dp))
    }
}

/** Flash cards: words the learner knows less often come up more often. */
@Composable
fun CardsScreen(graph: AppGraph, topic: String?) {
    val repo = graph.repository
    val progress by repo.progress.collectAsState()
    val p = LocalPalette.current
    val speaker = LocalSpeaker.current
    val pool = remember { repo.wordsIn(topic) }
    // No words to show (every hard word learned meanwhile, or all of a topic's words deleted): say so instead of crashing.
    if (pool.isEmpty()) {
        ScreenColumn { EmptyState("🌱", "Тут поки немає слів", "Усі слова звідси вже вивчено або видалено.") }
        return
    }
    fun pick(previous: Word?): Word = repo.nextCard(topic, pool, previous)
    // Back from a word's details, the same card is shown, as it was, until it is answered.
    val key = topic.orEmpty()
    val open = graph.openCards[key]
    var word by remember { mutableStateOf(open?.let { (danish, _) -> pool.firstOrNull { it.danish == danish } } ?: pick(null)) }
    var flipped by remember { mutableStateOf(open != null && open.second && open.first == word.danish) }
    LaunchedEffect(word, flipped) { graph.openCards[key] = word.danish to flipped }
    var exampleError by remember { mutableStateOf<String?>(null) }
    var loadingExample by remember { mutableStateOf(false) }
    val auto = progress.settings.autoSpeak

    // Said aloud once the card is turned over (its front asks in Ukrainian); when writing, after the answer.
    val fromDanish = progress.settings.cardsFromDanish
    if (auto && (flipped || fromDanish) && !progress.settings.recallCards) LaunchedEffect(word) { speaker.speak(word.display) }

    // Every word here learned: a small note pops up at the bottom, like the one for the daily goal — on opening
    // such a topic and the moment the last word is learned.
    val allKnown = pool.all { progress.isKnown(it) }
    var learnedNote by remember { mutableStateOf(false) }
    LaunchedEffect(allKnown) { learnedNote = allKnown }
    Box(Modifier.fillMaxSize()) {
        ScreenColumn {
            // The example on the card's back: the bundled one, else one made earlier (word page or AI) for the learner's own words.
            val cardExample = repo.content.details[word.danish]?.examples?.firstOrNull()
                ?: progress.wordDetails[word.danish]?.examples?.firstOrNull()
                ?: progress.exampleSentences[word.danish]?.let { LabeledExample("", it.danish, it.ukrainian) }
            val recall = progress.settings.recallCards
            // How to learn: write the word, or turn the card over and say whether it was known.
            // Beside it, a small button deals the cards in a random order.
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                CardMode(recall, Modifier.weight(1f)) { write ->
                    // A new word with the new way, so the answer seen the other way cannot be used.
                    if (write != recall) {
                        repo.updateSettings { it.copy(recallCards = write) }
                        word = pick(word)
                        flipped = false
                    }
                }
                ShuffleButton(progress.settings.shuffleCards) { repo.updateSettings { it.copy(shuffleCards = !it.shuffleCards) } }
            }
            // Which way the cards ask; a new word with the new way, as with the mode.
            Direction(fromDanish) {
                repo.updateSettings { it.copy(cardsFromDanish = !it.cardsFromDanish) }
                word = pick(word)
                flipped = false
            }
            if (recall) {
                // The card asks for the word; once answered, it moves on to the next one.
                RecallCard(graph, word, cardExample, fromDanish) { answer ->
                    repo.grade(word, answer)
                    word = pick(word)
                }
            } else {
                // A word with no example yet (one added from a text, say) gets one made when its card is turned — no button.
                if (flipped && cardExample == null && graph.isAiConfigured) {
                    LaunchedEffect(word) {
                        loadingExample = true
                        exampleError = null
                        try {
                            val reply = graph.ai.complete(listOf(ChatMessage(ChatRole.USER, AiTasks.examplePrompt(word))), json = true)
                            repo.cacheExample(word, AiTasks.parseExample(reply.text))
                        } catch (e: AiException) {
                            exampleError = e.message
                        } finally {
                            loadingExample = false
                        }
                    }
                }
                FlipCard(word, flipped, cardExample, fromDanish) { flipped = !flipped }
                HiddenUntil(flipped || fromDanish, Modifier.padding(top = 12.dp)) { SpeakPair(word.display, big = true) }
            }
            if (!recall) {
                // Speaking the word first only makes sense when the card is turned over, not when it is asked.
                Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                    Chip("Автоозвучення", selected = auto) {
                        repo.updateSettings { it.copy(autoSpeak = !it.autoSpeak) }
                        if (!auto && (flipped || fromDanish)) speaker.speak(word.display)
                    }
                }
                if (flipped) {
                    if (loadingExample) Thinking("Складаю приклад")
                    exampleError?.let { Note(it) }
                    SecondaryButton("Усі форми й приклади ›", Modifier.fillMaxWidth().padding(vertical = 8.dp)) { graph.navigator.open(Route.WordDetails(word.danish)) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                    val next = { correct: Boolean ->
                        repo.grade(word, correct)
                        word = pick(word)
                        flipped = false
                        exampleError = null
                    }
                    SecondaryButton("✗ Не знаю", Modifier.weight(1f), enabled = flipped, tint = p.bad) { next(false) }
                    SecondaryButton("✓ Знаю", Modifier.weight(1f), enabled = flipped, tint = p.ok) { next(true) }
                }
            }
            // Dots in the theme's colour, like the card's outline.
            WordLevel(progress.boxOf(word), p.accent)
        }
        if (learnedNote) QuietToast("Усі картки вивчено!", emoji = "✅") { learnedNote = false }
    }
}

/** How well the word is known: four dots in the theme's colour. */
@Composable
private fun WordLevel(box: Int, color: Color) {
    val p = LocalPalette.current
    Column(
        Modifier.fillMaxWidth().padding(top = 14.dp).semantics(mergeDescendants = true) { contentDescription = "Рівень слова: $box з $MAX_BOX" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Рівень слова", color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(end = 10.dp))
            repeat(MAX_BOX) { i ->
                Box(
                    Modifier
                        .padding(horizontal = 3.dp)
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(if (i < box) color else p.line),
                )
            }
        }
    }
}

private const val MAX_BOX = WordLevels.MAX

/** Form for adding the learner's own word. */
@Composable
fun AddWordScreen(graph: AppGraph, topic: String?) {
    val repo = graph.repository
    val p = LocalPalette.current
    var danish by remember { mutableStateOf(TextFieldValue("")) }
    var ukrainian by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(WordKind.OTHER) }
    var chosenTopic by remember { mutableStateOf(topic ?: LearningRepository.MY_WORDS) }
    // Until the learner picks a topic, the word goes to the one it fits (from similar words), else «Мої слова».
    var picked by remember { mutableStateOf(topic != null) }
    val suggested = remember(danish.text, ukrainian) { repo.suggestTopic(danish.text, ukrainian) }
    val target = if (picked) chosenTopic else suggested
    var menuOpen by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var duplicate by remember { mutableStateOf<Word?>(null) }
    val topics = listOf(LearningRepository.MY_WORDS) + repo.topics.map { it.name }.filter { it != LearningRepository.MY_WORDS }

    ScreenColumn {
        LargeTitle("Нове слово", danish = "Nyt ord")
        Subtitle("Слова з уроків, з роботи чи з життя")
        // The word and its translation in one card, each with a small flag label; the Danish letters sit by the label.
        Glass(Modifier.padding(top = 4.dp), padding = 14.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FieldLabel("🇩🇰  Данською", Modifier.weight(1f))
                listOf("æ", "ø", "å").forEach { letter ->
                    LetterKey(letter) {
                        val t = danish.text
                        val start = danish.selection.min
                        val end = danish.selection.max
                        danish = TextFieldValue(t.substring(0, start) + letter + t.substring(end), TextRange(start + letter.length))
                    }
                }
            }
            OutlinedTextField(
                value = danish,
                onValueChange = {
                    danish = it
                    CustomWordFactory.detectKind(it.text)?.let { k -> kind = k }
                },
                placeholder = { Text("наприклад: en bog") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).testTag("field-danish"),
            )
            FieldLabel("🇺🇦  Українською", Modifier.padding(top = 14.dp))
            OutlinedTextField(
                value = ukrainian,
                onValueChange = { ukrainian = it },
                placeholder = { Text("наприклад: книга") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).testTag("field-ukrainian"),
            )
        }
        SectionTitle("Частина мови")
        // Four even cards, two by two, each with a short example, instead of a cramped segmented strip.
        val kinds = listOf(
            Triple(WordKind.NOUN_EN, "Іменник en", "en bog"),
            Triple(WordKind.NOUN_ET, "Іменник et", "et hus"),
            Triple(WordKind.VERB, "Дієслово", "at gå"),
            Triple(WordKind.OTHER, "Інше", "god, her, og"),
        )
        kinds.chunked(2).forEach { row ->
            Row(Modifier.padding(bottom = 10.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (k, title, example) -> KindCard(title, example, kind == k) { kind = k } }
            }
        }
        SectionTitle("Тема")
        Box {
            Glass {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(onClickLabel = "Вибрати тему", role = Role.DropdownList) { menuOpen = true }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("topic-picker"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(p.accent.copy(alpha = ICON_TINT)), contentAlignment = Alignment.Center) {
                        Icon(painterResource(R.drawable.ic_list), contentDescription = null, tint = p.accent, modifier = Modifier.size(22.dp))
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(target, color = p.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 21.sp)
                        Text(
                            if (!picked && suggested != LearningRepository.MY_WORDS) "Пропоную тему за схожими словами — можна змінити" else "Натисни, щоб змінити",
                            color = p.muted,
                            fontSize = 13.sp,
                            lineHeight = 17.sp,
                        )
                    }
                    Text("▾", color = p.muted, fontSize = 16.sp)
                }
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                topics.forEach { t ->
                    DropdownMenuItem(text = { Text(t) }, onClick = {
                        chosenTopic = t
                        picked = true
                        menuOpen = false
                    })
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        message?.let { Note(it) }
        duplicate?.let { d -> SecondaryButton("Відкрити «${d.display}» ›", Modifier.fillMaxWidth().padding(bottom = 8.dp)) { graph.navigator.open(Route.WordDetails(d.danish)) } }
        PrimaryButton("Зберегти слово", Modifier.fillMaxWidth().padding(top = 8.dp)) {
            duplicate = null
            when (val created = CustomWordFactory.create(danish.text, ukrainian, kind, target)) {
                NewWordResult.MissingFields -> message = "Заповни слово й переклад."
                is NewWordResult.Ok -> when (val result = repo.addCustomWord(created.word)) {
                    is AddWordResult.Duplicate -> {
                        message = "Таке слово вже є: ${result.existing.display}"
                        duplicate = result.existing
                    }
                    is AddWordResult.Added -> {
                        val target = Route.Topic(result.word.topic)
                        val stack = graph.navigator.backStack.value
                        // Go back to the topic list if we came from it, otherwise show the topic instead of the form.
                        if (stack.size >= 2 && stack[stack.size - 2] == target) graph.navigator.back() else graph.navigator.replace(target)
                    }
                }
            }
        }
    }
}

@Composable
private fun FieldLabel(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, color = LocalPalette.current.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)

/** A small round key that types a Danish letter into the field. */
@Composable
private fun LetterKey(letter: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier
            .padding(start = 6.dp)
            .size(36.dp)
            .clip(CircleShape)
            .background(p.accent.copy(alpha = ICON_TINT))
            .clickable(onClickLabel = "Вставити $letter", role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(letter, color = p.accent, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun fieldColors() = LocalPalette.current.let { p ->
    OutlinedTextFieldDefaults.colors(
        focusedBorderColor = p.accent,
        unfocusedBorderColor = p.line,
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        cursorColor = p.accent,
        focusedTextColor = p.ink,
        unfocusedTextColor = p.ink,
        focusedPlaceholderColor = p.muted,
        unfocusedPlaceholderColor = p.muted,
    )
}

/** One part of speech: its name and an example; the chosen one gets an accent outline and tint. */
@Composable
private fun RowScope.KindCard(title: String, example: String, selected: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(shape)
            .background(if (selected) p.accent.copy(alpha = ICON_TINT) else p.glass)
            .border(if (selected) 2.dp else 1.dp, if (selected) p.accent else p.line, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(title, color = if (selected) p.accent else p.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Text(example, color = p.muted, fontSize = 13.sp, fontStyle = FontStyle.Italic)
    }
}

/** Finds any word, on every level and among the learner's own, by Danish (any form) or Ukrainian. */
@Composable
fun SearchScreen(graph: AppGraph) {
    val progress by graph.repository.progress.collectAsState()
    var query by remember { mutableStateOf("") }
    val results = remember(query, progress.customWords.size, progress.removedWords.size) { graph.search.find(query) }
    val list = rememberKeptList()
    // The large title is the first item: once it has scrolled away, the top bar shows the small one.
    TrackTitle { list.firstVisibleItemIndex > 0 }
    LazyColumn(Modifier.fillMaxSize().navigationBarsPadding().testTag("search-list"), state = list, contentPadding = PaddingValues(16.dp)) {
        item {
            LargeTitle("Пошук слова", danish = "Søg efter et ord")
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Данською чи українською") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp).testTag("search-field"),
            )
            when {
                query.trim().length < WordSearch.MIN_LENGTH -> Note(SEARCH_HELP)
                results.isEmpty() -> {
                    EmptyState("🔍", "Нічого не знайдено", "Це слово можна додати самому: «Слова» → «Додати своє слово».")
                    SecondaryButton("➕ Додати своє слово", Modifier.fillMaxWidth().padding(top = 10.dp)) { graph.navigator.open(Route.AddWord(null)) }
                }
            }
        }
        items(results, key = { it.danish }) { word ->
            WordRow(word, progress, tag = null) { graph.navigator.open(Route.WordDetails(word.danish)) }
        }
    }
}

const val SEARCH_HELP = "Шукає по всіх словах усіх рівнів і по твоїх власних. Можна вводити й форми: «bøger», «gik»."
