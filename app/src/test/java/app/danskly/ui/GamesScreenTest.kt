package app.danskly.ui

import app.danskly.core.games.ArticlesState
import androidx.compose.ui.test.assert
import app.danskly.core.games.GameKind
import app.danskly.core.games.LettersState
import app.danskly.core.games.Ordle
import app.danskly.core.games.PairsState
import app.danskly.core.games.TrueFalseState
import app.danskly.core.games.gameWords
import app.danskly.core.model.Article
import app.danskly.core.navigation.Route
import app.danskly.support.UiTest
import app.danskly.support.testGraph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * The «Ігри» tab. Each game is mirrored: the app and the mirror use the same random seed (7) and draw in the
 * same order, so the test always knows the answers.
 */
class GamesScreenTest : UiTest() {

    private fun texts(tag: String) = compose.onAllNodes(androidx.compose.ui.test.hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes()
        .flatMap { it.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.Text) { emptyList() } }.map { it.text }

    private fun pool() = graph.repository.let { gameWords(it.words, it.level.number) }

    @Test
    fun theTabListsBlitzAndTheGames() {
        launch()
        clickTag("tab:Ігри")
        assertEquals(Route.Games, graph.navigator.current)
        assertTrue(exists("Бліц"))
        GameKind.entries.forEach { assertTrue(it.title, exists(it.title)) }
        assertTrue(exists(GameKind.PAIRS.about))
        click("Бліц")
        assertEquals(Route.Quiz(null), graph.navigator.current)
        graph.navigator.back()
        click(GameKind.ARTICLES.title)
        assertEquals(Route.Game(GameKind.ARTICLES), graph.navigator.current)
    }

    @Test
    fun recordsShowInTheList() {
        val g = testGraph()
        g.repository.saveBlitz(9)
        g.repository.saveGame(GameKind.PAIRS, 41)
        g.repository.saveGame(GameKind.TRUE_FALSE, 23)
        launch(Route.Games, g)
        assertTrue(exists("🏆 Рекорд: 9"))
        assertTrue(exists("🏆 Рекорд: 41 с"))
        assertTrue(exists("🏆 Рекорд: 23"))
    }

    @Test
    fun pairsAreFoundAgainstTheClock() {
        launch(Route.Game(GameKind.PAIRS))
        val board = PairsState.start(pool(), Random(7))
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(3_100)
        assertEquals(listOf("⏱ 3 с"), texts("pairs-time"))
        val da = board.tiles.filter { it.danish }
        val uk = board.tiles.filter { !it.danish }
        // A miss first.
        clickTag("tile:${da[0].text}")
        compose.mainClock.advanceTimeBy(20)
        clickTag("tile:${uk.first { it.pair != da[0].pair }.text}")
        compose.mainClock.advanceTimeBy(50)
        assertTrue(exists("Пар: 0 з 6 · помилок: 1"))
        assertEquals(da[0].text, speaker.last)
        da.forEach { d ->
            clickTag("tile:${d.text}")
            compose.mainClock.advanceTimeBy(20)
            clickTag("tile:${uk.first { it.pair == d.pair }.text}")
            compose.mainClock.advanceTimeBy(20)
        }
        compose.mainClock.advanceTimeBy(50)
        val result = texts("game-result").single()
        // The clock stops with the last pair.
        compose.mainClock.advanceTimeBy(2_000)
        assertEquals(listOf(result), texts("game-result"))
        val seconds = result.removeSuffix(" с").toInt()
        assertTrue(seconds in 3..5)
        assertTrue(exists("Помилок: 1"))
        assertTrue(exists("🏆 Новий рекорд!"))
        assertEquals(seconds, graph.repository.progress.value.gameBest["pairs"])
        assertEquals(6, graph.repository.todayLog().actions)
        clickTag("game-again")
        compose.mainClock.advanceTimeBy(100)
        assertTrue(exists("Пар: 0 з 6 · помилок: 0"))
    }

    @Test
    fun trueOrFalseForAMinute() {
        launch(Route.Game(GameKind.TRUE_FALSE))
        val mirror = Random(7)
        val pool = pool()
        TrueFalseState.claim(pool, mirror)
        assertTrue(exists("Рекорду ще немає — постав перший!"))
        compose.mainClock.autoAdvance = false
        clickTag("game-start")
        var claim = TrueFalseState.claim(pool, mirror)
        compose.mainClock.advanceTimeBy(100)
        repeat(6) {
            assertEquals(listOf(claim.word.display), texts("tf-word"))
            assertEquals(listOf(claim.shown), texts("tf-shown"))
            clickTag(if (claim.isTrue) "tf-yes" else "tf-no")
            claim = TrueFalseState.claim(pool, mirror)
            compose.mainClock.advanceTimeBy(400)
        }
        assertEquals(listOf("×2  "), texts("tf-multiplier"))
        assertEquals(listOf("✅ 7"), texts("tf-score"))
        // A wrong answer ends the series.
        clickTag(if (claim.isTrue) "tf-no" else "tf-yes")
        compose.mainClock.advanceTimeBy(400)
        assertTrue(texts("tf-multiplier").isEmpty())
        compose.mainClock.advanceTimeBy(61_000)
        assertEquals(listOf("7"), texts("game-result"))
        assertTrue(exists("Правильно: 6 · помилок: 1"))
        assertTrue(exists("🏆 Новий рекорд!"))
        clickTag("game-again")
        compose.mainClock.advanceTimeBy(100)
        assertTrue(exists("🏆 Твій рекорд: 7"))
        clickTag("game-start")
        compose.mainClock.advanceTimeBy(61_000)
        assertTrue(exists("Рекорд: 7"))
    }

