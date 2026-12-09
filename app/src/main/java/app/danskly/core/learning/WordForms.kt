package app.danskly.core.learning

import app.danskly.core.model.Content
import app.danskly.core.model.Example
import app.danskly.core.model.LabeledExample
import app.danskly.core.model.VerbEntry
import app.danskly.core.model.Word

/** One line of a word's form table, e.g. "Минулий" → "gik". */
data class FormRow(val label: String, val form: String, val hint: String? = null)

enum class FormsKind { VERB, NOUN, ADJECTIVE }

/** Verified forms of a word plus the spellings used to find it in example sentences. */
data class WordForms(val kind: FormsKind, val rows: List<FormRow>, val spellings: List<String>)

/** A grammar example that contains a given word. */
data class FoundExample(val example: Example, val section: String)

/** Builds form tables (all tenses, plural, comparison) from the verified tables in [Content]. */
class WordFormsBuilder(private val content: Content) {

    fun formsOf(word: Word): WordForms? {
        if (word.isVerb) {
            val parts = word.verbBase.split(" ")
            val rest = parts.drop(1).joinToString(" ")
            val entry = content.verbs[parts.first()]
            if (entry != null && (rest.isEmpty() || rest == "sig")) {
                return WordForms(
                    kind = FormsKind.VERB,
                    rows = conjugate(entry, rest),
                    spellings = listOf(entry.infinitive, entry.present, entry.past, entry.participle, imperative(entry.infinitive)),
                )
            }
            return null
        }
        content.nouns[word.danish]?.takeIf { word.article != null }?.let { n ->
            return WordForms(
                kind = FormsKind.NOUN,
                rows = listOf(
                    FormRow(SINGULAR, word.display),
                    FormRow(SINGULAR_DEFINITE, n.definite),
                    FormRow(PLURAL, n.plural),
                    FormRow(PLURAL_DEFINITE, n.pluralDefinite),
                ),
                spellings = listOf(n.singular, n.definite, n.plural, n.pluralDefinite),
            )
        }
        content.adjectives[word.danish]?.let { a ->
            return WordForms(
                kind = FormsKind.ADJECTIVE,
                rows = listOf(
                    FormRow("З en-словом", "en ${a.base} …"),
                    FormRow("З et-словом", "et ${a.neuter} …"),
                    FormRow("Множина й означена форма", a.plural),
                    FormRow("Вищий ступінь", a.comparative),
                    FormRow("Найвищий ступінь", a.superlative),
                ),
                spellings = listOf(a.base, a.neuter, a.plural, a.comparative, a.superlative),
            )
        }
        return null
    }

    /**
     * The tenses a learner needs: infinitive, present, past and one line for førnutid and førdatid together
     * ("har / havde spist"). `rest` is "" or "sig" for reflexive verbs such as "glæde sig".
     */
    fun conjugate(v: VerbEntry, rest: String = ""): List<FormRow> {
        val tail = if (rest.isEmpty()) "" else " $rest"
        val perfectAux = auxiliary(v.auxiliary, "har", "er")
        val pluperfectAux = auxiliary(v.auxiliary, "havde", "var")
        return listOf(
            row(INFINITIVE, "at ${v.infinitive}$tail"),
            row(PRESENT, "${v.present}$tail"),
            row(PAST, "${v.past}$tail"),
            row(PERFECT, "$perfectAux / $pluperfectAux ${v.participle}$tail"),
        )
    }

    /** "spise" → "spis", "komme" → "kom", "gå" → "gå". */
    fun imperative(infinitive: String): String {
        val vowels = infinitive.count { it in VOWELS }
        if (vowels < 2 || !infinitive.endsWith("e")) return infinitive
        val stem = infinitive.dropLast(1)
        val doubled = stem.length >= 2 && stem.last() == stem[stem.length - 2] && stem.last() !in VOWELS
        return if (doubled) stem.dropLast(1) else stem
    }

