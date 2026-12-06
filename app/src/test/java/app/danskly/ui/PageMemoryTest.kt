package app.danskly.ui

import app.danskly.ui.components.PageMemory
import org.junit.Assert.assertEquals
import org.junit.Test

class PageMemoryTest {

    @Test
    fun keepsPlacesOnlyForPagesOnTheStack() {
        val m = PageMemory()
        m.keepOnly(setOf("Home", "Topics"))
        m.save("Topics", 900 to 0)
        m.save("Topic(Тіло)", 300 to 4)
        assertEquals(900 to 0, m.place("Topics"))
        assertEquals(0 to 0, m.place("Topic(Тіло)"))
        m.keepOnly(setOf("Home"))
        assertEquals(0 to 0, m.place("Topics"))
    }
}
