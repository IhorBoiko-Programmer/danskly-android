package app.danskly.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import app.danskly.core.navigation.Route

// The tile-to-screen transition: an element marked with growsInto(route) grows into that screen when it
// opens and the screen shrinks back into it on the way back, like a card unfolding into a page.

/** The scope of the screen switcher's shared transitions; null outside it (and in previews). */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

/** The animation of the screen being shown or hidden, which the shared transition follows. */
val LocalScreenScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/** Joins this element with the screen of [route]. Does nothing outside the screen switcher or with animations off. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.growsInto(route: Route): Modifier {
    val shared = LocalSharedScope.current
    val screen = LocalScreenScope.current
    if (shared == null || screen == null || !animationsOn()) return this
    return with(shared) {
        // The screen is laid out once at its full size and only scaled while it grows: laying it out again in
        // every frame (RemeasureToBounds) made long screens stutter on the phone.
        this@growsInto.sharedBounds(
            rememberSharedContentState(route),
            screen,
            enter = fadeIn(tween(GROW_MS)),
            exit = fadeOut(tween(GROW_MS)),
            boundsTransform = { _, _ -> tween(GROW_MS, easing = FastOutSlowInEasing) },
            resizeMode = SharedTransitionScope.ResizeMode.ScaleToBounds(ContentScale.Crop, Alignment.Center),
        )
    }
}

private const val GROW_MS = 320
