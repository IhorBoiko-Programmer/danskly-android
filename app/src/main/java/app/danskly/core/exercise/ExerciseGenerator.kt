package app.danskly.core.exercise

import app.danskly.core.learning.WordFormsBuilder
import app.danskly.core.model.Content
import app.danskly.core.model.GrammarRule
import app.danskly.core.model.Word
import app.danskly.core.text.TextTools
import kotlin.random.Random

/**
 * Creates exercise questions from the grammar examples, the verified form tables and the words.
 * Every generated question is guaranteed to be solvable: the right answer is among the options.
 */
class ExerciseGenerator(
    private val content: Content,
    private val words: () -> List<Word>,
    private val isStudied: (Word) -> Boolean,
    private val random: Random = Random.Default,
    private val speechAvailable: Boolean = true,
) : QuestionSource {
    private data class GapItem(val sentence: String, val answer: String, val translation: String, val wrong: List<String>, val rule: GrammarRule, val full: String, val key: String)
    private data class Sentence(val danish: String, val ukrainian: String, val rule: GrammarRule, val key: String)

    private val forms = WordFormsBuilder(content)
    private val structural = Regex("[→–=/()…]")
    private val marked = Regex("(^|[^\\p{L}])\\*([^*]+)\\*(?!\\p{L})")
    private val sentenceEnd = Regex("[.!?]$")

    private val gaps: List<GapItem>
    private val sentences: List<Sentence>

    init {
        val g = mutableListOf<GapItem>()
        val s = mutableListOf<Sentence>()
        for (section in content.grammar) for (rule in section.rules) for (ex in rule.examples) {
            if (structural.containsMatchIn(ex.danish)) continue
            val plain = ex.danish.replace("*", "").trim()
            val wordCount = plain.split(Regex("\\s+")).size
            if (wordCount in 3..10 && sentenceEnd.containsMatchIn(plain)) s += Sentence(plain, ex.ukrainian, rule, section.keyOf(rule))
            val m = marked.find(ex.danish) ?: continue
            val answer = m.groupValues[2]
            // Only sentences with hand-picked wrong words: words that would also fit must never be offered.
            if (wordCount < 3 || answer.split(" ").size > 3 || ex.wrong.size < WRONG_OPTIONS) continue
            val start = m.range.first + m.groupValues[1].length
            val withGap = ex.danish.substring(0, start) + GAP + ex.danish.substring(start + answer.length + 2)
            g += GapItem(withGap.replace("*", ""), answer, ex.ukrainian, ex.wrong, rule, plain, section.keyOf(rule))
        }
        gaps = g
        sentences = s
    }

    val gapCount: Int get() = gaps.size
    val sentenceCount: Int get() = sentences.size

    fun availableTypes(): List<ExerciseType> = ExerciseType.entries.filter { !it.needsSpeech || speechAvailable }

    override fun next(type: ExerciseType): Question = when (type) {
        ExerciseType.MIX -> next(availableTypes().filter { it != ExerciseType.MIX }.random(random))
        ExerciseType.GAP -> gap()
        ExerciseType.BUILD -> build()
        ExerciseType.WRITE -> write()
        ExerciseType.VERB -> verb()
        ExerciseType.NOUN -> noun()
        ExerciseType.DICTATION -> dictation()
    }

    /**
     * Practice of one rule with its own sentences, in a random order: a gap to fill when the sentence has
     * hand-picked wrong words, otherwise the sentence to build from tiles. Empty for a rule of tables or single words.
     */
    fun forRule(rule: GrammarRule): List<Question> {
        val own = gaps.filter { it.rule == rule }
        // One task per sentence: a gap when it has one, otherwise building it from tiles.
        val built = sentences.filter { it.rule == rule && own.none { g -> g.full == it.danish } }
        return (own.map { gapOf(it) } + built.map { buildOf(it) }).shuffled(random)
    }

    private data class Ask(val name: String, val answer: String, val wrong: List<String>, val rule: String)

    /** The key of the rule titled [rule] in section [section], when the content has it. */
    private fun ruleNamed(section: String, rule: String): String? =
        content.grammar.firstOrNull { it.title == section }?.let { s -> s.rules.firstOrNull { it.title == rule }?.let { s.keyOf(it) } }

    private fun gap(): ChoiceQuestion = gapOf(gaps.random(random))

    private fun gapOf(item: GapItem): ChoiceQuestion {
        return ChoiceQuestion(
            tag = ExerciseType.GAP.title,
            prompt = item.sentence,
            hint = item.translation,
            options = (item.wrong.take(WRONG_OPTIONS) + item.answer).shuffled(random),
            answer = item.answer,
            speak = item.full,
            // After the answer, the rule the sentence practises, so a mistake explains itself.
            explanation = "${item.translation}\n\nПравило «${item.rule.title}»: ${item.rule.body}",
            rule = item.key,
        )
    }

    private fun build(): TilesQuestion = buildOf(sentences.random(random))

    private fun buildOf(item: Sentence): TilesQuestion {
        val ending = item.danish.last().toString()
        val tokens = item.danish.dropLast(1).split(Regex("\\s+"))
        val used = tokens.map(TextTools::normalize).toSet()
        val extra = sentences.filter { it != item }.shuffled(random)
            .flatMap { TextTools.normalize(it.danish).split(" ") }
            .distinct().filter { it.length > 1 && it !in used }.take(2)
        return TilesQuestion(
            tag = ExerciseType.BUILD.title,
            prompt = item.ukrainian,
            tiles = (tokens + extra).shuffled(random),
            answer = tokens,
            ending = ending,
            speak = item.danish,
            rule = item.key,
        )
    }

    private fun write(): TypingQuestion {
        val simple = words().filter { it.danish.split(" ").size <= 3 && !it.danish.contains('?') && !it.danish.contains('!') }
        val studied = simple.filter(isStudied)
        val word = (if (studied.size >= MIN_STUDIED) studied else simple).random(random)
        val hint = when {
            word.article != null -> "Іменник: напиши разом з en або et"
            word.isVerb -> "Дієслово: напиши з at"
            else -> null
        }
        return TypingQuestion(
            tag = ExerciseType.WRITE.title,
            prompt = word.ukrainian,
            hint = hint,
            accepted = listOf(word.display),
            alternatives = listOf(word.verbBase),
            speak = word.display,
            word = word,
        )
    }

    private fun verb(): ChoiceQuestion {
        val usable = content.verbs.values.filter { v -> v.infinitive !in WordFormsBuilder.MODALS && !(v.infinitive.endsWith("s") && v.present == v.infinitive) }
        // Verbs from the learner's words; level 3 has almost none of the everyday verbs, so then any verb with forms.
        val candidates = usable.filter { v -> words().any { it.danish == "at ${v.infinitive}" } }.ifEmpty { usable }
        val v = candidates.random(random)
        val inf = v.infinitive
        val endsE = inf.endsWith("e")
        val stem = if (endsE) inf.dropLast(1) else inf
        val fakePast1 = (if (endsE) inf else inf + "e") + "de"
        val fakePast2 = stem + "te"
        val asks = mutableListOf(
            Ask("теперішній час", v.present, listOf(inf, v.past, stem + "er", inf + "r"), "Теперішній час"),
            Ask("минулий час", v.past, listOf(fakePast1, fakePast2, v.present, v.participle), "Минулий час"),
        )
        if (v.auxiliary != "har/er") {
            val other = if (v.auxiliary == "har") "er" else "har"
            asks += Ask("перфект", "${v.auxiliary} ${v.participle}", listOf("$other ${v.participle}", "${v.auxiliary} ${v.past}", "${v.auxiliary} ${stem}et"), "Перфект: har/er + дієприкметник")
        }
        val (name, answer, wrong, rule) = asks.random(random)
        val options = (wrong.distinct().filter { it != answer }.take(3) + answer).shuffled(random)
        return ChoiceQuestion(
            tag = ExerciseType.VERB.title,
            prompt = "at $inf → $name",
            hint = (words() + content.words).firstOrNull { it.danish == "at $inf" }?.ukrainian,
            options = options,
            answer = answer,
            speak = answer,
            explanation = "at $inf – ${v.present} – ${v.past} – ${v.auxiliary} ${v.participle}",
            rule = ruleNamed(VERBS, rule),
        )
    }

    private fun noun(): ChoiceQuestion {
        val nouns = words().filter { it.article != null }
        val withPlural = nouns.filter { content.nouns.containsKey(it.danish) }
        if (withPlural.isEmpty() || random.nextBoolean()) {
            val w = nouns.random(random)
            return ChoiceQuestion(
                tag = "Рід іменника",
                prompt = w.danish,
                hint = w.ukrainian,
                options = listOf("en", "et"),
                answer = w.article!!.text,
                speak = w.display,
                explanation = w.display,
                rule = ruleNamed(NOUNS, "Рід: en чи et"),
            )
        }
        val w = withPlural.random(random)
        val n = content.nouns.getValue(w.danish)
        val fake = listOf(w.danish + "er", if (w.danish.endsWith("e")) w.danish + "r" else w.danish + "e", n.definite, n.pluralDefinite)
            .distinct().filter { it != n.plural }.shuffled(random).take(3)
        return ChoiceQuestion(
            tag = "Множина",
            prompt = "${w.display} → множина",
            hint = w.ukrainian,
            options = (fake + n.plural).shuffled(random),
            answer = n.plural,
            speak = n.plural,
            explanation = "${w.display} – ${n.definite} – ${n.plural} – ${n.pluralDefinite}",
            rule = ruleNamed(NOUNS, "Множина"),
        )
    }

    private fun dictable(w: Word): Boolean = isDictable(w.display)

    private fun dictation(): TypingQuestion {
        val short = sentences.filter { it.danish.split(" ").size <= 6 }
        if (short.isNotEmpty() && random.nextInt(10) < 4) {
            val s = short.random(random)
            return TypingQuestion(
                tag = ExerciseType.DICTATION.title,
                prompt = "Послухай і запиши речення",
                hint = null,
                accepted = listOf(s.danish),
                speak = s.danish,
                audio = s.danish,
                explanation = s.ukrainian,
            )
        }
        // A real word to write: a noun with its article or a verb with «at» — never a pronoun, a little word
        // like «her» or a phrase like «nej da» that means nothing heard on its own.
        val w = words().filter { dictable(it) }.ifEmpty { words() }.random(random)
        return TypingQuestion(
            tag = ExerciseType.DICTATION.title,
            prompt = WORD_DICTATION,
            hint = null,
            accepted = listOf(w.display),
            alternatives = listOf(w.verbBase),
            speak = w.display,
            audio = w.display,
            word = w,
            explanation = w.ukrainian,
        )
    }

    companion object {
        const val GAP = "_____"
        private const val WRONG_OPTIONS = 3
        private const val MIN_DICTATION_LETTERS = 3
        private const val VERBS = "Дієслова"
        private const val NOUNS = "Іменники"

        /** The prompt of a dictation of one word. */
        const val WORD_DICTATION = "Послухай і запиши слово"

        /**
         * A word worth a dictation, as shown ("en bog", "at gå"): a noun with its article or a verb with «at», of
         * one word of three letters or more. Not a pronoun or a little word like "her", not a phrase like "nej da".
         */
        fun isDictable(display: String): Boolean {
            val parts = display.trim().split(' ')
            if (parts.size != 2 || parts[0].lowercase() !in DICTATION_PREFIXES) return false
            val b = parts[1]
            return b.length >= MIN_DICTATION_LETTERS && b.all { it.isLetter() || it == '-' }
        }

        private val DICTATION_PREFIXES = setOf("en", "et", "at")

        /**
         * False for a word dictation made before little words were left out of dictations, so a kept
         * mistake like "Nej da" or "her" does not come back.
         */
        fun isStillAsked(q: Question): Boolean =
            q !is TypingQuestion || q.prompt != WORD_DICTATION || isDictable(q.accepted.first())
        private const val MIN_STUDIED = 8
    }
}
