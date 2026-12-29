package app.danskly.feature.today

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.R
import app.danskly.core.exercise.ExerciseType
import app.danskly.core.learning.LearningRepository
import app.danskly.core.learning.Recall
import app.danskly.core.model.DailyTask
import app.danskly.core.model.LabeledExample
import app.danskly.core.model.Word
import app.danskly.core.navigation.Route
import app.danskly.core.text.TextTools
import app.danskly.feature.words.CardMode
import app.danskly.feature.words.Direction
import app.danskly.feature.words.RecallCard
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.ExampleRow
import app.danskly.ui.components.Flame
import app.danskly.ui.components.Glass
import app.danskly.ui.components.GoalRing
import app.danskly.ui.components.GroupedList
import app.danskly.ui.components.HighlightedText
import app.danskly.ui.components.LargeTitle
import app.danskly.ui.components.ListRow
import app.danskly.ui.components.LocalSpeaker
import app.danskly.ui.components.PrimaryButton
import app.danskly.ui.components.ProgressLine
import app.danskly.ui.components.ResultMark
import app.danskly.ui.components.SecondaryButton
import app.danskly.ui.components.SectionTitle
import app.danskly.ui.components.SpeakPair
import app.danskly.ui.components.StageLine
import app.danskly.ui.components.StepMark
import app.danskly.ui.components.Subtitle
import app.danskly.ui.theme.LocalPalette
import app.danskly.ui.theme.TileColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

private data class TodayItem(val task: DailyTask, val icon: String, val title: String, val subtitle: String, val route: Route)

@Composable
fun TodayScreen(graph: AppGraph, date: LocalDate = LocalDate.now()) {
    val repo = graph.repository
    val progress by repo.progress.collectAsState()
    // Read while progress is read above, so it follows every change; 0 once the streak is lost.
    val streak = remember(progress) { repo.currentStreak() }
    val p = LocalPalette.current
    val log = repo.todayLog()
    val (due, fresh) = repo.reviewCounts()
    val (section, rule) = repo.ruleOfDay()
    val text = repo.textOfDay()
    val items = listOf(
        TodayItem(DailyTask.REVIEW, "🔁", "Повторити слова", if (due + fresh > 0) "$due на повторення · $fresh нових" else "На сьогодні все повторено", Route.Review),
        TodayItem(DailyTask.RULE, "🧩", "Правило дня", repo.content.grammar[section].rules[rule].title, Route.Rule(section, rule)),
        TodayItem(DailyTask.EXERCISE, "🎲", "Вправа дня", "10 завдань різних типів", Route.Exercise(ExerciseType.MIX)),
        TodayItem(DailyTask.READING, "📖", "Текст дня", repo.content.reading[text].title, Route.Reading(text)),
    )
    ScreenColumn {
        LargeTitle("Сьогодні", danish = "I dag")
        Subtitle(date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.forLanguageTag("uk"))))
        // One card for the day: the goal is the four tasks below; the ring fills with each of them.
        val left = remember(progress) { repo.tasksLeft() }
        val done = items.size - left.size
        Glass(Modifier.padding(bottom = 12.dp).testTag("today-summary"), padding = 18.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GoalRing(done, items.size, p.accent, p.ok, size = 72.dp)
                Column(Modifier.padding(start = 16.dp).weight(1f)) {
                    Text(
                        if (left.isEmpty()) "Мету дня виконано" else "Мета дня: усі ${items.size} завдання",
                        color = if (left.isEmpty()) p.ok else p.ink,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (left.isEmpty()) "День зараховано в серію" else "Залишилось завдань: ${left.size}",
                        color = if (left.isEmpty()) p.ok else p.muted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 2.dp).testTag("streak-rule"),
                    )
                    // The streak only once there is one, with the flame.
                    if (streak > 0) {
                        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Flame(streak, 15.sp)
                            Text(" серія: ${TextTools.days(streak)}${if (progress.freezes > 0) " · заморозки: ${progress.freezes}" else ""}", color = p.muted, maxLines = 1)
                        }
                    }
                }
            }
        }
        FreezeNote(repo, progress)
        // Numbered like the session on the home screen: a tick once done, the next one in the theme's colour.
        val next = items.firstOrNull { it.task in left }
        GroupedList(items.withIndex().toList()) { (i, item) ->
            val done = item.task !in left
            ListRow(R.drawable.ic_section_sun, item.title, item.subtitle, lead = { StepMark("${i + 1}", done, current = item == next, size = 36.dp) }) { graph.navigator.open(item.route) }
        }
        // Yesterday's mistakes, when there are some to go over today.
        val mistakes = remember(progress) { repo.dueMistakes().size }
        if (mistakes > 0) {
            SectionTitle("Додатково")
            GroupedList(listOf(mistakes)) { n ->
                ListRow(R.drawable.ic_repeat, "Мої помилки", "На сьогодні: $n", lead = { StepMark("+", done = false, current = false, size = 36.dp) }) { graph.navigator.open(Route.Mistakes) }
            }
        }
    }
}

