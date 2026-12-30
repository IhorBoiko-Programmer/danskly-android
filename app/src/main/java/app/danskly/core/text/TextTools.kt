package app.danskly.core.text

/** A piece of text that is either plain or highlighted (marked with *asterisks* in the content). */
data class TextSegment(val text: String, val highlighted: Boolean)

object TextTools {

    private val MONTHS = listOf("січня", "лютого", "березня", "квітня", "травня", "червня", "липня", "серпня", "вересня", "жовтня", "листопада", "грудня")

    /** «24 грудня». */
    fun dayAndMonth(date: java.time.LocalDate): String = "${date.dayOfMonth} ${MONTHS[date.monthValue - 1]}"

    /** A word's meanings are listed with commas: «тонути, ковтати», never «тонути; ковтати». */
    /** The sentence of [text] with [word] in it, the word marked like «Jeg *går* hjem.»; null when it is not there. */
    fun sentenceWith(text: String, word: String): String? {
        val w = Regex("(?<!\\p{L})" + Regex.escape(word) + "(?!\\p{L})", RegexOption.IGNORE_CASE)
        val sentence = text.split(Regex("(?<=[.!?])\\s+|\n")).map { it.trim() }.firstOrNull { w.containsMatchIn(it) } ?: return null
        val m = w.find(sentence)!!
        return sentence.replaceRange(m.range, "*${m.value}*")
    }

    /** A sentence marked by [sentenceWith] as a gap and its word: «Jeg _____ hjem.» and «går». */
    fun gap(marked: String): Pair<String, String> {
        val start = marked.indexOf('*')
        val end = marked.indexOf('*', start + 1)
        return (marked.substring(0, start) + GAP + marked.substring(end + 1)) to marked.substring(start + 1, end)
    }

    const val GAP = "_____"

    /** «1 день», «3 дні», «7 днів». */
    fun days(n: Int): String {
        val word = when {
            n % 10 == 1 && n % 100 != 11 -> "день"
            n % 10 in 2..4 && n % 100 !in 12..14 -> "дні"
            else -> "днів"
        }
        return "$n $word"
    }

    fun meanings(text: String): String = text.replace(Regex("\\s*;\\s*"), ", ")

    private val punctuation = Regex("[.,!?;:«»\"“”]")
    private val spaces = Regex("\\s+")
    private val speakerPrefix = Regex("^\\p{Lu}[\\p{L}]+:\\s*", RegexOption.MULTILINE)
    private val sentenceBreak = Regex("([.!?])\\s+(?=[A-ZÆØÅ«\"„])")
    private val arrows = Regex("\\s*[→–]\\s*")
    private val slashes = Regex("\\s*/\\s*")

    /** Lower-cases and removes punctuation and extra spaces, for comparing typed answers. */
    fun normalize(text: String): String =
        text.lowercase().replace('’', '\'').replace('ʼ', '\'').replace(punctuation, "").replace(spaces, " ").trim()

    /** Each meaning of a translation on its own, for an answer in Ukrainian: «ой, гей (вигук)» → «ой», «гей». */
    fun meaningList(ukrainian: String): List<String> =
        ukrainian.split(',', ';').map { it.replace(Regex("\\(.*?\\)"), "").trim() }.filter { it.isNotEmpty() }

    /**
     * A translation the way the app writes them: meanings split by commas, never by «;» or « / », and the
     * Ukrainian apostrophe ’ — «гаразд; нічого» → «гаразд, нічого», «Що? / Чому?» → «Що? Чому?».
     */
    fun tidyMeaning(ukrainian: String): String =
        ukrainian.replace(semicolons, ", ").replace(slashAfterMark, "$1 ").replace(slashBetween, ", ").replace(apostrophe, "$1’$2")

    private val semicolons = Regex("\\s*;\\s*")
    private val slashAfterMark = Regex("([.?!…]) / ")
    private val slashBetween = Regex(" / ")
    private val apostrophe = Regex("(\\p{IsCyrillic})['ʼ](\\p{IsCyrillic})")

    /** Edit distance between two strings (insertions, deletions and substitutions all cost 1). */
    fun levenshtein(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            }
            prev = cur
        }
        return prev[b.length]
    }

    /** Prepares content text for speech: drops highlight marks and reads "→", "–" and "/" as pauses. */
    fun forSpeech(text: String): String =
        text.replace("*", "").replace(arrows, ", ").replace(slashes, ", ").trim()

    /** Removes "Name:" at the start of dialogue lines so they are not read aloud. */
    fun withoutSpeakerNames(text: String): String = text.replace(speakerPrefix, "")

    /**
     * Splits text into sentences for speech. Splits only when the next sentence starts with a
     * capital letter, so abbreviations such as "kl. 14.30" stay in one piece.
     */
    fun sentences(text: String): List<String> =
        text.replace(sentenceBreak, "$1\n").split('\n').map { it.trim() }.filter { it.isNotEmpty() }

    /** Splits "Jeg *bor* her" into plain and highlighted segments. */
    fun highlights(text: String): List<TextSegment> {
        val parts = text.split('*')
        return parts.mapIndexedNotNull { i, part ->
            if (part.isEmpty()) null else TextSegment(part, highlighted = i % 2 == 1)
        }
    }
}
