package app.danskly.core.progress

import app.danskly.core.json.Json
import app.danskly.core.json.obj
import app.danskly.core.model.AccentColor
import app.danskly.core.model.Article
import app.danskly.core.model.CardState
import app.danskly.core.model.DailyPlan
import app.danskly.core.model.DailyTask
import app.danskly.core.model.DayLog
import app.danskly.core.model.Example
import app.danskly.core.model.LabeledExample
import app.danskly.core.model.LearningGoal
import app.danskly.core.model.Level
import app.danskly.core.model.Progress
import app.danskly.core.model.Settings
import app.danskly.core.model.ThemeMode
import app.danskly.core.model.Word
import app.danskly.core.model.WordDetails
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgressCodecTest {

    private val full = Progress(
        cards = mapOf("bog" to CardState(2, 123456789L)),
        streak = 4,
        lastActiveDate = "2026-11-22",
        day = DayLog("2026-11-22", 7, setOf(DailyTask.REVIEW, DailyTask.READING)),
        plan = DailyPlan("2026-11-22", listOf("bog", "hus"), review = listOf("kat"), reviewed = listOf("kat"), rule = "Іменники › Множина"),
        rules = mapOf("Іменники › Множина" to CardState(1, 5L, 3L)),
        ruleLog = mapOf("Іменники › Множина" to "101"),
        contexts = mapOf("bog" to "Jeg læser en *bog*."),
        quizCorrect = 3,
        quizTotal = 5,
        readingScores = mapOf(1 to 3, 4 to 0),
        customWords = listOf(Word("skraldespand", "смітник", "Мої слова", Article.EN, true), Word("at støvsuge", "пилососити", "Мої слова", null, true)),
        wordDetails = mapOf("bog" to WordDetails("іменник", "часто", listOf("Множина" to "bøger"), listOf(LabeledExample("Дім", "Jeg læser.", "Я читаю.")), listOf(Example("en god bog", "добра книга")))),
        exampleSentences = mapOf("hus" to Example("Huset er stort.", "Будинок великий.")),
        settings = Settings("Sara", 0.7f, 0.5f, true, "kode", "https://danskly.example", Level.ADVANCED, LearningGoal.WORK, onboarded = true, reminderMinutes = 1170, tipsSeen = true, theme = ThemeMode.DARK, accent = AccentColor.GREEN, haptics = false, readingSize = 1.3f, newWordsPerDay = 15, recallCards = false, cardsFromDanish = true, shuffleCards = true),
        history = mapOf("2026-11-28" to 12, "2026-11-29" to 3),
        mistakes = mapOf("bog" to 2),
        freezes = 1,
        cardPlace = mapOf("" to "bog", "Подорожі" to "tog"),
        ordle = app.danskly.core.model.OrdleDay("2026-12-21", listOf("hotel", "onkel"), hint = true, letters = listOf(0, 2)),
        bestStreak = 9,
        freezeUsedOn = "2026-11-21",
        mistakesFixed = 3,
        examBest = mapOf("pd3:0" to 12, "pd2:1" to 9),
        goalDays = setOf("2026-12-05", "2026-12-06"),
        removedWords = setOf("bog"),
        passedWords = mapOf("Подорожі" to setOf("bog", "kuffert")),
    )

    @Test
    fun roundTripsEverything() {
        assertEquals(full, ProgressCodec.decode(ProgressCodec.encode(full)))
        assertEquals(Progress(), ProgressCodec.decode(ProgressCodec.encode(Progress())))
        // Settings saved before the look could be chosen: as the phone, red, with haptics, normal text.
        val old = ProgressCodec.decode("""{"version":1,"settings":{"theme":"PINK"}}""").settings
        assertEquals(listOf<Any>(ThemeMode.DARK, AccentColor.RED, true, 1f), listOf(old.theme, old.accent, old.haptics, old.readingSize))
        // Progress saved before the best streak was kept takes the current streak as the best.
        assertEquals(4, ProgressCodec.decode("""{"version":1,"streak":4}""").bestStreak)
        // Scores saved before PD2 came were PD3's, by part name.
        assertEquals(mapOf("pd3:0" to 12, "pd3:1" to 7), ProgressCodec.decode("""{"version":1,"exam":{"READING1":12,"READING2":7}}""").examBest)
    }

    @Test
    fun damagedOrMissingDataGivesFreshProgress() {
        assertEquals(Progress(), ProgressCodec.decode(null))
        assertEquals(Progress(), ProgressCodec.decode(" "))
        assertEquals(Progress(), ProgressCodec.decode("{broken"))
        assertEquals(Progress(), ProgressCodec.decode("[1]"))
        assertEquals(Progress(), ProgressCodec.decode("{}"))
        assertEquals(Progress(), ProgressCodec.decode("""{"day":{"actions":1}}"""))
    }

    @Test
    fun toleratesOddValues() {
        val p = ProgressCodec.decode(
            """{"day":{"date":"d","done":["REVIEW","NOPE"]},"reading":{"x":1,"2":"y","3":2},"settings":{"gender":"ALIEN"}}""",
        )
        assertEquals(setOf(DailyTask.REVIEW), p.day!!.done)
        assertEquals(mapOf(2 to 0, 3 to 2), p.readingScores)
        assertNull(p.settings.voiceName)
        assertEquals(Settings().speechRate, p.settings.speechRate)
        // The old default speed (0.95) becomes the new one, 1×; a chosen speed stays.
        assertEquals(1f, ProgressCodec.decode("""{"settings":{"rate":0.95}}""").settings.speechRate)
        assertEquals(0.8f, ProgressCodec.decode("""{"settings":{"rate":0.8}}""").settings.speechRate)
    }

    @Test
    fun detailsSkipIncompleteEntries() {
        val d = ProgressCodec.decodeDetails(
            Json.parse(
                """{"forms":[["a","b"],["c",""],["only"],"x"],"examples":[{"da":"x","uk":"y"},{"da":"","uk":"y"},{"da":"x"},5],"phrases":[{"da":"p","uk":"q"},{"da":" ","uk":"q"},{"uk":"q"},7]}""",
            ).obj(),
        )
        assertEquals(listOf("a" to "b"), d.forms)
        assertEquals(listOf(LabeledExample("", "x", "y")), d.examples)
        assertEquals(listOf(Example("p", "q")), d.phrases)
        assertEquals("", d.partOfSpeech)
        assertEquals("", d.usage)
    }

    @Test
    fun inMemoryStoreKeepsText() {
        val s = InMemoryProgressStore("a")
        assertEquals("a", s.load())
        s.save("b")
        assertEquals("b", s.load())
    }
}
