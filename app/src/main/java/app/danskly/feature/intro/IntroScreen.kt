package app.danskly.feature.intro

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.core.learning.Season
import app.danskly.ui.components.logo as logoDrawable
import app.danskly.ui.components.logoScale
import kotlinx.coroutines.async
import kotlinx.coroutines.delay

/**
 * The welcome screen on app start: the logo springs in, the greeting fades up,
 * and after a short moment the app opens. A tap anywhere skips it.
 */
@Composable
fun IntroScreen(season: Season? = null, onDone: () -> Unit) {
    val logo = remember { Animatable(0.6f) }
    val text = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        val pop = async { logo.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) }
        delay(TEXT_DELAY_MS)
        text.animateTo(1f, tween(TEXT_FADE_MS, easing = FastOutSlowInEasing))
        pop.await()
        delay(HOLD_MS)
        onDone()
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFFE0243F), Color(0xFFC8102E), Color(0xFF7A0618))))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClickLabel = "Пропустити", onClick = onDone)
            .testTag("intro"),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(
                Modifier
                    .size(LOGO)
                    .scale(logo.value)
                    .clip(RoundedCornerShape(32.dp))
                    .background(Color.White.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Image(painterResource(logoDrawable(season)), contentDescription = null, modifier = Modifier.size(LOGO).scale(logoScale(season)))
            }
            Text(
                "Danskly",
                Modifier.padding(top = 22.dp).scale(logo.value),
                color = Color.White,
                fontSize = 44.sp,
                fontWeight = FontWeight.Bold,
            )
            Column(
                Modifier
                    .padding(top = 18.dp)
                    .alpha(text.value)
                    .graphicsLayer { translationY = (1f - text.value) * SLIDE_PX },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Velkommen! 🇩🇰", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                Text("Ласкаво просимо до Danskly", color = Color.White.copy(alpha = 0.92f), fontSize = 17.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
        Text(
            "Данська мова українською",
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 36.dp).alpha(text.value),
            color = Color.White.copy(alpha = 0.8f),
            fontSize = 14.sp,
        )
    }
}

private val LOGO = 112.dp
private const val SLIDE_PX = 40f
private const val TEXT_DELAY_MS = 250L
private const val TEXT_FADE_MS = 500
private const val HOLD_MS = 900L
