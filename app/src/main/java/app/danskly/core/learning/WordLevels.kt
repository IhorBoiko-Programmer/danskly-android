package app.danskly.core.learning

import app.danskly.core.model.Progress

/**
 * What a word's level (its spaced-repetition box, 0–4) means for the learner: each «Знаю» moves it one
 * level up and puts the next review further away; «Не знаю» starts it again. From level 3 it counts as learned.
 */
object WordLevels {
    const val MAX = 4

    /** The line under the dots: what the level means and how far it is to «вивчене». */
    fun hint(level: Int): String = when {
        level <= 0 -> "Нове слово: кожне «Знаю» піднімає рівень"
        level < Progress.KNOWN_BOX -> "Ще ${Progress.KNOWN_BOX - level} × «Знаю» — і слово вивчене"
        level < MAX -> "Вивчене ✓ Ще раз «Знаю» — і повтор аж через 3 тижні"
        else -> "Вивчене надовго ✓"
    }

    /** What just happened to the word answered last. */
    fun after(word: String, level: Int, correct: Boolean): String =
        if (correct) "«$word» → рівень $level з $MAX · повтор ${whenNext(level)}" else "«$word» — знову з нуля, повторимо сьогодні"

    /** When a word of [level] comes back (the boxes' intervals: 0, 1, 3, 7 and 21 days). */
    fun whenNext(level: Int): String = when (level) {
        0 -> "сьогодні"
        1 -> "завтра"
        2 -> "через 3 дні"
        3 -> "через тиждень"
        else -> "через 3 тижні"
    }
}