    /** Grammar examples (full sentences) that contain any of the given spellings. */
    fun examplesWith(spellings: List<String>, limit: Int = 5): List<FoundExample> {
        val forms = spellings.filter { it.length > 1 }.map { it.lowercase() }.distinct()
        if (forms.isEmpty()) return emptyList()
        val pattern = Regex("(^|[^\\p{L}])(" + forms.joinToString("|") { Regex.escape(it) } + ")(?![\\p{L}])", RegexOption.IGNORE_CASE)
        return content.grammar.asSequence()
            .flatMap { s -> s.rules.asSequence().flatMap { r -> r.examples.asSequence().map { FoundExample(it.copy(danish = it.danish.replace("*", "")), s.title) } } }
            .filter { it.example.danish.trim().contains(' ') && pattern.containsMatchIn(it.example.danish) }
            .take(limit)
            .toList()
    }

    private fun row(label: String, form: String) = FormRow(label, form, TENSE_HINTS[label])

    private fun auxiliary(aux: String, har: String, er: String) = when (aux) {
        "har" -> har
        "er" -> er
        else -> "$har/$er"
    }

    companion object {
        const val INFINITIVE = "Інфінітив"
        const val PRESENT = "Теперішній"
        const val PAST = "Минулий"
        const val PERFECT = "Førnutid / førdatid"
        const val SINGULAR = "Однина"
        const val SINGULAR_DEFINITE = "Однина, означена"
        const val PLURAL = "Множина"
        const val PLURAL_DEFINITE = "Множина, означена"

        private const val VOWELS = "aeiouyæøå"
        val MODALS = setOf("kunne", "skulle", "ville", "måtte", "burde")

        val TENSE_HINTS = mapOf(
            INFINITIVE to "Словникова форма. Після модальних дієслів без at.",
            PRESENT to "Зараз, регулярно або найближчим часом.",
            PAST to "Завершена дія з точним часом (i går, sidste år).",
            PERFECT to "har — минуле, важливе зараз; havde — дія ще раніше, до іншої в минулому.",
        )

        /** Older names of the perfect tenses, as dictionary entries and the AI may still write them. */
        private val OLD_PERFECT = setOf("Перфект", PERFECT)
        private const val OLD_PLUPERFECT = "Плюсквамперфект"
        private val KEPT = setOf(INFINITIVE, PRESENT, PAST)

        /**
         * A verb's form list cut down to the four tenses we teach, with perfect and pluperfect joined into one
         * line ("har smagt / havde smagt" → "har / havde smagt"). Lists without verb tenses pass through as they are.
         */
        fun trimVerbForms(forms: List<Pair<String, String>>): List<Pair<String, String>> {
            if (forms.none { it.first == INFINITIVE }) return forms
            val perfect = forms.firstOrNull { it.first in OLD_PERFECT }?.second
            val pluperfect = forms.firstOrNull { it.first == OLD_PLUPERFECT }?.second
            val joined = when {
                perfect == null -> null
                pluperfect == null || perfect.contains(" / ") -> perfect
                else -> joinPerfects(perfect, pluperfect)
            }
            return forms.filter { it.first in KEPT } + listOfNotNull(joined?.let { PERFECT to it })
        }

        /** "har smagt til" + "havde smagt til" → "har / havde smagt til"; different endings stay whole. */
        private fun joinPerfects(perfect: String, pluperfect: String): String {
            val a = perfect.substringAfter(' ', "")
            val b = pluperfect.substringAfter(' ', "")
            return if (a.isNotEmpty() && a == b) "${perfect.substringBefore(' ')} / ${pluperfect.substringBefore(' ')} $a" else "$perfect / $pluperfect"
        }

        /** How a joined line is read aloud: "har / havde spist" → "har spist, havde spist". */
        fun spoken(form: String): String {
            val (auxes, rest) = form.split(" / ").let { parts ->
                if (parts.size != 2) return form
                listOf(parts[0], parts[1].substringBefore(' ')) to parts[1].substringAfter(' ', "")
            }
            return if (rest.isEmpty()) form else auxes.joinToString(", ") { "$it $rest" }
        }

        /** Example labels that name a tense we no longer show are dropped; the pluperfect joins the perfect. */
        fun trimVerbExamples(examples: List<LabeledExample>): List<LabeledExample> =
            examples.filter { it.label !in DROPPED_TENSES }.map { if (it.label == OLD_PLUPERFECT || it.label == "Перфект") it.copy(label = PERFECT) else it }

        private val DROPPED_TENSES = setOf("Майбутній", "Умовний", "Наказовий", "Пасив")
    }
}
