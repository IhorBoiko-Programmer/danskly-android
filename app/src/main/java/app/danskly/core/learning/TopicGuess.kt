package app.danskly.core.learning

import app.danskly.core.model.Topic
import app.danskly.core.model.Word

/**
 * Guesses which topic a new word belongs to, offline, from the words already there: «sundhed» goes to
 * «Здоров’я» (its Danish name), «en tandlæge» too (it ends in «læge», a health word), and a word that shares
 * a long root or translation with a topic's words goes there. With no clear winner, or for a whole phrase, it returns null.
 */
class TopicGuess(private val topics: () -> List<Topic>, private val words: () -> List<Word>) {

    fun guess(danish: String, ukrainian: String): String? {
        val word = bare(danish)
        if (word.length < MIN_ROOT || ' ' in word) return null
        val score = mutableMapOf<String, Int>()
        for (t in topics()) {
            if (t.danish.split(" ").any { bare(it) == word }) score.merge(t.name, TOPIC_NAME, Int::plus)
        }
        val meaning = roots(ukrainian)
        for (w in words()) {
            val other = bare(w.danish)
            val points = (if (other != word && related(word, other)) ROOT else 0) +
                (if (meaning.isNotEmpty() && roots(w.ukrainian).any { it in meaning }) MEANING else 0)
            if (points > 0) score.merge(w.topic, points, Int::plus)
        }
        val ranked = score.filterKeys { it != LearningRepository.MY_WORDS }.entries.sortedByDescending { it.value }
        val best = ranked.firstOrNull() ?: return null
        // A tie or a single weak hint is no answer.
        return best.key.takeIf { best.value >= ENOUGH && best.value > (ranked.getOrNull(1)?.value ?: 0) }
    }

    private companion object {
        const val MIN_ROOT = 4
        const val SHARED_START = 6
        const val UKRAINIAN_ROOT = 5
        const val TOPIC_NAME = 10
        const val ROOT = 2
        const val MEANING = 1
        const val ENOUGH = 3

        /** «en tandlæge» → «tandlæge». */
        fun bare(text: String): String = text.lowercase().trim().removePrefix("en ").removePrefix("et ").removePrefix("at ").trim()

        /** Compounds share a whole word («tandlæge» — «læge») or a long start («sygehus» — «sygeplejerske»). */
        fun related(a: String, b: String): Boolean {
            if (b.length < MIN_ROOT || ' ' in b) return false
            return a.endsWith(b) || a.startsWith(b) || b.endsWith(a) || b.startsWith(a) || a.commonPrefixWith(b).length >= SHARED_START
        }

        /** The starts of the longer Ukrainian words, so «лікарня» and «лікар» meet. */
        fun roots(text: String): Set<String> =
            text.lowercase().split(Regex("[^\\p{L}’']+")).filter { it.length >= UKRAINIAN_ROOT }.map { it.take(UKRAINIAN_ROOT) }.toSet()
    }
}
