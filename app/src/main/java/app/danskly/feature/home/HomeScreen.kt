package app.danskly.feature.home

import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.R
import app.danskly.core.content.AppInstaller
import app.danskly.core.content.AppRelease
import app.danskly.core.learning.Season
import app.danskly.core.learning.Seasons
import app.danskly.core.model.DailyTask
import app.danskly.core.model.Progress
import app.danskly.core.model.Word
import app.danskly.core.navigation.Route
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.TILE_EDGE
import app.danskly.ui.components.Flame
import app.danskly.ui.components.Glass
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
    val log = repo.todayLog()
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
            SessionCard(graph, progress, streak, Modifier.appear(0, intro)) { open(Route.Today) }
            WordOfDay(repo.wordOfDay(), Modifier.appear(1, intro)) { open(Route.WordDetails(it.danish)) }
            // The sections that are not in the tab bar, as a calm grid of three with no heading: icons carry the colour.
            TileRow(
                2,
                intro,
                Tile(R.drawable.ic_section_reading, "Читання", TileColors.reading) { open(Route.ReadingList) },
                Tile(R.drawable.ic_section_grammar, "Граматика", TileColors.grammar) { open(Route.Grammar) },
                Tile(R.drawable.ic_section_pronunciation, "Вимова", TileColors.pronunciation) { open(Route.Pronunciation) },
            )
            TileRow(
                5,
                intro,
                Tile(R.drawable.ic_section_writing, "Письмо", TileColors.writing) { open(Route.WritingList) },
                Tile(R.drawable.ic_section_blitz, "Бліц", TileColors.quiz) { open(Route.Quiz(null)) },
                Tile(R.drawable.ic_section_tutor, "ШІ-тренер", TileColors.tutor) { open(Route.Tutor) },
            )
        }
    }
}

private data class Tile(@DrawableRes val icon: Int, val title: String, val colors: Pair<Color, Color>, val onClick: () -> Unit)

