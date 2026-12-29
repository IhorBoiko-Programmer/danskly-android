package app.danskly.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.R
import app.danskly.core.learning.WordLevels
import app.danskly.core.navigation.Route
import app.danskly.core.speech.Speaker
import app.danskly.core.text.TextTools
import app.danskly.ui.theme.LocalPalette

/** The speaker used by every "listen" button. Provided once at the top of the app. */
val LocalSpeaker = staticCompositionLocalOf<Speaker> { error("Speaker not provided") }

/** The ground: the chosen accent colour washes down from the top and fades out by the middle of the screen. */
@Composable
fun AppBackground(content: @Composable () -> Unit) {
    val p = LocalPalette.current
    val strength = if (p.background.luminance() < HALF) DARK_WASH else LIGHT_WASH
    Box(
        Modifier
            .fillMaxSize()
            .background(p.background)
            .drawBehind { drawRect(Brush.verticalGradient(listOf(p.accent.copy(alpha = strength), Color.Transparent), endY = size.height * WASH_END)) },
    ) { content() }
}

private const val HALF = 0.5f
private const val LIGHT_WASH = 0.14f
private const val DARK_WASH = 0.26f
private const val WASH_END = 0.6f

/**
 * Whether the screen shows a large title and whether that title has scrolled out of sight. The top bar shows
 * its small title only then, so the name is never on screen twice. [large] counts the large titles composed.
 */
class TitleState {
    var large by mutableStateOf(0)
    var scrolled by mutableStateOf(false)
    val showSmall: Boolean get() = large == 0 || scrolled
}

val LocalTitleState = staticCompositionLocalOf { TitleState() }

@Composable
fun TopBar(title: String, showBack: Boolean, onBack: () -> Unit) {
    val p = LocalPalette.current
    val titles = LocalTitleState.current
    val titleAlpha by animateFloatAsState(if (titles.showSmall) 1f else 0f, tween(TITLE_FADE_MS), label = "title")
    Row(
        Modifier
            .fillMaxWidth()
            // Clear over a large title at the top of the page; frosted glass once the small title shows.
            .background(p.glass.copy(alpha = p.glass.alpha * titleAlpha))
            .testTag("top-bar")
            // The status bar is hidden; the bar still keeps clear of the camera cut-out.
            .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top))
            .height(52.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(96.dp)) {
            if (showBack) {
                Text(
                    "‹ Назад",
                    color = p.accent,
                    fontSize = 17.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClickLabel = "Назад", role = Role.Button, onClick = onBack)
                        .padding(8.dp)
                        .testTag("back"),
                )
            }
        }
        Text(title, Modifier.weight(1f).graphicsLayer { alpha = titleAlpha }.testTag("title"), textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = p.ink)
        // Settings open only from the home page; this keeps the small title centred.
        Spacer(Modifier.width(96.dp))
    }
}

/** How strongly a tile's outline shows the theme's colour; every tile in a grid uses it, so the app looks alike everywhere. */
const val TILE_EDGE = 0.45f

/** The outline of every tile: the colour of the chosen theme (blue theme, blue outlines), a little softened. */
@Composable
fun tileEdge(): Color = LocalPalette.current.accent.copy(alpha = TILE_EDGE)

/** A frosted-glass card. Tiles in a grid set [tile] for the theme-coloured outline. */
@Composable
fun Glass(modifier: Modifier = Modifier, radius: Dp = 18.dp, padding: Dp = 0.dp, tile: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(radius)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(p.glass)
            .border(1.dp, if (tile) tileEdge() else p.line, shape)
            .padding(padding),
        content = content,
    )
}