    @Test
    fun enOrEtUntilTheLivesAreGone() {
        launch(Route.Game(GameKind.ARTICLES))
        val repo = graph.repository
        val nouns = ArticlesState.nouns(pool(), repo.words)
        val mirror = Random(7)
        nouns.random(mirror)
        compose.mainClock.autoAdvance = false
        clickTag("game-start")
        var word = nouns.random(mirror)
        compose.mainClock.advanceTimeBy(100)
        fun next() {
            word = nouns.filter { it != word }.ifEmpty { nouns }.random(mirror)
            compose.mainClock.advanceTimeBy(50)
        }
        assertEquals(listOf(word.danish), texts("articles-word"))
        clickTag("article:${word.article!!.text}")
        assertEquals(word.display, speaker.last)
        next()
        assertEquals(listOf("🔤 1"), texts("articles-score"))
        // A wrong article takes a life.
        clickTag("article:${if (word.article == Article.EN) "et" else "en"}")
        next()
        assertEquals(listOf("❤️❤️🤍"), texts("articles-lives"))
        assertTrue(exists("Було не так — дивись уважно"))
        // Time running out takes one too.
        compose.mainClock.advanceTimeBy(ArticlesState.START_MS.toLong() + 200)
        next()
        assertEquals(listOf("❤️🤍🤍"), texts("articles-lives"))
        compose.mainClock.advanceTimeBy(ArticlesState.START_MS.toLong() + 200)
        assertEquals(listOf("1"), texts("game-result"))
        assertTrue(exists("🏆 Новий рекорд!"))
        assertEquals(1, repo.progress.value.gameBest["articles"])
        clickTag("game-again")
        compose.mainClock.advanceTimeBy(100)
        assertTrue(exists("🏆 Твій рекорд: 1"))
    }

    @Test
    fun aGameWithoutARecordEndsQuietly() {
        launch(Route.Game(GameKind.ARTICLES))
        compose.mainClock.autoAdvance = false
        clickTag("game-start")
        compose.mainClock.advanceTimeBy(100)
        repeat(3) { compose.mainClock.advanceTimeBy(ArticlesState.START_MS.toLong() + 200) }
        assertEquals(listOf("0"), texts("game-result"))
        assertFalse(exists("🏆 Новий рекорд!"))
        assertTrue(graph.repository.progress.value.gameBest.isEmpty())
    }

    @Test
    fun lettersMakeWordsAgainstTheClock() {
        launch(Route.Game(GameKind.LETTERS))
        val repo = graph.repository
        val words = LettersState.words(pool(), repo.words)
        val mirror = Random(7)
        assertTrue(exists("Рекорду ще немає — постав перший!"))
        compose.mainClock.autoAdvance = false
        clickTag("game-start")
        var game = LettersState.start(words.random(mirror), mirror)
        compose.mainClock.advanceTimeBy(100)
        fun nextWord() = words.filter { it != game.word }.ifEmpty { words }.random(mirror)
        fun id(c: Char) = game.tiles.first { it.letter == c && it.id !in game.typed }.id
        fun tap(id: Int) {
            clickTag("letter:$id")
            game = game.tap(id)
            compose.mainClock.advanceTimeByFrame()
        }
        assertEquals(listOf(game.word.ukrainian), texts("letters-hint"))
        // The whole word, letter by letter: said aloud, then the next one.
        game.answer.forEach { tap(id(it)) }
        assertTrue(game.isRight)
        compose.mainClock.advanceTimeBy(800)
        assertEquals(game.word.display, speaker.last)
        game = game.solvedThen(nextWord(), mirror)
        assertEquals(listOf(game.word.ukrainian), texts("letters-hint"))
        assertEquals(listOf("🔡 ${game.score}"), texts("letters-score"))
        // A letter taken back, a hint, then skipping.
        tap(game.tiles[0].id)
        clickTag("letters-back")
        game = game.back()
        compose.mainClock.advanceTimeByFrame()
        clickTag("letters-help")
        game = game.hint()
        compose.mainClock.advanceTimeByFrame()
        assertEquals(1, game.typed.size)
        clickTag("letters-skip")
        game = game.skippedThen(nextWord(), mirror)
        compose.mainClock.advanceTimeBy(100)
        assertEquals(listOf(game.word.ukrainian), texts("letters-hint"))
        // A wrong full word is a miss.
        val wrong = game.tiles.map { it.id }.let { if (game.tiles.joinToString("") { t -> t.letter.toString() } == game.answer) it.reversed() else it }
        wrong.forEach { tap(it) }
        assertEquals(1, game.misses)
        compose.mainClock.advanceTimeBy(91_000)
        assertEquals(listOf("${game.score}"), texts("game-result"))
        assertTrue(exists("Слів: 1 · помилок: 1"))
        assertTrue(exists("🏆 Новий рекорд!"))
        assertEquals(game.score, repo.progress.value.gameBest["letters"])
        clickTag("game-again")
        compose.mainClock.advanceTimeBy(100)
        assertTrue(exists("🏆 Твій рекорд: ${game.score}"))
    }

