package app.danskly

import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.danskly.core.navigation.Route
import app.danskly.core.time.FixedClock
import app.danskly.data.LauncherIcon
import app.danskly.support.testGraph
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h820dp-xxhdpi")
class MainActivityTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    fun launchesTheAppAndHandlesSystemBack() {
        val app = ApplicationProvider.getApplicationContext<DansklyApplication>()
        val graph = testGraph()
        app.graph = graph
        ActivityScenario.launch(DansklyActivity::class.java).use { scenario ->
            // A fresh start greets with the welcome screen; a tap skips it.
            compose.onNodeWithTag("intro").performClick()
            compose.waitUntil(5_000) { compose.onAllNodesWithTag("tile:Граматика").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("tile:Граматика").performScrollTo().performClick()
            compose.waitForIdle()
            assertEquals(Route.Grammar, graph.navigator.current)
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            compose.waitForIdle()
            assertEquals(Route.Home, graph.navigator.current)
            // The status bar stays hidden; a swipe from the top shows it for a moment.
            scenario.onActivity {
                it.onWindowFocusChanged(false)
                it.onWindowFocusChanged(true)
                val bars = WindowCompat.getInsetsController(it.window, it.window.decorView)
                assertEquals(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE, bars.systemBarsBehavior)
            }
        }
    }

    @Test
    fun leavingTheAppInDecemberPutsTheHatOnTheIcon() {
        val app = ApplicationProvider.getApplicationContext<DansklyApplication>()
        val december = FixedClock(LocalDate.of(2026, 12, 3).toEpochDay() * FixedClock.DAY_MILLIS)
        app.graph = testGraph(clock = december)
        ActivityScenario.launch(DansklyActivity::class.java).use { scenario ->
            scenario.moveToState(Lifecycle.State.CREATED)
            assertTrue(LauncherIcon.isHoliday(app))
        }
        // After the holidays the plain icon comes back.
        app.graph = testGraph(clock = FixedClock(LocalDate.of(2027, 1, 7).toEpochDay() * FixedClock.DAY_MILLIS))
        ActivityScenario.launch(DansklyActivity::class.java).use { scenario ->
            scenario.moveToState(Lifecycle.State.CREATED)
            assertFalse(LauncherIcon.isHoliday(app))
        }
    }

    @Test
    fun applicationCreatesItsGraphOnFirstUse() {
        val app = ApplicationProvider.getApplicationContext<DansklyApplication>()
        app.graph = null
        val first = app.graph()
        assertNotNull(first)
        assertEquals(first, app.graph())
    }
}
