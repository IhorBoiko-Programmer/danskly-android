package app.danskly.core.model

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
) {
    /** How the word is shown and spoken, e.g. "en bog" or "at gå". */
    val display: String get() = article?.let { "${it.text} $danish" } ?: danish

    val isVerb: Boolean get() = danish.startsWith("at ")

    /** The part after "at" for verbs, e.g. "glæde sig" for "at glæde sig". */
    val verbBase: String get() = danish.removePrefix("at ")
}

/** A word topic. Topics with the same [group] are shown together; an empty group means "show on top". */
data class Topic(val name: String, val icon: String, val group: String = "")

/** A heading on the words screen with its topics, e.g. "Дієслова" → Щоденні дії, Мова й думки… */
data class TopicGroup(val name: String, val topics: List<Topic>)

/** A Danish sentence with its translation. In grammar, [wrong] holds hand-picked wrong words for the gap exercise. */
data class Example(val danish: String, val ukrainian: String, val wrong: List<String> = emptyList())

data class GrammarRule(val title: String, val body: String, val examples: List<Example>)

data class GrammarSection(val title: String, val icon: String, val rules: List<GrammarRule>)

data class WritingTask(
    val title: String,
    val task: String,
    val sample: String,
    val tips: String,
    val icon: String = "📝",
    /** 1 = A1–A2, 2 = A2–B1, 3 = B2+ (see [Level]). */
    val level: Int = Level.DEFAULT.number,
)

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
)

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

/** A writing task of the mock exam, with a bar chart (task A) or statements to comment on (task B). */
data class ExamWriting(
    val title: String,
    val danish: String,
    val ukrainian: String,
    val minWords: Int,
    val chart: List<Pair<String, Int>> = emptyList(),
    val statements: List<Example> = emptyList(),
)

/** A whole practice Prøve i Dansk 3: two reading parts and the writing part. */
data class MockExam(
    val booklet: String,
    val texts: List<ExamText>,
    val findQuestions: List<ExamQuestion>,
    val article: ExamText,
    val articleQuestions: List<ExamQuestion>,
    val paragraphs: GapText,
    val paragraphOptions: List<Example>,
    val words: GapText,
    val email: ExamWriting,
    val taskA: ExamWriting,
    val taskB: ExamWriting,
)

/** Everything the app teaches. Loaded once from the bundled JSON files. */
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
    val mockExam: MockExam? = null,
) {
    val ruleCount: Int get() = grammar.sumOf { it.rules.size }
}