    private fun typeWord(word: String) {
        word.forEach { clickTag("key:$it") }
        clickTag("key-enter")
    }

    @Test
    fun ordleIsGuessedOnceADay() {
        launch(Route.Game(GameKind.ORDLE))
        val repo = graph.repository
        val word = Ordle.wordOfDay(Ordle.answers(repo.words), repo.today())
        val answer = Ordle.answerOf(word)
        val other = Ordle.dictionary(repo.content).first { it != answer && it.length == answer.length && it.all { c -> c in "qwertyuiopåasdfghjklæøzxcvbnm" } }
        // Too short, then not a word: shaken, not counted.
        assertTrue(exists("Вгадай данське слово з ${answer.length} ${if (answer.length < 5) "літери" else "літер"} за 6 спроб"))
        typeWord("ab")
        assertTrue(exists("Потрібно ${answer.length} ${if (answer.length < 5) "літери" else "літер"}"))
        clickTag("key-back")
        clickTag("key-back")
        typeWord("q".repeat(answer.length))
        assertTrue(exists("Такого слова немає в словнику"))
        repeat(answer.length) { clickTag("key-back") }
        assertFalse(has("ordle-problem"))
        // A real word: its letters are coloured; the translation can be shown.
        typeWord(other)
        assertEquals(listOf(other), repo.ordleToday()!!.guesses)
        compose.onNode(androidx.compose.ui.test.hasTestTag("cell:0:0")).assert(androidx.compose.ui.test.hasAnyDescendant(androidx.compose.ui.test.hasText(other[0].uppercase())))
        clickTag("ordle-show-hint")
        assertTrue(exists("💡 ${word.ukrainian}"))
        assertTrue(repo.ordleToday()!!.hint)
        // One letter: shown faintly in the row being typed, kept for the day.
        clickTag("ordle-letter")
        assertEquals(1, repo.ordleToday()!!.letters.size)
        val place = repo.ordleToday()!!.letters.single()
        compose.onNode(androidx.compose.ui.test.hasTestTag("cell:1:$place")).assert(androidx.compose.ui.test.hasAnyDescendant(androidx.compose.ui.test.hasText(answer[place].uppercase())))
        // The word itself: won in two, said aloud, a record.
        typeWord(answer)
        assertTrue(exists("Вгадано за 2 спроби!"))
        assertTrue(exists("🏆 Новий рекорд!"))
        assertEquals(listOf(word.display), texts("ordle-word"))
        assertEquals(word.display, speaker.last)
        assertEquals(2, repo.progress.value.gameBest["ordle"])
        assertFalse(has("key-enter"))
        assertTrue(exists("Нове слово дня — завтра"))
        // One more word, as many as wanted: a new game that is not the day's and is not kept.
        clickTag("ordle-more")
        assertTrue(has("key-enter"))
        assertFalse(has("ordle-end"))
        clickTag("ordle-show-hint")
        val more = Ordle.answers(repo.words).first { "💡 ${it.ukrainian}".let { t -> exists(t) } && Ordle.answerOf(it) != answer }
        typeWord(Ordle.answerOf(more))
        assertTrue(exists("Вгадано за 1 спробу!"))
        assertTrue(exists("🏆 Новий рекорд!"))
        assertFalse(exists("Нове слово дня — завтра"))
        assertEquals(listOf(other, answer), repo.ordleToday()!!.guesses)
        // Opened again the same day: the finished game, no keyboard.
        compose.runOnUiThread { graph.navigator.open(Route.Games) }
        compose.waitForIdle()
        assertTrue(exists("🏆 Рекорд: за 1 спробу"))
        clickTag("row:Ordle")
        assertTrue(has("ordle-end"))
        assertTrue(exists("💡 ${word.ukrainian}").not())
    }

    @Test
    fun ordleCanBeLost() {
        launch(Route.Game(GameKind.ORDLE))
        val repo = graph.repository
        val answer = Ordle.answerOf(Ordle.wordOfDay(Ordle.answers(repo.words), repo.today()))
        val other = Ordle.dictionary(repo.content).first { it != answer && it.length == answer.length && it.all { c -> c in "qwertyuiopåasdfghjklæøzxcvbnm" } }
        repeat(Ordle.TRIES) { typeWord(other) }
        assertTrue(exists("Цього разу ні"))
        assertTrue(exists("Нове слово дня — завтра"))
        assertEquals(null, repo.progress.value.gameBest["ordle"])
    }
}
