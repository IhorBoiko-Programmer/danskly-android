package app.danskly.feature.games

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.R
import app.danskly.core.games.ArticlesState
import app.danskly.core.games.GameKind
import app.danskly.core.games.GuessProblem
import app.danskly.core.games.LetterMark
import app.danskly.core.games.LettersState
import app.danskly.core.games.Ordle
import app.danskly.core.games.OrdleState
import app.danskly.core.games.PairsState
import app.danskly.core.games.TrueFalseState
import app.danskly.core.games.gameWords
import app.danskly.core.model.Article
import app.danskly.core.model.Word
import app.danskly.core.navigation.Route
import app.danskly.feature.words.plural
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.Glass
import app.danskly.ui.components.GroupedList
import app.danskly.ui.components.LargeTitle
import app.danskly.ui.components.ListRow
import app.danskly.ui.components.LocalSpeaker
import app.danskly.ui.components.PrimaryButton
import app.danskly.ui.components.ProgressLine
import app.danskly.ui.components.SecondaryButton
import app.danskly.ui.components.SpeakPair
import app.danskly.ui.components.Subtitle
import app.danskly.ui.components.animationsOn
import app.danskly.ui.components.beatOn
import app.danskly.ui.components.shakeOn
import app.danskly.ui.theme.LocalPalette
import kotlinx.coroutines.delay

/** The «Ігри» tab: Бліц and the games, each with its record. */
@Composable
fun GamesScreen(graph: AppGraph) {
    val progress by graph.repository.progress.collectAsState()
    ScreenColumn {
        LargeTitle("Ігри", danish = "Spil")
        Subtitle("Слова твого рівня — граючись. Кожна відповідь іде в денну мету.")
        GroupedList(listOf<GameKind?>(null) + GameKind.entries) { kind ->
            if (kind == null) {
                val best = progress.blitzBest
                ListRow(R.drawable.ic_section_blitz, "Бліц", if (best > 0) "Рекорд: $best" else "Хвилина · три життя", LocalPalette.current.accent) {
                    graph.navigator.open(Route.Quiz(null))
                }
            } else {
                val best = progress.gameBest[kind.key]
                ListRow(kind.iconRes(), kind.title, best?.let { recordText(kind, it) } ?: kind.about, kind.colors.first) {
                    graph.navigator.open(Route.Game(kind))
                }
            }
        }
    }
}

/**
 * Every game in the app's own colour (its icon, timer line, score and big buttons): the accent and a lighter
 * end for gradients. Green and red stay for right and wrong.
 */
@Suppress("UnusedReceiverParameter")
private val GameKind.colors: Pair<Color, Color>
    @Composable get() = LocalPalette.current.accent.let { it to it.copy(alpha = GRADIENT_END) }

/** Each game's line icon. */
@DrawableRes
private fun GameKind.iconRes(): Int = when (this) {
    GameKind.ORDLE -> R.drawable.ic_grid
    GameKind.PAIRS -> R.drawable.ic_pairs
    GameKind.LETTERS -> R.drawable.ic_tiles
    GameKind.TRUE_FALSE -> R.drawable.ic_check
    GameKind.ARTICLES -> R.drawable.ic_tag
}

/** A record as it is shown: guesses for Ordle, a time for «Знайди пару», points for the others. */
private fun recordText(kind: GameKind, best: Int) = when {
    kind == GameKind.ORDLE -> "Рекорд: за ${plural(best, "спробу", "спроби", "спроб")}"
    kind.lowerIsBetter -> "Рекорд: $best с"
    else -> "Рекорд: $best"
}

/** One game of the «Ігри» tab. */
@Composable
fun GameScreen(graph: AppGraph, kind: GameKind) {
    when (kind) {
        GameKind.ORDLE -> OrdleGame(graph)
        GameKind.PAIRS -> PairsGame(graph)
        GameKind.LETTERS -> LettersGame(graph)
        GameKind.TRUE_FALSE -> TrueFalseGame(graph)
        // `else` (here GameKind.ARTICLES): an exhaustive `when` adds a branch no test can reach.
        else -> ArticlesGame(graph)
    }
}

// ---------- Знайди пару ----------

