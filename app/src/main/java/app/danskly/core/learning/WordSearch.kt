package app.danskly.core.learning

import app.danskly.core.model.Word

/** Finds words by Danish (any form: "bøger" finds en bog) or by Ukrainian, on every level. */
class WordSearch(private val words: () -> List<Word>, private val forms: WordFormsBuilder) {

    fun find(query: String, limit: Int = MAX_RESULTS): List<Word> {
        val q = query.trim().lowercase()
        if (q.length < MIN_LENGTH) return emptyList()
        return words()
            .mapNotNull { w -> rank(w, q)?.let { w to it } }
            .sortedWith(compareBy({ it.second }, { it.first.danish.length }))
            .map { it.first }
            .take(limit)
    }

    /** 0 = exact match, 1 = starts with the query, 2 = contains it; null = no match. */
    private fun rank(w: Word, q: String): Int? {
        val danish = listOf(w.danish, w.display, w.verbBase).map { it.lowercase() }
        val ukrainian = w.ukrainian.lowercase().split(",", ";", "(", ")").map { it.trim() }
        val spellings = forms.formsOf(w)?.spellings.orEmpty().map { it.lowercase() }
        return when {
            q in danish || q in ukrainian || q in spellings -> 0
            danish.any { it.startsWith(q) } || ukrainian.any { it.startsWith(q) } -> 1
            danish.any { q in it } || w.ukrainian.lowercase().contains(q) -> 2
            else -> null
        }
    }

    companion object {
        const val MIN_LENGTH = 2
        const val MAX_RESULTS = 50
    }
}
