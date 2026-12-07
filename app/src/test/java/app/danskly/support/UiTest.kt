package app.danskly.support

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.danskly.AppGraph
import app.danskly.core.navigation.Route
import app.danskly.ui.DansklyApp
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Base for screen tests: runs the real app UI on the JVM with Robolectric. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h820dp-xxhdpi")
abstract class UiTest {

    @get:Rule
    val compose = createComposeRule()

    lateinit var graph: AppGraph

    /** Links the app opens (for example "download the new version") instead of a real browser. */
    val openedLinks = mutableListOf<String>()
    private val uriHandler = object : UriHandler {
        override fun openUri(uri: String) {
            openedLinks += uri
        }
    }
    val speaker: FakeSpeaker get() = graph.speaker as FakeSpeaker
    val ai: FakeAiClient get() = graph.ai as FakeAiClient

    /** Answers camera and gallery requests at once, as if the learner took or picked a photo. */
    val activityResults = FakeActivityResults()
    private val resultsOwner = object : androidx.activity.result.ActivityResultRegistryOwner {
        override val activityResultRegistry = activityResults
    }

    /**
     * FileProvider remembers the app's folders in a static cache, but Robolectric gives every test a new
     * data folder in the same class loader. Forget the cache so the camera's photo file can be shared.
     */
    @org.junit.Before
    fun forgetFileProviderFolders() {
        androidx.core.content.FileProvider::class.java.declaredFields
            .filter { java.lang.reflect.Modifier.isStatic(it.modifiers) && Map::class.java.isAssignableFrom(it.type) }
            .forEach { field ->
                field.isAccessible = true
                val cache = field.get(null) as MutableMap<*, *>
                synchronized(cache) { cache.clear() }
            }
    }

    /** Shows the app, optionally opening [route] on top of the home screen. */
    fun launch(
        route: Route? = null,
        g: AppGraph = testGraph(),
        dark: Boolean? = false,
        intro: Boolean = false,
        backdrop: app.danskly.ui.components.Backdrop = app.danskly.ui.components.Backdrop.AURORA,
    ) {
        graph = g
        route?.let { graph.navigator.open(it) }
        compose.setContent {
            CompositionLocalProvider(
                LocalUriHandler provides uriHandler,
                androidx.activity.compose.LocalActivityResultRegistryOwner provides resultsOwner,
                app.danskly.ui.components.LocalBackdrop provides backdrop,
            ) { DansklyApp(graph, dark, showIntro = intro) }
        }
        compose.waitForIdle()
    }

    fun text(value: String, substring: Boolean = false): SemanticsNodeInteraction =
        compose.onNodeWithText(value, substring = substring, useUnmergedTree = false)

    fun tag(value: String): SemanticsNodeInteraction = compose.onNodeWithTag(value)

    fun click(value: String, substring: Boolean = false) {
        text(value, substring).scrollIfPossible().performClick()
        compose.waitForIdle()
    }

    fun clickTag(value: String) {
        tag(value).scrollIfPossible().performClick()
        compose.waitForIdle()
    }

    /** Scrolls the node into view when it lives in a scrolling screen; the top bar does not scroll. */
    fun SemanticsNodeInteraction.scrollIfPossible(): SemanticsNodeInteraction = try {
        performScrollTo()
    } catch (e: AssertionError) {
        this
    }

    /** Matches nodes whose test tag starts with [prefix], e.g. every `option:…`. */
    fun tagStartsWith(prefix: String) = androidx.compose.ui.test.SemanticsMatcher("testTag starts with $prefix") {
        it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(prefix) == true
    }

    /** True when a node with [tag] is on screen (unmerged, so tags inside clickable rows count). */
    fun has(tag: String): Boolean = compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    fun exists(value: String, substring: Boolean = false): Boolean =
        compose.onAllNodes(androidx.compose.ui.test.hasText(value, substring = substring)).fetchSemanticsNodes().isNotEmpty()
}
