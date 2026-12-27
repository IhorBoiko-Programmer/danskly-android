package app.danskly.core.learning

import app.danskly.core.model.Word

/** The orders of «Усі слова». */
enum class WordOrder(val title: String) {
    TOPICS("За темами"),
    FREQUENT("Найчастіші"),
    PD3("Для ПД3"),
    LEVEL("За рівнем"),
}

/**
 * How often a word is used. [Word.rank] is its place among the app's words by how often they and their forms
 * come up in Danish film and TV subtitles (OpenSubtitles 2018, FrequencyWords); 0 for a phrase or an unmet word.
 */
object WordFrequency {
    const val TOP_SMALL = 100
    const val TOP_LARGE = 1000

    /** «ТОП-100» or «ТОП-1000» for the most used words, otherwise none. */
    fun tag(word: Word): String? = when (word.rank) {
        in 1..TOP_SMALL -> "ТОП-$TOP_SMALL"
        in 1..TOP_LARGE -> "ТОП-$TOP_LARGE"
        else -> null
    }

    /**
     * [words] in [order]. Frequent: the most used first, phrases and words with no rank last. For PD3 (B1): words
     * up to A2–B1 first, the most used of them first. By level: easiest first, the most used first within a level.
     */
    fun order(words: List<Word>, order: WordOrder): List<Word> = when (order) {
        WordOrder.TOPICS -> words
        WordOrder.FREQUENT -> words.sortedBy { byRank(it) }
        WordOrder.PD3 -> words.sortedWith(compareBy<Word> { if (it.level in 1..PD3_LEVEL) 0 else 1 }.thenBy { byRank(it) })
        WordOrder.LEVEL -> words.sortedWith(compareBy<Word> { it.level.takeIf { l -> l > 0 } ?: Int.MAX_VALUE }.thenBy { byRank(it) })
    }

    private fun byRank(word: Word): Int = word.rank.takeIf { it > 0 } ?: Int.MAX_VALUE

    private const val PD3_LEVEL = 2
}
