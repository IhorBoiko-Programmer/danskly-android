package app.danskly.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.ui.theme.LocalPalette
import kotlin.math.PI
import kotlin.math.sin

// Pieces of the app's look: the daily-goal ring, falling snow, friendly empty screens and loading skeletons.

/**
 * A ring that fills as the day's work grows, with "7/20" inside. When the goal is reached the ring closes
 * in [done] colour and gives a little pulse.
 */
@Composable
fun GoalRing(actions: Int, goal: Int, color: Color, done: Color, modifier: Modifier = Modifier, size: Dp = 64.dp) {
    val p = LocalPalette.current
    val moving = animationsOn()
    val reached = actions >= goal
    val target = (actions.toFloat() / goal).coerceIn(0f, 1f)
    val fill = remember { Animatable(if (moving) 0f else target) }
    LaunchedEffect(target) { fill.animateTo(target, tween(RING_MS, easing = FastOutSlowInEasing)) }
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(reached) {
        if (moving && reached) {
            pulse.snapTo(PULSE)
            pulse.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessLow))
        }
    }
    Box(
        modifier
            .size(size)
            .graphicsLayer {
                scaleX = pulse.value
                scaleY = pulse.value
            }
            .semantics { contentDescription = "Мета дня: $actions з $goal" }
            .testTag("goal-ring"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val width = this.size.minDimension * RING_WIDTH
            val stroke = Stroke(width = width, cap = StrokeCap.Round)
            val inset = width / 2
            val arcSize = androidx.compose.ui.geometry.Size(this.size.width - width, this.size.height - width)
            drawArc(p.line, 0f, FULL, false, Offset(inset, inset), arcSize, style = stroke)
            drawArc(if (reached) done else color, START, FULL * fill.value, false, Offset(inset, inset), arcSize, style = stroke)
        }
        Text(
            if (reached) "✓" else "$actions/$goal",
            color = if (reached) done else p.ink,
            fontSize = if (reached) 24.sp else 13.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** Snowflakes drifting down over the screen, for the winter holidays. Nothing falls with animations off. */
@Composable
fun Snowfall(modifier: Modifier = Modifier, color: Color = Color.White) {
    if (!animationsOn()) return
    val fall = rememberInfiniteTransition(label = "snow")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(SNOW_MS, easing = LinearEasing)), label = "fall")
    val radius = with(LocalDensity.current) { FLAKE.dp.toPx() }
    Canvas(modifier.fillMaxSize().testTag("snow")) {
        repeat(FLAKES) { i ->
            // Each flake has its own column, speed, size and sway, from its number, so the snow looks random but stays put.
            val column = (i * GOLDEN) % 1f
            val speed = 0.6f + (i * 7 % 5) / 10f
            val y = ((fall.value * speed + i / FLAKES.toFloat()) % 1f) * size.height
            val sway = sin((fall.value * 2 * PI * speed + i).toFloat()) * radius * 3
            val r = radius * (0.6f + (i % 3) * 0.3f)
            drawCircle(color.copy(alpha = SNOW_ALPHA), r, Offset(column * size.width + sway, y))
        }
    }
}

/** A friendly empty screen: a big gently floating line icon, a title and what to do next. */
@Composable
fun EmptyState(@DrawableRes icon: Int, title: String, text: String, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val moving = animationsOn()
    val float = rememberInfiniteTransition(label = "float")
        .animateFloat(0f, if (moving) 1f else 0f, infiniteRepeatable(tween(FLOAT_MS), RepeatMode.Reverse), label = "bob")
    val lift = with(LocalDensity.current) { LIFT.dp.toPx() }
    Column(modifier.fillMaxWidth().padding(vertical = 24.dp).testTag("empty-state"), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(112.dp)
                .graphicsLayer { translationY = -float.value * lift }
                .clip(RoundedCornerShape(36.dp))
                .background(p.accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(icon), contentDescription = null, tint = p.accent, modifier = Modifier.size(48.dp))
        }
        Text(title, color = p.ink, fontSize = 19.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp))
        Text(text, color = p.muted, fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp, start = 12.dp, end = 12.dp))
    }
}

/** Grey lines that shimmer where text is about to appear, while the AI writes it. */
@Composable
fun Skeleton(lines: Int, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val moving = animationsOn()
    val glow = rememberInfiniteTransition(label = "skeleton")
        .animateFloat(SHIMMER_LOW, if (moving) SHIMMER_HIGH else SHIMMER_LOW, infiniteRepeatable(tween(SHIMMER_MS), RepeatMode.Reverse), label = "glow")
    Column(modifier.fillMaxWidth().testTag("skeleton")) {
        repeat(lines) { i ->
            // The last line is shorter, like the end of a paragraph.
            val width = if (i == lines - 1) LAST_LINE else 1f
            Box(
                Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth(width)
                    .height(14.dp)
                    .graphicsLayer { alpha = glow.value }
                    .clip(RoundedCornerShape(7.dp))
                    .background(p.muted.copy(alpha = 0.35f)),
            )
        }
    }
}

private const val RING_MS = 900
private const val PULSE = 1.18f
private const val RING_WIDTH = 0.11f
private const val FULL = 360f
private const val START = -90f
private const val SNOW_MS = 14_000
private const val FLAKES = 28
private const val FLAKE = 2.5f
private const val GOLDEN = 0.618034f
private const val SNOW_ALPHA = 0.75f
private const val FLOAT_MS = 1600
private const val LIFT = 8
private const val SHIMMER_MS = 750
private const val SHIMMER_LOW = 0.35f
private const val SHIMMER_HIGH = 1f
private const val LAST_LINE = 0.6f
