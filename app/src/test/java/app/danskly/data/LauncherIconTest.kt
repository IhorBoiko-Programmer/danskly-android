package app.danskly.data

import android.content.ComponentName
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import app.danskly.DansklyApplication
import app.danskly.R
import app.danskly.core.learning.Season
import app.danskly.ui.components.logo
import app.danskly.ui.components.logoScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LauncherIconTest {

    private val app = ApplicationProvider.getApplicationContext<DansklyApplication>()

    private fun state(name: String) = app.packageManager.getComponentEnabledSetting(ComponentName(app, name))

    @Test
    fun swapsTheIconForTheHolidaysAndBack() {
        // Out of the box the plain icon is in the app list.
        assertFalse(LauncherIcon.isHoliday(app))
        LauncherIcon.apply(app, holiday = false)
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, state(LauncherIcon.PLAIN))

        LauncherIcon.apply(app, holiday = true)
        assertTrue(LauncherIcon.isHoliday(app))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, state(LauncherIcon.PLAIN))
        // Asking again changes nothing.
        LauncherIcon.apply(app, holiday = true)
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, state(LauncherIcon.HOLIDAY))

        LauncherIcon.apply(app, holiday = false)
        assertFalse(LauncherIcon.isHoliday(app))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, state(LauncherIcon.PLAIN))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, state(LauncherIcon.HOLIDAY))
    }

    @Test
    fun theLogoWearsAHatOnlyInTheSnowySeason() {
        assertEquals(R.drawable.ic_launcher_foreground, logo(null))
        assertEquals(R.drawable.ic_launcher_foreground, logo(Season("🐣", "God påske!", "", snow = false)))
        assertEquals(R.drawable.ic_launcher_foreground_holiday, logo(Season("🎄", "Glædelig jul!", "", snow = true)))
        // The hat needs a bit more room in the tile.
        assertTrue(logoScale(Season("🎄", "Glædelig jul!", "", snow = true)) < logoScale(null))
    }
}
