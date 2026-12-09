package app.danskly.core.learning

import org.junit.Assert.assertEquals
import org.junit.Test

class WordLevelsTest {

    @Test
    fun hintsForEveryLevel() {
        assertEquals("Нове слово: кожне «Знаю» піднімає рівень", WordLevels.hint(0))
        assertEquals("Ще 2 × «Знаю» — і слово вивчене", WordLevels.hint(1))
        assertEquals("Ще 1 × «Знаю» — і слово вивчене", WordLevels.hint(2))
        assertEquals("Вивчене ✓ Ще раз «Знаю» — і повтор аж через 3 тижні", WordLevels.hint(3))
        assertEquals("Вивчене надовго ✓", WordLevels.hint(4))
    }

    @Test
    fun whatHappenedAfterAnAnswer() {
        assertEquals("«hus» → рівень 1 з 4 · повтор завтра", WordLevels.after("hus", 1, correct = true))
        assertEquals("«hus» — знову з нуля, повторимо сьогодні", WordLevels.after("hus", 0, correct = false))
        assertEquals(listOf("сьогодні", "завтра", "через 3 дні", "через тиждень", "через 3 тижні"), (0..4).map { WordLevels.whenNext(it) })
    }

    @Test
    fun matchesTheRepetitionBoxes() {
        assertEquals(WordLevels.MAX, SpacedRepetition().maxBox)
    }
}
