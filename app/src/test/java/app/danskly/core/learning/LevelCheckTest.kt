package app.danskly.core.learning

import app.danskly.core.TestContent
import app.danskly.core.model.Level
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LevelCheckTest {

    private fun test() = LevelCheck(TestContent.content, Random(3))

    private fun LevelCheck.play(right: (PlacementQuestion) -> Boolean): PlacementResult {
        while (current != null) {
            val q = current!!
            answer(if (right(q)) q.answer else q.options.first { it != q.answer })
        }
        return result()
    }

    @Test
    fun startsInTheMiddleWithFourOptionsAndMixesInGrammar() {
        val t = test()
        val first = t.current!!
        assertEquals(2, first.level)
        assertFalse(first.grammar)
        assertEquals(4, first.options.size)
        assertTrue(first.answer in first.options)
        repeat(3) { t.answer(t.current!!.answer) }
        assertTrue(t.current!!.grammar)
        assertEquals(3, t.answered)
    }

    @Test
    fun allRightIsAdvancedAllWrongIsBeginner() {
        val top = test().play { true }
        assertEquals(Level.ADVANCED, top.level)
        assertEquals(100, top.words)
        assertEquals(100, top.grammar)
        val low = test().play { false }
        assertEquals(Level.BEGINNER, low.level)
        assertEquals(0, low.words)
    }

    @Test
    fun rightOnEasyWrongOnHardIsTheMiddle() {
        val mid = test().play { it.grammar || it.level < 3 }
        assertEquals(Level.INTERMEDIATE, mid.level)
    }

    @Test
    fun overMeansNoMoreQuestions() {
        val t = test()
        t.play { true }
        assertNull(t.current)
        assertEquals(LevelCheck.LENGTH, t.answered)
        assertFalse(t.answer("x"))
        assertEquals(0, LevelCheck(TestContent.content).result().grammar)
    }
}
