package app.danskly.core.model

import kotlin.random.Random

/** Grammatical gender of a Danish noun: common ("en") or neuter ("et"). */
enum class Article(val text: String) {
    EN("en"),
    ET("et");

    companion object {
        fun fromText(text: String?): Article? = entries.firstOrNull { it.text == text }
    }
}

/** A vocabulary item. `danish` is stored without the article; verbs keep their "at". */
data class Word(
    val danish: String,
    val ukrainian: String,
    val topic: String,
    val article: Article? = null,
    val isCustom: Boolean = false,
    /** 1 = A1–A2, 2 = A2–B1, 3 = B2+ (see [Level]). */
    val level: Int = Level.DEFAULT.number,
    /** Its place by how often it is used (see [app.danskly.core.learning.WordFrequency]); 0 when not known. */
    val rank: Int = 0,
) {
    /** How the word is shown and spoken, e.g. "en bog" or "at gå". */
    val display: String get() = article?.let { "${it.text} $danish" } ?: danish

    val isVerb: Boolean get() = danish.startsWith("at ")

    /** False for the learner's own word whose level is not known yet ([level] 0). */
    val hasLevel: Boolean get() = level in Level.entries.map { it.number }

    /** The part after "at" for verbs, e.g. "glæde sig" for "at glæde sig". */
    val verbBase: String get() = danish.removePrefix("at ")
}

/** A word topic. Topics with the same [group] are shown together; an empty group means "show on top". */
/** A word topic; [danish] and [groupDanish] are its name and its group's name in Danish. */
/** A word topic; [grammar] is the title of the grammar section that explains its words (parts of speech), or empty. */
data class Topic(val name: String, val icon: String, val group: String = "", val danish: String = "", val groupDanish: String = "", val grammar: String = "")

/** A heading on the words screen with its topics, e.g. "Дієслова" → Щоденні дії, Мова й думки… */
data class TopicGroup(val name: String, val topics: List<Topic>, val danish: String = "")

/** A Danish sentence with its translation. In grammar, [wrong] holds hand-picked wrong words for the gap exercise. */
data class Example(val danish: String, val ukrainian: String, val wrong: List<String> = emptyList())

/** A grammar rule; [level] is the level it belongs to (1 = A1–A2, 2 = A2–B1, 3 = B2+, see [Level]). */
data class GrammarRule(val title: String, val body: String, val examples: List<Example>, val danish: String = "", val level: Int = Level.DEFAULT.number)

data class GrammarSection(val title: String, val icon: String, val rules: List<GrammarRule>, val danish: String = "") {
    /** How progress names a rule of this section: «Іменники › Множина» (titles repeat across sections). */
    fun keyOf(rule: GrammarRule): String = "$title › ${rule.title}"
}

data class WritingTask(
    val title: String,
    val task: String,
    val sample: String,
    val tips: String,
    val icon: String = "📝",
    /** 1 = A1–A2, 2 = A2–B1, 3 = B2+ (see [Level]). */
    val level: Int = Level.DEFAULT.number,
    /** The title in Danish, shown under the Ukrainian one. */
    val titleDanish: String = "",
)

/** A key word of a reading topic and the word topic it fits (e.g. «Транспорт»), where it can be added to be learned. */
data class KeyWord(val danish: String, val ukrainian: String, val topic: String)

/** A question to talk about, with a sample answer (Danish and its translation) to learn from. */
data class TalkQuestion(val danish: String, val ukrainian: String, val answer: Example)

/** A comprehension question; the first option is always the correct one. */
data class ReadingQuestion(val question: String, val hint: String, val options: List<String>)

data class ReadingText(
    val title: String,
    val kind: String,
    val icon: String,
    val danish: String,
    val ukrainian: String,
    val questions: List<ReadingQuestion>,
    /** 1 = A1–A2, 2 = A2–B1, 3 = B2+ (see [Level]). */
    val level: Int = Level.DEFAULT.number,
    /** The title in Danish, shown under the Ukrainian one. */
    val titleDanish: String = "",
    /** Key words of a conversation topic, each with the word topic it belongs in. */
    val words: List<KeyWord> = emptyList(),
    /** Questions to talk about, as at the oral Prøve i Dansk 3; empty for ordinary texts. */
    val talk: List<TalkQuestion> = emptyList(),
    /** Two pictures to describe, the way the oral exam's conversation starts. */
    val pictures: List<Picture> = emptyList(),
) {
    /** A conversation topic for the oral exam, not just a text to read. */
    val isTopic: Boolean get() = talk.isNotEmpty()
}