@Composable
private fun PairsGame(graph: AppGraph) {
    val repo = graph.repository
    val p = LocalPalette.current
    val speaker = LocalSpeaker.current
    val pool = remember { gameWords(repo.words, repo.level.number) }
    var board by remember { mutableStateOf(PairsState.start(pool, graph.random)) }
    var seconds by remember { mutableIntStateOf(0) }
    var record by remember { mutableStateOf(false) }
    // The clock counts up until the last pair is found.
    LaunchedEffect(board.words) {
        while (!board.isDone) {
            delay(TICK_MS)
            if (!board.isDone) seconds++
        }
    }
    LaunchedEffect(board.isDone) {
        if (board.isDone) record = repo.saveGame(GameKind.PAIRS, seconds)
    }
    ScreenColumn {
        LargeTitle(GameKind.PAIRS.title, danish = GameKind.PAIRS.danish, center = true)
        if (board.isDone) {
            Result(
                kind = GameKind.PAIRS,
                big = "$seconds с",
                line = "Помилок: ${board.misses}",
                record = record,
                best = repo.progress.value.gameBest[GameKind.PAIRS.key]?.let { "Рекорд: $it с" }.orEmpty(),
            ) {
                board = PairsState.start(pool, graph.random)
                seconds = 0
                record = false
            }
            return@ScreenColumn
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("$seconds с", Modifier.weight(1f).testTag("pairs-time"), color = p.ink, fontWeight = FontWeight.Bold)
            Text("Пар: ${board.matched.size} з ${board.words.size} · помилок: ${board.misses}", color = p.muted, fontSize = 14.sp, modifier = Modifier.testTag("pairs-count"))
        }
        board.tiles.chunked(COLUMNS).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { tile ->
                    val gone = board.isGone(tile)
                    val chosen = board.selected == tile.id
                    val missed = tile.id in board.lastMiss
                    val color = GameKind.PAIRS.colors.first
                    val edge = when {
                        chosen -> color
                        missed -> p.bad
                        else -> p.line
                    }
                    // A found pair shrinks away; the chosen tile lifts a little.
                    val size by animateFloatAsState(if (gone) 0f else if (chosen) CHOSEN_SCALE else 1f, spring(dampingRatio = BOUNCY), label = "tile")
                    Box(
                        Modifier
                            .weight(1f)
                            .height(TILE_HEIGHT.dp)
                            .popIn(board.words)
                            .graphicsLayer {
                                scaleX = size
                                scaleY = size
                                alpha = size.coerceIn(0f, 1f)
                            }
                            .shakeOn(if (missed) board.misses else 0)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (chosen) color.copy(alpha = CHOSEN) else p.glass)
                            .border(1.5.dp, edge, RoundedCornerShape(14.dp))
                            .clickable(enabled = !gone, role = Role.Button) {
                                if (tile.danish) speaker.speak(tile.text)
                                val before = board.matched.size
                                board = board.tap(tile.id)
                                if (board.matched.size > before) repo.recordAction()
                            }
                            .padding(6.dp)
                            .testTag("tile:${tile.text}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            tile.text,
                            color = if (tile.danish) p.ink else p.muted,
                            fontSize = 15.sp,
                            lineHeight = 18.sp,
                            fontWeight = if (tile.danish) FontWeight.SemiBold else FontWeight.Normal,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
        Text("Торкнись слова, а потім його перекладу", color = p.muted, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
    }
}

// ---------- Правда чи ні ----------

@Composable
private fun TrueFalseGame(graph: AppGraph) {
    val repo = graph.repository
    val p = LocalPalette.current
    val colors = GameKind.TRUE_FALSE.colors
    val pool = remember { gameWords(repo.words, repo.level.number) }
    var playing by remember { mutableStateOf<Boolean?>(null) }
    var game by remember { mutableStateOf(TrueFalseState()) }
    var claim by remember { mutableStateOf(TrueFalseState.claim(pool, graph.random)) }
    var seconds by remember { mutableIntStateOf(TrueFalseState.SECONDS) }
    var flash by remember { mutableStateOf<Boolean?>(null) }
    var record by remember { mutableStateOf(false) }
    LaunchedEffect(playing) {
        if (playing == true) {
            while (seconds > 0) {
                delay(TICK_MS)
                seconds--
            }
            playing = false
            record = repo.saveGame(GameKind.TRUE_FALSE, game.score)
        }
    }
    LaunchedEffect(flash, claim) {
        if (flash != null) {
            delay(FLASH_MS)
            flash = null
        }
    }
    ScreenColumn {
        LargeTitle(GameKind.TRUE_FALSE.title, danish = GameKind.TRUE_FALSE.danish, center = true)
        when (playing) {
            null -> Rules(
                GameKind.TRUE_FALSE,
                "Переклад правильний? «Так» чи «Ні».\n60 секунд · серія — більше очок",
                repo.progress.value.gameBest[GameKind.TRUE_FALSE.key],
            ) {
                game = TrueFalseState()
                seconds = TrueFalseState.SECONDS
                claim = TrueFalseState.claim(pool, graph.random)
                playing = true
            }
            true -> {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "$seconds с",
                        Modifier.weight(1f).beatOn(seconds, seconds <= HURRY).testTag("tf-time"),
                        color = if (seconds <= HURRY) p.bad else p.ink,
                        fontWeight = FontWeight.Bold,
                    )
                    if (game.multiplier > 1) Text("×${game.multiplier}  ", color = p.ok, fontWeight = FontWeight.Bold, modifier = Modifier.popIn(game.multiplier).testTag("tf-multiplier"))
                    Box(contentAlignment = Alignment.Center) {
                        Text("✓ ${game.score}", color = colors.first, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("tf-score"))
                        FloatUp(game.right, "+${game.multiplier}", p.ok)
                    }
                }
                ProgressLine(seconds / TrueFalseState.SECONDS.toFloat(), colors.first, colors.second, Modifier.padding(top = 6.dp, bottom = 24.dp))
                val edge = when (flash) {
                    true -> p.ok
                    false -> p.bad
                    null -> p.line
                }
                Box(
                    Modifier.fillMaxWidth().popIn(claim).clip(RoundedCornerShape(22.dp)).background(p.glass).border(2.dp, edge, RoundedCornerShape(22.dp)).padding(vertical = 36.dp, horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(claim.word.display, fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, color = p.ink, textAlign = TextAlign.Center, modifier = Modifier.testTag("tf-word"))
                        Text("=", fontSize = 22.sp, color = p.muted, modifier = Modifier.padding(vertical = 6.dp))
                        Text(claim.shown, fontSize = 22.sp, lineHeight = 28.sp, color = p.ink, textAlign = TextAlign.Center, modifier = Modifier.testTag("tf-shown"))
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf(false, true).forEach { yes ->
                        BigChoice(if (yes) "✓ Так" else "✗ Ні", if (yes) p.ok else p.bad, Modifier.weight(1f).testTag(if (yes) "tf-yes" else "tf-no")) {
                            val right = claim.isTrue == yes
                            repo.recordAction()
                            game = game.answer(claim, yes)
                            flash = right
                            claim = TrueFalseState.claim(pool, graph.random)
                        }
                    }
                }
            }
            else -> Result(
                kind = GameKind.TRUE_FALSE,
                big = "${game.score}",
                line = "Правильно: ${game.right} · помилок: ${game.wrong}",
                record = record,
                best = repo.progress.value.gameBest[GameKind.TRUE_FALSE.key]?.let { "Рекорд: $it" }.orEmpty(),
            ) {
                record = false
                playing = null
            }
        }
    }
}

// ---------- en чи et ----------

@Composable
private fun ArticlesGame(graph: AppGraph) {
    val repo = graph.repository
    val p = LocalPalette.current
    val speaker = LocalSpeaker.current
    val nouns = remember { ArticlesState.nouns(gameWords(repo.words, repo.level.number), repo.words) }
    var playing by remember { mutableStateOf<Boolean?>(null) }
    var game by remember { mutableStateOf(ArticlesState()) }
    var word by remember { mutableStateOf(nouns.random(graph.random)) }
    var turn by remember { mutableIntStateOf(0) }
    var record by remember { mutableStateOf(false) }
    val left = remember { Animatable(1f) }

    fun next(after: ArticlesState) {
        game = after
        if (after.isOver) {
            playing = false
            record = repo.saveGame(GameKind.ARTICLES, after.score)
        } else {
            word = nouns.filter { it != word }.ifEmpty { nouns }.random(graph.random)
            turn++
        }
    }
    // Each noun waits a little less than the last; when the bar runs out, it is a miss.
    LaunchedEffect(playing, turn) {
        if (playing == true) {
            left.snapTo(1f)
            left.animateTo(0f, tween(game.timeMs, easing = LinearEasing))
            next(game.miss())
        }
    }
    ScreenColumn {
        LargeTitle(GameKind.ARTICLES.title, danish = GameKind.ARTICLES.danish, center = true)
        when (playing) {
            null -> Rules(
                GameKind.ARTICLES,
                "Обери en чи et, поки не скінчився час.\nЩораз швидше · три життя",
                repo.progress.value.gameBest[GameKind.ARTICLES.key],
            ) {
                game = ArticlesState()
                word = nouns.random(graph.random)
                playing = true
            }
            true -> {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "♥".repeat(game.lives) + "♡".repeat(ArticlesState.LIVES - game.lives),
                        Modifier.weight(1f).shakeOn(game.lives).testTag("articles-lives"),
                        color = p.bad,
                        fontSize = 20.sp,
                    )
                    Box(contentAlignment = Alignment.Center) {
                        Text("✓ ${game.score}", color = p.accent, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("articles-score"))
                        FloatUp(game.score, "+1", p.ok)
                    }
                }
                Box(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 28.dp).height(8.dp).clip(RoundedCornerShape(4.dp)).background(p.line)) {
                    Box(Modifier.fillMaxWidth(left.value).height(8.dp).background(if (left.value < HURRY_SHARE) p.bad else p.accent))
                }
                Text(
                    word.danish,
                    fontSize = 40.sp,
                    lineHeight = 46.sp,
                    fontWeight = FontWeight.Bold,
                    color = p.ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().popIn(turn).testTag("articles-word"),
                )
                Text(word.ukrainian, color = p.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                Row(Modifier.fillMaxWidth().padding(top = 36.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Article.entries.forEach { a ->
                        BigChoice(a.text, p.accent, Modifier.weight(1f).testTag("article:${a.text}")) {
                            repo.recordAction()
                            speaker.speak(word.display)
                            next(game.answer(word, a))
                        }
                    }
                }
                if (game.lastWrong) Text("Було не так — дивись уважно", color = p.bad, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 14.dp))
            }
            else -> Result(
                kind = GameKind.ARTICLES,
                big = "${game.score}",
                line = "Слів із правильним артиклем",
                record = record,
                best = repo.progress.value.gameBest[GameKind.ARTICLES.key]?.let { "Рекорд: $it" }.orEmpty(),
            ) {
                record = false
                playing = null
            }
        }
    }
}