@Composable
fun LargeTitle(text: String, modifier: Modifier = Modifier, danish: String = "", center: Boolean = false) {
    // While the large title is in view, the top bar keeps its small title hidden.
    val titles = LocalTitleState.current
    DisposableEffect(titles) {
        titles.large++
        onDispose { titles.large-- }
    }
    // [center]: for screens built around the middle, like the games.
    val wide = if (center) Modifier.fillMaxWidth() else Modifier
    val align = if (center) TextAlign.Center else TextAlign.Start
    Text(
        text,
        modifier.then(wide).padding(top = 8.dp, bottom = 4.dp),
        fontSize = 32.sp,
        lineHeight = 38.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        color = LocalPalette.current.ink,
        textAlign = align,
    )
    if (danish.isNotEmpty()) DanishLine(danish, wide.padding(bottom = 6.dp), fontSize = 16.sp, align = align)
}

@Composable
fun Subtitle(text: String, modifier: Modifier = Modifier, center: Boolean = false) {
    Text(text, modifier.fillMaxWidth().padding(bottom = 12.dp), color = LocalPalette.current.muted, textAlign = if (center) TextAlign.Center else TextAlign.Start)
}

@Composable
fun SectionTitle(text: String) {
    // Only page titles carry a Danish name; section headings stay short and quiet.
    Text(text, Modifier.padding(top = 18.dp, bottom = 8.dp), fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold, color = LocalPalette.current.ink)
}

/** A heading's name in Danish, in small italics under the Ukrainian one. */
@Composable
fun DanishLine(text: String, modifier: Modifier = Modifier, fontSize: TextUnit = 13.sp, align: TextAlign = TextAlign.Start) {
    Text(
        "🇩🇰 $text",
        modifier.testTag("da:$text"),
        color = LocalPalette.current.accent,
        fontSize = fontSize,
        lineHeight = fontSize * DANISH_LINE_HEIGHT,
        fontStyle = FontStyle.Italic,
        textAlign = align,
    )
}

private const val DANISH_LINE_HEIGHT = 1.3f

@Composable
fun Note(text: String, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Row(modifier.fillMaxWidth().padding(vertical = 6.dp).height(IntrinsicSize.Min).clip(RoundedCornerShape(12.dp)).background(p.glass)) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(p.accent))
        Text(text, Modifier.padding(12.dp), color = p.ink)
    }
}

/** A row in a grouped list: a line icon on a soft tile of its colour, title, optional subtitle and a chevron. */
@Composable
fun ListRow(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String? = null,
    color: Color = Color(0xFF5E5CE6),
    trailing: String = "›",
    lead: (@Composable () -> Unit)? = null,
    switch: Boolean? = null,
    onClick: () -> Unit,
) {
    val p = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = title, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("row:$title"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (lead != null) {
            lead()
        } else {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(iconBrush(color)), contentAlignment = Alignment.Center) {
                Icon(painterResource(icon), contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, color = p.ink)
            if (subtitle != null) Text(subtitle, color = p.muted, fontSize = 13.sp)
        }
        // An on/off setting shows a switch in the accent; the whole row turns it.
        if (switch != null) {
            Switch(
                checked = switch,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(checkedTrackColor = p.accent, checkedThumbColor = Color.White, uncheckedTrackColor = p.glass, uncheckedBorderColor = p.line),
            )
        } else {
            Text(trailing, color = p.muted, fontSize = 22.sp)
        }
    }
}

/**
 * A step's mark in a plan of the day: its number in an outlined circle, a green tick once done, or + for an extra.
 * The next step to do is drawn in the theme's colour. Home and «Сьогодні» use the same marks.
 */
@Composable
fun StepMark(mark: String, done: Boolean, current: Boolean, size: Dp = 28.dp) {
    val p = LocalPalette.current
    val edge = when {
        done -> p.ok
        current -> p.accent
        else -> p.line
    }
    Box(Modifier.size(size).clip(CircleShape).border(1.5.dp, edge, CircleShape), contentAlignment = Alignment.Center) {
        Text(if (done) "✓" else mark, color = if (done) p.ok else if (current) p.accent else p.muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

/** Thin separator between list rows. */
@Composable
fun RowDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(LocalPalette.current.line))
}

/** Lists rows inside one glass card with separators. */
@Composable
fun <T> GroupedList(items: List<T>, row: @Composable (T) -> Unit) {
    Glass {
        items.forEachIndexed { i, item ->
            if (i > 0) RowDivider()
            row(item)
        }
    }
}

/**
 * The app's buttons are one system:
 * - [PrimaryButton]: the one main action on a screen, filled with the accent colour;
 * - [SecondaryButton]: any other action, glass with a thin edge;
 * - a [SecondaryButton] with a [tint] only where the colour means something: green «Знаю», red «Не знаю» or «Видалити».
 * All share one height, corner, padding and type, so no section paints its buttons its own colour.
 */
@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    AppButton(text, modifier, enabled, primary = true, onClick = onClick)
}