/** Verified forms of a verb. `auxiliary` is "har", "er" or "har/er". */
data class VerbEntry(
    val infinitive: String,
    val present: String,
    val past: String,
    val participle: String,
    val auxiliary: String,
)

data class NounEntry(val singular: String, val definite: String, val plural: String, val pluralDefinite: String)

data class AdjectiveEntry(
    val base: String,
    val neuter: String,
    val plural: String,
    val comparative: String,
    val superlative: String,
)

data class Letter(val letter: String, val word: String, val ukrainian: String)

data class SoundTopic(val title: String, val body: String, val examples: List<Example>)

/** A topic for part 1 of the oral exam: the learner presents it; [points] are questions to cover. */
data class OralTopic(val icon: String, val title: String, val ukrainian: String, val points: List<Example>)

/** One of the two pictures in part 2 of the oral exam, drawn with emoji and described in a sentence. */
data class Picture(val emoji: String, val danish: String, val ukrainian: String)

/** Part 2 of the oral exam: two pictures on one subject and questions the examiner may ask. */
data class PictureTalk(val icon: String, val title: String, val ukrainian: String, val pictures: List<Picture>, val questions: List<Example>)

/** A text in the mock exam; [id] is its letter or number. */
data class ExamText(val id: String, val title: String, val danish: String, val ukrainian: String)

/** A question with options, one of them right: a reading question, a word gap or a missing paragraph. */
data class ExamQuestion(val danish: String, val ukrainian: String, val options: List<String>, val answer: Int)

/** A text with gaps: [parts] has one piece more than [gaps], and gap i comes right after parts[i]. */
data class GapText(val title: String, val ukrainian: String, val parts: List<String>, val gaps: List<ExamQuestion>)

/** A writing task of the mock exam, with a bar chart or statements to comment on. [short] names it on the A/B buttons. */
data class ExamWriting(
    val title: String,
    val danish: String,
    val ukrainian: String,
    val minWords: Int,
    val short: String = "",
    val chart: List<Pair<String, Int>> = emptyList(),
    val statements: List<Example> = emptyList(),
)

/** A task of a reading part. */
sealed interface ReadingTask {
    val title: String
    val instruction: String
    val questions: List<ExamQuestion>
}

/**
 * Questions on one or more texts. When a question's options are the texts' letters, the answer is a text
 * ("in which text…", "which ad is missing these words"); otherwise each question has its own options.
 */
data class QuestionsTask(
    override val title: String,
    override val instruction: String,
    val texts: List<ExamText>,
    override val questions: List<ExamQuestion>,
) : ReadingTask

/** A text with gaps. With a [bank] every gap is filled from it (words, sentences or paragraphs); otherwise each gap has its own options. */
data class GapTask(
    override val title: String,
    override val instruction: String,
    val text: GapText,
    val bank: List<Example>,
) : ReadingTask {
    override val questions: List<ExamQuestion> get() = text.gaps
}

/** A timed reading part of the exam. [summary] is the line shown on the exam page. */
data class ReadingPart(val title: String, val minutes: Int, val summary: String, val rules: String, val tasks: List<ReadingTask>)

/** One writing task, or a choice of two (A or B). */
data class WritingSlot(val title: String, val choices: List<ExamWriting>)

/** The writing part: all its tasks share one time limit. */
data class WritingPart(val minutes: Int, val summary: String, val rules: String, val slots: List<WritingSlot>)

/** A whole practice exam (Prøve i Dansk 2 or 3): how it goes, its reading parts and its writing part. */
data class MockExam(val key: String, val title: String, val about: List<Example>, val reading: List<ReadingPart>, val writing: WritingPart)

/** Part 3 of the oral Prøve i Dansk 2: a situation two candidates talk about together. */
data class PairTask(val icon: String, val title: String, val ukrainian: String, val situation: Example)

/** Everything the app teaches. Loaded once from the bundled JSON files. */
/** The name progress keeps for rule [rule] of section [section]. */
fun Content.ruleKey(section: Int, rule: Int): String = grammar[section].keyOf(grammar[section].rules[rule])

