package app.danskly.core.learning

import app.danskly.core.model.Word
import app.danskly.core.model.WordDetails

/** A dictionary word found for a word in a text; [sure] is false when it was only guessed from the ending. */
data class LookupResult(val word: Word, val sure: Boolean)

/** A piece of a text line: a word that can be tapped, or the name of who is speaking in a dialogue. */
data class TextPiece(val text: String, val word: String?, val isSpeaker: Boolean = false)

/**
 * Finds the dictionary word behind any form met in a text: "bøger" → en bog, "gik" → at gå,
 * "kommunen" → en kommune. Uses the verified form tables and the forms on the word pages.
 */
class WordLookup(
    private val words: () -> List<Word>,
    private val forms: WordFormsBuilder,
    private val details: Map<String, WordDetails>,
) {
    private var built: Pair<Int, Map<String, Word>>? = null

    /** Built once and again only when the learner adds a word of their own. */
    private val index: Map<String, Word>
        get() {
            val all = words()
            built?.takeIf { it.first == all.size }?.let { return it.second }
            return build(all).also { built = all.size to it }
        }

    private fun build(all: List<Word>): Map<String, Word> {
        val map = HashMap<String, Word>()
        // Base forms first, so "bog" finds the noun and not some other word that has it as a form.
        all.forEach { map.putIfAbsent(it.danish.lowercase(), it) }
        all.forEach { map.putIfAbsent(it.verbBase.lowercase(), it) }
        // "at øve sig", "at stå op": the verb itself is found too.
        all.filter { it.isVerb }.forEach { map.putIfAbsent(it.verbBase.substringBefore(' ').lowercase(), it) }
        for (w in all) {
            val spellings = forms.formsOf(w)?.spellings.orEmpty() + details[w.danish]?.forms.orEmpty().flatMap { spellingsIn(it.second) }
            spellings.forEach { map.putIfAbsent(it.lowercase(), w) }
        }
        return map
    }

    /**
     * The dictionary word [token] is a form of, or null. Case and the punctuation around it do not matter.
     * A form missing from the tables is found by its ending: "kontoret" → kontor, "klassen" → klasse.
     */
    fun find(token: String): Word? = lookUp(token)?.word

    /** Like [find], but also tells whether the word is a known form or only a guess from its ending. */
    fun lookUp(token: String): LookupResult? {
        val clean = token.lowercase().trim { !it.isLetter() }
        val map = index
        map[clean]?.let { return LookupResult(it, sure = true) }
        return endings.firstNotNullOfOrNull { e ->
            if (clean.endsWith(e) && clean.length - e.length >= MIN_STEM) map[clean.dropLast(e.length)] else null
        }?.let { LookupResult(it, sure = false) }
    }

    companion object {
        private const val MIN_STEM = 3

        /** Endings of definite and plural nouns, verb forms and adjective forms, longest first. */
        private val endings = listOf("erne", "ene", "ede", "ne", "en", "et", "er", "te", "e", "n", "r", "s", "t")

        private val helpers = setOf("en", "et", "at", "har", "er", "havde", "var", "vil", "ville", "bliver", "blev", "mere", "mest", "den", "det", "de")

        /** The one-word spellings in a form like "har spist", "en bog / bøger", "mere moderne". */
        fun spellingsIn(form: String): List<String> = form.split('/', ',', ';')
            .map { part -> part.trim().split(Regex("\\s+")).filter { it !in helpers } }
            .filter { it.size == 1 }
            .map { it.single().trim { c -> !c.isLetter() } }
            .filter { danishWord.matches(it) }

        private val danishWord = Regex("^[A-Za-zÆØÅæøåÉéÜü-]{2,}$")
        private val speaker = Regex("^(\\p{Lu}[\\p{L}]*):$")

        /**
         * The pieces of one line of a text, split at spaces. A piece keeps its punctuation ("bøger,");
         * [TextPiece.word] is the bare word, null for numbers and dashes. "Anna:" at the start of a line
         * is the speaker in a dialogue.
         */
        fun pieces(line: String): List<TextPiece> = line.split(' ').filter { it.isNotEmpty() }.mapIndexed { i, raw ->
            val bare = raw.trim { !it.isLetter() }
            when {
                i == 0 && speaker.matches(raw) -> TextPiece(raw, null, isSpeaker = true)
                bare.isEmpty() || raw.any { it.isDigit() } -> TextPiece(raw, null)
                else -> TextPiece(raw, bare)
            }
        }
    }
}
