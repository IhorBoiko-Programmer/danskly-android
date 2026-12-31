package app.danskly.ui

import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import app.danskly.core.exercise.ExerciseType
import app.danskly.core.learning.finishDay
import app.danskly.core.learning.learnTopic
import app.danskly.core.model.DailyTask
import app.danskly.core.navigation.Route
import app.danskly.support.UiTest
import app.danskly.support.testGraph
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.robolectric.annotation.GraphicsMode

/**
 * Renders every screen to a PNG (light and dark) so the whole app can be reviewed visually.
 * Run `./gradlew recordRoborazziDebug`; images land in app/screenshots/.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotTest : UiTest() {

    private fun scrollTo(text: String) {
        compose.onNodeWithText(text).performScrollTo()
    }

    private fun shoot(name: String, route: Route?, dark: Boolean = false, prepare: () -> Unit = {}) {
        launch(route, testGraph(), dark)
        prepare()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("screenshots/${if (dark) "dark" else "light"}/$name.png")
    }

    /** The look the learner uses (dark, blue), for the screens changed most recently. */
    private fun mine(name: String, route: Route, prepare: () -> Unit = {}) {
        val g = testGraph()
        g.repository.updateSettings { it.copy(accent = app.danskly.core.model.AccentColor.BLUE) }
        launch(route, g, dark = true)
        prepare()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("screenshots/mine/$name.png")
    }

    /** Starts a game with the clock held, so the screenshot shows it being played, not its end. */
    private fun startPaused() {
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("game-start").performClick()
        compose.mainClock.advanceTimeBy(1_500)
    }

    @Test fun mineHomeTiles() = mine("01c_home_tiles", Route.Home) {
        graph.repository.updateSettings { it.copy(tipsSeen = true) }
        compose.waitForIdle()
        compose.onNodeWithTag("tile:Ігри").performScrollTo()
    }
    @Test fun mineFreshStats() = mine("24c_stats_fresh", Route.Stats)
    @Test fun mineOral() = mine("10g_oral_pictures", Route.Oral(app.danskly.core.exam.ExamLevel.PD3)) {
        click(graph.repository.content.pictureTalks.first().title)
        tag("oral-answer").performTextInput("Jeg ser en mand, der cykler til arbejde.")
        click("Відповісти")
    }
    @Test fun mineNumbersAnswered() = mine("10d_numbers_answered", Route.Numbers) {
        tag("number-answer").performTextInput("12")
        click("Перевірити")
    }
    @Test fun mineSpeakingListening() = mine("19e_speaking_listening", Route.Speaking) {
        activityResults.hold = true
        click("Сказати")
    }
    @Test fun homeTilesLight() = shoot("01c_home_tiles", Route.Home) {
        graph.repository.updateSettings { it.copy(tipsSeen = true) }
        compose.waitForIdle()
        compose.onNodeWithTag("tile:Ігри").performScrollTo()
    }
    @Test fun freshStatsLight() = shoot("24c_stats_fresh", Route.Stats)
    @Test fun mineCards() = mine("06_cards", Route.Cards("Подорожі"))
    @Test fun mineRecall() = mine("06c_recall_ask", Route.Cards("Подорожі")) {
        graph.repository.updateSettings { it.copy(recallCards = true) }
    }
    @Test fun mineRecallRight() = mine("06d_recall_right", Route.Cards("Подорожі")) {
        graph.repository.updateSettings { it.copy(recallCards = true) }
        compose.waitForIdle()
        compose.onNodeWithTag("recall-input").performTextInput(graph.repository.wordsIn("Подорожі")[0].display)
        compose.onNodeWithTag("recall-check").performScrollTo().performClick()
        compose.onNodeWithTag("recall-card").performScrollTo()
    }
    @Test fun mineRecallCloze() = mine("06e_recall_cloze", Route.Cards("Подорожі")) {
        graph.repository.saveContext(graph.repository.wordsIn("Подорожі")[0], "Vi kom for sent, fordi *toget* var forsinket.")
        graph.repository.updateSettings { it.copy(recallCards = true) }
    }
    @Test fun mineWordLevel() = mine("08b_word_level", Route.WordDetails("at gå"))
    @Test fun minePhrases() = mine("05b_phrases", Route.Topic("Сталі фрази"))
    @Test fun mineAllWordsFrequent() = mine("05c_all_words_frequent", Route.Topic(null)) {
        compose.onNodeWithTag("order:FREQUENT").performScrollTo().performClick()
        compose.onNodeWithTag("word-order").performScrollTo()
    }
    @Test fun mineRuleLevel() = mine("17d_rule_level", Route.Rule(0, 1)) {
        val grammar = graph.repository.content.grammar
        graph.repository.recordRule(grammar[0].keyOf(grammar[0].rules[1]), true)
    }
    @Test fun mineWeakSpots() = mine("40b_weak_spots", Route.Stats) {
        val grammar = graph.repository.content.grammar
        listOf(0 to "0001", 1 to "0101", 2 to "1101").forEach { (r, log) ->
            log.forEach { graph.repository.recordRule(grammar[2].keyOf(grammar[2].rules[r]), it == '1') }
        }
        compose.onNodeWithTag("weak-rules").performScrollTo()
    }
    @Test fun mineNewWordsADay() = mine("50b_settings_new_words", Route.Settings) {
        compose.onNodeWithTag("new-words-per-day").performScrollTo()
    }
    @Test fun mineReview() = mine("03_review", Route.Review)
    @Test fun mineTopic() = mine("05_topic", Route.Topic("Подорожі"))
    @Test fun mineQuiz() = mine("09_quiz", Route.Quiz("Подорожі"))
    @Test fun mineBlitz() = mine("09d_blitz", Route.Quiz(null))
    @Test fun mineNumbers() = mine("10c_numbers", Route.Numbers)
    @Test fun mineExam() = mine("10e_exam", Route.Exam(app.danskly.core.exam.ExamLevel.PD3))
    @Test fun mineWrite() = mine("13_ex_write", Route.Exercise(ExerciseType.WRITE))
    @Test fun mineMistakes() = mine("27_mistakes", Route.Mistakes)
    @Test fun mineSettings() = mine("23_settings", Route.Settings)
    @Test fun mineGrammar() = mine("17_grammar", Route.Grammar)
    @Test fun mineVerbTable() = mine("17b_verb_table", Route.VerbTable)
    @Test fun mineComparison() = mine("17c_comparison_table", Route.ComparisonTable)
    @Test fun mineGrammarVerbs() = mine("18_grammar_verbs", Route.GrammarSection(2))
    @Test fun mineReminder() = mine("50_settings_reminder", Route.Settings) {
        graph.repository.updateSettings { it.copy(reminderMinutes = 20 * 60) }
        compose.waitForIdle()
        compose.onNodeWithTag("reminder-minute-down").performScrollTo()
    }
    @Test fun mineGames() = mine("40_games", Route.Games)
    @Test fun mineOrdle() = mine("45_game_ordle", Route.Game(app.danskly.core.games.GameKind.ORDLE)) {
        "hotel".forEach { compose.onNodeWithTag("key:$it").performClick() }
        compose.onNodeWithTag("key-enter").performClick()
        "tan".forEach { compose.onNodeWithTag("key:$it").performClick() }
    }
    @Test fun mineOrdleWon() = mine("45b_game_ordle_won", Route.Game(app.danskly.core.games.GameKind.ORDLE)) {
        val repo = graph.repository
        val answer = app.danskly.core.games.Ordle.answerOf(app.danskly.core.games.Ordle.wordOfDay(app.danskly.core.games.Ordle.answers(repo.words), repo.today()))
        answer.forEach { compose.onNodeWithTag("key:$it").performClick() }
        compose.onNodeWithTag("key-enter").performClick()
        compose.onNodeWithTag("ordle-more").performScrollTo()
    }
    @Test fun minePairs() = mine("41_game_pairs", Route.Game(app.danskly.core.games.GameKind.PAIRS))
    @Test fun mineTrueFalse() = mine("42_game_truefalse", Route.Game(app.danskly.core.games.GameKind.TRUE_FALSE))
    @Test fun mineTrueFalsePlaying() = mine("42b_game_truefalse_playing", Route.Game(app.danskly.core.games.GameKind.TRUE_FALSE)) { startPaused() }
    @Test fun mineArticlesPlaying() = mine("43_game_articles", Route.Game(app.danskly.core.games.GameKind.ARTICLES)) { startPaused() }
    @Test fun mineLettersRules() = mine("44a_game_letters_rules", Route.Game(app.danskly.core.games.GameKind.LETTERS))
    @Test fun mineLetters() = mine("44_game_letters", Route.Game(app.danskly.core.games.GameKind.LETTERS)) { startPaused() }
    @Test fun mineDictation() = mine("14_ex_dictation", Route.Exercise(ExerciseType.DICTATION))

    @Test
    fun intro() {
        compose.mainClock.autoAdvance = false
        launch(intro = true)
        compose.mainClock.advanceTimeBy(1_200)
        compose.onRoot().captureRoboImage("screenshots/light/00_intro.png")
    }

    @Test
    fun onboardingGoal() {
        launch(g = testGraph(onboarded = false))
        clickTag("choice:Іспит Prøve i Dansk")
        compose.onRoot().captureRoboImage("screenshots/light/00b_onboarding_goal.png")
    }

    @Test
    fun onboardingLevel() {
        launch(g = testGraph(onboarded = false))
        clickTag("choice:Іспит Prøve i Dansk")
        click("Далі")
        clickTag("choice:Рівень 2 · A2–B1 · Середній")
        compose.onRoot().captureRoboImage("screenshots/light/00c_onboarding_level.png")
    }

    @Test
    fun onboardingLevelTest() {
        launch(g = testGraph(onboarded = false))
        clickTag("choice:Іспит Prøve i Dansk")
        click("Далі")
        clickTag("level-test")
        compose.onRoot().captureRoboImage("screenshots/light/00d_level_test.png")
        repeat(16) {
            compose.onAllNodes(androidx.compose.ui.test.hasTestTag("level-option"))[0].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            compose.waitForIdle()
        }
        compose.onRoot().captureRoboImage("screenshots/light/00e_level_result.png")
    }

    @Test fun home() = shoot("01_home", null)
    @Test fun homeDark() = shoot("01_home", null, dark = true)
    @Test fun today() = shoot("02_today", Route.Today)
    @Test fun review() = shoot("03_review", Route.Review)
    @Test fun reviewBack() = shoot("03b_review_back", Route.Review) { clickTag("flip-card") }
    @Test fun topics() = shoot("04_topics", Route.Topics)
    @Test fun topicsDark() = shoot("04_topics", Route.Topics, dark = true)
    @Test fun topicsVerbs() = shoot("04b_topics_verbs", Route.Topics) { scrollTo("Прикметники") }
    @Test fun quizResult() = shoot("09c_quiz_result", Route.Quiz("Тіло")) {
        clickTag("start-test")
        val n = minOf(app.danskly.feature.quiz.QUIZ_LENGTH, graph.repository.wordsIn("Тіло").size)
        repeat(n) { i ->
            compose.onAllNodes(tagStartsWith("option:"))[0].performClick()
            click(if (i == n - 1) "Результат" else "Далі")
        }
    }
    @Test fun topic() = shoot("05_topic", Route.Topic("Подорожі"))
    @Test fun cards() = shoot("06_cards", Route.Cards("Подорожі")) { clickTag("flip-card") }
    @Test fun wordVerb() = shoot("07_word_verb", Route.WordDetails("at gå"))
    @Test fun wordNoun() = shoot("07b_word_noun", Route.WordDetails("kuffert"))
    @Test fun wordDark() = shoot("07_word_verb", Route.WordDetails("at gå"), dark = true)
    /** The longest phrase: the Danish and the translation must share the row, not squeeze each other. */
    @Test fun longPhrase() {
        launch(Route.Topic("Думка й аргументи"), testGraph(level = app.danskly.core.model.Level.ADVANCED))
        compose.onNodeWithTag("word-list").performScrollToNode(androidx.compose.ui.test.hasTestTag("word:På den ene side… på den anden side…"))
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("screenshots/light/05c_long_phrase.png")
    }
    /** A learned topic: green with a tick. */
    @Test fun learnedTopic() {
        val g = testGraph()
        g.repository.learnTopic("Тіло")
        launch(Route.Topics, g)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("screenshots/light/04b_topics_learned.png")
    }
    @Test fun addWord() = shoot("08_add_word", Route.AddWord(null))
    @Test fun photoWords() = shoot("08b_photo_words", Route.PhotoWords) {
        activityResults.result = true
        clickTag("source:camera")
        clickTag("pick:beboere")
        clickTag("pick:ulejligheden")
    }
    @Test fun photoWordsDark() = shoot("08b_photo_words", Route.PhotoWords, dark = true) {
        activityResults.result = true
        clickTag("source:camera")
        clickTag("pick:beboere")
        click("Перекласти вибрані (1)")
    }
    @Test fun quiz() = shoot("09_quiz", Route.Quiz("Подорожі"))
    @Test fun quizQuestion() = shoot("09b_quiz_question", Route.Quiz("Подорожі")) { clickTag("start-test") }
    @Test fun blitz() = shoot("09d_blitz", Route.Quiz(null))
    @Test fun blitzPlaying() = shoot("09e_blitz_playing", Route.Quiz(null)) {
        compose.mainClock.autoAdvance = false
        click("Старт")
        compose.mainClock.advanceTimeBy(3_200)
    }
    @Test fun exercises() = shoot("10_exercises", Route.Exercises)
    @Test fun gap() = shoot("11_ex_gap", Route.Exercise(ExerciseType.GAP))
    @Test fun build() = shoot("12_ex_build", Route.Exercise(ExerciseType.BUILD)) { clickTag("bank:0") }
    @Test fun write() = shoot("13_ex_write", Route.Exercise(ExerciseType.WRITE))
    @Test fun dictation() = shoot("14_ex_dictation", Route.Exercise(ExerciseType.DICTATION))
    @Test fun numbers() = shoot("10c_numbers", Route.Numbers)
    @Test fun numbersAnswered() = shoot("10d_numbers_answered", Route.Numbers) {
        tag("number-answer").performTextInput("12")
        click("Перевірити")
    }
    @Test fun hear() = shoot("10h_hear", Route.Hear) { clickTag("option:${speaker.last}") }
    @Test fun shadow() = shoot("10i_shadow", Route.Shadow) {
        activityResults.answer = { input ->
            val said = (input as android.content.Intent).getStringExtra(android.speech.RecognizerIntent.EXTRA_PROMPT)!!
            androidx.activity.result.ActivityResult(android.app.Activity.RESULT_OK, android.content.Intent().putStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS, arrayListOf(said.substringBeforeLast(" "))))
        }
        click("Повторити")
    }
    @Test fun dialogues() = shoot("10j_dialogues", Route.Dialogues)
    @Test fun dialogue() = shoot("10k_dialogue", Route.Dialogue(0)) {
        graph.repository.content.listening.dialogues[0].questions.forEach { q -> clickTag("option:${q.options[q.answer]}") }
    }
    @Test fun citizen() = shoot("10l_citizen", Route.Citizen)
    @Test fun citizenPractice() = shoot("10m_citizen_practice", Route.CitizenTest("democracy")) {
        val q = graph.repository.content.citizen.questions.first { it.topic == "democracy" && exists(it.danish) }
        clickTag("option:${q.options[q.answer].danish}")
    }
    @Test fun exam() = shoot("10e_exam", Route.Exam(app.danskly.core.exam.ExamLevel.PD3))
    @Test fun oralMenu() = shoot("10f_oral_menu", Route.Oral(app.danskly.core.exam.ExamLevel.PD3))
    @Test fun oralTalk() = shoot("10g_oral_pictures", Route.Oral(app.danskly.core.exam.ExamLevel.PD3)) {
        click(graph.repository.content.pictureTalks.first().title)
        tag("oral-answer").performTextInput("Jeg ser en mand, der cykler til arbejde.")
        click("Відповісти")
    }
    @Test fun mockReading() = shoot("10h_mock_reading1", Route.MockExam(app.danskly.core.exam.ExamLevel.PD3, 0)) {
        compose.mainClock.autoAdvance = false
        text("Почати · 25 хв").scrollIfPossible()
        compose.mainClock.advanceTimeBy(1_000)
        text("Почати · 25 хв").performClick()
        compose.mainClock.advanceTimeBy(83_000)
    }
    @Test fun mockReadingResult() = shoot("10i_mock_reading2_result", Route.MockExam(app.danskly.core.exam.ExamLevel.PD3, 1)) {
        compose.mainClock.autoAdvance = false
        text("Почати · 65 хв").scrollIfPossible()
        compose.mainClock.advanceTimeBy(1_000)
        text("Почати · 65 хв").performClick()
        compose.mainClock.advanceTimeBy(100)
        graph.repository.content.mockExams.getValue("pd3").reading[1].tasks[0].questions.forEachIndexed { i, _ ->
            tag("opt:t0:$i:1").scrollIfPossible()
            compose.mainClock.advanceTimeBy(1_000)
            tag("opt:t0:$i:1").performClick()
        }
        text("Здати роботу").scrollIfPossible()
        compose.mainClock.advanceTimeBy(1_000)
        text("Здати роботу").performClick()
        // The first try earns a badge; wait for its confetti to go away.
        compose.mainClock.advanceTimeBy(3_600)
        tag("exam-result-end").scrollIfPossible()
        compose.mainClock.advanceTimeBy(100)
    }
    @Test fun mockWriting() = shoot("10j_mock_writing", Route.MockExam(app.danskly.core.exam.ExamLevel.PD3, 2)) {
        compose.mainClock.autoAdvance = false
        text("Почати · 2,5 год").scrollIfPossible()
        compose.mainClock.advanceTimeBy(1_000)
        text("Почати · 2,5 год").performClick()
        compose.mainClock.advanceTimeBy(100)
        tag("task:1:A").scrollIfPossible()
        compose.mainClock.advanceTimeBy(100)
    }
    @Test fun statsBadges() {
        val clock = app.danskly.core.time.FixedClock(20_000 * app.danskly.core.time.FixedClock.DAY_MILLIS)
        val g = testGraph(clock = clock)
        repeat(8) {
            g.repository.finishDay()
            clock.advanceDays(1)
        }
        g.repository.learnTopic("Тіло")
        g.repository.saveBlitz(14)
        launch(Route.Stats, g)
        tag("freezes").scrollIfPossible()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("screenshots/light/22b_stats_badges.png")
    }
    @Test fun readingList() = shoot("15_reading_list", Route.ReadingList)
    private fun topicIndex() = testGraph().repository.content.reading.indexOfFirst { it.title == "Діти й екрани" }
    @Test fun readingTopic() = shoot("16c_reading_topic", Route.Reading(topicIndex()))
    @Test fun readingTopicWords() = shoot("16d_reading_topic_words", Route.Reading(topicIndex())) { compose.onNodeWithTag("topic-word:5").performScrollTo() }
    @Test fun readingTalk() = shoot("16e_reading_talk", Route.TopicSpeak(topicIndex()))
    @Test fun games() = shoot("40_games", Route.Games)
    @Test fun gamePairs() = shoot("41_game_pairs", Route.Game(app.danskly.core.games.GameKind.PAIRS))
    @Test fun gameTrueFalse() = shoot("42_game_truefalse", Route.Game(app.danskly.core.games.GameKind.TRUE_FALSE)) { clickTag("game-start") }
    @Test fun gameArticles() = shoot("43_game_articles", Route.Game(app.danskly.core.games.GameKind.ARTICLES)) { clickTag("game-start") }
    @Test fun readingPictures() = shoot("16f_reading_pictures", Route.TopicPictures(topicIndex()))
    @Test fun readingSample() = shoot("16g_reading_sample", Route.TopicSpeak(topicIndex())) {
        clickTag("sample:0")
        clickTag("mine:0")
        tag("my-answer:0").performTextInput("Jeg synes, at børn skal være 12 år.")
        clickTag("check-answer:0")
        compose.onNodeWithTag("answer-feedback:0").performScrollTo()
    }
    @Test fun topicTalk() = shoot("16h_topic_talk", Route.TopicTalk(topicIndex()))
    @Test fun reading() = shoot("16_reading", Route.Reading(3))
    @Test fun readingWord() = shoot("16b_reading_word", Route.Reading(3)) {
        // The first word of the text that is a form of a dictionary word, so the card shows "form → word".
        val text = graph.repository.content.reading[3].danish
        val tag = text.split('\n').withIndex().firstNotNullOf { (li, line) ->
            app.danskly.core.learning.WordLookup.pieces(line).withIndex()
                .firstOrNull { (_, p) -> p.word?.let { w -> graph.lookup.find(w)?.let { !it.danish.equals(w, true) } } == true }
                ?.let { "w:$li:${it.index}" }
        }
        clickTag(tag)
    }
    @Test fun grammar() = shoot("17_grammar", Route.Grammar)

    @Test fun verbTable() = shoot("17b_verb_table", Route.VerbTable)

    @Test fun comparisonTable() = shoot("17c_comparison_table", Route.ComparisonTable)

    @Test fun grammarSection() = shoot("18_grammar_verbs", Route.GrammarSection(2))
    @Test fun grammarExam() = shoot("18b_grammar_exam", Route.GrammarSection(9))
    @Test fun pronunciation() = shoot("19_pronunciation", Route.Pronunciation)
    @Test fun pronunciationRules() = shoot("19b_pronunciation_rules", Route.Pronunciation) {
        compose.onNodeWithText("Літера y").performScrollTo()
    }
    @Test fun pronunciationRulesEnd() = shoot("19c_pronunciation_rules_end", Route.Pronunciation) {
        compose.onNodeWithText("Злите мовлення").performScrollTo()
    }
    @Test fun writingList() = shoot("20_writing_list", Route.WritingList)
    @Test fun writing() = shoot("21_writing", Route.Writing(3)) { click("Приклад відповіді") }
    @Test fun tutor() = shoot("22_tutor", Route.Tutor) { click("Розмова: подорожі") }
    @Test fun tutorStart() = shoot("22c_tutor_start", Route.Tutor) {
        click("Розмова: подорожі")
        clickTag("new-chat")
    }
    @Test fun speaking() = shoot("19d_speaking", Route.Speaking) {
        activityResults.answer = { input ->
            val said = (input as android.content.Intent).getStringExtra(android.speech.RecognizerIntent.EXTRA_PROMPT)!!
            androidx.activity.result.ActivityResult(
                android.app.Activity.RESULT_OK,
                android.content.Intent().putStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS, arrayListOf(said)),
            )
        }
        click("Сказати")
    }
    @Test fun speakingListening() = shoot("19e_speaking_listening", Route.Speaking) {
        activityResults.hold = true
        click("Сказати")
    }
    @Test fun blitzLastSeconds() {
        launch(Route.Quiz(null), testGraph())
        compose.mainClock.autoAdvance = false
        click("Старт")
        compose.mainClock.advanceTimeBy(52_100)
        compose.onRoot().captureRoboImage("screenshots/light/09f_blitz_last_seconds.png")
    }
    /** The home screen of a learner who closed «З чого почати». */
    @Test fun homeReturning() {
        val g = app.danskly.support.testGraph()
        g.repository.updateSettings { it.copy(tipsSeen = true) }
        launch(null, g)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("screenshots/light/01b_home_returning.png")
    }
    @Test fun homeReturningDark() {
        val g = app.danskly.support.testGraph()
        g.repository.updateSettings { it.copy(tipsSeen = true) }
        launch(null, g, dark = true)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("screenshots/dark/01b_home_returning.png")
    }
    /** The quiet note at the top, the moment the daily goal is reached. */
    @Test fun celebration() {
        val g = app.danskly.support.testGraph()
        g.repository.updateSettings { it.copy(tipsSeen = true) }
        listOf(DailyTask.REVIEW, DailyTask.RULE, DailyTask.EXERCISE).forEach { g.repository.markDone(it) }
        launch(null, g)
        compose.mainClock.autoAdvance = false
        g.repository.markDone(DailyTask.READING)
        compose.mainClock.advanceTimeBy(900)
        compose.onRoot().captureRoboImage("screenshots/light/26_goal_note.png")
    }
    @Test fun stats() {
        val g = app.danskly.support.testGraph()
        val words = g.repository.words.take(6)
        words.take(3).forEach { g.repository.grade(it, false) }
        repeat(26) { g.repository.recordAction() }
        g.repository.recordQuizAnswer(true)
        launch(Route.Stats, g)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("screenshots/light/24_stats.png")
    }
    @Test fun statsDark() {
        val g = app.danskly.support.testGraph()
        g.repository.words.take(2).forEach { g.repository.grade(it, false) }
        repeat(8) { g.repository.recordAction() }
        launch(Route.Stats, g, dark = true)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("screenshots/dark/24_stats.png")
    }
    @Test fun search() = shoot("25_search", Route.Search) {
        compose.onNodeWithTag("search-field").performTextInput("bog")
    }
    @Test fun settingsLook() = shoot("23c_settings_look", Route.Settings, dark = true) {
        clickTag("accent:BLUE")
        tag("accent:BLUE").scrollIfPossible()
    }
    @Test fun homeDecember() {
        val december = app.danskly.core.time.FixedClock(java.time.LocalDate.of(2026, 12, 2).toEpochDay() * app.danskly.core.time.FixedClock.DAY_MILLIS)
        launch(null, testGraph(clock = december), dark = true)
        repeat(7) { graph.repository.recordAction() }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("screenshots/dark/01b_home_december.png")
    }
    @Test fun emptyTopic() = shoot("05c_empty_topic", Route.Topic(app.danskly.core.learning.LearningRepository.MY_WORDS))
    @Test fun settings() = shoot("23_settings", Route.Settings)
    @Test fun settingsVoices() = shoot("23b_settings_voices", Route.Settings) { click("Magnus (Enhanced)") }
    @Test fun settingsDark() = shoot("23_settings", Route.Settings, dark = true)

    // ---------- more screens, and the dark theme (the app's default) for the main ones ----------
    @Test fun mistakes() = shoot("27_mistakes", Route.Mistakes)
    @Test fun prepositions() = shoot("28_topic_prepositions", Route.Topic("Прийменники"))
    @Test fun rule() = shoot("29_rule", Route.Rule(2, 0))
    @Test fun podcast() = shoot("30_reading_podcast", Route.Reading(38))
    @Test fun todayDone() {
        val g = testGraph()
        g.repository.finishDay()
        launch(Route.Today, g)
        compose.onRoot().captureRoboImage("screenshots/light/31_today_done.png")
    }
    @Test fun addWordSuggested() = shoot("32_add_word_topic", Route.AddWord(null)) {
        compose.onNodeWithTag("field-danish").performTextInput("sundhed")
    }
    @Test fun deleteWord() = shoot("33_delete_word", Route.WordDetails("tog")) { compose.onNodeWithText("Видалити це слово").performScrollTo().performClick() }
    @Test fun mix() = shoot("34_ex_mix", Route.Exercise(ExerciseType.MIX))
    @Test fun verbForms() = shoot("35_ex_verbs", Route.Exercise(ExerciseType.VERB))

    @Test fun todayDark() = shoot("02_today", Route.Today, dark = true)
    @Test fun reviewDark() = shoot("03_review", Route.Review, dark = true)
    @Test fun reviewBackDark() = shoot("03b_review_back", Route.Review, dark = true) { clickTag("flip-card") }
    @Test fun topicDark() = shoot("05_topic", Route.Topic("Подорожі"), dark = true)
    @Test fun cardsDark() = shoot("06_cards", Route.Cards("Подорожі"), dark = true) { clickTag("flip-card") }
    @Test fun wordNounDark() = shoot("07b_word_noun", Route.WordDetails("kuffert"), dark = true)
    @Test fun addWordDark() = shoot("08_add_word", Route.AddWord(null), dark = true)
    @Test fun quizDark() = shoot("09_quiz", Route.Quiz("Подорожі"), dark = true)
    @Test fun quizQuestionDark() = shoot("09b_quiz_question", Route.Quiz("Подорожі"), dark = true) { clickTag("start-test") }
    @Test fun blitzDark() = shoot("09d_blitz", Route.Quiz(null), dark = true)
    @Test fun exercisesDark() = shoot("10_exercises", Route.Exercises, dark = true)
    @Test fun numbersDark() = shoot("10c_numbers", Route.Numbers, dark = true)
    @Test fun examDark() = shoot("10e_exam", Route.Exam(app.danskly.core.exam.ExamLevel.PD3), dark = true)
    @Test fun oralMenuDark() = shoot("10f_oral_menu", Route.Oral(app.danskly.core.exam.ExamLevel.PD3), dark = true)
    @Test fun gapDark() = shoot("11_ex_gap", Route.Exercise(ExerciseType.GAP), dark = true)
    @Test fun buildDark() = shoot("12_ex_build", Route.Exercise(ExerciseType.BUILD), dark = true) { clickTag("bank:0") }
    @Test fun writeDark() = shoot("13_ex_write", Route.Exercise(ExerciseType.WRITE), dark = true)
    @Test fun readingListDark() = shoot("15_reading_list", Route.ReadingList, dark = true)
    @Test fun readingDark() = shoot("16_reading", Route.Reading(3), dark = true)
    @Test fun grammarDark() = shoot("17_grammar", Route.Grammar, dark = true)
    @Test fun grammarSectionDark() = shoot("18_grammar_verbs", Route.GrammarSection(2), dark = true)
    @Test fun pronunciationDark() = shoot("19_pronunciation", Route.Pronunciation, dark = true)
    @Test fun writingListDark() = shoot("20_writing_list", Route.WritingList, dark = true)
    @Test fun writingDark() = shoot("21_writing", Route.Writing(3), dark = true) { click("Приклад відповіді") }
    @Test fun tutorDark() = shoot("22_tutor", Route.Tutor, dark = true) { click("Розмова: подорожі") }
    @Test fun tutorStartDark() = shoot("22c_tutor_start", Route.Tutor, dark = true) {
        click("Розмова: подорожі")
        clickTag("new-chat")
    }
    @Test fun searchDark() = shoot("25_search", Route.Search, dark = true) {
        compose.onNodeWithTag("search-field").performTextInput("rejse")
    }
    @Test fun mistakesDark() = shoot("27_mistakes", Route.Mistakes, dark = true)
    @Test fun prepositionsDark() = shoot("28_topic_prepositions", Route.Topic("Прийменники"), dark = true)
    @Test fun ruleDark() = shoot("29_rule", Route.Rule(2, 0), dark = true)
    @Test fun podcastDark() = shoot("30_reading_podcast", Route.Reading(38), dark = true)
    @Test fun addWordSuggestedDark() = shoot("32_add_word_topic", Route.AddWord(null), dark = true) {
        compose.onNodeWithTag("field-danish").performTextInput("sundhed")
    }
    @Test fun deleteWordDark() = shoot("33_delete_word", Route.WordDetails("tog"), dark = true) { compose.onNodeWithText("Видалити це слово").performScrollTo().performClick() }
    @Test fun mixDark() = shoot("34_ex_mix", Route.Exercise(ExerciseType.MIX), dark = true)

    // ---------- the background follows the chosen accent colour ----------
    private fun accentHome(accent: app.danskly.core.model.AccentColor, dark: Boolean) {
        val g = testGraph()
        g.repository.updateSettings { it.copy(tipsSeen = true, accent = accent) }
        launch(null, g, dark = dark)
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("screenshots/accents/${accent.name.lowercase()}_${if (dark) "dark" else "light"}.png")
    }
    @Test fun accentBlueLight() = accentHome(app.danskly.core.model.AccentColor.BLUE, false)
    @Test fun accentBlueDark() = accentHome(app.danskly.core.model.AccentColor.BLUE, true)
    @Test fun accentGreenLight() = accentHome(app.danskly.core.model.AccentColor.GREEN, false)
    @Test fun accentGreenDark() = accentHome(app.danskly.core.model.AccentColor.GREEN, true)
    @Test fun accentPurpleLight() = accentHome(app.danskly.core.model.AccentColor.PURPLE, false)
    @Test fun accentPurpleDark() = accentHome(app.danskly.core.model.AccentColor.PURPLE, true)
    @Test fun accentOrangeLight() = accentHome(app.danskly.core.model.AccentColor.ORANGE, false)
    @Test fun accentOrangeDark() = accentHome(app.danskly.core.model.AccentColor.ORANGE, true)
}
