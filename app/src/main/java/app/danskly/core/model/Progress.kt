package app.danskly.core.model

import app.danskly.core.exercise.Question

/** Spaced-repetition state of one word: its box (0–4) and when it is due again. */
/** A word's level ([box]), when it is due next, and the day (epoch day) its level last moved, if ever. */
data class CardState(val box: Int, val dueAt: Long, val stepDay: Long = NEVER) {
    companion object {
        const val NEVER = -1L
    }
}

/** The four things the "Today" screen asks the learner to do every day. */
enum class DailyTask { REVIEW, RULE, EXERCISE, READING }

/** What has been done on one calendar day (date as ISO "2026-11-22"). */
data class DayLog(val date: String, val actions: Int = 0, val done: Set<DailyTask> = emptySet())

/** The new words chosen for a given day, so the plan stays the same all day. */
data class DailyPlan(
    val date: String,
    val newWords: List<String>,
    /** Words due this morning, chosen once for the day so the review stays the same list when the learner comes back. */
    val review: List<String> = emptyList(),
    /** Words of today's review already answered: coming back goes on from the next one. */
    val reviewed: List<String> = emptyList(),
    /** Today's rule (see [app.danskly.core.model.GrammarSection.keyOf]), chosen with the plan so it stays all day. */
    val rule: String? = null,
)

/** Whether a voice sounds female or male, as far as its name or features tell. Shown next to the voice name. */
enum class VoiceGender { FEMALE, MALE }

data class Settings(
    /** The chosen voice; null means "the best voice on the phone". */
    val voiceName: String? = null,
    val speechRate: Float = 1f,
    val volume: Float = 1f,
    val autoSpeak: Boolean = false,
    val accessCode: String = "",
    /** Overrides the AI server address built into the app (empty = use the built-in one). */
    val serverUrl: String = "",
    val level: Level = Level.DEFAULT,
    val goal: LearningGoal? = null,
    /** False until the learner has chosen a goal and a level on first start. */
    val onboarded: Boolean = false,
    /** Daily reminder time in minutes after midnight; null = no reminder. */
    val reminderMinutes: Int? = null,
    /** True once the learner closed the "З чого почати" card on the home screen. */
    val tipsSeen: Boolean = false,
    /** Light or dark; dark by default. */
    val theme: ThemeMode = ThemeMode.DARK,
    /** The colour of buttons, links and Danish names. */
    val accent: AccentColor = AccentColor.RED,
    /** A light buzz on taps and answers. */
    val haptics: Boolean = true,
    /** Text size of reading texts: one of [READING_SIZES], 1 = normal. */
    val readingSize: Float = 1f,
    /** How many new words a day's plan brings (see [app.danskly.core.learning.LearningRepository.NEW_WORDS_CHOICES]). */
    val newWordsPerDay: Int = 10,
    /** Cards ask for the word (typed or said) instead of being turned over and rated «Знаю» / «Не знаю». */
    val recallCards: Boolean = true,
    /** Cards show the Danish word and ask for its meaning, instead of the other way round. */
    val cardsFromDanish: Boolean = false,
    /** Cards in a random order (still each word once per round) instead of the list's order. */
    val shuffleCards: Boolean = false,
) {
    companion object {
        val READING_SIZES = listOf(0.85f, 1f, 1.15f, 1.3f, 1.5f)
    }
}

/** The app's look, chosen in Settings. */
enum class ThemeMode(val title: String) {
    LIGHT("Світла"),
    DARK("Темна"),
}

/** Accent colours to choose from, as 0xAARRGGBB for the light and the dark look. */
/**
 * An accent colour: [light] for the light theme, [dark] for text and icons on the dark theme, and [darkFill]
 * for filled buttons and chips there, deep enough for white text to read.
 */
enum class AccentColor(val title: String, val light: Long, val dark: Long, val darkFill: Long) {
    RED("Червоний", 0xFFC8102E, 0xFFFF6B81, 0xFFDF3250),
    BLUE("Синій", 0xFF0A63D6, 0xFF64A8FF, 0xFF2F7BEA),
    GREEN("Зелений", 0xFF1E8E3E, 0xFF4CD97B, 0xFF1C914B),
    PURPLE("Фіолетовий", 0xFF7B3FE4, 0xFFB78CFF, 0xFF8656EE),
    ORANGE("Помаранчевий", 0xFFC2510A, 0xFFFF9F43, 0xFFD2650F),
}

data class LabeledExample(val label: String, val danish: String, val ukrainian: String)

/** An AI-written dictionary entry for a word, cached after the first request. */
/** A day's Ordle: the day (ISO date), the guesses made, whether the translation was shown and the letters opened. */
data class OrdleDay(val day: String, val guesses: List<String>, val hint: Boolean = false, val letters: List<Int> = emptyList())

data class WordDetails(
    val partOfSpeech: String,
    val usage: String,
    val forms: List<Pair<String, String>>,
    val examples: List<LabeledExample>,
    val phrases: List<Example>,
)

