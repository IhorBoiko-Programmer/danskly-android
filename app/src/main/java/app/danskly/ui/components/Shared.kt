package app.danskly.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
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
        this@growsInto.sharedBounds(
            rememberSharedContentState(route),
            screen,
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
        )
    }
}
