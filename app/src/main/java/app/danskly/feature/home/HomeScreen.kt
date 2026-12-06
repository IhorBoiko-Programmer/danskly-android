package app.danskly.feature.home

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.core.content.AppInstaller
import app.danskly.core.content.AppRelease
import app.danskly.core.learning.Season
import app.danskly.core.learning.Seasons
import app.danskly.core.model.DailyTask
import app.danskly.core.model.Word
import app.danskly.core.navigation.Route
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.DanishLine
import app.danskly.ui.components.Flame
import app.danskly.ui.components.Glass
import app.danskly.ui.components.GoalRing
import app.danskly.ui.components.ICON_TINT
import app.danskly.ui.components.PrimaryButton
import app.danskly.ui.components.ProgressLine
import app.danskly.ui.components.SecondaryButton
import app.danskly.ui.components.SettingsButton
import app.danskly.ui.components.SpeakButton
import app.danskly.ui.components.appear
import app.danskly.ui.components.logo
import app.danskly.ui.components.logoScale
import app.danskly.ui.components.playIntro
import app.danskly.ui.components.popIn
import app.danskly.ui.theme.LocalPalette
import app.danskly.ui.theme.TileColors
import java.io.IOException
import java.time.LocalTime
import kotlinx.coroutines.launch

/** A Danish holiday greeting with its translation, to hear and to learn. */
@Composable
private fun SeasonCard(season: Season) {
    val p = LocalPalette.current
    Glass(Modifier.fillMaxWidth().padding(bottom = 12.dp).popIn().testTag("season"), padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(season.emoji, fontSize = 30.sp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(season.danish, color = p.ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(season.ukrainian, color = p.muted, fontSize = 14.sp)
            }
            SpeakButton(season.danish)
        }
    }
}

/** Greeting in Danish and Ukrainian for the time of day. */
fun greetingFor(hour: Int): Pair<String, String> = when {
    hour < 10 -> "Godmorgen" to "доброго ранку"
    hour < 18 -> "Goddag" to "добрий день"
    else -> "Godaften" to "добрий вечір"
}

@Composable
fun HomeScreen(graph: AppGraph, hour: Int = LocalTime.now().hour) {
    val repo = graph.repository
    val progress by repo.progress.collectAsState()
    // Read while progress is read above, so it follows every change; 0 once the streak is lost.
    val streak = remember(progress) { repo.currentStreak() }
    val p = LocalPalette.current
    val content = repo.content
    val known = repo.words.count { progress.isKnown(it) }
    val log = repo.todayLog()
    val due = repo.dueWords().size
    val fresh = repo.newWordsToday().size
    val (da, uk) = greetingFor(hour)
    val open: (Route) -> Unit = { graph.navigator.open(it) }
    val intro = playIntro()

    ScreenColumn {
        // Only the settings button, at the top of the page: it scrolls away with everything else.
        // The greeting with the settings gear beside it: no bar over the home screen, and it scrolls away with the page.
        Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top)), verticalAlignment = Alignment.CenterVertically) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = p.accent, fontWeight = FontWeight.SemiBold)) { append("$da! ") }
                    withStyle(SpanStyle(color = p.muted)) { append("· $uk") }
                },
                Modifier.weight(1f),
            )
            SettingsButton { open(Route.Settings) }
        }
        Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            // The logo keeps the app icon's own Danish red whatever accent colour is chosen, so the hat always stands out.
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(LOGO_REDS))) {
                val season = Seasons.of(repo.today())
                Image(painterResource(logo(season)), contentDescription = null, modifier = Modifier.size(48.dp).scale(logoScale(season)).testTag("logo"))
            }
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = p.ink)) { append("Dansk") }
                    withStyle(SpanStyle(color = p.accent)) { append("ly") }
                },
                Modifier.padding(start = 12.dp),
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        val goal = progress.settings.goal
        Text(
            listOfNotNull(goal?.let { "${it.emoji} ${it.title}" }, progress.settings.level.label).joinToString(" · "),
            color = p.muted,
            fontSize = 13.sp,
            modifier = Modifier
                .padding(bottom = 12.dp)
                .clickable(onClickLabel = "Змінити рівень") { open(Route.Settings) }
                .testTag("my-level"),
        )
        Seasons.of(repo.today())?.let { SeasonCard(it) }
        val newApp by graph.updates.newApp.collectAsState()
        newApp?.let { release -> NewVersionCard(release, graph.installer, onLater = graph.updates::dismissNewApp) }
        if (!progress.settings.tipsSeen) GettingStarted { repo.updateSettings { it.copy(tipsSeen = true) } }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val todaySubtitle = if (due + fresh > 0) "$due на повторення · $fresh нових" else "Повторення на сьогодні виконано"
            WideTile("☀️", "Сьогодні", "I dag", todaySubtitle, TileColors.today, Modifier.appear(0, intro), onClick = { open(Route.Today) }) {
                // The daily goal is the four tasks of «Сьогодні»: the ring fills with each and closes with a pulse.
                val left = remember(progress) { repo.tasksLeft().size }
                val tasks = DailyTask.entries.size
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    GoalRing(tasks - left, tasks, TileColors.today.first, p.ok, size = 56.dp)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(
                            if (left == 0) "🎉 Мету дня виконано!" else "Завдання дня: ${tasks - left} з $tasks",
                            color = if (left == 0) p.ok else p.muted,
                            fontSize = 13.sp,
                            fontWeight = if (left == 0) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.testTag("tasks-done"),
                        )
                        // The streak on its own line, so it never squeezes into a narrow corner of the tile.
                        if (streak > 0) {
                            Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                Flame(streak, 14.sp)
                                Text(" серія ${streak} дн.", color = p.muted, fontSize = 13.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
            WordOfDay(repo.wordOfDay(), Modifier.appear(1, intro)) { open(Route.WordDetails(it.danish)) }
            WideTile("📚", "Слова", "Ord", "${repo.words.size} слів · ${repo.topics.size} тем", TileColors.words, Modifier.appear(2, intro), onClick = { open(Route.Topics) }) {
                ProgressLine(known / repo.words.size.toFloat(), TileColors.words.first, TileColors.words.second, Modifier.padding(top = 8.dp, bottom = 4.dp))
                Text("Вивчено $known", color = p.muted, fontSize = 13.sp)
            }
            // The small tiles come in one by one, left then right, row after row.
            TileRow(
                3,
                intro,
                Tile("✏️", "Завдання", "Opgaver", TileColors.exercises) { open(Route.Exercises) },
                Tile("🎧", "Читання й слухання", "Læsning og lytning", TileColors.reading) { open(Route.ReadingList) },
            )
            TileRow(
                5,
                intro,
                Tile("🧩", "Граматика", "Grammatik", TileColors.grammar) { open(Route.Grammar) },
                Tile("🔊", "Вимова", "Udtale", TileColors.pronunciation) { open(Route.Pronunciation) },
            )
            TileRow(
                7,
                intro,
                Tile("✍️", "Письмо", "Skrivning", TileColors.writing) { open(Route.WritingList) },
                Tile("⚡", "Бліц", "Lynquiz", TileColors.quiz) { open(Route.Quiz(null)) },
            )
            TileRow(
                9,
                intro,
                Tile("✨", "ШІ-тренер", "AI-træner", TileColors.tutor) { open(Route.Tutor) },
                Tile("📊", "Мій прогрес", "Mine fremskridt", TileColors.stats) { open(Route.Stats) },
            )
        }
    }
}

