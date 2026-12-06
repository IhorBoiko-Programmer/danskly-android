package app.danskly.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Where each page on the back stack was scrolled to, so «Назад» lands where the learner left off (by the topic
 * they opened, say). A page that leaves the stack is forgotten and opens at the top next time.
 */
class PageMemory {
    private var alive: Set<String> = emptySet()
    private val places = mutableMapOf<String, Pair<Int, Int>>()

    /** The pages now on the stack; the others are forgotten. */
    fun keepOnly(pages: Set<String>) {
        alive = pages
        places.keys.retainAll(pages)
    }

    fun place(page: String): Pair<Int, Int> = places[page] ?: (0 to 0)

    /** Remembers where [page] was, unless it has already left the stack. */
    fun save(page: String, place: Pair<Int, Int>) {
        if (page in alive) places[page] = place
    }
}

val LocalPageMemory = staticCompositionLocalOf { PageMemory() }

/** The page being drawn, as the key [PageMemory] keeps it under. */
val LocalPage = staticCompositionLocalOf { "" }

/** A scroll state that starts where this page was left and remembers its place when the page goes away. */
@Composable
fun rememberKeptScroll(): ScrollState {
    val memory = LocalPageMemory.current
    val page = LocalPage.current
    val scroll = remember { ScrollState(memory.place(page).first) }
    DisposableEffect(Unit) { onDispose { memory.save(page, scroll.value to 0) } }
    return scroll
}

/** Like [rememberKeptScroll], for a lazy list. */
@Composable
fun rememberKeptList(): LazyListState {
    val memory = LocalPageMemory.current
    val page = LocalPage.current
    val list = remember { memory.place(page).let { (item, offset) -> LazyListState(item, offset) } }
    DisposableEffect(Unit) { onDispose { memory.save(page, list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset) } }
    return list
}