@Composable
fun SecondaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, tint: Color? = null, onClick: () -> Unit) {
    AppButton(text, modifier, enabled, primary = false, tint = tint, onClick = onClick)
}

@Composable
private fun AppButton(
    text: String,
    modifier: Modifier,
    enabled: Boolean,
    primary: Boolean,
    tint: Color? = null,
    onClick: () -> Unit,
) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(14.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, label = "press")
    val haptic = LocalHapticFeedback.current
    Box(
        modifier
            .scale(scale)
            .clip(shape)
            // A tinted button is glass with only an edge of its colour, like the tiles: no coloured fill.
            // A button that cannot be pressed yet is plain glass with grey text, not a faded colour.
            .heightIn(min = BUTTON_HEIGHT.dp)
            .background(if (enabled && primary) p.accent else p.glass)
            .border(1.dp, if (!enabled) p.line else if (primary) p.accent else tint?.copy(alpha = TINT_EDGE) ?: p.line, shape)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button) {
                // A light tick under the finger (quiet when haptics are off in Settings).
                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics { contentDescription = text },
        contentAlignment = Alignment.Center,
    ) {
        val color = if (primary) Color.White else tint ?: p.ink
        Text(text, color = if (enabled) color else p.muted, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

/** A pill that can be selected, e.g. quiz modes or exercise presets. */
@Composable
fun Chip(text: String, selected: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(50)
    val haptic = LocalHapticFeedback.current
    Text(
        text,
        modifier
            .clip(shape)
            .background(if (selected) p.accent else p.glass)
            .border(1.dp, if (selected) p.accent else p.line, shape)
            .clickable(role = Role.Button) {
                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onClick()
            }
            .semantics { this.selected = selected }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        color = if (selected) Color.White else p.muted,
        fontSize = 14.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
    )
}

/**
 * The app's one way to pick one of a few options: a round track with equal parts, the chosen one filled with the
 * accent. Cards, new words a day, speech speed, the theme and the order of words all use it. [selected] may be
 * none of them (a speed set by the slider).
 */
@Composable
fun <T> Segmented(options: List<Pair<T, String>>, selected: T?, modifier: Modifier, tagOf: (T) -> String, onSelect: (T) -> Unit) {
    val p = LocalPalette.current
    val haptic = LocalHapticFeedback.current
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(p.glass)
            .border(1.dp, p.line, RoundedCornerShape(50))
            .padding(4.dp),
    ) {
        options.forEach { (value, label) ->
            val on = value == selected
            Text(
                label,
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (on) p.accent else Color.Transparent)
                    .clickable(role = Role.Tab) {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onSelect(value)
                    }
                    .semantics { this.selected = on }
                    .padding(vertical = 10.dp)
                    .testTag(tagOf(value)),
                color = if (on) Color.White else p.muted,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                fontSize = 15.sp,
                maxLines = 1,
            )
        }
    }
}

/** Round "listen" button. With [slow] it shows a turtle and speaks slower. */
@Composable
fun SpeakButton(text: String, big: Boolean = false, slow: Boolean = false) {
    val p = LocalPalette.current
    val speaker = LocalSpeaker.current
    val clean = TextTools.forSpeech(text)
    val size = when {
        big && !slow -> 60.dp
        big -> 46.dp
        else -> 36.dp
    }
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(p.accent.copy(alpha = 0.12f))
            .clickable(onClickLabel = if (slow) "Повільно" else "Прослухати", role = Role.Button) { speaker.speak(text, slow) }
            .semantics { contentDescription = (if (slow) "Повільно: " else "Прослухати: ") + clean },
        contentAlignment = Alignment.Center,
    ) {
        if (slow) {
            Text("🐢", fontSize = if (big) 22.sp else 16.sp)
        } else {
            Icon(painterResource(R.drawable.ic_speaker), contentDescription = null, tint = p.accent, modifier = Modifier.size(if (big) 30.dp else 20.dp))
        }
    }
}

