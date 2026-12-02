package app.danskly

import android.app.Application
import android.os.Bundle
import app.danskly.data.AndroidSpeaker
import app.danskly.data.DansklyWidget
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import app.danskly.ui.DansklyApp

class DansklyApplication : Application() {
    /** Created on first use, so tests can replace it before the activity starts. */
    var graph: AppGraph? = null

    fun graph(): AppGraph = graph ?: AppGraph.create(this).also { graph = it }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val graph = (application as DansklyApplication).graph()
        // The welcome screen shows on a fresh start, not when the screen rotates.
        val fresh = savedInstanceState == null
        setContent { DansklyApp(graph, showIntro = fresh) }
    }

    /** Back in the app: the voice engine reconnects if it lost its voices, and new voices show up. */
    override fun onResume() {
        super.onResume()
        ((application as DansklyApplication).graph().speaker as? AndroidSpeaker)?.wake()
    }

    /** Leaving the app: the home-screen widget shows what was just done. */
    override fun onPause() {
        super.onPause()
        DansklyWidget.refresh(this)
    }
}
