package app.danskly.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.R
import app.danskly.ui.theme.LocalPalette
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

// Small pieces of motion shared by the screens. Every one of them stands still when the learner
// turned animations off on the phone.

/** The home tiles come in one after another only the first time Home shows after the app starts. */
private var introPlayed = false

/** True once per app start: whether the home screen should play its entrance. */
@Composable
fun playIntro(): Boolean {
    val moving = animationsOn()
    return remember { (moving && !introPlayed).also { introPlayed = true } }
}

/** Fades [index] steps after the first item and rises into place, when [play] is true. */
@Composable
fun Modifier.appear(index: Int, play: Boolean): Modifier {
    val shown = remember { Animatable(if (play) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (play) {
            delay(index * STAGGER_MS)
            shown.animateTo(1f, tween(APPEAR_MS, easing = FastOutSlowInEasing))
        }
    }
    val rise = with(LocalDensity.current) { RISE.dp.toPx() }
    return graphicsLayer {
        alpha = shown.value
        translationY = (1 - shown.value) * rise
    }
}

/** [target] counted up from zero when it first shows, then rolling to each new value. */
@Composable
fun countUp(target: Int): Int {
    val moving = animationsOn()
    val value = remember { Animatable(if (moving) 0f else target.toFloat()) }
    LaunchedEffect(target) { if (moving) value.animateTo(target.toFloat(), tween(COUNT_MS, easing = FastOutSlowInEasing)) else value.snapTo(target.toFloat()) }
    return value.value.roundToInt()
}

/** The last streak a flame showed, so a flame can tell when the streak has grown. */
private var lastStreak = -1

/** 🔥 that breathes gently while there is a streak and jumps when the streak grows. */
@Composable
fun Flame(streak: Int, fontSize: TextUnit, modifier: Modifier = Modifier) {
    val moving = animationsOn()
    val grew = remember(streak) { (lastStreak in 0 until streak).also { lastStreak = streak } }
    val jump = remember(streak) { Animatable(if (moving && grew) JUMP else 1f) }
    LaunchedEffect(streak) { jump.animateTo(1f, spring(dampingRatio = 0.3f, stiffness = Spring.StiffnessLow)) }
    val breath = rememberInfiniteTransition(label = "flame")
        .animateFloat(1f, if (moving && streak > 0) BREATH else 1f, infiniteRepeatable(tween(BREATH_MS), RepeatMode.Reverse), label = "breath")
    Text(
        "🔥",
        modifier
            .graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 1f)
                scaleX = jump.value * breath.value
                scaleY = jump.value * breath.value
            }
            .testTag("flame"),
        fontSize = fontSize,
    )
}

/** Grows from nothing with a springy overshoot when it first shows, like a badge being stamped on. */
@Composable
fun Modifier.popIn(): Modifier {
    val moving = animationsOn()
    val size = remember { Animatable(if (moving) 0f else 1f) }
    LaunchedEffect(Unit) { size.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMediumLow)) }
    return graphicsLayer {
        scaleX = size.value
        scaleY = size.value
    }
}

/**
 * A short shake, played each time [key] changes after the first time (for a lost life), or right away when
 * [from] is given and differs from [key] (for a wrong answer as it shows).
 */
@Composable
fun Modifier.shakeOn(key: Int, from: Int? = null): Modifier {
    val moving = animationsOn()
    val first = remember { from ?: key }
    val shift = remember { Animatable(0f) }
    LaunchedEffect(key) {
        if (moving && key != first) {
            shift.animateTo(0f, keyframes { durationMillis = SHAKE_MS; -1f at 60; 1f at 140; -0.6f at 220; 0.3f at 300 })
        }
    }
    val distance = with(LocalDensity.current) { SHAKE.dp.toPx() }
    return graphicsLayer { translationX = shift.value * distance }
}