/** Normal and slow listen buttons side by side. */
@Composable
fun SpeakPair(text: String, big: Boolean = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        SpeakButton(text, big)
        SpeakButton(text, big, slow = true)
    }
}

@Composable
fun ProgressLine(fraction: Float, start: Color, end: Color, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    // Fills from empty when it appears, and glides to a new value.
    val shown = remember { Animatable(0f) }
    LaunchedEffect(fraction) { shown.animateTo(fraction, tween(PROGRESS_MS)) }
    Box(modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)).background(p.line)) {
        Box(
            Modifier
                .fillMaxWidth(shown.value.coerceIn(0.02f, 1f))
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Brush.horizontalGradient(listOf(start, end))),
        )
    }
}

/** Text where *marked* parts are shown bold in the accent colour. */
@Composable
fun HighlightedText(text: String, style: TextStyle = TextStyle.Default, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Text(highlight(text, p.accent), modifier, style = style, color = p.ink)
}

fun highlight(text: String, accent: Color): AnnotatedString = buildAnnotatedString {
    TextTools.highlights(text).forEach { seg ->
        if (seg.highlighted) withStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold)) { append(seg.text) } else append(seg.text)
    }
}

/** A Danish example with its translation, a red bar on the left and listen buttons. */
@Composable
fun ExampleRow(danish: String, ukrainian: String, tag: String? = null, slowButton: Boolean = false) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(p.accent))
        Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
            if (tag != null) Text(tag, color = p.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            HighlightedText(danish, TextStyle(fontWeight = FontWeight.SemiBold))
            Text(ukrainian, color = p.muted, fontSize = 14.sp)
        }
        if (slowButton) SpeakPair(danish) else SpeakButton(danish)
    }
}

/**
 * A word's or a rule's level the same way everywhere: «Рівень слова» and the stage's name in a soft accent pill
 * («Нове», «Знайоме», «Запам’ятовується», «Засвоєне», «Вивчене»), as on a word's page.
 */
@Composable
fun StageLine(label: String, box: Int, modifier: Modifier) {
    val p = LocalPalette.current
    Row(
        modifier.semantics(mergeDescendants = true) { contentDescription = "$label: $box з ${WordLevels.MAX}" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(end = 8.dp))
        Text(
            WordLevels.NAMES[box],
            Modifier.clip(RoundedCornerShape(50)).background(p.accent.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 3.dp).testTag("stage"),
            color = p.accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** A result's mark: a line icon, white in a round of the accent, springing in (exercises, Blitz, games). */
@Composable
fun ResultMark(@DrawableRes icon: Int, modifier: Modifier) {
    val p = LocalPalette.current
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(88.dp).popIn().clip(CircleShape).background(Brush.linearGradient(listOf(p.accent, p.accent.copy(alpha = 0.6f)))),
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(icon), contentDescription = null, tint = Color.White, modifier = Modifier.size(40.dp)) }
    }
}

/** The soft tint behind a list or topic icon: [color] at low strength, so the icon stands out on glass. */
fun iconBrush(color: Color): Brush = SolidColor(color.copy(alpha = ICON_TINT))

private const val PROGRESS_MS = 700
private const val BUTTON_HEIGHT = 52
private const val TINT_EDGE = 0.5f

/** The gear that opens Settings: in the top bar, and on the home screen next to the greeting. */
@Composable
fun SettingsButton(onClick: () -> Unit) {
    Icon(
        painterResource(R.drawable.ic_settings),
        contentDescription = "Налаштування",
        tint = LocalPalette.current.accent,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(8.dp)
            .size(24.dp)
            .testTag("settings"),
    )
}

