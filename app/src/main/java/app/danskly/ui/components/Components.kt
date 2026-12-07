package app.danskly.ui.components

import androidx.compose.ui.graphics.luminance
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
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
import app.danskly.core.navigation.Route
import app.danskly.core.speech.Speaker
import app.danskly.core.text.TextTools
import app.danskly.ui.theme.LocalPalette
import app.danskly.ui.theme.Palette

/** The speaker used by every "listen" button. Provided once at the top of the app. */
val LocalSpeaker = staticCompositionLocalOf<Speaker> { error("Speaker not provided") }

/** The aurora: soft pink, blue and violet glows behind the frosted-glass surfaces. */
@Composable
fun AppBackground(content: @Composable () -> Unit) {
    val p = LocalPalette.current
    val backdrop = LocalBackdrop.current
    val dark = p.background.luminance() < HALF
    Box(
        Modifier
            .fillMaxSize()
            .background(backdrop.base(dark) ?: p.background)
            .drawBehind { if (backdrop == Backdrop.AURORA) aurora(p) else backdrop.draw(this, dark, p.accent) },
    ) { content() }
}

private fun DrawScope.aurora(p: Palette) {
    drawCircle(Brush.radialGradient(listOf(p.blobWarm, Color.Transparent), Offset(size.width * 0.1f, 0f), size.width * 0.9f), size.width * 0.9f, Offset(size.width * 0.1f, 0f))
    drawCircle(Brush.radialGradient(listOf(p.blobCool, Color.Transparent), Offset(size.width, size.height * 0.3f), size.width), size.width, Offset(size.width, size.height * 0.3f))
    val violet = Offset(size.width * 0.4f, size.height)
    drawCircle(Brush.radialGradient(listOf(p.blobViolet, Color.Transparent), violet, size.width * 1.1f), size.width * 1.1f, violet)
}

/** Background ideas, each with a light and a dark version, to compare side by side. */
enum class Backdrop {
    /** The pink, blue and violet glows the app has now. */
    AURORA,
    /** A calm cool wash: blue-grey by day, deep slate by night. */
    MIST {
        override fun base(dark: Boolean) = if (dark) Color(0xFF0D111C) else Color(0xFFF3F5FA)
        override fun draw(scope: DrawScope, dark: Boolean, accent: Color) = with(scope) {
            val colors = if (dark) listOf(Color(0xFF16203A), Color(0xFF0D111C), Color(0xFF0B0E17)) else listOf(Color(0xFFE2E9F7), Color(0xFFF3F5FA), Color(0xFFF7F4FA))
            drawRect(Brush.verticalGradient(colors))
            glow(if (dark) Color(0x332F5BB0) else Color(0x3398B8F0), 1f, 0.05f, 0.9f)
        }
    },
    /** Plain: near-white grey or graphite, the cards carry all the colour. */
    CLEAN {
        override fun base(dark: Boolean) = if (dark) Color(0xFF101114) else Color(0xFFF2F3F6)
    },
    /** Soft peach light at the top by day, a warm rose glow at night. */
    DAWN {
        override fun base(dark: Boolean) = if (dark) Color(0xFF110D13) else Color(0xFFFAF7F4)
        override fun draw(scope: DrawScope, dark: Boolean, accent: Color) = with(scope) {
            val top = if (dark) Color(0xFF2A1520) else Color(0xFFFDE7DC)
            drawRect(Brush.verticalGradient(listOf(top, base(dark)), endY = size.height * 0.55f))
            glow(if (dark) Color(0x40A8475F) else Color(0x30F6B6C8), 0.9f, 0f, 0.8f)
        }
    },
    /** Northern lights: a green-teal band across the top. */
    NORDLYS {
        override fun base(dark: Boolean) = if (dark) Color(0xFF071014) else Color(0xFFF1F6F5)
        override fun draw(scope: DrawScope, dark: Boolean, accent: Color) = with(scope) {
            glow(if (dark) Color(0x5514806A) else Color(0x3366D2B4), 0.15f, 0f, 0.9f)
            glow(if (dark) Color(0x44205C9E) else Color(0x2C7FB2F0), 0.85f, 0.08f, 0.8f)
        }
    },
    /** Danish: warm paper by day, near-black at night, with one red light in the top corner. */
    DANISH {
        override fun base(dark: Boolean) = if (dark) Color(0xFF0F0A0C) else Color(0xFFF5F3EF)
        override fun draw(scope: DrawScope, dark: Boolean, accent: Color) = scope.glow(if (dark) Color(0x55A0102A) else Color(0x26E0002A), 0.05f, -0.02f, 1.1f)
    },
    /** A diagonal blend, lavender to blue by day, indigo to violet at night. */
    MESH {
        override fun base(dark: Boolean) = if (dark) Color(0xFF0C0B1A) else Color(0xFFF2F1FA)
        override fun draw(scope: DrawScope, dark: Boolean, accent: Color) = with(scope) {
            val colors = if (dark) listOf(Color(0xFF1B1640), Color(0xFF0C0B1A), Color(0xFF0E1A33)) else listOf(Color(0xFFEDE6FB), Color(0xFFF4F3FA), Color(0xFFE3EEFB))
            drawRect(Brush.linearGradient(colors, Offset.Zero, Offset(size.width, size.height)))
        }
    },
    /** A neutral ground with a big soft light in the chosen accent colour, and a smaller one below. */
    ACCENT_GLOW {
        override fun base(dark: Boolean) = if (dark) Color(0xFF0C0D12) else Color(0xFFF4F4F7)
        override fun draw(scope: DrawScope, dark: Boolean, accent: Color) = with(scope) {
            glow(accent.copy(alpha = if (dark) 0.30f else 0.16f), 0.1f, 0f, 1f)
            glow(accent.copy(alpha = if (dark) 0.14f else 0.08f), 0.9f, 1f, 0.9f)
        }
    },
    /** The accent colour washes down from the top and fades out by the middle of the screen. */
    ACCENT_WASH {
        override fun base(dark: Boolean) = if (dark) Color(0xFF0C0D12) else Color(0xFFF5F5F8)
        override fun draw(scope: DrawScope, dark: Boolean, accent: Color) = with(scope) {
            drawRect(Brush.verticalGradient(listOf(accent.copy(alpha = if (dark) 0.26f else 0.14f), Color.Transparent), endY = size.height * 0.6f))
        }
    };

