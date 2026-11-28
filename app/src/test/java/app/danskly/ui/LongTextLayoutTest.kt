package app.danskly.ui

import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import app.danskly.core.model.Level
import app.danskly.core.navigation.Route
import app.danskly.support.UiTest
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The longest words and phrases of every level, in their topic lists, with normal and large fonts:
 * the Danish text and the translation must both get a readable width (never one letter per line).
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE) // real text measuring; without it Robolectric makes every letter 1px wide
class LongTextLayoutTest : UiTest() {

    private fun checkLongestWords() {
        launch()
        for (level in Level.entries) {
            graph.repository.updateSettings { it.copy(level = level) }
            val longest = graph.repository.words
                .sortedByDescending { it.display.length + it.ukrainian.length }
                .take(LONGEST)
            for (word in longest) {
                graph.navigator.open(Route.Topic(word.topic))
                compose.waitForIdle()
                val row = "word:${word.danish}"
                compose.onNodeWithTag("word-list").performScrollToNode(hasTestTag(row))
                compose.waitForIdle()
                for (text in listOf(word.display, word.ukrainian)) {
                    val node = compose.onNode(hasText(text) and hasAnyAncestor(hasTestTag(row)), useUnmergedTree = true).fetchSemanticsNode()
                    val details = if (node.size.width >= MIN_WIDTH_PX) "" else {
                        val all = compose.onAllNodes(hasAnyAncestor(hasTestTag(row)), useUnmergedTree = true).fetchSemanticsNodes()
                        " ROW ${compose.onNodeWithTag(row).fetchSemanticsNode().boundsInRoot} NODES " +
                            all.joinToString(" | ") { "${it.config} ${it.boundsInRoot}" }
                    }
                    assertTrue("«$text» (${level.label}) is only ${node.size.width}px wide$details", node.size.width >= MIN_WIDTH_PX)
                }
                graph.navigator.back()
                compose.waitForIdle()
            }
        }
    }

    @Test fun normalFont() = checkLongestWords()

    @Test @Config(fontScale = 1.3f)
    fun largeFont() = checkLongestWords()

    private companion object {
        const val LONGEST = 8
        /** About five letters at xxhdpi. */
        const val MIN_WIDTH_PX = 150
    }
}
