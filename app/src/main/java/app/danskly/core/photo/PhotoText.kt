package app.danskly.core.photo

import app.danskly.core.learning.WordFormsBuilder
import app.danskly.core.model.Word

/** Reads the text in a photo. The app uses the phone's on-device recognizer; tests use a fake. */
fun interface TextReader {
    /** [image] is the photo's address on the phone (a content:// URI). Throws when the text cannot be read. */
    suspend fun read(image: String): String

    companion object {
        /** For graphs that never read photos (previews, most tests). */
        val NONE = TextReader { throw UnsupportedOperationException("No text reader") }
    }
}

/** A word from a photographed text, as written there, and the dictionary word it is a form of (if any). */
data class FoundWord(val text: String, val known: Word?)

/** Turns a photographed (or pasted) text into words the learner can pick for their dictionary. */
class PhotoText(private val words: List<Word>, private val forms: WordFormsBuilder) {

    /** Every spelling of every dictionary word: "bøger" → en bog, "gik" → at gå. */
    private val index: Map<String, Word> by lazy {
        val map = HashMap<String, Word>()
        for (w in words) {
            val spellings = listOf(w.danish, w.verbBase) + forms.formsOf(w)?.spellings.orEmpty()
            spellings.forEach { map.putIfAbsent(it.lowercase(), w) }
        }
        map
    }

    /**
     * The words of [text]. The phone's recognizer does not know Danish and often reads ø as o and å as a
     * ("bornene", "udendors"), so a word that is not in the dictionary but becomes a dictionary word with
     * those letters put back is shown corrected.
     */
    fun find(text: String): List<FoundWord> = split(clean(text)).map { word ->
        index[word]?.let { return@map FoundWord(word, it) }
        val fixed = danishVariants(word).firstOrNull { it in index }
        if (fixed != null) FoundWord(fixed, index[fixed]) else FoundWord(word, null)
    }.distinctBy { it.text }

    companion object {
        /** More words than anyone picks from at once; keeps a photo of a whole page manageable. */
        const val MAX_WORDS = 300

        private val lineBreakHyphen = Regex("-\\s*\\n\\s*")
        private val graveA = Regex("(?<=\\p{L})[àáâ]|[àáâ](?=\\p{L})")
        private val swaps = mapOf('o' to 'ø', 'a' to 'å', 'e' to 'æ')

        /** Letters the recognizer uses for Danish ones: tàr → tår, ö → ø, ä → æ. */
        fun clean(text: String): String = text
            .replace(graveA, "å")
            .replace('ö', 'ø').replace('Ö', 'Ø').replace('ä', 'æ').replace('Ä', 'Æ')

        /** [word] with one or two of o/a/e turned into ø/å/æ, fewest changes first. */
        fun danishVariants(word: String): List<String> {
            val spots = word.indices.filter { word[it] in swaps }
            val one = spots.map { i -> word.replaceRange(i, i + 1, swaps.getValue(word[i]).toString()) }
            val two = spots.flatMap { i -> spots.filter { it > i }.map { j -> Pair(i, j) } }.map { (i, j) ->
                val chars = word.toCharArray()
                chars[i] = swaps.getValue(word[i])
                chars[j] = swaps.getValue(word[j])
                String(chars)
            }
            return one + two
        }

        /** The AI's corrected text, unless it is empty or clearly not a correction of [original]. */
        fun acceptFix(original: String, fixed: String): String {
            val clean = fixed.trim().removePrefix("```").removeSuffix("```").trim()
            return if (clean.isNotEmpty() && clean.length <= original.length * 2 + 20) clean else original
        }

        /** Short forms that are not words to learn: kl. 8, ca. 20, fx, dvs., osv., tlf. … */
        val ABBREVIATIONS = setOf("kl", "ca", "fx", "dvs", "osv", "mv", "nr", "tlf", "bl", "mht", "pga", "evt", "jf", "ift", "inkl", "mm", "hhv", "vh")

        private val token = Regex("\\p{L}+(?:-\\p{L}+)*")

        /** The distinct words of [text] in reading order, lower-cased, without numbers, one-letter words and abbreviations. */
        fun split(text: String): List<String> = token.findAll(text.replace(lineBreakHyphen, ""))
            .map { it.value.lowercase() }
            .filter { it.length >= 2 && it !in ABBREVIATIONS }
            .distinct()
            .take(MAX_WORDS)
            .toList()
    }
}