/**
 * A question the learner got wrong. It comes back after 1, 3 and 7 days ([step] 0, 1, 2) and is gone once
 * answered right three times in a row; a wrong answer starts it again from 1 day.
 */
data class MistakeEntry(val question: Question, val step: Int, val due: Long)

/** Everything the learner has done. Saved on the device after every change. */
data class Progress(
    val cards: Map<String, CardState> = emptyMap(),
    val streak: Int = 0,
    val lastActiveDate: String? = null,
    val day: DayLog? = null,
    val plan: DailyPlan? = null,
    val quizCorrect: Int = 0,
    val quizTotal: Int = 0,
    val readingScores: Map<Int, Int> = emptyMap(),
    val customWords: List<Word> = emptyList(),
    val wordDetails: Map<String, WordDetails> = emptyMap(),
    val exampleSentences: Map<String, Example> = emptyMap(),
    /** Chats with the AI tutor, the newest first (see [app.danskly.core.ai.TutorChats]). */
    val chats: List<app.danskly.core.ai.SavedChat> = emptyList(),
    val settings: Settings = Settings(),
    /** Learning actions per day ("2026-11-29" → 14), the last [HISTORY_DAYS] days. */
    val history: Map<String, Int> = emptyMap(),
    /** How often each word was answered wrong (by its Danish form). */
    val mistakes: Map<String, Int> = emptyMap(),
    /** Topics passed before [passedWords] was kept, with the number of words the topic had then. */
    val passedTopics: Map<String, Int> = emptyMap(),
    /** Topics whose test was passed, with the words (by Danish form) the topic had then. */
    val passedWords: Map<String, Set<String>> = emptyMap(),
    /** The best Бліц score. */
    val blitzBest: Int = 0,
    /** The record of each game of the «Ігри» tab, by [app.danskly.core.games.GameKind.key] (a time in seconds for «Знайди пару»). */
    val gameBest: Map<String, Int> = emptyMap(),
    /** The word (Danish form) each topic's cards stopped at, by topic ("" = all words). */
    val cardPlace: Map<String, String> = emptyMap(),
    /** Today's (or the last played day's) Ordle. */
    val ordle: OrdleDay? = null,
    /** Questions answered wrong, waiting to come back (see [MistakeEntry]). */
    val mistakeLog: List<MistakeEntry> = emptyList(),
    /** Streak freezes held (one is earned for every 7 days in a row); each covers one missed day. */
    val freezes: Int = 0,
    /** The longest streak so far, for the badges. */
    val bestStreak: Int = 0,
    /** The day a freeze last saved the streak, so the app can say so that day. */
    val freezeUsedOn: String? = null,
    /** Kept mistakes answered right three times and gone from «Мої помилки». */
    val mistakesFixed: Int = 0,
    /** The best score of each reading part of the mock exams, by [app.danskly.core.exam.scoreKey]. */
    val examBest: Map<String, Int> = emptyMap(),
    /** Days ("2026-12-06") when all four tasks of «Сьогодні» were done: the daily goal. The last [HISTORY_DAYS]. */
    val goalDays: Set<String> = emptySet(),
    /** Words the learner deleted from their lists (by Danish form); «Повернути видалені слова» brings them back. */
    val removedWords: Set<String> = emptySet(),
    /** The last answers per skill (Skill name → "1101…", right = '1'), for «Мої навички». */
    val skillLog: Map<String, String> = emptyMap(),
    /** Rule levels, kept like a word's (rule key → state). */
    val rules: Map<String, CardState> = emptyMap(),
    /** The last answers per rule (rule key → "1101…"), for weak spots. */
    val ruleLog: Map<String, String> = emptyMap(),
    /** The sentence of a text each word was added from, its form marked (see [app.danskly.core.text.TextTools.sentenceWith]). */
    val contexts: Map<String, String> = emptyMap(),
) {
    /** A word counts as learned once it reaches box 3. */
    fun isKnown(word: Word): Boolean = (cards[word.danish]?.box ?: 0) >= KNOWN_BOX

    /** A topic is done once its test was passed; a word added later makes it open again until the next test. */
    /** A topic is done (green) once every word in it is learned and its test is passed. */
    fun isTopicDone(topic: String, words: List<Word>): Boolean = hasPassed(topic, words) && words.all { isKnown(it) }

    fun hasPassed(topic: String, words: List<Word>): Boolean {
        if (words.isEmpty()) return false
        val passed = passedWords[topic] ?: return passedTopics[topic] == words.size
        // A word the topic did not have at the test opens it again (one the learner added, a new word of the same
        // level). Words of a level the test did not cover do not: tests passed when topics showed one level only stay passed.
        val tested = words.filter { it.danish in passed }.map { it.level }.toSet()
        if (tested.isEmpty()) return false
        return words.all { it.danish in passed || (!it.isCustom && it.level !in tested) }
    }

    fun boxOf(word: Word): Int = cards[word.danish]?.box ?: 0

    companion object {
        const val HISTORY_DAYS = 60
        const val KNOWN_BOX = 3
    }
}
