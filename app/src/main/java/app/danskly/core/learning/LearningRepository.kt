package app.danskly.core.learning

import app.danskly.core.ai.ChatMessage
import app.danskly.core.ai.SavedChat
import app.danskly.core.ai.TutorChats
import app.danskly.core.exercise.ExerciseGenerator
import app.danskly.core.exercise.ExerciseSession
import app.danskly.core.exercise.Question
import app.danskly.core.exercise.forReview
import app.danskly.core.games.GameKind
import app.danskly.core.model.Content
import app.danskly.core.model.DailyPlan
import app.danskly.core.model.DailyTask
import app.danskly.core.model.DayLog
import app.danskly.core.model.Example
import app.danskly.core.model.KeyWord
import app.danskly.core.model.LearningGoal
import app.danskly.core.model.Level
import app.danskly.core.model.MistakeEntry
import app.danskly.core.model.OrdleDay
import app.danskly.core.model.Progress
import app.danskly.core.model.Settings
import app.danskly.core.model.Topic
import app.danskly.core.model.TopicGroup
import app.danskly.core.model.Word
import app.danskly.core.model.WordDetails
import app.danskly.core.model.findRule
import app.danskly.core.model.ruleKey
import app.danskly.core.progress.ProgressCodec
import app.danskly.core.progress.ProgressStore
import app.danskly.core.text.TextTools
import app.danskly.core.time.Clock
import app.danskly.core.time.FixedClock
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface AddWordResult {
    data class Added(val word: Word) : AddWordResult
    data class Duplicate(val existing: Word) : AddWordResult
}

/**
 * The single source of truth for the learner's progress. Every change goes through here,
 * is published to [progress] and saved to the [store] straight away.
 */
/** A rule that goes wrong often: section and rule, and how many recent answers were right. */
data class WeakRule(val section: Int, val rule: Int, val percent: Int)