/** The section and rule named [key] (see [GrammarSection.keyOf]), or null for a rule that is no longer there. */
fun Content.findRule(key: String): Pair<Int, Int>? {
    grammar.forEachIndexed { s, section -> section.rules.forEachIndexed { r, rule -> if (section.keyOf(rule) == key) return s to r } }
    return null
}

data class Content(
    val topics: List<Topic>,
    val words: List<Word>,
    val grammar: List<GrammarSection>,
    val writingTasks: List<WritingTask>,
    val writingPhrases: List<String>,
    val reading: List<ReadingText>,
    val verbs: Map<String, VerbEntry>,
    val nouns: Map<String, NounEntry>,
    val adjectives: Map<String, AdjectiveEntry>,
    val alphabet: List<Letter>,
    val sounds: List<SoundTopic>,
    /** Ready-made dictionary entries for bundled words, so the word page opens instantly and offline. */
    val details: Map<String, WordDetails> = emptyMap(),
    val oralTopics: List<OralTopic> = emptyList(),
    val pictureTalks: List<PictureTalk> = emptyList(),
    val mockExams: Map<String, MockExam> = emptyMap(),
    val pd2Topics: List<OralTopic> = emptyList(),
    val pairTasks: List<PairTask> = emptyList(),
    val listening: Listening = Listening(),
    val citizen: Citizen = Citizen(),
    /** The tables of «Граматика»: irregular verbs and comparison of adjectives. */
    val tables: GrammarTables = GrammarTables(),
) {
    val ruleCount: Int get() = grammar.sumOf { it.rules.size }
}

/** A line of a dialogue to listen to: who says it (A or B), the Danish and its translation. */
/** One irregular verb: its four forms, the auxiliary of its perfect (har, er or har/er) and its meaning. */
data class IrregularVerb(val infinitive: String, val present: String, val past: String, val participle: String, val auxiliary: String, val ukrainian: String)

/** An adjective with its comparative and superlative; [irregular] for the ones like god – bedre – bedst. */
data class Comparison(val base: String, val comparative: String, val superlative: String, val ukrainian: String, val irregular: Boolean)

data class GrammarTables(val verbs: List<IrregularVerb> = emptyList(), val adjectives: List<Comparison> = emptyList())

data class DialogueLine(val who: String, val danish: String, val ukrainian: String)

/** A question about what was heard, in Ukrainian, with the index of the right option. */
data class ListenQuestion(val question: String, val options: List<String>, val answer: Int) {
    /** The same question with the options in a random order, so the right one isn't always in the same place. */
    fun mixed(random: Random): ListenQuestion {
        val order = options.indices.shuffled(random)
        return copy(options = order.map { options[it] }, answer = order.indexOf(answer))
    }
}

data class Dialogue(
    val icon: String,
    val title: String,
    val ukrainian: String,
    val level: Int,
    val lines: List<DialogueLine>,
    val questions: List<ListenQuestion>,
)

/** A sentence to say after the speaker, with the level it suits. */
data class ShadowSentence(val danish: String, val ukrainian: String, val level: Int)

/**
 * Listening practice from `listening.json`: groups of words that sound alike («Що ти почув?»),
 * sentences to repeat after the speaker and short dialogues with questions.
 */
data class Listening(
    val pairs: List<List<Example>> = emptyList(),
    val shadow: List<ShadowSentence> = emptyList(),
    val dialogues: List<Dialogue> = emptyList(),
)

/** A part of the citizenship test's material: democracy, everyday life, culture or history. */
data class CitizenTopic(val key: String, val icon: String, val title: String, val danish: String)

/** A question of «Medborgerskabsprøven» in Danish with its translation; options carry translations too. */
data class CitizenQuestion(
    val topic: String,
    val danish: String,
    val ukrainian: String,
    val options: List<Example>,
    val answer: Int,
    val why: String,
) {
    /** The same question with the options in a random order, so the right one isn't always first. */
    fun mixed(random: Random): CitizenQuestion {
        val order = options.indices.shuffled(random)
        return copy(options = order.map { options[it] }, answer = order.indexOf(answer))
    }
}

/** Practice for «Medborgerskabsprøven» from `citizen.json`. */
data class Citizen(val topics: List<CitizenTopic> = emptyList(), val questions: List<CitizenQuestion> = emptyList())
