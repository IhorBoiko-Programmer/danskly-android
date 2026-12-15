package app.danskly.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.ui.theme.LocalPalette
import kotlinx.coroutines.delay

/** False when the learner turned animations off on the phone (Developer options or accessibility). */
@Composable
fun animationsOn(): Boolean {
    val context = LocalContext.current
    return remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }
}

/**
 * A quiet note for a moment worth marking (a passed topic, the daily goal, a new badge): a small glass pill
 * slides down from the top with a green tick drawing itself, or with [emoji] instead, and after a moment it
 * slides away. It covers nothing else and can be tapped away early. No confetti.
 */
@Composable
fun QuietToast(message: String, emoji: String? = null, onDone: () -> Unit) {
    val p = LocalPalette.current
    val moving = animationsOn()
    val haptic = LocalHapticFeedback.current
    val shown = remember(message) { Animatable(if (moving) 0f else 1f) }
    val tick = remember(message) { Animatable(if (moving) 0f else 1f) }
    LaunchedEffect(message) {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        shown.animateTo(1f, spring(dampingRatio = TOAST_DAMPING, stiffness = Spring.StiffnessMediumLow))
        tick.animateTo(1f, tween(TICK_MS, easing = FastOutSlowInEasing))
        delay(TOAST_HOLD_MS)
        shown.animateTo(0f, tween(TOAST_OUT_MS))
        onDone()
    }
    val drop = with(LocalDensity.current) { TOAST_DROP.dp.toPx() }
    Box(
        Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            // Above the bottom bar, like a snackbar, so it never covers a page's title.
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
            .padding(bottom = TOAST_BOTTOM.dp, start = 24.dp, end = 24.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Row(
            Modifier
                .graphicsLayer {
                    translationY = (1f - shown.value) * drop
                    alpha = shown.value
                }
                .clip(RoundedCornerShape(50))
                .background(p.background)
                .border(1.dp, p.ok.copy(alpha = TOAST_EDGE), RoundedCornerShape(50))
                .clickable(onClickLabel = "Закрити", onClick = onDone)
                .padding(start = 12.dp, end = 18.dp, top = 10.dp, bottom = 10.dp)
                .testTag("toast"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (emoji != null) Text(emoji, fontSize = 20.sp) else Canvas(Modifier.size(22.dp)) {
                val stroke = 2.2.dp.toPx()
                drawCircle(p.ok, radius = size.minDimension / 2 - stroke / 2, style = Stroke(stroke))
                // The tick draws itself from its short stroke to the long one.
                val path = Path().apply {
                    moveTo(size.width * 0.28f, size.height * 0.52f)
                    lineTo(size.width * 0.44f, size.height * 0.67f)
                    lineTo(size.width * 0.73f, size.height * 0.36f)
                }
                val measure = PathMeasure().apply { setPath(path, false) }
                val part = Path()
                measure.getSegment(0f, measure.length * tick.value, part, true)
                drawPath(part, p.ok, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            Text(message, Modifier.padding(start = 10.dp), color = p.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
        }
    }
}

private const val TOAST_DAMPING = 0.75f
private const val TICK_MS = 350
private const val TOAST_HOLD_MS = 1800L
private const val TOAST_OUT_MS = 250
private const val TOAST_DROP = 72
/** How far above the bottom of the screen the note sits: clear of the bottom bar. */
private const val TOAST_BOTTOM = 96
private const val TOAST_EDGE = 0.5f