/** A quick swell each time [key] changes; for the last seconds of a timer. */
@Composable
fun Modifier.beatOn(key: Int, beating: Boolean): Modifier {
    val moving = animationsOn()
    val size = remember { Animatable(1f) }
    LaunchedEffect(key) {
        if (moving && beating) {
            size.snapTo(BEAT)
            size.animateTo(1f, tween(BEAT_MS))
        }
    }
    return graphicsLayer {
        scaleX = size.value
        scaleY = size.value
    }
}

/** Three dots that hop one after another while the AI is writing. Read out as [label]. */
@Composable
fun TypingDots(label: String, modifier: Modifier = Modifier, color: Color = LocalPalette.current.muted) {
    val moving = animationsOn()
    val hop = with(LocalDensity.current) { HOP.dp.toPx() }
    val dots = rememberInfiniteTransition(label = "dots")
    Row(
        modifier.semantics { contentDescription = label }.testTag("typing"),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(DOTS) { i ->
            val phase = dots.animateFloat(
                0f,
                if (moving) 1f else 0f,
                infiniteRepeatable(tween(DOTS_MS, easing = LinearEasing), initialStartOffset = StartOffset(i * DOT_GAP_MS)),
                label = "dot",
            )
            Box(
                Modifier
                    .graphicsLayer {
                        val up = hopAt(phase.value)
                        translationY = -up * hop
                        alpha = 0.45f + up * 0.55f
                    }
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

/** A microphone with rings spreading out of it, while the phone is listening. */
@Composable
fun ListeningMic(color: Color, modifier: Modifier = Modifier) {
    val moving = animationsOn()
    val rings = rememberInfiniteTransition(label = "rings")
    Box(modifier.size(MIC_AREA.dp).semantics { contentDescription = "Слухаю" }.testTag("listening"), contentAlignment = Alignment.Center) {
        repeat(RINGS) { i ->
            val wave = rings.animateFloat(
                0f,
                if (moving) 1f else 0f,
                infiniteRepeatable(tween(RING_MS, easing = LinearEasing), initialStartOffset = StartOffset(i * RING_MS / RINGS)),
                label = "ring",
            )
            Box(
                Modifier
                    .size(MIC.dp)
                    .graphicsLayer {
                        val grow = 1f + wave.value * (MIC_AREA / MIC.toFloat() - 1f)
                        scaleX = grow
                        scaleY = grow
                        alpha = (1f - wave.value) * RING_ALPHA
                    }
                    .clip(CircleShape)
                    .background(color),
            )
        }
        Box(Modifier.size(MIC.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_mic), contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
        }
    }
}

/** How high a dot is at [phase] of its loop: one quick hop at the start, then a rest. */
internal fun hopAt(phase: Float): Float = if (phase < HOP_PART) sin(phase / HOP_PART * PI.toFloat()) else 0f

/**
 * [text] followed by typing dots: what the app is busy with while it waits for the AI. With [lines], shimmering
 * grey lines show where the answer will appear.
 */
@Composable
fun Thinking(text: String, modifier: Modifier = Modifier, lines: Int = 0) {
    val p = LocalPalette.current
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(text, color = p.muted, fontSize = 15.sp)
            TypingDots(text)
        }
        if (lines > 0) Skeleton(lines)
    }
}

private const val STAGGER_MS = 55L
private const val APPEAR_MS = 380
private const val RISE = 28
private const val COUNT_MS = 900
private const val JUMP = 1.7f
private const val BREATH = 1.12f
private const val BREATH_MS = 900
private const val SHAKE_MS = 360
private const val SHAKE = 8
private const val BEAT = 1.25f
private const val BEAT_MS = 320
private const val DOTS = 3
private const val DOTS_MS = 1100
private const val DOT_GAP_MS = 160
private const val HOP = 5
private const val HOP_PART = 0.4f
private const val MIC = 64
private const val MIC_AREA = 140
private const val RINGS = 3
private const val RING_MS = 1800
private const val RING_ALPHA = 0.45f
