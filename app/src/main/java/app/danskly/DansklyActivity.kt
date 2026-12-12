package app.danskly

import android.app.Application
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.danskly.core.learning.Seasons
import app.danskly.data.AndroidSpeaker
import app.danskly.data.DansklyWidget
import app.danskly.data.LauncherIcon
import app.danskly.ui.DansklyApp

class DansklyApplication : Application() {
    /** Created on first use, so tests can replace it before the activity starts. */
    var graph: AppGraph? = null

    fun graph(): AppGraph = graph ?: AppGraph.create(this).also { graph = it }
}

class DansklyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideStatusBar()
        val graph = (application as DansklyApplication).graph()
        // The welcome screen shows on a fresh start, not when the screen rotates.
        val fresh = savedInstanceState == null
        setContent { DansklyApp(graph, showIntro = fresh && !startsSession(intent)) }
        if (fresh) openSession(intent)
    }

    /** The app is already open and the reminder's «Почати сесію» was tapped. */
    public override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openSession(intent)
    }

    private fun startsSession(intent: Intent?) = intent?.getBooleanExtra(START_SESSION, false) == true

    /** From the reminder: straight into the first step of today's session (once the learner has set up the app). */
    private fun openSession(intent: Intent?) {
        val graph = (application as DansklyApplication).graph()
        if (startsSession(intent) && graph.repository.progress.value.settings.onboarded) graph.session.start()
    }

    companion object {
        /** Extra of the reminder's «Почати сесію» button. */
        const val START_SESSION = "app.danskly.START_SESSION"
    }

    /** Back in the app: the voice engine reconnects if it lost its voices, and new voices show up. */
    override fun onResume() {
        super.onResume()
        ((application as DansklyApplication).graph().speaker as? AndroidSpeaker)?.wake()
    }

    /** Back from another app or a system dialog: the status bar hides again. */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideStatusBar()
    }

    /** No clock and battery over the app; a swipe from the top shows them for a moment. */
    private fun hideStatusBar() = WindowCompat.getInsetsController(window, window.decorView).run {
        systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        hide(WindowInsetsCompat.Type.statusBars())
    }

    /** Leaving the app: the home-screen widget shows what was just done. */
    override fun onPause() {
        super.onPause()
        DansklyWidget.refresh(this)
    }

    /** Out of sight: the icon in the app list gets its hat in the winter holidays, or loses it after them. */
    override fun onStop() {
        super.onStop()
        val graph = (application as DansklyApplication).graph()
        LauncherIcon.apply(this, Seasons.of(graph.repository.today())?.snow == true)
    }
}
