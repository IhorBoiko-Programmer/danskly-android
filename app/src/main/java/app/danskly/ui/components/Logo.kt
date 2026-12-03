package app.danskly.ui.components

import androidx.annotation.DrawableRes
import app.danskly.R
import app.danskly.core.learning.Season

/** The "d." of the logo; in the winter holidays it wears a Santa hat, like the app icon. */
@DrawableRes
fun logo(season: Season?): Int = if (season?.snow == true) R.drawable.ic_launcher_foreground_holiday else R.drawable.ic_launcher_foreground

/** How much the logo drawable is enlarged inside its tile (the icon drawable leaves room for the launcher's mask); less with the hat, so it fits. */
fun logoScale(season: Season?): Float = if (season?.snow == true) HAT_SCALE else LOGO_SCALE

private const val LOGO_SCALE = 1.75f
private const val HAT_SCALE = 1.55f