/**
 * Centred text of up to two lines that never breaks inside a word: when the longest word is wider than the space,
 * the text gets smaller until it fits (but not below [MIN_FIT_SP]). Measured and drawn by hand, so it also works
 * inside rows that ask their children for intrinsic sizes.
 */
@Composable
fun WholeWordsText(text: String, fontSize: TextUnit, color: Color, modifier: Modifier = Modifier, fontWeight: FontWeight? = null, fontStyle: FontStyle? = null) {
    val measurer = rememberTextMeasurer()
    val laidOut = remember { arrayOfNulls<TextLayoutResult>(1) }
    val words = text.split(' ')
    Layout(
        modifier
            .semantics { this.text = AnnotatedString(text) }
            .drawBehind { laidOut[0]?.let { drawText(it) } },
    ) { _, constraints ->
        fun style(size: Float) = TextStyle(
            color = color, fontSize = size.sp, lineHeight = (size * FIT_LINE_HEIGHT).sp,
            fontWeight = fontWeight, fontStyle = fontStyle, textAlign = TextAlign.Center,
        )
        fun widest(size: Float) = words.maxOf { measurer.measure(it, style(size), maxLines = 1).size.width }
        var size = fontSize.value
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else widest(size)
        while (size > MIN_FIT_SP && widest(size) > width) size -= FIT_STEP_SP
        val result = measurer.measure(text, style(size), TextOverflow.Ellipsis, maxLines = 2, constraints = Constraints.fixedWidth(width))
        laidOut[0] = result
        layout(width, result.size.height) {}
    }
}

private const val MIN_FIT_SP = 8f
private const val FIT_STEP_SP = 0.5f
private const val FIT_LINE_HEIGHT = 1.18f

/** Tells the top bar once the large title has scrolled out of sight (about 56 dp down the page). */
@Composable
fun TrackTitle(scrolledPast: () -> Boolean) {
    val titles = LocalTitleState.current
    val past by remember { derivedStateOf(scrolledPast) }
    SideEffect { titles.scrolled = past }
}

/** The tab bar at the bottom: the five main sections, the current one in the accent colour. */
@Composable
fun BottomBar(current: Route, onTab: (Route) -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .background(p.glass)
            .drawBehind { drawLine(p.line, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) }
            .navigationBarsPadding()
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .testTag("tab-bar"),
    ) {
        TAB_ITEMS.forEach { (route, icon, label) ->
            val selected = route == current
            val pill by animateColorAsState(if (selected) p.accent.copy(alpha = TAB_PILL) else Color.Transparent, label = "tab")
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClickLabel = label, role = Role.Tab) { onTab(route) }
                    .padding(vertical = 4.dp)
                    .semantics { this.selected = selected }
                    .testTag("tab:$label"),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(width = 54.dp, height = 30.dp).clip(RoundedCornerShape(15.dp)).background(pill), contentAlignment = Alignment.Center) {
                    Icon(painterResource(icon), contentDescription = null, tint = if (selected) p.accent else p.muted, modifier = Modifier.size(22.dp))
                }
                Text(
                    label,
                    Modifier.padding(top = 2.dp),
                    color = if (selected) p.accent else p.muted,
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                )
            }
        }
    }
}

private val TAB_ITEMS = listOf(
    Triple(Route.Home, R.drawable.ic_section_home, "Головна"),
    Triple(Route.Topics, R.drawable.ic_section_words, "Слова"),
    Triple(Route.Exercises, R.drawable.ic_section_tasks, "Завдання"),
    Triple(Route.Games, R.drawable.ic_section_games, "Ігри"),
    Triple(Route.Stats, R.drawable.ic_section_progress, "Прогрес"),
)
private const val TAB_PILL = 0.16f
private const val TITLE_FADE_MS = 180

/** How strongly an icon's square is tinted with its colour: soft, so the emoji stands out. */
const val ICON_TINT = 0.2f
