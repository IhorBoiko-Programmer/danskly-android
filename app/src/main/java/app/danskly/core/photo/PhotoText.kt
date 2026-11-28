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

    fun find(text: String): List<FoundWord> = split(text).map { FoundWord(it, index[it]) }

    companion object {
        /** More words than anyone picks from at once; keeps a photo of a whole page manageable. */
        const val MAX_WORDS = 300

        private val lineBreakHyphen = Regex("-\\s*\\n\\s*")
        private val token = Regex("\\p{L}+(?:-\\p{L}+)*")

        /** The distinct words of [text] in reading order, lower-cased, without numbers and one-letter words. */
        fun split(text: String): List<String> = token.findAll(text.replace(lineBreakHyphen, ""))
            .map { it.value.lowercase() }
            .filter { it.length >= 2 }
            .distinct()
            .take(MAX_WORDS)
            .toList()
    }
}
