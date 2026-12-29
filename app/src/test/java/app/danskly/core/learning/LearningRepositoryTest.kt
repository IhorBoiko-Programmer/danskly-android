package app.danskly.core.learning

import app.danskly.core.TestContent
import app.danskly.core.model.Article
import app.danskly.core.model.CardState
import app.danskly.core.model.DailyPlan
import app.danskly.core.model.DailyTask
import app.danskly.core.model.Example
import app.danskly.core.model.KeyWord
import app.danskly.core.model.LabeledExample
import app.danskly.core.model.LearningGoal
import app.danskly.core.model.Level
import app.danskly.core.model.Progress
import app.danskly.core.model.Word
import app.danskly.core.model.WordDetails
import app.danskly.core.progress.InMemoryProgressStore
import app.danskly.core.progress.ProgressCodec
import app.danskly.core.time.FixedClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LearningRepositoryTest {

    private val day = FixedClock.DAY_MILLIS
    private val clock = FixedClock(20_000 * day)
    private val store = InMemoryProgressStore()
    private val repo = LearningRepository(TestContent.content, store, clock)
    private val bog get() = repo.findWord("bog")!!

    @Test
    fun gradingMovesWordsThroughBoxesAndSaves() {
        val today = clock.today().toEpochDay()
        repo.grade(bog, correct = true)
        assertEquals(CardState(1, clock.millis + day, today), repo.progress.value.cards["bog"])
        // Answering again the same day doesn't move the level: it climbs only when due.
        repo.grade(bog, correct = true)
        assertEquals(1, repo.progress.value.boxOf(bog))
        clock.advanceDays(1)
        repo.grade(bog, Recall.GOOD)
        clock.advanceDays(3)
        repo.grade(bog, Recall.EASY)
        assertTrue(repo.progress.value.isKnown(bog))
        assertEquals(clock.millis + 14 * day, repo.progress.value.cards.getValue("bog").dueAt)
        // A mistake takes one level, and right the same day doesn't give it back.
        repo.grade(bog, correct = false)
        assertEquals(2, repo.progress.value.boxOf(bog))
        repo.grade(bog, Recall.GOOD)
        assertEquals(2, repo.progress.value.boxOf(bog))
        assertTrue(repo.dueWords().isEmpty())
        assertEquals(repo.progress.value, ProgressCodec.decode(store.load()))
    }

    @Test
    fun aWordsPlanSaysWhenItsNextLevelCanCome() {
        val today = clock.today()
        assertEquals(LevelPlan(0, null, false, today), repo.levelPlan(bog))
        assertEquals(listOf(0, 0, 1, 2), Recall.entries.map { repo.daysUntilNext(bog, it) })
        repo.grade(bog, true)
        assertEquals(LevelPlan(1, today.plusDays(1), true, today), repo.levelPlan(bog))
        // Not due yet: whatever the answer (but «Важко», again today), it comes back when it was due.
        assertEquals(listOf(0, 0, 1, 1), Recall.entries.map { repo.daysUntilNext(bog, it) })
        clock.advanceDays(1)
        assertEquals(LevelPlan(1, today.plusDays(1), true, today.plusDays(1)).copy(countedToday = false), repo.levelPlan(bog))
        assertEquals(listOf(0, 0, 3, 6), Recall.entries.map { repo.daysUntilNext(bog, it) })
    }

    @Test
    fun theNumberOfNewWordsADayCanBeChangedAndTodaysPlanFollows() {
        val first = repo.newWordsToday()
        assertEquals(10, first.size)
        repo.setNewWordsPerDay(5)
        assertEquals(first.take(5), repo.newWordsToday())
        repo.grade(first[0], true)
        repo.setNewWordsPerDay(20)
        // The words already in today's plan stay first; more come after them.
        assertEquals(first.drop(1), repo.newWordsToday().take(9))
        assertEquals(19, repo.newWordsToday().size)
        assertEquals(20, LearningRepository(TestContent.content, store, clock).progress.value.settings.newWordsPerDay)
        // The next day's plan has 20 new words.
        clock.advanceDays(1)
        assertEquals(20, repo.newWordsToday().size)
    }

    @Test
    fun dueWordsAreThoseWhoseTimeHasCome() {
        repo.grade(bog, true)
        assertTrue(repo.dueWords().isEmpty())
        clock.advanceDays(1)
        assertEquals(listOf(bog), repo.dueWords())
    }

    @Test
    fun streakGrowsOnConsecutiveDaysAndResetsAfterAGap() {
        // Practice alone does not count: the day joins the streak once all of today's tasks are done.
        repo.recordAction()
        repo.recordAction()
        assertEquals(0, repo.progress.value.streak)
        assertEquals(2, repo.todayLog().actions)
        assertEquals(DailyTask.entries, repo.tasksLeft())
        repo.recordAction(DailyTask.RULE)
        repo.markDone(DailyTask.EXERCISE)
        repo.markDone(DailyTask.READING)
        assertEquals(listOf(DailyTask.REVIEW), repo.tasksLeft())
        assertFalse(repo.dayComplete())
        assertEquals(0, repo.progress.value.streak)
        repo.markDone(DailyTask.REVIEW)
        assertTrue(repo.dayComplete())
        assertEquals(1, repo.progress.value.streak)
        // Doing more the same day does not count twice.
        repo.recordAction(DailyTask.RULE)
        assertEquals(1, repo.progress.value.streak)
        clock.advanceDays(1)
        repo.recordAction()
        assertEquals(1, repo.todayLog().actions)
        repo.finishDay()
        assertEquals(2, repo.progress.value.streak)
        clock.advanceDays(3)
        repo.finishDay()
        assertEquals(1, repo.progress.value.streak)
    }

    @Test
    fun withNothingToReviewTheReviewCountsAsDone() {
        repo.newWordsToday().forEach { repo.grade(it, true) }
        assertEquals(listOf(DailyTask.RULE, DailyTask.EXERCISE, DailyTask.READING), repo.tasksLeft())
        repo.markDone(DailyTask.RULE)
        repo.markDone(DailyTask.EXERCISE)
        repo.recordAction(DailyTask.READING)
        assertTrue(repo.dayComplete())
        assertEquals(1, repo.progress.value.streak)
    }

    @Test
    fun markDoneTicksWithoutCounting() {
        repo.markDone(DailyTask.EXERCISE)
        assertEquals(0, repo.todayLog().actions)
        assertEquals(setOf(DailyTask.EXERCISE), repo.todayLog().done)
    }

    @Test
    fun newWordsAreStableForTheDayAndSkipSeenWords() {
        val first = repo.newWordsToday()
        assertEquals(10, first.size)
        assertTrue(first.all { it.level == Level.INTERMEDIATE.number })
        repo.grade(first.first(), true)
        assertEquals(first.drop(1), repo.newWordsToday())
        clock.advanceDays(1)
        assertNotEquals(first.drop(1), repo.newWordsToday())
    }

    @Test
    fun ruleAndTextOfDayChangeDaily() {
        val rule = repo.ruleOfDay()
        val text = repo.textOfDay()
        clock.advanceDays(1)
        assertNotEquals(rule, repo.ruleOfDay())
        assertNotEquals(text, repo.textOfDay())
        assertTrue(repo.textOfDay() in TestContent.content.reading.indices)
    }

    @Test
    fun rulesGetLevelsAndComeBackAsTheRuleOfTheDayWhenDue() {
        val content = TestContent.content
        val (s, r) = repo.ruleOfDay()
        val key = content.grammar[s].keyOf(content.grammar[s].rules[r])
        // Practised today: one level, and today's rule stays the same all day.
        repeat(3) { repo.recordRule(key, true) }
        assertEquals(1, repo.ruleLevel(s, r))
        assertEquals(s to r, repo.ruleOfDay())
        // Tomorrow it is due again, so it is the rule of the day once more.
        clock.advanceDays(1)
        assertEquals(s to r, repo.ruleOfDay())
        repo.recordRule(key, true)
        assertEquals(2, repo.ruleLevel(s, r))
        // The next day a new rule, not one started already.
        clock.advanceDays(1)
        assertNotEquals(s to r, repo.ruleOfDay())
        // A mistake takes a level, and the rule comes back the next day.
        repo.recordRule(key, false)
        assertEquals(1, repo.ruleLevel(s, r))
        clock.advanceDays(1)
        assertEquals(s to r, repo.ruleOfDay())
        // A plan saved before rules were planned, or naming a rule no longer there, still has a rule.
        val today = clock.today().toString()
        repo.restore(ProgressCodec.encode(repo.progress.value.copy(plan = DailyPlan(today, emptyList(), rule = "Немає › Такого"))))
        assertTrue(repo.ruleOfDay().first in content.grammar.indices)
    }

    @Test
    fun rulesThatOftenGoWrongAreWeakSpots() {
        val content = TestContent.content
        val keys = content.grammar[0].rules.take(4).map { content.grammar[0].keyOf(it) }
        assertEquals(emptyList<WeakRule>(), repo.weakRules())
        // Two answers are too few to say; three with one right is weak; all right is not.
        repeat(2) { repo.recordRule(keys[0], false) }
        assertEquals(emptyList<WeakRule>(), repo.weakRules())
        repo.recordRule(keys[0], true)
        listOf(true, true, false).forEach { repo.recordRule(keys[1], it) }
        repeat(3) { repo.recordRule(keys[2], true) }
        repeat(3) { repo.recordRule(keys[3], false) }
        assertEquals(listOf(WeakRule(0, 3, 0), WeakRule(0, 0, 33), WeakRule(0, 1, 66)), repo.weakRules())
        // A rule no longer in the content is left out.
        repo.restore(ProgressCodec.encode(repo.progress.value.copy(ruleLog = mapOf("Немає › Такого" to "000"))))
        assertEquals(emptyList<WeakRule>(), repo.weakRules())
    }

    @Test
    fun ruleOfDayIsOfTheLearnersLevelOrEasier() {
        val grammar = TestContent.content.grammar
        repo.setLevel(Level.BEGINNER)
        repeat(40) {
            val (s, r) = repo.ruleOfDay()
            assertEquals(1, grammar[s].rules[r].level)
            clock.advanceDays(1)
        }
        repo.setLevel(Level.ADVANCED)
        val seen = (1..400).map { clock.advanceDays(1); repo.ruleOfDay().let { (s, r) -> grammar[s].rules[r].level } }.toSet()
        assertEquals(setOf(1, 2, 3), seen)
    }

    @Test
    fun ownWordsListTheirMeaningsWithCommas() {
        repo.addCustomWord(Word("synke", "тонути; ковтати", LearningRepository.MY_WORDS))
        assertEquals("тонути, ковтати", repo.progress.value.customWords.single().ukrainian)
        // A word saved before, with a semicolon, comes back with a comma.
        store.save(store.load()!!.replace("тонути, ковтати", "тонути; ковтати"))
        assertEquals("тонути, ковтати", LearningRepository(TestContent.content, store, clock).progress.value.customWords.single().ukrainian)
    }

    @Test
    fun customWordsAppearInMyWordsTopicFirst() {
        val word = Word("skraldespand", "смітник", LearningRepository.MY_WORDS, Article.EN)
        val result = repo.addCustomWord(word)
        assertTrue(result is AddWordResult.Added)
        assertEquals(LearningRepository.MY_WORDS, repo.topics.first().name)
        assertEquals("⭐", repo.topics.first().icon)
        assertEquals(listOf(word.copy(isCustom = true, level = 0)), repo.wordsIn(LearningRepository.MY_WORDS))
        assertEquals(repo.words.size, repo.wordsIn(null).size)
        repo.addCustomWord(Word("x-ord", "x", "Власна тема"))
        assertEquals("•", repo.topics.first { it.name == "Власна тема" }.icon)
        repo.addCustomWord(Word("y-ord", "y", "Подорожі"))
        assertEquals(1, repo.topics.count { it.name == "Подорожі" })
    }

    @Test
    fun topicsSplitIntoTopListAndGroups() {
        assertEquals(emptyList<String>(), repo.topTopics.map { it.name })
        assertEquals(listOf("Корисні вирази", "Люди й спілкування"), repo.topicGroups.take(2).map { it.name })
        assertEquals(listOf("Щоденні дії", "Мова й думки", "Рух і дозвілля", "Справи й рішення", "Життя й почуття", "Сталі вирази"),
            repo.topicGroups.first { it.name == "Дієслова" }.topics.map { it.name })
        repo.addCustomWord(Word("skraldespand", "смітник", LearningRepository.MY_WORDS, Article.EN))
        assertEquals(listOf(LearningRepository.MY_WORDS), repo.topTopics.map { it.name })
        assertEquals(repo.topics.size, repo.topTopics.size + repo.topicGroups.sumOf { it.topics.size })
    }

    @Test
    fun everyLevelIsSeenTogetherEasierFirst() {
        assertEquals(Level.INTERMEDIATE, repo.level)
        repo.addCustomWord(Word("x-ord", "x", "Тема з одним словом", level = 3))
        for (level in Level.entries) {
            repo.setLevel(level)
            // All the words, of every level, whatever the learner's level; easier ones first.
            assertEquals(repo.activeWords.sortedBy { it.level }, repo.words)
            assertEquals(repo.words, repo.wordsIn(null))
            assertEquals(setOf(1, 2, 3), repo.wordsIn("Подорожі").map { it.level }.toSet())
            assertTrue(repo.words.any { it.danish == "x-ord" })
            assertTrue(repo.topics.all { t -> repo.wordsIn(t.name).isNotEmpty() })
        }
        assertEquals(TestContent.content.words.size + 1, repo.allWords.size)
        assertNotNull(repo.findWord("tog"))
    }

    @Test
    fun newWordsOfTheLearnersLevelComeFirstThenEasierThenHarder() {
        repo.setLevel(Level.INTERMEDIATE)
        assertTrue(repo.newWordsToday().all { it.level == 2 })
        clock.advanceDays(1)
        repo.setLevel(Level.ADVANCED)
        assertTrue(repo.newWordsToday().all { it.level == 3 })
        // When a level runs out, the nearest easier one follows, before anything harder.
        val g = LearningRepository(TestContent.content.copy(words = TestContent.content.words.filter { it.level != 2 }), app.danskly.core.progress.InMemoryProgressStore(), clock)
        g.setLevel(Level.INTERMEDIATE)
        assertEquals(1, g.newWordsToday().first().level)
    }

    @Test
    fun onboardingSetsGoalAndLevelAndRepicksToday() {
        assertFalse(repo.progress.value.settings.onboarded)
        assertTrue(repo.recommendedTopics.isEmpty())
        repo.newWordsToday()
        repo.completeOnboarding(LearningGoal.WORK, Level.BEGINNER)
        val s = repo.progress.value.settings
        assertTrue(s.onboarded)
        assertEquals(LearningGoal.WORK, s.goal)
        assertEquals(Level.BEGINNER, s.level)
        assertEquals(null, repo.progress.value.plan)
        assertEquals("Робота й навчання", repo.recommendedTopics.first().name)
        assertEquals(LearningGoal.WORK.topics.size, repo.recommendedTopics.size)
        repo.newWordsToday()
        repo.setLevel(Level.ADVANCED)
        assertEquals(null, repo.progress.value.plan)
        repo.newWordsToday()
        repo.setGoal(LearningGoal.TRAVEL)
        assertEquals(null, repo.progress.value.plan)
        assertEquals("Подорожі", repo.recommendedTopics.first().name)
    }

    @Test
    fun newWordsComeOnlyFromTheLearnersLevel() {
        for (level in Level.entries) {
            repo.setLevel(level)
            val words = repo.newWordsToday()
            assertEquals(10, words.size)
            assertTrue("${level.name}: ${words.map { it.level }}", words.all { it.level == level.number })
        }
    }

    @Test
    fun goalTopicsComeFirstForNewWords() {
        repo.completeOnboarding(LearningGoal.TRAVEL, Level.INTERMEDIATE)
        val first = repo.newWordsToday().first()
        assertTrue(first.topic in LearningGoal.TRAVEL.topics)
    }

    @Test
    fun duplicateWordsAreRejected() {
        val result = repo.addCustomWord(Word("Bog", "книга", LearningRepository.MY_WORDS))
        assertEquals(AddWordResult.Duplicate(bog), result)
    }

    @Test
    fun deletingACustomWordForgetsEverythingAboutIt() {
        val w = (repo.addCustomWord(Word("ord1", "слово", LearningRepository.MY_WORDS)) as AddWordResult.Added).word
        repo.grade(w, true)
        repo.cacheExample(w, Example("a", "b"))
        repo.cacheDetails(w, details())
        repo.deleteCustomWord(w)
        val p = repo.progress.value
        assertNull(repo.findWord("ord1"))
        assertFalse("ord1" in p.cards || "ord1" in p.wordDetails || "ord1" in p.exampleSentences)
    }

    @Test
    fun deletedBuiltInWordsLeaveEveryListUntilRestored() {
        repo.grade(bog, false)
        clock.advanceDays(10)
        assertTrue(bog in repo.dueWords() && bog in repo.hardWords())
        repo.deleteWord(bog)
        assertFalse(bog in repo.words || bog in repo.activeWords || bog in repo.dueWords() || bog in repo.hardWords())
        assertFalse(bog in repo.newWordsToday() || bog == repo.wordOfDay())
        assertNotNull(repo.findWord("bog"))
        repo.resetProgress()
        assertEquals(setOf("bog"), repo.progress.value.removedWords)
        repo.restoreWords()
        assertTrue(bog in repo.activeWords)
    }

    @Test
    fun deletedWordsLeaveTodaysNewWords() {
        val first = repo.newWordsToday().first()
        repo.deleteWord(first)
        assertFalse(first in repo.newWordsToday())
    }

    @Test
    fun addingADeletedWordAgainBringsItBack() {
        repo.deleteWord(bog)
        assertEquals(AddWordResult.Duplicate(bog), repo.addCustomWord(Word("bog", "книга", LearningRepository.MY_WORDS)))
        assertTrue(bog in repo.activeWords)
    }

    @Test
    fun deletingTheLearnersOwnWordRemovesItForGood() {
        val w = (repo.addCustomWord(Word("ord2", "слово", LearningRepository.MY_WORDS)) as AddWordResult.Added).word
        repo.deleteWord(w)
        assertNull(repo.findWord("ord2"))
        assertTrue(repo.progress.value.removedWords.isEmpty())
    }

    @Test
    fun quizAndReadingScoresAreKept() {
        repo.recordQuizAnswer(true)
        repo.recordQuizAnswer(false)
        repo.saveReadingScore(2, 3)
        val p = repo.progress.value
        assertEquals(1, p.quizCorrect)
        assertEquals(2, p.quizTotal)
        assertEquals(mapOf(2 to 3), p.readingScores)
        assertTrue(DailyTask.READING in repo.todayLog().done)
    }

    @Test
    fun settingsCachesAndReset() {
        repo.updateSettings { it.copy(voiceName = "Magnus", speechRate = 1.2f) }
        repo.cacheDetails(bog, details())
        repo.cacheExample(bog, Example("Jeg læser en bog.", "Я читаю книгу."))
        repo.grade(bog, true)
        repo.resetProgress()
        val p = repo.progress.value
        assertTrue(p.cards.isEmpty())
        assertEquals("Magnus", p.settings.voiceName)
        assertEquals(1, p.wordDetails.size)
        repo.clearAiCache()
        assertTrue(repo.progress.value.wordDetails.isEmpty() && repo.progress.value.exampleSentences.isEmpty())
    }

    @Test
    fun loadsPreviouslySavedProgress() {
        repo.grade(bog, true)
        val again = LearningRepository(TestContent.content, store, clock)
        assertEquals(1, again.progress.value.boxOf(bog))
    }

    private fun details() = WordDetails("іменник", "часто", listOf("a" to "b"), listOf(LabeledExample("l", "d", "u")), listOf(Example("p", "q")))

    @Test
    fun aTopicIsDoneWhenItsTestIsPassedUntilANewWordComes() {
        val topic = LearningRepository.MY_WORDS
        assertFalse(repo.isTopicDone(topic))
        repo.addCustomWord(app.danskly.core.model.Word("kuffertrem", "ремінь", topic))
        repo.passTopic(topic)
        // The test alone is not enough: the words must be learned too.
        assertTrue(repo.isTopicPassed(topic))
        assertFalse(repo.isTopicDone(topic))
        repo.learnTopic(topic)
        assertTrue(repo.isTopicDone(topic))
        assertFalse(repo.progress.value.hasPassed(topic, emptyList()))
        repo.addCustomWord(app.danskly.core.model.Word("paraply", "парасолька", topic))
        assertFalse(repo.isTopicDone(topic))
        assertEquals(
            mapOf(topic to setOf("kuffertrem")),
            app.danskly.core.progress.ProgressCodec.decode(app.danskly.core.progress.ProgressCodec.encode(repo.progress.value)).passedWords,
        )
    }

    @Test
    fun aPassedTopicStaysPassedWhenTheLevelChanges() {
        val topic = repo.topics.first { it.group.isNotEmpty() }.name
        repo.setLevel(Level.ADVANCED)
        repo.learnTopic(topic)
        assertTrue(repo.isTopicDone(topic))
        // The topic has the same words on every level now.
        repo.setLevel(Level.BEGINNER)
        assertTrue(repo.isTopicDone(topic))
    }

    @Test
    fun aTestPassedWhenTopicsShowedOneLevelStaysPassed() {
        val a1 = Word("tog", "потяг", "T", Article.ET, level = 1)
        val a2 = Word("rejse", "подорож", "T", Article.EN, level = 2)
        val a2new = Word("rute", "маршрут", "T", Article.EN, level = 2)
        val mine = Word("min", "моє", "T", isCustom = true, level = 2)
        val p = app.danskly.core.model.Progress(passedWords = mapOf("T" to setOf("rejse")))
        // Passed with the level-2 words: the level-1 words shown now do not take it away…
        assertTrue(p.hasPassed("T", listOf(a1, a2)))
        // …but a new word of the tested level, or one the learner added, opens it again.
        assertFalse(p.hasPassed("T", listOf(a1, a2, a2new)))
        assertFalse(p.hasPassed("T", listOf(a2, mine)))
        // A test with none of the topic's words does not count.
        assertFalse(p.hasPassed("T", listOf(a1)))
    }

    @Test
    fun topicsPassedBeforeWordListsWereKeptCountExactly() {
        val words = listOf(bog)
        assertTrue(app.danskly.core.model.Progress(passedTopics = mapOf("T" to 1)).hasPassed("T", words))
        assertFalse(app.danskly.core.model.Progress(passedTopics = mapOf("T" to 2)).hasPassed("T", words))
    }

    @Test
    fun blitzKeepsTheBestScore() {
        assertTrue(repo.saveBlitz(5))
        assertFalse(repo.saveBlitz(3))
        assertFalse(repo.saveBlitz(5))
        assertTrue(repo.saveBlitz(6))
        assertEquals(6, app.danskly.core.progress.ProgressCodec.decode(app.danskly.core.progress.ProgressCodec.encode(repo.progress.value)).blitzBest)
    }

    @Test
    fun backupMovesAllProgressToAnotherPhone() {
        repo.know(listOf(bog))
        repo.updateSettings { it.copy(reminderMinutes = 420, level = app.danskly.core.model.Level.ADVANCED) }
        val other = LearningRepository(TestContent.content, InMemoryProgressStore(), clock)
        assertTrue(other.restore(repo.backup()))
        assertTrue(other.progress.value.isKnown(bog))
        assertEquals(420, other.progress.value.settings.reminderMinutes)
        assertTrue(other.progress.value.settings.onboarded)
    }

    @Test
    fun somethingElseIsNotRestored() {
        repo.grade(bog, true)
        val before = repo.progress.value
        listOf("hello", "{}", """{"version":1}""", """{"cards":{}}""", "[1]").forEach { assertFalse(it, repo.restore(it)) }
        assertEquals(before, repo.progress.value)
    }

    @Test
    fun textOfTheDayIsAtTheLearnersLevel() {
        repeat(30) {
            assertEquals(repo.level.number, repo.content.reading[repo.textOfDay()].level)
            clock.advanceDays(1)
        }
        val onlyLevelTwo = TestContent.content.copy(reading = TestContent.content.reading.filter { it.level == 2 })
        val beginner = LearningRepository(onlyLevelTwo, InMemoryProgressStore(), clock)
        beginner.updateSettings { it.copy(level = app.danskly.core.model.Level.BEGINNER) }
        assertTrue(beginner.textOfDay() in onlyLevelTwo.reading.indices)
    }

    @Test
    fun todaysReviewIsOneListForTheWholeDay() {
        // 40 words learned yesterday: today 30 of them are due, the longest waiting first, plus 10 new words.
        repo.words.take(40).forEach { repo.grade(it, false) }
        clock.advanceDays(1)
        val list = repo.todaysReview()
        assertEquals(LearningRepository.MAX_REVIEW + LearningRepository.NEW_WORDS_PER_DAY, list.size)
        assertEquals(LearningRepository.MAX_REVIEW to LearningRepository.NEW_WORDS_PER_DAY, repo.reviewCounts())
        // Half-way through, leaving and coming back goes on with the same words, from the next one.
        list.take(12).forEachIndexed { i, w -> repo.grade(w, i % 2 == 0) }
        assertEquals(list, repo.todaysReview())
        assertEquals(list.drop(12), repo.reviewLeft())
        // A word answered «Не знаю» is due again at once, but it does not come back into today's list.
        assertTrue(list[1] in repo.dueWords())
        assertFalse(list[1] in repo.reviewLeft())
        // Practising a word elsewhere today counts too.
        repo.grade(list[20], true)
        assertFalse(list[20] in repo.reviewLeft())
        assertTrue(DailyTask.REVIEW in repo.tasksLeft())
        repo.reviewLeft().forEach { repo.grade(it, true) }
        assertTrue(repo.reviewLeft().isEmpty())
        assertFalse(DailyTask.REVIEW in repo.tasksLeft())
        // The next day brings a new list.
        clock.advanceDays(1)
        assertNotEquals(list, repo.todaysReview())
    }

    @Test
    fun eachKeyWordGoesIntoItsOwnTopicWithItsArticle() {
        val words = listOf(
            KeyWord("et pres", "тиск", "Почуття й характер"),
            KeyWord("en ladestander", "зарядна станція", "Транспорт"),
            KeyWord("at lade op", "заряджати", "Техніка й інтернет"),
            KeyWord("en bog", "книга", "Освіта"),
        )
        assertFalse(repo.hasWords(words))
        assertEquals("bog", repo.dictionaryWord(words[3])?.danish)
        assertEquals(null, repo.dictionaryWord(words[1]))
        assertTrue(repo.addKeyWord(words[1]))
        assertFalse(repo.addKeyWord(words[1]))
        assertEquals(2, repo.addTopicWords(words))
        val mine = repo.progress.value.customWords.associateBy { it.danish }
        assertEquals(Article.ET, mine.getValue("pres").article)
        assertEquals("Почуття й характер", mine.getValue("pres").topic)
        assertEquals(Article.EN, mine.getValue("ladestander").article)
        assertEquals("Транспорт", mine.getValue("ladestander").topic)
        assertEquals(null, mine.getValue("at lade op").article)
        assertTrue(repo.wordsIn("Транспорт").any { it.danish == "ladestander" })
        assertTrue(repo.hasWords(words))
        assertEquals(0, repo.addTopicWords(words))
    }

    @Test
    fun ownWordsGetTheirLevelFromTheTextOrLater() {
        assertTrue(repo.addKeyWord(KeyWord("en ladeboks", "зарядний пристрій", "Транспорт"), level = 3))
        repo.addCustomWord(Word("skraldespand", "смітник", LearningRepository.MY_WORDS, Article.EN))
        val (fromText, typed) = repo.progress.value.customWords
        assertEquals(3, fromText.level)
        assertTrue(fromText.hasLevel)
        assertFalse(typed.hasLevel)
        assertEquals(listOf(typed), repo.wordsWithoutLevel())
        repo.setLevels(mapOf("skraldespand" to 9))
        assertEquals(listOf(typed), repo.wordsWithoutLevel())
        repo.setLevels(mapOf("skraldespand" to 1, "nope" to 2))
        assertTrue(repo.wordsWithoutLevel().isEmpty())
        // Kept after a restart, and an unknown level stays unknown.
        val again = LearningRepository(TestContent.content, store, clock).progress.value.customWords
        assertEquals(listOf(3, 1), again.map { it.level })
    }

    @Test
    fun aKeyWordWithoutAKnownTopicGoesWhereItIsGuessed() {
        val word = KeyWord("en ladeboks", "домашній зарядний пристрій", "Нема такої теми")
        assertTrue(repo.addKeyWord(word))
        assertEquals(repo.suggestTopic(word.danish, word.ukrainian), repo.progress.value.customWords.single().topic)
    }

    @Test
    fun keptDictationsOfLittlePhrasesAreDroppedOnLoad() {
        fun dictation(word: String) = app.danskly.core.exercise.TypingQuestion(
            tag = "Диктант",
            prompt = app.danskly.core.exercise.ExerciseGenerator.WORD_DICTATION,
            hint = null,
            accepted = listOf(word),
            alternatives = listOf(word),
            speak = word,
            audio = word,
        )
        repo.recordMistake(dictation("Nej da"))
        repo.recordMistake(dictation("ja"))
        repo.recordMistake(dictation("her"))
        repo.recordMistake(dictation("et bord"))
        assertEquals(4, repo.progress.value.mistakeLog.size)
        val again = LearningRepository(TestContent.content, store, clock)
        assertEquals(listOf("et bord"), again.progress.value.mistakeLog.map { (it.question as app.danskly.core.exercise.TypingQuestion).accepted.single() })
    }

    @Test
    fun cardsGoInTheListsOrderFromWhereTheyStoppedOrShuffled() {
        val pool = repo.wordsIn("Подорожі")
        // In order: the list's first word, then the next one, skipping words already known.
        assertEquals(pool[0], repo.nextCard("Подорожі", pool, null))
        repo.know(listOf(pool[1]))
        assertEquals(pool[2], repo.nextCard("Подорожі", pool, pool[0]))
        // Next time the cards open where they stopped, also after a restart.
        val again = LearningRepository(TestContent.content, store, clock)
        assertEquals(pool[2], again.nextCard("Подорожі", pool, null))
        assertEquals(pool[0], again.nextCard("Подорожі", pool, pool.last()))
        // Every word known: simply the next one; a single word comes again.
        val one = listOf(pool[1])
        assertEquals(pool[1], again.nextCard("x", one, pool[1]))
    }

    @Test
    fun shuffledCardsAreADeckEachWordOncePerRound() {
        val pool = repo.wordsIn("Подорожі")
        repo.updateSettings { it.copy(shuffleCards = true) }
        assertTrue(LearningRepository(TestContent.content, store, clock).progress.value.settings.shuffleCards)
        repo.know(listOf(pool[1]))
        val round = (1 until pool.size - 1).runningFold(repo.nextCard("Подорожі", pool, null)) { prev, _ -> repo.nextCard("Подорожі", pool, prev) }
        // Every word not known comes exactly once, in a random order; the known word never.
        assertEquals((pool - pool[1]).toSet(), round.toSet())
        assertEquals(round.size, round.toSet().size)
        assertTrue(round.map { pool.indexOf(it) } != round.map { pool.indexOf(it) }.sorted())
        // Then the next round starts with the same order.
        assertEquals(round[0], repo.nextCard("Подорожі", pool, round.last()))
    }

    @Test
    fun gameRecordsAreBestScoresOrShortestTimes() {
        assertFalse(repo.saveGame(app.danskly.core.games.GameKind.TRUE_FALSE, 0))
        assertTrue(repo.saveGame(app.danskly.core.games.GameKind.TRUE_FALSE, 12))
        assertFalse(repo.saveGame(app.danskly.core.games.GameKind.TRUE_FALSE, 10))
        assertTrue(repo.saveGame(app.danskly.core.games.GameKind.TRUE_FALSE, 15))
        assertTrue(repo.saveGame(app.danskly.core.games.GameKind.PAIRS, 40))
        assertFalse(repo.saveGame(app.danskly.core.games.GameKind.PAIRS, 45))
        assertTrue(repo.saveGame(app.danskly.core.games.GameKind.PAIRS, 31))
        assertEquals(mapOf("truefalse" to 15, "pairs" to 31), repo.progress.value.gameBest)
        assertEquals(mapOf("truefalse" to 15, "pairs" to 31), LearningRepository(TestContent.content, store, clock).progress.value.gameBest)
    }
}