@Composable
private fun TileRow(first: Int, intro: Boolean, vararg tiles: Tile) {
    // The tiles of a row take the height of the tallest, so the row lines up even when a name wraps.
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.forEachIndexed { i, t ->
            Box(Modifier.weight(1f).fillMaxHeight().appear(first + i, intro)) {
                TileCard(t.title, t.colors, wide = false, onClick = t.onClick, modifier = Modifier.fillMaxHeight()) { pressed ->
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        TileIcon(t.icon, t.colors, pressed, size = 48)
                        Text(
                            t.title,
                            Modifier.padding(top = 8.dp),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            textAlign = TextAlign.Center,
                            color = LocalPalette.current.ink,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Today's plan as one card: the steps with their state, how far along the day is, and one «Продовжити» button
 * that opens the next step (the session then offers each following step in turn).
 */
@Composable
private fun SessionCard(graph: AppGraph, progress: Progress, streak: Int, modifier: Modifier, openToday: () -> Unit) {
    val p = LocalPalette.current
    val steps = remember(progress) { graph.session.steps() }
    val next = steps.firstOrNull { !it.done }
    val left = remember(progress) { graph.repository.tasksLeft().size }
    val tasks = DailyTask.entries.size
    Glass(modifier, radius = 24.dp, padding = 20.dp) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClickLabel = "Сьогодні", onClick = openToday)
                .testTag("tile:Сьогодні"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("СЬОГОДНІ", Modifier.weight(1f), color = p.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text("Усі завдання ›", color = p.muted, fontSize = 13.sp)
        }
        Text(
            if (left == 0) "Мету дня виконано" else "Твоя сесія на сьогодні",
            Modifier.padding(top = 6.dp),
            color = p.ink,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            if (left == 0) "Усі завдання зроблено — день іде в серію" else "Крок за кроком — близько 15 хвилин",
            Modifier.padding(top = 2.dp, bottom = 10.dp).testTag("session-note"),
            color = p.muted,
            fontSize = 14.sp,
        )
        // The four daily tasks are numbered like «Завдання дня: N з 4»; mistakes due today come after them as an extra.
        steps.filter { it.task != null }.forEachIndexed { i, step -> SessionStepRow("${i + 1}", step, current = step == next) }
        steps.firstOrNull { it.task == null }?.let { extra ->
            Text("ДОДАТКОВО", color = p.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp).testTag("session-extra"))
            SessionStepRow("+", extra, current = extra == next)
        }
        // How much of the day is done, with the streak beside it.
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Завдання дня: ${tasks - left} з $tasks", Modifier.weight(1f).testTag("tasks-done"), color = p.muted, fontSize = 13.sp)
            if (streak > 0) {
                Flame(streak, 14.sp)
                Text(" серія $streak дн.", color = p.muted, fontSize = 13.sp, maxLines = 1)
            }
        }
        if (next != null) {
            PrimaryButton(if (steps.none { it.done }) "Почати" else "Продовжити", Modifier.fillMaxWidth().padding(top = 14.dp).testTag("session-start")) { graph.session.start() }
        }
    }
}

/** One step of the session: a numbered circle (or + for an extra; a tick once done), its name and what it holds. */
@Composable
private fun SessionStepRow(mark: String, step: app.danskly.core.learning.SessionStep, current: Boolean) {
    val p = LocalPalette.current
    val edge = when {
        step.done -> p.ok
        current -> p.accent
        else -> p.line
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).testTag("step:${step.title}"), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(28.dp).clip(CircleShape).border(1.5.dp, edge, CircleShape), contentAlignment = Alignment.Center) {
            Text(if (step.done) "✓" else mark, color = if (step.done) p.ok else if (current) p.accent else p.muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text(step.title, color = p.ink, fontSize = 15.sp, fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal)
            Text(step.subtitle, color = p.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
            .border(1.dp, p.line, shape)
            .padding(20.dp)
            .testTag("getting-started"),
    ) {
        Text("ПЕРШІ КРОКИ", color = p.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Text("З чого почати", color = p.ink, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))
        Text("Чотири речі, які варто знати про Danskly", color = p.muted, fontSize = 14.sp, modifier = Modifier.padding(top = 2.dp, bottom = 6.dp))
        // Each step: the section's own line icon in its colour, a short name and one line about it.
        listOf(
            Step(R.drawable.ic_section_sun, TileColors.today.first, "Сьогодні", "План із 4 завдань: слова, правило, вправа й текст."),
            Step(R.drawable.ic_section_words, TileColors.words.first, "Слова", "Теми твого рівня: вивчи слова в картках і склади тест."),
            Step(R.drawable.ic_section_tasks, TileColors.exercises.first, "Завдання", "Вправи, твої помилки й пробні іспити PD2 і PD3."),
            Step(R.drawable.ic_section_tutor, TileColors.tutor.first, "ШІ-тренер", "Пояснить правило, поговорить данською, перевірить текст."),
        ).forEach { step ->
            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(step.color.copy(alpha = ICON_TINT)), contentAlignment = Alignment.Center) {
                    Icon(painterResource(step.icon), contentDescription = null, tint = step.color, modifier = Modifier.size(24.dp))
                }
                Column(Modifier.padding(start = 14.dp)) {
                    Text(step.title, color = p.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(step.text, color = p.muted, fontSize = 14.sp, lineHeight = 19.sp)
                }
            }
        }
        PrimaryButton("Зрозуміло", Modifier.fillMaxWidth().padding(top = 18.dp), onClick = onClose)
    }
}

private class Step(@DrawableRes val icon: Int, val color: Color, val title: String, val text: String)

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
            // Plain frosted glass with a calm outline.
            .background(p.glass)
            .border(1.dp, p.line, shape)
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
    // An outline in the tile's colour, as on every tile; under the finger it lights up fully.
    val glow by animateFloatAsState(if (pressed) 1f else 0f, tween(GLOW_MS), label = "glow")
    val shape = RoundedCornerShape(if (wide) 26.dp else 22.dp)
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = if (wide) 0.dp else 104.dp)
            .scale(scale)
            .clip(shape)
            // Plain frosted glass; only a calm outline in the tile's colour tells the sections apart.
            .background(p.glass)
            .border((1f + glow).dp, lerp(colors.first.copy(alpha = TILE_EDGE), colors.first, glow), shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClickLabel = label, onClick = onClick)
            .padding(if (wide) 16.dp else 12.dp)
            .testTag("tile:$label"),
    ) { content(pressed) }
}

/** The section's line icon on a soft tint; it grows and tilts while its tile is pressed. */
@Composable
private fun TileIcon(@DrawableRes icon: Int, colors: Pair<Color, Color>, pressed: Boolean, size: Int) {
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
        // Danskly's own line icon in the section's colour, on a soft tint of it.
        Icon(painterResource(icon), contentDescription = null, tint = colors.first, modifier = Modifier.size((size * ICON_SHARE).dp))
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

private const val GLOW_MS = 120

/** The app icon's red, light to dark, behind the logo. */
private val LOGO_REDS = listOf(Color(0xFFFF6B81), Color(0xFFC8102E), Color(0xFF8E0B20))

/** How much of its tinted square a line icon fills. */
private const val ICON_SHARE = 0.52f
