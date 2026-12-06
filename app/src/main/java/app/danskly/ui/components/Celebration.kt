package app.danskly.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.ui.theme.LocalPalette
import kotlin.random.Random

private class Piece(val x: Float, val delay: Float, val speed: Float, val drift: Float, val spin: Float, val color: Color, val wide: Boolean)

private val COLORS = listOf(
    Color(0xFFFF2D55), Color(0xFFFF9F0A), Color(0xFFFFD60A), Color(0xFF30D158),
    Color(0xFF0A84FF), Color(0xFFBF5AF2), Color(0xFF64D2FF),
)

/** False when the learner turned animations off on the phone (Developer options or accessibility). */
@Composable
fun animationsOn(): Boolean {
    val context = LocalContext.current
    return remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }
}

/**
 * Confetti falling over the screen with [message] in the middle, for about three seconds.
 * Tapping it closes it early. With animations turned off on the phone only the message shows.
 */
@Composable
fun Celebration(message: String, onDone: () -> Unit) {
    val p = LocalPalette.current
    val moving = animationsOn()
    val time = remember(message) { Animatable(0f) }
    val pieces = remember(message) {
        val random = Random(message.hashCode())
        List(PIECES) {
            Piece(random.nextFloat(), random.nextFloat() * 0.35f, 0.7f + random.nextFloat() * 0.6f, random.nextFloat() * 2 - 1, random.nextFloat() * 720 - 360, COLORS[it % COLORS.size], random.nextBoolean())
        }
    }
    LaunchedEffect(message) {
        time.animateTo(1f, tween(DURATION_MS, easing = LinearEasing))
        onDone()
    }
    Box(Modifier.fillMaxSize().clickable(onClickLabel = "Закрити", onClick = onDone).testTag("celebration"), contentAlignment = Alignment.Center) {
        if (moving) {
            Canvas(Modifier.fillMaxSize()) {
                pieces.forEach { piece ->
                    val t = ((time.value - piece.delay) / (1 - piece.delay)).coerceIn(0f, 1f)
                    val y = -40f + (size.height + 80f) * t * piece.speed
                    val x = size.width * piece.x + piece.drift * 60f * t * size.width / 400f
                    val pieceSize = if (piece.wide) Size(28f, 14f) else Size(14f, 22f)
                    rotate(piece.spin * t, Offset(x, y)) {
                        drawRect(piece.color, Offset(x - pieceSize.width / 2, y - pieceSize.height / 2), pieceSize, alpha = 1f - t * 0.3f)
                    }
                }
            }
        }
        // The message pops in, stays, and fades out at the end.
        val pop = (time.value * POP_SPEED).coerceAtMost(1f)
        val fade = ((1f - time.value) * FADE_SPEED).coerceAtMost(1f)
        Text(
            message,
            Modifier
                .padding(32.dp)
                .graphicsLayer {
                    scaleX = 0.6f + 0.4f * pop
                    scaleY = 0.6f + 0.4f * pop
                    alpha = fade
                }
                .clip(RoundedCornerShape(24.dp))
                .background(p.background)
                .border(1.5.dp, p.accent.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                .padding(horizontal = 24.dp, vertical = 18.dp),
            color = p.ink,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

private const val PIECES = 90
private const val DURATION_MS = 3000
private const val POP_SPEED = 6f
private const val FADE_SPEED = 5f
