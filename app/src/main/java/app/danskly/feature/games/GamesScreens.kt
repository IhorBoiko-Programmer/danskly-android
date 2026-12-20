package app.danskly.feature.games

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.core.games.ArticlesState
import app.danskly.core.games.GameKind
import app.danskly.core.games.PairsState
import app.danskly.core.games.TrueFalseState
import app.danskly.core.games.gameWords
import app.danskly.core.model.Article
import app.danskly.core.navigation.Route
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.GroupedList
import app.danskly.ui.components.LargeTitle
import app.danskly.ui.components.ListRow
import app.danskly.ui.components.LocalSpeaker
import app.danskly.ui.components.PrimaryButton
import app.danskly.ui.components.ProgressLine
import app.danskly.ui.components.SecondaryButton
import app.danskly.ui.components.Subtitle
import app.danskly.ui.components.beatOn
import app.danskly.ui.components.shakeOn
import app.danskly.ui.theme.LocalPalette
import app.danskly.ui.theme.TileColors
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
                ListRow("⚡", "Бліц", if (best > 0) "Рекорд: $best" else "Хвилина, три життя, якомога більше слів", TileColors.quiz.first) {
                    graph.navigator.open(Route.Quiz(null))
                }
            } else {
                val best = progress.gameBest[kind.key]
                ListRow(kind.emoji, kind.title, best?.let { recordText(kind, it) } ?: kind.about, TileColors.quiz.first) {
                    graph.navigator.open(Route.Game(kind))
                }
            }
        }
    }
}

/** A record as it is shown: a time for «Знайди пару», points for the others. */
private fun recordText(kind: GameKind, best: Int) = if (kind.lowerIsBetter) "Рекорд: $best с" else "Рекорд: $best"

/** One game of the «Ігри» tab. */
@Composable
fun GameScreen(graph: AppGraph, kind: GameKind) {
    when (kind) {
        GameKind.PAIRS -> PairsGame(graph)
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
        LargeTitle(GameKind.PAIRS.title, danish = GameKind.PAIRS.danish)
        if (board.isDone) {
            Result(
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
            Text("⏱ $seconds с", Modifier.weight(1f).testTag("pairs-time"), color = p.ink, fontWeight = FontWeight.Bold)
            Text("Пар: ${board.matched.size} з ${board.words.size} · помилок: ${board.misses}", color = p.muted, fontSize = 14.sp, modifier = Modifier.testTag("pairs-count"))
        }
        board.tiles.chunked(COLUMNS).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { tile ->
                    val gone = board.isGone(tile)
                    val chosen = board.selected == tile.id
                    val missed = tile.id in board.lastMiss
                    val edge = when {
                        chosen -> p.accent
                        missed -> p.bad
                        else -> p.line
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .height(TILE_HEIGHT.dp)
                            .alpha(if (gone) 0f else 1f)
                            .shakeOn(if (missed) board.misses else 0)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (chosen) p.accent.copy(alpha = CHOSEN) else p.glass)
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
        LargeTitle(GameKind.TRUE_FALSE.title, danish = GameKind.TRUE_FALSE.danish)
        when (playing) {
            null -> Rules(
                "Бачиш слово й переклад — тисни «Так», якщо правильно, «Ні», якщо ні. 60 секунд. Кожні ${TrueFalseState.STEP} правильних поспіль — множник очок більший.",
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
                        "⏱ $seconds с",
                        Modifier.weight(1f).beatOn(seconds, seconds <= HURRY).testTag("tf-time"),
                        color = if (seconds <= HURRY) p.bad else p.ink,
                        fontWeight = FontWeight.Bold,
                    )
                    if (game.multiplier > 1) Text("×${game.multiplier}  ", color = p.ok, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("tf-multiplier"))
                    Text("✅ ${game.score}", color = TileColors.quiz.first, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("tf-score"))
                }
                ProgressLine(seconds / TrueFalseState.SECONDS.toFloat(), TileColors.quiz.first, TileColors.quiz.second, Modifier.padding(top = 6.dp, bottom = 24.dp))
                val edge = when (flash) {
                    true -> p.ok
                    false -> p.bad
                    null -> p.line
                }
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(p.glass).border(2.dp, edge, RoundedCornerShape(22.dp)).padding(vertical = 36.dp, horizontal = 16.dp),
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
        LargeTitle(GameKind.ARTICLES.title, danish = GameKind.ARTICLES.danish)
        when (playing) {
            null -> Rules(
                "Іменник з’являється без артикля — обери en чи et, поки не скінчився час. З кожним словом часу менше. Три життя.",
                repo.progress.value.gameBest[GameKind.ARTICLES.key],
            ) {
                game = ArticlesState()
                word = nouns.random(graph.random)
                playing = true
            }
            true -> {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "❤️".repeat(game.lives) + "🤍".repeat(ArticlesState.LIVES - game.lives),
                        Modifier.weight(1f).shakeOn(game.lives).testTag("articles-lives"),
                    )
                    Text("🔤 ${game.score}", color = TileColors.quiz.first, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("articles-score"))
                }
                Box(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 28.dp).height(8.dp).clip(RoundedCornerShape(4.dp)).background(p.line)) {
                    Box(Modifier.fillMaxWidth(left.value).height(8.dp).background(if (left.value < HURRY_SHARE) p.bad else TileColors.quiz.first))
                }
                Text(
                    word.danish,
                    fontSize = 40.sp,
                    lineHeight = 46.sp,
                    fontWeight = FontWeight.Bold,
                    color = p.ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().testTag("articles-word"),
                )
                Text(word.ukrainian, color = p.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                Row(Modifier.fillMaxWidth().padding(top = 36.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Article.entries.forEach { a ->
                        BigChoice(a.text, TileColors.quiz.first, Modifier.weight(1f).testTag("article:${a.text}")) {
                            repo.recordAction()
                            speaker.speak(word.display)
                            next(game.answer(word, a))
                        }
                    }
                }
                if (game.lastWrong) Text("Було не так — дивись уважно", color = p.bad, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 14.dp))
            }
            else -> Result(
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

// ---------- parts ----------

@Composable
private fun Rules(text: String, best: Int?, onStart: () -> Unit) {
    val p = LocalPalette.current
    Subtitle(text)
    Text(
        best?.let { "🏆 Твій рекорд: $it" } ?: "Рекорду ще немає — постав перший!",
        Modifier.padding(top = 8.dp),
        color = p.ink,
        fontWeight = FontWeight.SemiBold,
    )
    PrimaryButton("Старт", Modifier.fillMaxWidth().padding(top = 20.dp).testTag("game-start"), onClick = onStart)
}

@Composable
private fun Result(big: String, line: String, record: Boolean, best: String, onAgain: () -> Unit) {
    val p = LocalPalette.current
    Text(
        big,
        fontSize = 56.sp,
        fontWeight = FontWeight.Bold,
        color = TileColors.quiz.first,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp).testTag("game-result"),
    )
    Text(line, color = p.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Text(
        if (record) "🏆 Новий рекорд!" else best,
        color = if (record) p.ok else p.muted,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    )
    PrimaryButton("Ще раз", Modifier.fillMaxWidth().padding(top = 24.dp).testTag("game-again"), onClick = onAgain)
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
private const val COLUMNS = 3
private const val TILE_HEIGHT = 76
private const val CHOSEN = 0.18f
private const val CHOICE_HEIGHT = 72
private const val CHOICE_TINT = 0.14f