    /** The flat colour under the drawing; null keeps the palette's own. */
    open fun base(dark: Boolean): Color? = null

    open fun draw(scope: DrawScope, dark: Boolean, accent: Color) = Unit
}

private fun DrawScope.glow(color: Color, x: Float, y: Float, radius: Float) {
    val center = Offset(size.width * x, size.height * y)
    drawCircle(Brush.radialGradient(listOf(color, Color.Transparent), center, size.width * radius), size.width * radius, center)
}

val LocalBackdrop = staticCompositionLocalOf { Backdrop.AURORA }

private const val HALF = 0.5f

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

/** A frosted-glass card. */
@Composable
fun Glass(modifier: Modifier = Modifier, radius: Dp = 18.dp, padding: Dp = 0.dp, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(radius)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(p.glass)
            .border(1.dp, p.line, shape)
            .padding(padding),
        content = content,
    )
}

@Composable
fun LargeTitle(text: String, modifier: Modifier = Modifier, danish: String = "") {
    // While the large title is in view, the top bar keeps its small title hidden.
    val titles = LocalTitleState.current
    DisposableEffect(titles) {
        titles.large++
        onDispose { titles.large-- }
    }
    Text(text, modifier.padding(top = 8.dp, bottom = 4.dp), fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp, color = LocalPalette.current.ink)
    if (danish.isNotEmpty()) DanishLine(danish, Modifier.padding(bottom = 6.dp), fontSize = 16.sp)
}

@Composable
fun Subtitle(text: String, modifier: Modifier = Modifier, center: Boolean = false) {
    Text(text, modifier.fillMaxWidth().padding(bottom = 12.dp), color = LocalPalette.current.muted, textAlign = if (center) TextAlign.Center else TextAlign.Start)
}

@Composable
fun SectionTitle(text: String, danish: String = "") {
    if (danish.isEmpty()) {
        Text(text, Modifier.padding(top = 18.dp, bottom = 8.dp), fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold, color = LocalPalette.current.ink)
    } else {
        Column(Modifier.padding(top = 18.dp, bottom = 8.dp)) {
            Text(text, fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold, color = LocalPalette.current.ink)
            DanishLine(danish)
        }
    }
}

/** A heading's name in Danish, in small italics under the Ukrainian one. */
@Composable
fun DanishLine(text: String, modifier: Modifier = Modifier, fontSize: TextUnit = 13.sp) {
    Text(
        "🇩🇰 $text",
        modifier.testTag("da:$text"),
        color = LocalPalette.current.accent,
        fontSize = fontSize,
        lineHeight = fontSize * DANISH_LINE_HEIGHT,
        fontStyle = FontStyle.Italic,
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

/** A row in a grouped list: coloured icon, title, optional subtitle and a chevron. */
@Composable
fun ListRow(icon: String, title: String, subtitle: String? = null, color: Color = Color(0xFF5E5CE6), trailing: String = "›", danish: String = "", onClick: () -> Unit) {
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
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(iconBrush(color)), contentAlignment = Alignment.Center) {
            Text(icon, fontSize = 22.sp)
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, color = p.ink)
            if (danish.isNotEmpty()) DanishLine(danish)
            if (subtitle != null) Text(subtitle, color = p.muted, fontSize = 13.sp)
        }
        Text(trailing, color = p.muted, fontSize = 22.sp)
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
            .background(if (selected) p.ink else p.glass)
            .border(1.dp, if (selected) p.ink else p.line, shape)
            .clickable(role = Role.Button) {
                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onClick()
            }
            .semantics { this.selected = selected }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        color = if (selected) p.background else p.muted,
        fontSize = 14.sp,
    )
}

/** Segmented control with equal-width options. */
@Composable
fun <T> Segmented(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(12.dp)).background(p.line).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEach { (value, label) ->
            val on = value == selected
            Text(
                label,
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (on) p.ink else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(value) }
                    .semantics { this.selected = on }
                    .padding(vertical = 10.dp),
                color = if (on) p.background else p.ink,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                fontSize = 14.sp,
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

/** Buttons that type æ, ø and å, which are missing on Ukrainian keyboards. */
@Composable
fun DanishLetters(onLetter: (String) -> Unit) {
    Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("æ", "ø", "å").forEach { letter -> Chip(letter, modifier = Modifier.widthIn(min = 48.dp)) { onLetter(letter) } }
    }
}

/** The soft tint behind a list or topic icon: [color] at low strength, so the emoji stands out on glass. */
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
    Triple(Route.Stats, R.drawable.ic_section_progress, "Прогрес"),
)
private const val TAB_PILL = 0.16f
private const val TITLE_FADE_MS = 180

/** How strongly an icon's square is tinted with its colour: soft, so the emoji stands out. */
const val ICON_TINT = 0.2f