private data class Tile(val icon: String, val title: String, val danish: String, val colors: Pair<Color, Color>, val onClick: () -> Unit)

@Composable
private fun TileRow(first: Int, intro: Boolean, left: Tile, right: Tile) {
    // Both tiles take the height of the taller one, so the row lines up even when a title wraps.
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(left, right).forEachIndexed { i, t ->
            Box(Modifier.weight(1f).fillMaxHeight().appear(first + i, intro)) {
                TileCard(t.title, t.colors, wide = false, onClick = t.onClick, modifier = Modifier.fillMaxHeight()) { pressed ->
                    // Icon and title centred; every tile in a row has the same height.
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        TileIcon(t.icon, t.colors, pressed, size = 64)
                        Text(
                            t.title,
                            Modifier.padding(top = 12.dp),
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            lineHeight = 21.sp,
                            textAlign = TextAlign.Center,
                            color = LocalPalette.current.ink,
                        )
                        DanishLine(t.danish, Modifier.padding(top = 2.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun WideTile(icon: String, title: String, danish: String, subtitle: String, colors: Pair<Color, Color>, modifier: Modifier, onClick: () -> Unit, extra: @Composable () -> Unit) {
    TileCard(title, colors, wide = true, onClick = onClick, modifier = modifier) { pressed ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            TileIcon(icon, colors, pressed, size = 74)
            Column(Modifier.padding(start = 16.dp).weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = LocalPalette.current.ink)
                DanishLine(danish)
                Text(subtitle, color = LocalPalette.current.muted, fontSize = 13.sp)
                extra()
            }
        }
    }
}

/** For a new learner: what the main parts of the app are for. Closed for good with «Зрозуміло». */
@Composable
private fun GettingStarted(onClose: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(26.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(shape)
            .background(p.glass)
            .border(1.5.dp, TileColors.exercises.first.copy(alpha = TILE_OUTLINE), shape)
            .padding(18.dp)
            .testTag("getting-started"),
    ) {
        Text("👋 З чого почати", color = p.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        listOf(
            "☀️" to "«Сьогодні» — щоденний план із 4 завдань: слова, правило, вправа й текст. Виконай усі — і мету дня досягнуто.",
            "📚" to "«Слова» — теми твого рівня. Склади тест теми — і вона стане зеленою.",
            "✏️" to "Завдання: вправи, твої помилки й пробні іспити PD2 і PD3 з ШІ-екзаменатором.",
            "✨" to "ШІ-тренер пояснить правило, поговорить з тобою данською й перевірить твій текст.",
        ).forEach { (icon, text) ->
            Row(Modifier.padding(top = 10.dp)) {
                Text(icon, fontSize = 18.sp)
                Text(text, Modifier.padding(start = 10.dp), color = p.ink, fontSize = 14.sp, lineHeight = 19.sp)
            }
        }
        Text(
            "Зрозуміло",
            Modifier
                .padding(top = 14.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(p.accent.copy(alpha = 0.14f))
                .clickable(role = Role.Button, onClick = onClose)
                .padding(horizontal = 18.dp, vertical = 10.dp),
            color = p.accent,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** Today's word: big, colourful, with its translation; tap for the full entry, 🔊 to hear it. */
@Composable
private fun WordOfDay(word: Word, modifier: Modifier, onOpen: (Word) -> Unit) {
    val p = LocalPalette.current
    val colors = TileColors.pronunciation
    val shape = RoundedCornerShape(26.dp)
    // See-through like the other tiles: glass with a pink wash and edge, the word in normal text.
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            // Plain frosted glass; only a calm outline in the tile's colour tells the sections apart.
            .background(p.glass)
            .border(1.5.dp, colors.first.copy(alpha = TILE_OUTLINE), shape)
            .clickable(role = Role.Button, onClickLabel = "Слово дня: ${word.display}") { onOpen(word) }
            .padding(18.dp)
            .testTag("word-of-day"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("СЛОВО ДНЯ", color = colors.first, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text(word.display, color = p.ink, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold)
            Text(word.ukrainian, color = p.ink, fontSize = 15.sp)
            Text("${word.topic} · натисни, щоб побачити приклади", color = p.muted, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 4.dp))
        }
        SpeakButton(word.display)
    }
}

/** A big tile that shrinks a little while pressed, with a springy bounce back. */
@Composable
private fun TileCard(
    label: String,
    colors: Pair<Color, Color>,
    wide: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (Boolean) -> Unit,
) {
    val p = LocalPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "tile")
    // Under the finger the outline lights up in the tile's colour.
    val glow by animateFloatAsState(if (pressed) 1f else 0f, tween(GLOW_MS), label = "glow")
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = if (wide) 0.dp else 136.dp)
            .scale(scale)
            .clip(shape)
            // Plain frosted glass; only a calm outline in the tile's colour tells the sections apart.
            .background(p.glass)
            .border((1.5f + glow).dp, colors.first.copy(alpha = TILE_OUTLINE + (1f - TILE_OUTLINE) * glow), shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClickLabel = label, onClick = onClick)
            .padding(16.dp)
            .testTag("tile:$label"),
    ) { content(pressed) }
}

/** Gradient app-style icon that grows and tilts while its tile is pressed. */
@Composable
private fun TileIcon(icon: String, colors: Pair<Color, Color>, pressed: Boolean, size: Int) {
    val scale by animateFloatAsState(if (pressed) 1.14f else 1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "icon")
    val tilt by animateFloatAsState(if (pressed) -8f else 0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "tilt")
    Box(
        Modifier
            .size(size.dp)
            .scale(scale)
            .rotate(tilt)
            .clip(RoundedCornerShape((size * 0.29).dp))
            .background(colors.first.copy(alpha = ICON_TINT)),
        contentAlignment = Alignment.Center,
    ) {
        Text(icon, fontSize = (size * 0.48).sp)
    }
}

/** Shown on the home screen when a newer build of the app is published (builds outside Google Play). */
@Composable
private fun NewVersionCard(release: AppRelease, installer: AppInstaller?, onLater: () -> Unit) {
    val p = LocalPalette.current
    val uri = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var progress by remember { mutableStateOf<Float?>(null) }
    var failed by remember { mutableStateOf(false) }
    Glass(Modifier.padding(bottom = 12.dp).testTag("new-version"), padding = 16.dp) {
        Text("🎉 Доступна нова версія ${release.versionName} (збірка ${release.versionCode})", fontWeight = FontWeight.Bold, color = p.ink)
        val note = when {
            failed -> "Не вдалося завантажити. Перевір інтернет або завантаж через браузер."
            progress != null -> "Завантажую… ${Math.round(progress!! * 100)}%"
            else -> "Оновлення встановиться поверх цієї версії. Прогрес збережеться."
        }
        Text(note, color = if (failed) p.bad else p.muted, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp).testTag("update-status"))
        progress?.let { ProgressLine(it, TileColors.today.first, TileColors.today.second, Modifier.padding(top = 8.dp)) }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("Пізніше", Modifier.weight(1f), onClick = onLater)
            if (installer == null || failed) {
                PrimaryButton(if (failed) "У браузері" else "Оновити", Modifier.weight(1f)) { uri.openUri(release.url) }
            } else {
                PrimaryButton("Оновити", Modifier.weight(1f), enabled = progress == null) {
                    progress = 0f
                    scope.launch {
                        try {
                            installer.install(release) { progress = it }
                        } catch (e: IOException) {
                            failed = true
                        }
                        progress = null
                    }
                }
            }
        }
    }
}

private const val TILE_OUTLINE = 0.45f
private const val GLOW_MS = 120

/** The app icon's red, light to dark, behind the logo. */
private val LOGO_REDS = listOf(Color(0xFFFF6B81), Color(0xFFC8102E), Color(0xFF8E0B20))