class LearningRepository(
    val content: Content,
    private val store: ProgressStore,
    private val clock: Clock,
    private val srs: SpacedRepetition = SpacedRepetition(),
) {
    // Kept mistakes that would no longer be asked (dictations of little phrases) are dropped on load.
    private val state = MutableStateFlow(
        ProgressCodec.decode(store.load()).let { p -> p.copy(mistakeLog = p.mistakeLog.filter { ExerciseGenerator.isStillAsked(it.question) }) },
    )
    val progress: StateFlow<Progress> = state.asStateFlow()

    private val current: Progress get() = state.value

    // ---------- words & topics ----------

    /** Every word, of every level: for looking a word up. */
    val allWords: List<Word> get() = content.words + current.customWords

    /** Every word the learner has not deleted. */
    val activeWords: List<Word> get() = allWords.filter { it.danish !in current.removedWords }

    /**
     * The words the learner sees: all of them, every level together, easier ones first. The level only decides
     * which new words come first each day (see [byLevel]) and how hard texts, letters, the exam and the AI are.
     */
    val words: List<Word> get() = activeWords.sortedBy { it.level }

    /** Content topics that have words, with "My words" first if the learner added any. */
    val topics: List<Topic>
        get() {
            val extra = current.customWords.map { it.topic }.distinct()
                .filter { name -> content.topics.none { it.name == name } }
                .map { Topic(it, if (it == MY_WORDS) MY_WORDS_ICON else "•") }
            val names = words.map { it.topic }.toSet()
            return extra.sortedByDescending { it.name == MY_WORDS } + content.topics.filter { it.name in names }
        }

    /** Topics without a group (useful phrases, the learner's own topics), shown above the groups. */
    val topTopics: List<Topic> get() = topics.filter { it.group.isEmpty() }

    /** Grouped topics in the order of the content file. */
    val topicGroups: List<TopicGroup>
        get() = topics.filter { it.group.isNotEmpty() }.groupBy { it.group }.map { (name, list) -> TopicGroup(name, list, list.first().groupDanish) }

    fun wordsIn(topic: String?): List<Word> = when (topic) {
        null -> words
        HARD_WORDS -> hardWords()
        else -> words.filter { it.topic == topic }
    }

    /**
     * The next card of [topic] after [previous] (null for the first card), like a deck: every word not known yet
     * comes once before any comes again, and known words are left out. In order the deck is the list (easier words
     * first); shuffled it is the same words in a random order, the same all day. The cards go on from where the
     * learner stopped last time; when every word is known, simply the next word of the deck.
     */
    fun nextCard(topic: String?, pool: List<Word>, previous: Word?): Word {
        val p = current
        val deck = if (p.settings.shuffleCards) pool.shuffled(Random(clock.today().toEpochDay() + topic.hashCode())) else pool
        val from = previous ?: p.cardPlace[topic.orEmpty()]?.let { place -> deck.firstOrNull { it.danish == place } }
        val start = from?.let { deck.indexOf(it) + if (previous != null) 1 else 0 } ?: 0
        val ring = deck.indices.map { deck[(start + it) % deck.size] }
        val next = ring.firstOrNull { p.boxOf(it) < Progress.KNOWN_BOX && (it != previous || deck.size == 1) } ?: ring.first()
        update { it.copy(cardPlace = it.cardPlace + (topic.orEmpty() to next.danish)) }
        return next
    }

    /** Marks [topic] as done: its test was passed with all the words it has now. */
    fun passTopic(topic: String) = update { it.copy(passedWords = it.passedWords + (topic to wordsIn(topic).map { w -> w.danish }.toSet())) }

    fun isTopicDone(topic: String): Boolean = current.isTopicDone(topic, wordsIn(topic))

    /** Whether the topic's test is passed with all its current words (the badges count these). */
    fun isTopicPassed(topic: String): Boolean = current.hasPassed(topic, wordsIn(topic))

    /** Saves a Бліц score; true when it is a new record. */
    /**
     * Saves a game's result; true when it is a new record (a better score, or a shorter time where
     * [GameKind.lowerIsBetter]). A score of 0 is never a record.
     */
    fun saveGame(kind: GameKind, score: Int): Boolean {
        val old = current.gameBest[kind.key]
        val record = score > 0 && (old == null || if (kind.lowerIsBetter) score < old else score > old)
        if (record) update { it.copy(gameBest = it.gameBest + (kind.key to score)) }
        return record
    }

    /** Today's Ordle so far, or null when it has not been played today. */
    fun ordleToday(): OrdleDay? = current.ordle?.takeIf { it.day == clock.today().toString() }

    /** Keeps today's Ordle, so it goes on where it stopped and can be played once a day. */
    fun saveOrdle(guesses: List<String>, hint: Boolean, letters: List<Int>) =
        update { it.copy(ordle = OrdleDay(clock.today().toString(), guesses, hint, letters)) }

    fun saveBlitz(score: Int): Boolean {
        val record = score > current.blitzBest
        if (record) update { it.copy(blitzBest = score) }
        return record
    }

    /** A word of the learner's level for today; a different one every day. */
    fun wordOfDay(): Word {
        // A word worth a day: not a pronoun, preposition, particle or interjection like «hov».
        val little = content.topics.filter { it.group == LITTLE_WORDS }.map { it.name }.toSet()
        val pool = content.words.filter { it.level == level.number && it.danish !in current.removedWords && it.topic !in little }.ifEmpty { content.words }
        return pool[Math.floorMod(clock.today().toEpochDay() * WORD_OF_DAY_STEP, pool.size.toLong()).toInt()]
    }

    /** Words answered wrong that are not learned yet, the most often missed first (any level). */
    fun hardWords(): List<Word> = activeWords
        .filter { (current.mistakes[it.danish] ?: 0) > 0 && !current.isKnown(it) }
        .sortedByDescending { current.mistakes[it.danish] }

    /** Actions per day for the last [days] days, oldest first (today last). */
    fun lastDays(days: Int = WEEK): List<Pair<java.time.LocalDate, Int>> {
        val today = clock.today()
        return (days - 1 downTo 0).map { today.minusDays(it.toLong()) }.map { it to (current.history[it.toString()] ?: 0) }
    }

    fun findWord(danish: String): Word? = allWords.firstOrNull { it.danish == danish }

    /** Adds the learner's own word; [level] 0 means not known yet (the AI is asked later, see [wordsWithoutLevel]). */
    fun addCustomWord(word: Word, level: Int = 0): AddWordResult {
        allWords.firstOrNull { it.danish.equals(word.danish, ignoreCase = true) }?.let { found ->
            // Adding a word the learner deleted earlier brings it back.
            update { it.copy(removedWords = it.removedWords - found.danish) }
            return AddWordResult.Duplicate(found)
        }
        val added = word.copy(isCustom = true, level = level, ukrainian = TextTools.meanings(word.ukrainian))
        update { it.copy(customWords = it.customWords + added) }
        return AddWordResult.Added(added)
    }

    fun deleteCustomWord(word: Word) = update {
        it.copy(
            customWords = it.customWords.filterNot { w -> w.danish == word.danish },
            cards = it.cards - word.danish,
            wordDetails = it.wordDetails - word.danish,
            exampleSentences = it.exampleSentences - word.danish,
            contexts = it.contexts - word.danish,
        )
    }

    /** Keeps the sentence of a text [word] was added from, so its card can ask for it in that sentence. */
    fun saveContext(word: Word, sentence: String) = update { it.copy(contexts = it.contexts + (word.danish to sentence)) }

    private val topicGuess = TopicGuess({ content.topics }, { activeWords })

    /** The names of the built-in word topics a new word can go to. */
    fun wordTopics(): List<String> = content.topics.map { it.name }

    /** The topic a new word most likely belongs to, or «Мої слова» when none fits clearly. */
    /**
     * Adds a reading topic's key word to the dictionary to learn with cards and review, a noun with its article
     * and a verb with "at", into the word topic it fits (or, if that is not a topic of the app, the topic guessed
     * from the word, else "Мої слова"). False when it is in the dictionary already.
     */
    fun addKeyWord(w: KeyWord, level: Int = 0): Boolean {
        val kind = CustomWordFactory.detectKind(w.danish) ?: WordKind.OTHER
        val home = w.topic.takeIf { t -> content.topics.any { it.name == t } } ?: suggestTopic(w.danish, w.ukrainian)
        val made = CustomWordFactory.create(w.danish, w.ukrainian, kind, home) as NewWordResult.Ok
        return addCustomWord(made.word, level) is AddWordResult.Added
    }

    /** Adds every key word of a reading topic (of [level]), each into its own topic; returns how many were new. */
    fun addTopicWords(words: List<KeyWord>, level: Int = 0): Int = words.count { addKeyWord(it, level) }

    /** The learner's own words whose level is not known yet, at most [MAX_LEVEL_CHECK] at a time. */
    fun wordsWithoutLevel(): List<Word> = current.customWords.filterNot { it.hasLevel }.take(MAX_LEVEL_CHECK)

    /** Levels for the learner's own words, by Danish form; anything not 1–3 is left out. */
    fun setLevels(levels: Map<String, Int>) = update { p ->
        p.copy(customWords = p.customWords.map { w -> levels[w.danish]?.takeIf { it in 1..Level.entries.size }?.let { w.copy(level = it) } ?: w })
    }

    /** The dictionary's word for a key word ("en nøgle" finds "nøgle"), or null when it is not there yet. */
    fun dictionaryWord(w: KeyWord): Word? {
        val bare = w.danish.trim().replace(Regex("^(en|et) ", RegexOption.IGNORE_CASE), "")
        return allWords.firstOrNull { it.danish.equals(bare, ignoreCase = true) }
    }

    /** True when every key word of a reading topic is already in the dictionary. */
    fun hasWords(words: List<KeyWord>): Boolean = words.all { dictionaryWord(it) != null }

    fun suggestTopic(danish: String, ukrainian: String): String = topicGuess.guess(danish, ukrainian) ?: MY_WORDS

    /** Deletes a word from the learner's lists: their own word for good, a built-in one until restored. */
    fun deleteWord(word: Word) = if (word.isCustom) deleteCustomWord(word) else update { it.copy(removedWords = it.removedWords + word.danish) }

    /** Brings back every deleted built-in word. */
    fun restoreWords() = update { it.copy(removedWords = emptySet()) }

    // ---------- learning actions ----------

    /** Records an answer about a word: moves it through the boxes and counts a daily action. */
    /**
     * One answer about a word: moves its card a level up or back to the start. For «Слова» in «Мої навички»
     * see [WordsSkill]: by default only words seen before count, so meeting a new word is not a mistake.
     */
    fun grade(word: Word, correct: Boolean, skill: WordsSkill = WordsSkill.IF_SEEN) = grade(word, if (correct) Recall.GOOD else Recall.WRONG, skill)

    /** Where [word] stands: its level, the day the next level can come (null: never answered) and whether today already counted. */
    fun levelPlan(word: Word): LevelPlan {
        val today = clock.today()
        val card = current.cards[word.danish] ?: return LevelPlan(0, null, false, today)
        val days = maxOf(0L, (card.dueAt - clock.nowMillis() + FixedClock.DAY_MILLIS - 1) / FixedClock.DAY_MILLIS)
        return LevelPlan(card.box, today.plusDays(days), card.stepDay == today.toEpochDay(), today)
    }

    /** In how many days [word] comes back if answered with [recall] now (0: still today). */
    fun daysUntilNext(word: Word, recall: Recall): Int {
        val now = clock.nowMillis()
        val card = srs.grade(current.cards[word.danish], recall, now, clock.today().toEpochDay())
        return ((card.dueAt - now + FixedClock.DAY_MILLIS - 1) / FixedClock.DAY_MILLIS).toInt()
    }

    /** One answer about a word with how easily it came (see [SpacedRepetition]). */
    fun grade(word: Word, recall: Recall, skill: WordsSkill = WordsSkill.IF_SEEN) {
        val seen = word.danish in progress.value.cards
        val correct = recall != Recall.WRONG
        update { p ->
            val mistakes = if (correct) p.mistakes else p.mistakes + (word.danish to (p.mistakes[word.danish] ?: 0) + 1)
            val card = srs.grade(p.cards[word.danish], recall, clock.nowMillis(), clock.today().toEpochDay())
            p.copy(cards = p.cards + (word.danish to card), mistakes = mistakes)
        }
        if (skill == WordsSkill.ALWAYS || (skill == WordsSkill.IF_SEEN && seen)) recordSkill(Skill.WORDS, correct)
        markReviewed(word)
        recordAction()
    }

    /** Saves a tutor chat (a new one when [id] is null) and returns its id, to keep saving it as it goes on. */
    fun saveChat(id: Long?, messages: List<ChatMessage>): Long {
        val chat = SavedChat(id ?: clock.nowMillis(), messages)
        update { it.copy(chats = TutorChats.save(it.chats, chat)) }
        return chat.id
    }

    fun deleteChat(id: Long) = update { it.copy(chats = TutorChats.delete(it.chats, id)) }

    /** One answer towards «Мої навички». */
    fun recordSkill(skill: Skill, correct: Boolean) = update { p ->
        p.copy(skillLog = p.skillLog + (skill.name to Skills.add(p.skillLog[skill.name].orEmpty(), correct)))
    }

    /** A whole sheet at once, such as a text's questions: [right] of [total]. */
    fun recordSkill(skill: Skill, right: Int, total: Int) = repeat(total) { recordSkill(skill, it < right) }

    /** Counts one learning action for today's goal; optionally ticks a daily task (which may complete the day). */
    fun recordAction(task: DailyTask? = null) {
        val free = nothingToReview()
        update { p ->
            val today = clock.today().toString()
            val log = p.todayLog(today)
            val history = (p.history + (today to (p.history[today] ?: 0) + 1)).toSortedMap().entries.toList()
                .takeLast(Progress.HISTORY_DAYS).associate { it.key to it.value }
            p.copy(day = log.copy(actions = log.actions + 1, done = log.done + listOfNotNull(task)), history = history).counted(today, free)
        }
    }

    /** Ticks a daily task without counting an extra action. */
    fun markDone(task: DailyTask) {
        val free = nothingToReview()
        update { p ->
            val today = clock.today().toString()
            val log = p.todayLog(today)
            p.copy(day = log.copy(done = log.done + task)).counted(today, free)
        }
    }

    /** Today's tasks still to do for the streak; the review counts as done when there is nothing to review. */
    fun tasksLeft(): List<DailyTask> {
        val done = todayLog().done
        return DailyTask.entries.filter { it !in done && !(it == DailyTask.REVIEW && nothingToReview()) }
    }

    /** True once every task of "Сьогодні" is done today: the daily goal, and the day counts for the streak. */
    fun dayComplete(): Boolean = tasksLeft().isEmpty()

    private fun nothingToReview(): Boolean = reviewLeft().isEmpty()

    /** All of today's tasks done: the daily goal is reached and the day joins the streak. */
    private fun Progress.counted(today: String, nothingToReview: Boolean): Progress {
        val needed = DailyTask.entries.filter { !(it == DailyTask.REVIEW && nothingToReview) }
        if (!todayLog(today).done.containsAll(needed)) return this
        val days = (goalDays + today).sorted().takeLast(Progress.HISTORY_DAYS).toSet()
        return withStreak(today).copy(goalDays = days)
    }

    fun recordQuizAnswer(correct: Boolean) {
        update { it.copy(quizTotal = it.quizTotal + 1, quizCorrect = it.quizCorrect + if (correct) 1 else 0) }
    }

    fun saveReadingScore(textIndex: Int, score: Int) {
        update { it.copy(readingScores = it.readingScores + (textIndex to score)) }
        recordSkill(Skill.READING, score, content.reading[textIndex].questions.size)
        recordAction(DailyTask.READING)
    }

    // ---------- my mistakes ----------

    /** Keeps a wrongly answered question to come back tomorrow (again from the start if it was already kept). */
    fun recordMistake(question: Question) = update { p ->
        val key = ExerciseSession.promptOf(question)
        val entry = MistakeEntry(question.forReview(), step = 0, due = clock.nowMillis() + DAY_MILLIS)
        p.copy(mistakeLog = (p.mistakeLog.filterNot { ExerciseSession.promptOf(it.question) == key } + entry).takeLast(MAX_MISTAKES))
    }

    /** Whole days until [entry] comes back; 0 when it is due. */
    fun daysUntil(entry: MistakeEntry): Long = ((entry.due - clock.nowMillis() + DAY_MILLIS - 1) / DAY_MILLIS).coerceAtLeast(0)

    /** Mistakes whose day has come, oldest first. */
    fun dueMistakes(): List<MistakeEntry> = current.mistakeLog.filter { it.due <= clock.nowMillis() }.sortedBy { it.due }

    /**
     * A kept mistake answered again: right moves it on to come back after 3 and then 7 days and after the
     * third right answer it is gone; wrong starts it again from 1 day.
     */
    fun reviewMistake(question: Question, correct: Boolean) = update { p ->
        val key = ExerciseSession.promptOf(question)
        val entry = p.mistakeLog.firstOrNull { ExerciseSession.promptOf(it.question) == key } ?: return@update p
        val rest = p.mistakeLog - entry
        val step = if (correct) entry.step + 1 else 0
        if (step >= REVIEW_DAYS.size) {
            p.copy(mistakeLog = rest, mistakesFixed = p.mistakesFixed + 1)
        } else {
            p.copy(mistakeLog = rest + entry.copy(step = step, due = clock.nowMillis() + REVIEW_DAYS[step] * DAY_MILLIS))
        }
    }

    // ---------- today ----------

    /** Today's date by the app's clock. */
    fun today(): LocalDate = clock.today()

    fun todayLog(): DayLog = current.todayLog(clock.today().toString())

    fun dueWords(): List<Word> {
        val now = clock.nowMillis()
        return activeWords.filter { w -> current.cards[w.danish]?.let { srs.isDue(it, now) } ?: false }
    }

    // ---------- level and goal ----------

    val level: Level get() = current.settings.level

    /** Topics for the learner's goal, in the goal's order (empty without a goal). */
    val recommendedTopics: List<Topic>
        get() = current.settings.goal?.topics.orEmpty().mapNotNull { name -> topics.firstOrNull { it.name == name } }

    fun completeOnboarding(goal: LearningGoal, level: Level) =
        update { it.copy(settings = it.settings.copy(goal = goal, level = level, onboarded = true), plan = null) }

    /** A new level or goal picks today's new words again. */
    fun setLevel(level: Level) = update { it.copy(settings = it.settings.copy(level = level), plan = null) }

    fun setGoal(goal: LearningGoal) = update { it.copy(settings = it.settings.copy(goal = goal), plan = null) }

    /**
     * Today's plan, made once a day: up to the learner's number of new words a day (topics of the learner's goal first,
     * then the usual topic order) and the words due today, the longest waiting first, at most [MAX_REVIEW].
     */
    private fun todaysPlan(): DailyPlan {
        val today = clock.today().toString()
        current.plan?.takeIf { it.date == today }?.let { return it }
        val unseen = unseenWords()
        // Due now or later today (a word answered yesterday evening is due this evening), the longest waiting first.
        val soon = clock.nowMillis() + FixedClock.DAY_MILLIS / 2
        val due = activeWords.mapNotNull { w -> current.cards[w.danish]?.takeIf { it.dueAt <= soon }?.let { w to it.dueAt } }
            .sortedBy { it.second }.take(MAX_REVIEW).map { it.first }
        return DailyPlan(today, unseen.take(current.settings.newWordsPerDay).map { it.danish }, due.map { it.danish }, rule = pickRule())
            .also { p -> update { it.copy(plan = p) } }
    }

    /** Words never answered, in the order new words come in. */
    private fun unseenWords(): List<Word> =
        (recommendedTopics + topics).map { it.name }.distinct().flatMap { t -> wordsIn(t) }.filter { it.danish !in current.cards }.sortedBy { byLevel(it) }

    /**
     * The order new words come in: the learner's own words and their level first, then easier levels (closest first),
     * then harder ones. The sort is stable, so the topic order stays within each step.
     */
    private fun byLevel(w: Word): Int {
        val diff = w.level - level.number
        return when {
            w.isCustom || diff == 0 -> 0
            diff < 0 -> -diff
            else -> HARDER + diff
        }
    }

    /**
     * How many new words a day: today's plan follows at once, keeping the words already in it (fewer: the first
     * [count]; more: the next unseen ones after them).
     */
    fun setNewWordsPerDay(count: Int) {
        val plan = todaysPlan()
        updateSettings { it.copy(newWordsPerDay = count) }
        val more = unseenWords().map { it.danish }.filter { it !in plan.newWords }
        update { it.copy(plan = plan.copy(newWords = (plan.newWords + more).take(count))) }
    }

    /** Today's new words not seen yet, fixed for the whole day. */
    fun newWordsToday(): List<Word> =
        todaysPlan().newWords.mapNotNull { findWord(it) }.filter { it.danish !in current.cards && it.danish !in current.removedWords }

    /**
     * Today's review: the same list all day, due words first, then the new ones. Leaving half-way and
     * coming back goes on where the learner stopped instead of starting again with other words.
     */
    fun todaysReview(): List<Word> {
        val plan = todaysPlan()
        return (plan.review + plan.newWords).distinct().mapNotNull { findWord(it) }.filter { it.danish !in current.removedWords }
    }

    /** Words of today's review not answered yet, in order. */
    fun reviewLeft(): List<Word> {
        val answered = todaysPlan().reviewed.toSet()
        return todaysReview().filter { it.danish !in answered }
    }

    /** What is left of today's review: words to repeat and new words. */
    fun reviewCounts(): Pair<Int, Int> = reviewLeft().partition { it.danish in current.cards }.let { (due, fresh) -> due.size to fresh.size }

    /** A word of today's review was answered, in the review or anywhere else today: it is not asked again today. */
    private fun markReviewed(word: Word) {
        val plan = todaysPlan()
        val planned = word.danish in plan.review || word.danish in plan.newWords
        if (planned && word.danish !in plan.reviewed) update { it.copy(plan = plan.copy(reviewed = plan.reviewed + word.danish)) }
    }

    /** Index (section, rule) of today's grammar rule, one of the learner's level or easier; changes every day. */
    fun ruleOfDay(): Pair<Int, Int> = todaysPlan().rule?.let { content.findRule(it) } ?: newRule()

    /**
     * Today's rule: one due again (the one with the most recent mistakes first), so a rule comes back after
     * 1, 3, 7 and 21 days like a word; otherwise a rule not started yet, a different one each day.
     */
    private fun pickRule(): String {
        val soon = clock.nowMillis() + FixedClock.DAY_MILLIS / 2
        val due = current.rules.filter { (k, c) -> c.dueAt <= soon && content.findRule(k) != null }.keys
            .sortedByDescending { k -> current.ruleLog[k].orEmpty().count { it == '0' } }
        return due.firstOrNull() ?: newRule().let { (s, r) -> content.ruleKey(s, r) }
    }

    /** A rule of the learner's level not started yet (any rule once all are), a different one each day. */
    private fun newRule(): Pair<Int, Int> {
        val all = content.grammar.flatMapIndexed { s, section -> section.rules.indices.map { s to it } }
        val fit = all.filter { (s, r) -> content.grammar[s].rules[r].level <= level.number }.ifEmpty { all }
        val fresh = fit.filter { (s, r) -> content.ruleKey(s, r) !in current.rules }.ifEmpty { fit }
        return fresh[Math.floorMod(clock.today().toEpochDay(), fresh.size.toLong()).toInt()]
    }

    // ---------- rules ----------

    /** One answer about rule [key]: kept for weak spots; the rule's level moves like a word's, one level a day when due. */
    fun recordRule(key: String, correct: Boolean) = update { p ->
        val card = srs.grade(p.rules[key], if (correct) Recall.GOOD else Recall.WRONG, clock.nowMillis(), clock.today().toEpochDay())
        p.copy(rules = p.rules + (key to card), ruleLog = p.ruleLog + (key to Skills.add(p.ruleLog[key].orEmpty(), correct)))
    }

    /** The level of a rule, 0 to [WordLevels.MAX]. */
    fun ruleLevel(section: Int, rule: Int): Int = current.rules[content.ruleKey(section, rule)]?.box ?: 0

    /** Rules answered at least [MIN_RULE_ANSWERS] times with under [WEAK_PERCENT]% right lately, the weakest first. */
    fun weakRules(): List<WeakRule> = current.ruleLog.mapNotNull { (key, log) ->
        val (s, r) = content.findRule(key) ?: return@mapNotNull null
        val percent = log.count { it == '1' } * PERCENT / log.length
        WeakRule(s, r, percent).takeIf { log.length >= MIN_RULE_ANSWERS && percent < WEAK_PERCENT }
    }.sortedBy { it.percent }.take(MAX_WEAK_RULES)

    /** Today's text: one at the learner's level, a different one each day (any level if none fits). */
    fun textOfDay(): Int {
        val mine = content.reading.indices.filter { content.reading[it].level == level.number }.ifEmpty { content.reading.indices.toList() }
        return mine[Math.floorMod(clock.today().toEpochDay(), mine.size.toLong()).toInt()]
    }

    // ---------- settings & caches ----------

    fun updateSettings(change: (Settings) -> Settings) = update { it.copy(settings = change(it.settings)) }

    fun cacheDetails(word: Word, details: WordDetails) = update { it.copy(wordDetails = it.wordDetails + (word.danish to details)) }

    fun cacheExample(word: Word, example: Example) = update { it.copy(exampleSentences = it.exampleSentences + (word.danish to example)) }

    fun clearAiCache() = update { it.copy(wordDetails = emptyMap(), exampleSentences = emptyMap()) }

    /** Forgets learning progress but keeps settings, the learner's own words and AI caches. */
    /** All progress as text, for a backup file (to move to another phone or keep safe). */
    fun backup(): String = ProgressCodec.encode(current)

    /** Replaces progress with a backup made by [backup]; false (and nothing changed) if [text] is not one. */
    fun restore(text: String): Boolean {
        val saved = ProgressCodec.decodeBackup(text) ?: return false
        update { saved.copy(settings = saved.settings.copy(onboarded = true)) }
        return true
    }

    fun resetProgress() = update {
        Progress(customWords = it.customWords, removedWords = it.removedWords, wordDetails = it.wordDetails, exampleSentences = it.exampleSentences, settings = it.settings)
    }

    private fun update(change: (Progress) -> Progress) {
        val next = change(state.value)
        state.value = next
        store.save(ProgressCodec.encode(next))
    }

    private fun Progress.todayLog(today: String): DayLog = day?.takeIf { it.date == today } ?: DayLog(today)

    /**
     * The day all tasks are done: the streak grows if yesterday was done too, or if freezes cover the days
     * missed in between. Every 7 days in a row earn a freeze (at most [MAX_FREEZES]).
     */
    private fun Progress.withStreak(today: String): Progress {
        if (lastActiveDate == today) return this
        val missed = missedDays()
        val saved = missed != null && missed in 1..freezes
        val next = if (missed == 0L || saved) streak + 1 else 1
        val used = if (saved) missed!!.toInt() else 0
        val earned = if (next % FREEZE_EVERY == 0) 1 else 0
        return copy(
            streak = next,
            bestStreak = maxOf(bestStreak, next),
            lastActiveDate = today,
            freezes = minOf(MAX_FREEZES, freezes - used + earned),
            freezeUsedOn = if (saved) today else freezeUsedOn,
        )
    }

    /** Whole days without practice between the last active day and today; null before the first one. */
    private fun Progress.missedDays(): Long? = lastActiveDate?.let { ChronoUnit.DAYS.between(LocalDate.parse(it), clock.today()) - 1 }

    /** The streak as it stands today: kept while today, yesterday or freezes still cover the gap, else 0. */
    fun currentStreak(): Int {
        val missed = current.missedDays() ?: return 0
        return if (missed <= current.freezes) current.streak else 0
    }

    /** Days missed that a freeze will cover if the learner practises today (0 when nothing is at risk). */
    fun daysToFreeze(): Int = current.missedDays()?.takeIf { it in 1..current.freezes }?.toInt() ?: 0

    /** True on the day a freeze saved the streak. */
    fun freezeSavedToday(): Boolean = current.freezeUsedOn == clock.today().toString()

    /** Keeps the best score of a reading part of the mock exam and counts the work for today. */
    fun saveExamScore(part: String, score: Int) {
        update { it.copy(examBest = it.examBest + (part to maxOf(score, it.examBest[part] ?: 0))) }
        recordAction()
    }

    companion object {
        const val MY_WORDS = "Мої слова"
        const val MAX_LEVEL_CHECK = 40
        const val MY_WORDS_ICON = "⭐"
        const val NEW_WORDS_PER_DAY = 10
        /** The numbers of new words a day the learner can pick in Settings. */
        val NEW_WORDS_CHOICES = listOf(5, 10, 15, 20)
        /** At most this many due words in one day's review; the rest wait for the next days. */
        const val MAX_REVIEW = 30
        const val MIN_RULE_ANSWERS = 3
        const val WEAK_PERCENT = 80
        const val MAX_WEAK_RULES = 3
        private const val PERCENT = 100
        private const val HARDER = 10
        /** A virtual topic: the learner's hard words (see [hardWords]). */
        const val HARD_WORDS = "Важкі слова"
        const val WEEK = 7
        /** Jumps through the list, so consecutive days show words from different topics. */
        private const val WORD_OF_DAY_STEP = 37L
        /** The group of little words, never a word of the day. */
        const val LITTLE_WORDS = "Службові слова"
        const val DAY_MILLIS = 86_400_000L
        /** After how many days a kept mistake comes back: first, after one right answer, after two. */
        val REVIEW_DAYS = listOf(1L, 3L, 7L)
        /** The oldest mistakes are dropped beyond this many. */
        const val MAX_MISTAKES = 200
        /** A streak freeze is earned for every this many days in a row. */
        const val FREEZE_EVERY = 7
        const val MAX_FREEZES = 2
    }
}