/** Spaced-repetition session: due words first, then today's new words. */
@Composable
fun ReviewScreen(graph: AppGraph) {
    val repo = graph.repository
    val p = LocalPalette.current
    val speaker = LocalSpeaker.current
    val settings = repo.progress.collectAsState().value.settings
    val autoSpeak = settings.autoSpeak && !settings.recallCards
    // Today's list stays the same all day: coming back goes on from the next word, not from a new list.
    val queue = remember { repo.reviewLeft().toMutableList() }
    val total = remember { repo.todaysReview().size }
    // Words still to answer when the screen opened: none means today's list was already done.
    val toGo = remember { queue.size }
    var done by remember { mutableStateOf(total - queue.size) }
    var flipped by remember { mutableStateOf(false) }
    var current by remember { mutableStateOf(queue.firstOrNull()) }

    ScreenColumn {
        val word = current
        if (word == null) {
            if (toGo > 0) LaunchedEffect(Unit) { repo.markDone(DailyTask.REVIEW) }
            ResultMark(R.drawable.ic_check, Modifier.padding(top = 24.dp, bottom = 8.dp))
            Text(
                if (toGo > 0) "Готово!" else "Усе повторено",
                Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
                fontSize = 32.sp,
                lineHeight = 38.sp,
                fontWeight = FontWeight.Bold,
                color = LocalPalette.current.ink,
                textAlign = TextAlign.Center,
            )
            Subtitle(if (toGo > 0) "Ти пройшов $total слів. Наступні повторення з’являться завтра." else "На сьогодні все повторено. Можеш узяти нову тему в розділі «Слова».", center = true)
            PrimaryButton("Зробити вправу дня", Modifier.fillMaxWidth()) { graph.navigator.open(Route.Exercise(ExerciseType.MIX)) }
            return@ScreenColumn
        }
        // The card asks in Ukrainian, so the Danish word is said only once it is turned over.
        val fromDanish = settings.cardsFromDanish
        if (autoSpeak && (flipped || fromDanish)) LaunchedEffect(word, done) { speaker.speak(word.display) }
        // The same choice as in the cards; a changed way puts this word at the end, so it can't be peeked at.
        fun later() {
            queue.removeAt(0)
            queue.add(word)
            current = queue.first()
            flipped = false
        }
        CardMode(settings.recallCards, Modifier.padding(bottom = 6.dp)) { write ->
            if (write != settings.recallCards) {
                repo.updateSettings { it.copy(recallCards = write) }
                later()
            }
        }
        Direction(fromDanish) {
            repo.updateSettings { it.copy(cardsFromDanish = !it.cardsFromDanish) }
            later()
        }
        ProgressLine(done / total.toFloat(), p.accent, p.accent.copy(alpha = 0.6f))
        Subtitle("$done з $total" + if (word.danish !in repo.progress.value.cards) " · нове слово" else "", Modifier.padding(top = 6.dp), center = true)
        val example = repo.content.details[word.danish]?.examples?.firstOrNull()
        // Recall: the learner says or types the word first, as in the cards.
        if (settings.recallCards) {
            RecallCard(graph, word, example, fromDanish) { answer ->
                repo.grade(word, answer)
                queue.removeAt(0)
                // «Важко»: once more at the end of today's review.
                if (answer == Recall.HARD) queue.add(word) else done++
                current = queue.firstOrNull()
            }
            return@ScreenColumn
        }
        FlipCard(word, flipped, example, fromDanish) { flipped = !flipped }
        HiddenUntil(flipped || fromDanish, Modifier.padding(vertical = 12.dp)) { SpeakPair(word.display, big = true) }
        if (flipped) {
            SecondaryButton("Усі форми й приклади ›", Modifier.fillMaxWidth().padding(bottom = 8.dp)) { graph.navigator.open(Route.WordDetails(word.danish)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // Not known: the word goes back to the first box (it comes again soon) and the next word shows.
            SecondaryButton("✗ Не знаю", Modifier.weight(1f), enabled = flipped, tint = p.bad) {
                repo.grade(word, correct = false)
                queue.removeAt(0)
                done++
                flipped = false
                current = queue.firstOrNull()
            }
            SecondaryButton("✓ Знаю", Modifier.weight(1f), enabled = flipped, tint = p.ok) {
                repo.grade(word, correct = true)
                queue.removeAt(0)
                done++
                flipped = false
                current = queue.firstOrNull()
            }
        }
    }
}

/**
 * Keeps its place but shows (and can be pressed or read out) only once [shown]: the buttons that say the Danish
 * word wait until the card is turned, so nothing below the card moves.
 */
@Composable
fun HiddenUntil(shown: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .testTag(if (shown) "speak-shown" else "speak-hidden")
            .fillMaxWidth()
            .alpha(if (shown) 1f else 0f)
            .then(if (shown) Modifier else Modifier.clearAndSetSemantics {}.pointerInput(Unit) { blockTouches() }),
        contentAlignment = Alignment.Center,
    ) { content() }
}

private suspend fun PointerInputScope.blockTouches() = awaitPointerEventScope {
    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
}

/**
 * Ukrainian on the front, the Danish word on the back (the same way round as writing it, so neither way
 * gives the answer away); it turns over like a real card.
 * The card has the colour of the word's topic group: lighter on the front, deeper on the back.
 */
@Composable
fun FlipCard(word: Word, flipped: Boolean, example: LabeledExample?, fromDanish: Boolean, onFlip: () -> Unit) {
    // A new word starts on the side it should show, with no turn: turning back from the last word's
    // translation would flash the new word's translation for a moment. Only a tap on the same word turns it.
    val turn = remember(word) { Animatable(if (flipped) HALF_TURN else 0f) }
    LaunchedEffect(turn, flipped) { turn.animateTo(if (flipped) HALF_TURN else 0f, tween(FLIP_MS)) }
    // Past the middle of the turn the back is showing. Read once per side, not on every frame of the turn.
    val backShowing by remember(turn) { derivedStateOf { turn.value > HALF_TURN / 2 } }
    val p = LocalPalette.current
    val shape = RoundedCornerShape(24.dp)
    // Plain glass like the home tiles, with an outline in the theme's colour (green theme, green card). Both sides are laid out at once,
    // so the card keeps one height through the turn and nothing below it jumps; the angle is only drawn.
    Box(
        Modifier
            .padding(top = 4.dp)
            .fillMaxWidth()
            .graphicsLayer {
                rotationY = turn.value
                cameraDistance = CAMERA_DISTANCE * density
                // The card lifts a little towards the learner in the middle of the turn.
                val lift = 1f + LIFT * sin(turn.value / HALF_TURN * PI.toFloat())
                scaleX = lift
                scaleY = lift
            }
            .clip(shape)
            .background(p.glass)
            .border(1.5.dp, p.accent.copy(alpha = EDGE), shape)
            .clickable(onClickLabel = "Перевернути картку", onClick = onFlip)
            .padding(vertical = 48.dp, horizontal = 20.dp)
            .testTag("flip-card"),
        contentAlignment = Alignment.Center,
    ) {
        CardSide(visible = !backShowing, Modifier.graphicsLayer { alpha = if (turn.value > HALF_TURN / 2) 0f else 1f }) {
            // The word's level (A1–A2, A2–B1, B2+) above it; the learner's own words once it is known.
            if (word.hasLevel) Box(Modifier.padding(bottom = 12.dp)) { app.danskly.feature.words.LevelPill(word.level) }
            // A long phrase gets a smaller size, so it fits on two lines instead of four.
            val front = if (fromDanish) word.display else word.ukrainian
            val size = if (front.length > LONG_PHRASE) 28 else 34
            Text(front, fontSize = size.sp, lineHeight = (size * 1.25f).sp, fontWeight = FontWeight.Bold, color = p.ink, textAlign = TextAlign.Center)
            Text(if (fromDanish) "торкнись, щоб побачити переклад" else "торкнись, щоб побачити данською", color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        }
        // The back is mirrored once more, so its text reads normally.
        CardSide(
            visible = backShowing,
            Modifier.graphicsLayer {
                rotationY = HALF_TURN
                alpha = if (turn.value > HALF_TURN / 2) 1f else 0f
            },
        ) {
            val (big, small) = if (fromDanish) word.ukrainian to word.display else word.display to word.ukrainian
            val size = if (big.length > LONG_PHRASE) 28 else 34
            Text(big, fontSize = size.sp, lineHeight = (size * 1.25f).sp, fontWeight = FontWeight.Bold, color = p.ink, textAlign = TextAlign.Center)
            Text(small, color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
            example?.let {
                Text(it.danish, color = p.ink, fontSize = 15.sp, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 14.dp).testTag("card-example"))
                Text(it.ukrainian, color = p.muted, fontSize = 13.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

/** One side of [FlipCard]: always laid out, but only the side facing the learner can be read out or found. */
@Composable
private fun CardSide(visible: Boolean, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.then(if (visible) Modifier else Modifier.clearAndSetSemantics {}),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

/** One grammar rule, e.g. the rule of the day. */
@Composable
fun RuleScreen(graph: AppGraph, section: Int, rule: Int) {
    val repo = graph.repository
    val s = repo.content.grammar[section]
    val r = s.rules[rule]
    LaunchedEffect(section, rule) {
        if (repo.ruleOfDay() == section to rule && DailyTask.RULE !in repo.todayLog().done) repo.recordAction(DailyTask.RULE)
    }
    val progress by repo.progress.collectAsState()
    val level = remember(progress) { repo.ruleLevel(section, rule) }
    ScreenColumn {
        Subtitle(s.title, Modifier.padding(bottom = 0.dp))
        LargeTitle(r.title)
        RuleLevel(level)
        Glass(padding = 16.dp) {
            HighlightedText(r.body, modifier = Modifier.padding(bottom = 8.dp))
            r.examples.forEach { ExampleRow(it.danish, it.ukrainian) }
        }
        SecondaryButton("Усі правила розділу «${s.title}»", Modifier.fillMaxWidth().padding(top = 12.dp)) { graph.navigator.open(Route.GrammarSection(section)) }
        // Practice of this very rule: its own sentences, plus tasks the AI makes for it.
        PrimaryButton("Потренувати це правило", Modifier.fillMaxWidth().padding(top = 10.dp)) { graph.navigator.open(Route.RulePractice(section, rule)) }
    }
}


/** The rule's level, named like a word's: it grows with practice spread over days. */
@Composable
private fun RuleLevel(level: Int) {
    StageLine("Рівень правила", level, Modifier.padding(bottom = 12.dp).testTag("rule-level"))
}

private const val HALF_TURN = 180f
private const val LIFT = 0.06f
private const val FLIP_MS = 420
private const val CAMERA_DISTANCE = 14f
private const val EDGE = 0.45f
private const val LONG_PHRASE = 16

/** Says when a streak freeze saved the streak today, or will save it once the learner does something today. */
@Composable
private fun FreezeNote(repo: app.danskly.core.learning.LearningRepository, progress: app.danskly.core.model.Progress) {
    val (saved, risk) = remember(progress) { repo.freezeSavedToday() to repo.daysToFreeze() }
    val text = when {
        saved -> "Заморозка зберегла твою серію. Нова з’являється за кожні 7 днів поспіль."
        risk > 0 -> "Пропущено: ${TextTools.days(risk)}. Виконай сьогодні всі завдання, і заморозка збереже серію."
        else -> null
    }
    text?.let { app.danskly.ui.components.Note(it, Modifier.padding(bottom = 12.dp).testTag("freeze-note")) }
}