// ---------- Ordle ----------

/** The keyboard of Ordle, with the Danish letters where a Danish keyboard has them. */
private val KEY_ROWS = listOf("qwertyuiopå", "asdfghjklæø", "zxcvbnm")

@Composable
private fun OrdleGame(graph: AppGraph) {
    val repo = graph.repository
    val p = LocalPalette.current
    val speaker = LocalSpeaker.current
    val colors = GameKind.ORDLE.colors
    val answers = remember { Ordle.answers(repo.words) }
    // First the word of the day (kept for the day); after it, as many more words as the learner wants.
    var word by remember { mutableStateOf(Ordle.wordOfDay(answers, repo.today())) }
    var daily by remember { mutableStateOf(true) }
    val dictionary = remember { Ordle.dictionary(repo.content) }
    val saved = remember { repo.ordleToday() }
    var game by remember { mutableStateOf(OrdleState(Ordle.answerOf(word), saved?.guesses.orEmpty(), revealed = saved?.letters.orEmpty())) }
    var hint by remember { mutableStateOf(saved?.hint == true) }
    var problem by remember { mutableStateOf<GuessProblem?>(null) }
    var shakes by remember { mutableIntStateOf(0) }
    var record by remember { mutableStateOf(false) }
    fun enter() {
        problem = game.problem(dictionary)
        if (problem != null) {
            shakes++
            return
        }
        game = game.submit()
        repo.recordAction()
        if (daily) repo.saveOrdle(game.guesses, hint, game.revealed)
        if (game.isWon) record = repo.saveGame(GameKind.ORDLE, game.guesses.size)
        if (game.isOver) speaker.speak(word.display)
    }
    ScreenColumn {
        LargeTitle(GameKind.ORDLE.title, danish = GameKind.ORDLE.danish, center = true)
        Subtitle("Вгадай данське слово з ${lettersText(game.answer.length)} за ${Ordle.TRIES} спроб", center = true)
        // The board: six rows of five; a row's colours spring in when it is guessed.
        Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            repeat(Ordle.TRIES) { row ->
                val guess = game.guesses.getOrNull(row)
                val letters = guess ?: if (row == game.guesses.size) game.typed else ""
                val marks = guess?.let { Ordle.marks(it, game.answer) }
                Row(
                    Modifier.padding(bottom = 6.dp).shakeOn(if (row == game.guesses.size) shakes else 0),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // Six letters get a little narrower cells, so the row still fits.
                    val cell = if (game.answer.length > Ordle.LENGTHS.last - 1) CELL_NARROW else CELL
                    repeat(game.answer.length) { col ->
                        val letter = letters.getOrNull(col)
                        val mark = marks?.get(col)
                        // An opened letter shows faintly in the row being typed until a letter is typed there.
                        val opened = if (row == game.guesses.size && letter == null && col in game.revealed) game.answer[col] else null
                        Box(
                            Modifier
                                .size(cell.dp)
                                .popIn(mark ?: letter)
                                .clip(RoundedCornerShape(10.dp))
                                .background(mark?.let { markColor(it) } ?: p.glass)
                                .border(1.5.dp, if (mark != null) Color.Transparent else if (letter != null) colors.first else p.line, RoundedCornerShape(10.dp))
                                .testTag("cell:$row:$col"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                (letter ?: opened)?.uppercase().orEmpty(),
                                color = if (mark != null) Color.White else if (letter == null) p.muted else p.ink,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
        problem?.let { Text(problemText(it, game.answer.length), color = p.bad, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("ordle-problem")) }
        if (game.isOver) {
            OrdleEnd(word, game, record, daily) {
                word = Ordle.another(answers, word, graph.random)
                daily = false
                game = OrdleState(Ordle.answerOf(word))
                hint = false
                record = false
            }
        } else {
            // The translation as a way out, when nothing comes to mind.
            // Two kinds of help: the translation, and one letter at a time.
            if (hint) Text(word.ukrainian, color = p.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp).testTag("ordle-hint"))
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.Center) {
                if (!hint) {
                    TextButton(onClick = {
                        hint = true
                        if (daily) repo.saveOrdle(game.guesses, true, game.revealed)
                    }, Modifier.testTag("ordle-show-hint")) { Text("Переклад", color = p.accent) }
                }
                if (game.canReveal) {
                    TextButton(onClick = {
                        game = game.reveal()
                        if (daily) repo.saveOrdle(game.guesses, hint, game.revealed)
                    }, Modifier.testTag("ordle-letter")) { Text("Одна літера", color = p.accent) }
                }
            }
            OrdleKeyboard(game.keyMarks, onKey = {
                problem = null
                game = game.type(it)
            }, onBack = {
                problem = null
                game = game.back()
            }, onEnter = ::enter)
        }
    }
}

/** «3 літери», «5 літер». */
private fun lettersText(n: Int) = plural(n, "літера", "літери", "літер")

private fun problemText(problem: GuessProblem, length: Int) =
    if (problem == GuessProblem.SHORT) "Потрібно ${lettersText(length)}" else "Такого слова немає в словнику"

/** Green: right place; amber: in the word elsewhere; grey: not in it. */
private val MARK_COLORS = mapOf(
    LetterMark.RIGHT to Color(0xFF2FA84F),
    LetterMark.PLACE to Color(0xFFD4A21C),
    LetterMark.NONE to Color(0xFF4A4F5C),
)

private fun markColor(mark: LetterMark): Color = MARK_COLORS.getValue(mark)

@Composable
private fun OrdleKeyboard(marks: Map<Char, LetterMark>, onKey: (Char) -> Unit, onBack: () -> Unit, onEnter: () -> Unit) {
    val p = LocalPalette.current
    KEY_ROWS.forEachIndexed { i, row ->
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
            if (i == KEY_ROWS.lastIndex) Key("✓", Modifier.weight(WIDE_KEY).testTag("key-enter"), p.accent, onEnter)
            row.forEach { c -> Key(c.toString(), Modifier.weight(1f).testTag("key:$c"), marks[c]?.let { markColor(it) } ?: p.glass) { onKey(c) } }
            if (i == KEY_ROWS.lastIndex) Key("⌫", Modifier.weight(WIDE_KEY).testTag("key-back"), p.glass, onBack)
        }
    }
}

@Composable
private fun Key(label: String, modifier: Modifier, color: Color, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        modifier.height(KEY_HEIGHT.dp).clip(RoundedCornerShape(8.dp)).background(color).border(1.dp, p.line, RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = p.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
}

/** The end of a game: how it went, the word with its translation, and another word to play. */
@Composable
private fun OrdleEnd(word: Word, game: OrdleState, record: Boolean, daily: Boolean, onMore: () -> Unit) {
    val p = LocalPalette.current
    Glass(Modifier.fillMaxWidth().popIn(game.answer to game.isWon).testTag("ordle-end"), padding = 18.dp) {
        Text(
            if (game.isWon) "Вгадано за ${plural(game.guesses.size, "спробу", "спроби", "спроб")}!" else "Цього разу ні",
            color = p.ink,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        if (record) Text("Новий рекорд!", color = p.ok, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
        // The word, its translation and the speak buttons, one under another in the middle.
        Text(word.display, color = p.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 14.dp).testTag("ordle-word"))
        Text(word.ukrainian, color = p.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 2.dp))
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.Center) { SpeakPair(word.display) }
        if (daily) Text("Нове слово дня — завтра", color = p.muted, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
        PrimaryButton("Ще одне слово", Modifier.fillMaxWidth().padding(top = 14.dp).testTag("ordle-more"), onClick = onMore)
    }
}

// ---------- Склади слово ----------

@Composable
private fun LettersGame(graph: AppGraph) {
    val repo = graph.repository
    val p = LocalPalette.current
    val speaker = LocalSpeaker.current
    val words = remember { LettersState.words(gameWords(repo.words, repo.level.number), repo.words) }
    var game by remember { mutableStateOf<LettersState?>(null) }
    var seconds by remember { mutableIntStateOf(LettersState.SECONDS) }
    var over by remember { mutableStateOf(false) }
    var record by remember { mutableStateOf(false) }
    fun nextWord(now: LettersState) = words.filter { it != now.word }.ifEmpty { words }.random(graph.random)
    val playing = game != null && !over
    LaunchedEffect(playing) {
        if (playing) {
            while (seconds > 0) {
                delay(TICK_MS)
                seconds--
            }
            over = true
            record = repo.saveGame(GameKind.LETTERS, game!!.score)
        }
    }
    // A word made: it is said aloud, shown in green for a moment, then the next one comes.
    val made = game?.takeIf { it.isRight }
    LaunchedEffect(made) {
        if (made != null) {
            repo.recordAction()
            speaker.speak(made.word.display)
            delay(MADE_MS)
            game = made.solvedThen(nextWord(made), graph.random)
        }
    }
    ScreenColumn {
        LargeTitle(GameKind.LETTERS.title, danish = GameKind.LETTERS.danish, center = true)
        val now = game
        when {
            now == null -> Rules(
                GameKind.LETTERS,
                "Склади данське слово з літер.\n90 секунд · підказка −${LettersState.HINT_COST}",
                repo.progress.value.gameBest[GameKind.LETTERS.key],
            ) {
                seconds = LettersState.SECONDS
                over = false
                game = LettersState.start(words.random(graph.random), graph.random)
            }
            over -> Result(
                kind = GameKind.LETTERS,
                big = "${now.score}",
                line = "Слів: ${now.solved} · помилок: ${now.misses}",
                record = record,
                best = repo.progress.value.gameBest[GameKind.LETTERS.key]?.let { "Рекорд: $it" }.orEmpty(),
            ) {
                record = false
                game = null
            }
            else -> LettersBoard(now, seconds, onTap = { game = now.tap(it) }, onBack = { game = now.back() }, onHint = { game = now.hint() }) {
                game = now.skippedThen(nextWord(now), graph.random)
            }
        }
    }
}

@Composable
private fun LettersBoard(game: LettersState, seconds: Int, onTap: (Int) -> Unit, onBack: () -> Unit, onHint: () -> Unit, onSkip: () -> Unit) {
    val p = LocalPalette.current
    val colors = GameKind.LETTERS.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "$seconds с",
            Modifier.weight(1f).beatOn(seconds, seconds <= HURRY).testTag("letters-time"),
            color = if (seconds <= HURRY) p.bad else p.ink,
            fontWeight = FontWeight.Bold,
        )
        Box(contentAlignment = Alignment.Center) {
            Text("✓ ${game.score}", color = colors.first, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("letters-score"))
            FloatUp(game.solved, "+", p.ok)
        }
    }
    ProgressLine(seconds / LettersState.SECONDS.toFloat(), colors.first, colors.second, Modifier.padding(top = 6.dp, bottom = 24.dp))
    Text(game.word.ukrainian, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, color = p.ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().popIn(game.word).testTag("letters-hint"))
    game.word.article?.let { Text("${it.text} …", color = p.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) }
    // The word as typed so far, one slot per letter.
    Row(
        Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 24.dp).shakeOn(game.misses).testTag("letters-typed"),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        // Long words get narrower slots, so nine letters still fit across.
        val slot = if (game.answer.length > LONG_WORD) SLOT_NARROW else SLOT
        game.answer.indices.forEach { i ->
            val letter = game.typedText.getOrNull(i)
            val edge = if (game.isRight) p.ok else if (letter != null) p.accent else p.line
            Box(
                Modifier.size(slot.dp).popIn(letter to game.isRight).clip(RoundedCornerShape(10.dp)).background(if (game.isRight) p.ok.copy(alpha = CHOSEN) else p.glass).border(1.5.dp, edge, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) { Text(letter?.toString().orEmpty(), color = p.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
        }
    }
    game.tiles.chunked(LETTER_COLUMNS).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
            row.forEach { tile ->
                val used = tile.id in game.typed
                // A used letter sinks back and fades; it springs up again when it is free.
                val size by animateFloatAsState(if (used) USED_SCALE else 1f, spring(dampingRatio = BOUNCY), label = "letter")
                Box(
                    Modifier
                        .size(LETTER.dp)
                        .popIn(game.word)
                        .graphicsLayer {
                            scaleX = size
                            scaleY = size
                        }
                        .alpha(if (used) USED else 1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(p.glass)
                        .background(Brush.linearGradient(listOf(colors.first.copy(alpha = TINT), colors.second.copy(alpha = TINT))))
                        .border(1.5.dp, if (used) p.line else colors.first, RoundedCornerShape(14.dp))
                        .clickable(enabled = !used, role = Role.Button) { onTap(tile.id) }
                        .testTag("letter:${tile.id}"),
                    contentAlignment = Alignment.Center,
                ) { Text(tile.letter.toString(), color = p.ink, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SecondaryButton("⌫", Modifier.weight(1f).testTag("letters-back"), enabled = game.typed.isNotEmpty(), onClick = onBack)
        SecondaryButton("Підказка", Modifier.weight(2f).testTag("letters-help"), onClick = onHint)
        SecondaryButton("Далі ›", Modifier.weight(1.4f).testTag("letters-skip"), onClick = onSkip)
    }
}

// ---------- parts ----------

/** The game's line icon, white in a round of the accent, springing in. */
@Composable
private fun Hero(kind: GameKind, @DrawableRes icon: Int = kind.iconRes()) {
    Box(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 18.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(HERO.dp).popIn(icon).clip(CircleShape).background(Brush.linearGradient(listOf(kind.colors.first, kind.colors.second))),
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(icon), contentDescription = null, tint = Color.White, modifier = Modifier.size(HERO_ICON.dp)) }
    }
}

@Composable
private fun Rules(kind: GameKind, text: String, best: Int?, onStart: () -> Unit) {
    val p = LocalPalette.current
    Hero(kind)
    Glass(Modifier.fillMaxWidth(), padding = 18.dp) {
        Text(text, color = p.ink, fontSize = 16.sp, lineHeight = 23.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
    Box(Modifier.fillMaxWidth().padding(top = 16.dp), contentAlignment = Alignment.Center) {
        Text(
            best?.let { "Твій рекорд: ${recordText(kind, it).removePrefix("Рекорд: ")}" } ?: "Рекорду ще немає — постав перший!",
            Modifier.clip(RoundedCornerShape(50)).background(kind.colors.first.copy(alpha = CHOSEN)).padding(horizontal = 16.dp, vertical = 8.dp),
            color = p.ink,
            fontWeight = FontWeight.SemiBold,
        )
    }
    PrimaryButton("Старт", Modifier.fillMaxWidth().padding(top = 20.dp).testTag("game-start"), onClick = onStart)
}

@Composable
private fun Result(kind: GameKind, big: String, line: String, record: Boolean, best: String, onAgain: () -> Unit) {
    val p = LocalPalette.current
    Hero(kind, if (record) R.drawable.ic_trophy else R.drawable.ic_target)
    Text(
        big,
        fontSize = 60.sp,
        fontWeight = FontWeight.Bold,
        color = kind.colors.first,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().popIn(big).testTag("game-result"),
    )
    Text(line, color = p.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Text(
        if (record) "Новий рекорд!" else best,
        color = if (record) p.ok else p.muted,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).popIn(record),
    )
    PrimaryButton("Ще раз", Modifier.fillMaxWidth().padding(top = 24.dp).testTag("game-again"), onClick = onAgain)
}

/**
 * A spring-in each time [key] changes (and when first shown): from a little smaller and see-through to full
 * size. Still when animations are off.
 */
@Composable
private fun Modifier.popIn(key: Any?): Modifier {
    val moving = animationsOn()
    val shown = remember { Animatable(1f) }
    LaunchedEffect(key) {
        if (moving) {
            shown.snapTo(0f)
            shown.animateTo(1f, spring(dampingRatio = BOUNCY, stiffness = Spring.StiffnessMediumLow))
        }
    }
    return graphicsLayer {
        val size = POP_FROM + (1f - POP_FROM) * shown.value
        scaleX = size
        scaleY = size
        alpha = shown.value.coerceIn(0f, 1f)
    }
}

/** A small «+1» that rises from the score and fades each time [key] grows. */
@Composable
private fun FloatUp(key: Int, text: String, color: Color) {
    val moving = animationsOn()
    val first = remember { key }
    val rise = remember { Animatable(1f) }
    LaunchedEffect(key) {
        if (moving && key != first) {
            rise.snapTo(0f)
            rise.animateTo(1f, tween(FLOAT_MS))
        }
    }
    val distance = with(LocalDensity.current) { FLOAT_UP.dp.toPx() }
    Text(
        text,
        color = color,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.graphicsLayer {
            translationY = -rise.value * distance
            alpha = 1f - rise.value
        },
    )
}

@Composable
private fun BigChoice(text: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .height(CHOICE_HEIGHT.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(color.copy(alpha = CHOICE_TINT))
            .border(1.5.dp, color, RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = LocalPalette.current.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

private const val TICK_MS = 1000L
private const val FLASH_MS = 350L
private const val HURRY = 10
private const val HURRY_SHARE = 0.3f
private const val MADE_MS = 700L
private const val CELL = 54
private const val CELL_NARROW = 46
private const val KEY_HEIGHT = 48
private const val WIDE_KEY = 1.6f

private const val BOUNCY = 0.55f
private const val CHOSEN_SCALE = 1.06f
private const val USED_SCALE = 0.85f
private const val POP_FROM = 0.7f
private const val HERO = 96
private const val HERO_ICON = 44
private const val GRADIENT_END = 0.6f
private const val TINT = 0.16f
private const val FLOAT_MS = 600
private const val FLOAT_UP = 26
private const val SLOT = 36
private const val SLOT_NARROW = 30
private const val LONG_WORD = 7
private const val LETTER = 52
private const val LETTER_COLUMNS = 5
private const val USED = 0.3f
private const val COLUMNS = 3
private const val TILE_HEIGHT = 76
private const val CHOSEN = 0.18f
private const val CHOICE_HEIGHT = 72
private const val CHOICE_TINT = 0.14f
