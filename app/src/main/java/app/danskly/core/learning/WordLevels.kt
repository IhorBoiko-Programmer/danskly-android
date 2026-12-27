package app.danskly.core.learning

/**
 * A word's level is its spaced-repetition box, 0–4: each «Знаю» moves it one level up and puts the next review
 * further away; «Не знаю» starts it again. The cards show it as four dots.
 */
object WordLevels {
    const val MAX = 4

    /** What each level is called, from a new word (0) to a learned one ([MAX]). */
    val NAMES = listOf("Нове", "Знайоме", "Запам’ятовується", "Засвоєне", "Вивчене")
}
