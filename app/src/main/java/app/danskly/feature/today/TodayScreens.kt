package app.danskly.feature.today

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.core.exercise.ExerciseType
import app.danskly.core.learning.LearningRepository
import app.danskly.core.model.DailyTask
import app.danskly.core.model.LabeledExample
import app.danskly.core.model.Word
import app.danskly.core.navigation.Route
import app.danskly.feature.words.topicColor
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
import app.danskly.ui.components.SecondaryButton
import app.danskly.ui.components.SectionTitle
import app.danskly.ui.components.SpeakPair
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
    val due = repo.dueWords().size
    val fresh = repo.newWordsToday().size
    val (section, rule) = repo.ruleOfDay()
    val text = repo.textOfDay()
    val goal = LearningRepository.DAILY_GOAL
    val items = listOf(
        TodayItem(DailyTask.REVIEW, "🔁", "Повторити слова", if (due + fresh > 0) "$due на повторення · $fresh нових" else "На сьогодні все повторено", Route.Review),
        TodayItem(DailyTask.RULE, "🧩", "Правило дня", repo.content.grammar[section].rules[rule].title, Route.Rule(section, rule)),
        TodayItem(DailyTask.EXERCISE, "🎲", "Вправа дня", "10 завдань різних типів", Route.Exercise(ExerciseType.MIX)),
        TodayItem(DailyTask.READING, "📖", "Текст дня", repo.content.reading[text].title, Route.Reading(text)),
    )
    ScreenColumn {
        LargeTitle("Сьогодні", danish = "I dag")
        Subtitle(date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.forLanguageTag("uk"))))
        // One card for the day: the goal ring, the streak and a bar for each of the four tasks.
        val left = remember(progress) { repo.tasksLeft() }
        Glass(Modifier.padding(bottom = 12.dp).testTag("today-summary"), padding = 18.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GoalRing(log.actions, goal, TileColors.today.first, p.ok, size = 72.dp)
                Column(Modifier.padding(start = 16.dp).weight(1f)) {
                    Text(
                        if (log.actions >= goal) "Денну мету виконано!" else "Ще ${goal - log.actions} дій до денної мети",
                        color = if (log.actions >= goal) p.ok else p.ink,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    // The streak only once there is one, with the flame.
                    if (streak > 0) {
                        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Flame(streak, 15.sp)
                            Text(" серія $streak дн.${if (progress.freezes > 0) " · 🧊 ${progress.freezes}" else ""}", color = p.muted, maxLines = 1)
                        }
                    }
                }
            }
            // The day joins the streak once all four tasks are done.
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items.forEach { item ->
                    Box(
                        Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (item.task in left) p.line else p.ok),
                    )
                }
            }
            Text(
                if (left.isEmpty()) "🔥 Усі завдання виконано — день зараховано в серію!" else "Завдання дня: ${items.size - left.size} з ${items.size} · виконай усі, і серія зросте",
                color = if (left.isEmpty()) p.ok else p.muted,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 8.dp).testTag("streak-rule"),
            )
        }
        FreezeNote(repo, progress)
        GroupedList(items) { item ->
            val done = item.task !in left
            ListRow(if (done) "✅" else item.icon, item.title, item.subtitle, if (done) p.ok else TileColors.today.first) { graph.navigator.open(item.route) }
        }
        // Yesterday's mistakes, when there are some to go over today.
        val mistakes = remember(progress) { repo.dueMistakes().size }
        if (mistakes > 0) {
            SectionTitle("Ще на сьогодні", "Mere i dag")
            GroupedList(listOf(mistakes)) { n ->
                ListRow("🔁", "Мої помилки", "Сьогодні повертається: $n", TileColors.today.first, danish = "Mine fejl") { graph.navigator.open(Route.Mistakes) }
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
    val autoSpeak = repo.progress.collectAsState().value.settings.autoSpeak
    val queue = remember { (repo.dueWords().shuffled(graph.random).take(MAX_DUE) + repo.newWordsToday()).toMutableList() }
    val total = remember { queue.size }
    var done by remember { mutableStateOf(0) }
    var flipped by remember { mutableStateOf(false) }
    var current by remember { mutableStateOf(queue.firstOrNull()) }

    ScreenColumn {
        val word = current
        if (word == null) {
            if (total > 0) LaunchedEffect(Unit) { repo.markDone(DailyTask.REVIEW) }
            Text("🎉", Modifier.fillMaxWidth().padding(top = 24.dp), fontSize = 64.sp, textAlign = TextAlign.Center)
            LargeTitle(if (total > 0) "Готово!" else "Усе повторено", Modifier.fillMaxWidth())
            Subtitle(if (total > 0) "Ти пройшов $total слів. Наступні повторення з’являться завтра." else "Слів на повторення немає. Можеш узяти нову тему в розділі «Слова».", center = true)
            PrimaryButton("Зробити вправу дня", Modifier.fillMaxWidth()) { graph.navigator.open(Route.Exercise(ExerciseType.MIX)) }
            return@ScreenColumn
        }
        if (autoSpeak && !flipped) LaunchedEffect(word, done) { speaker.speak(word.display) }
        ProgressLine(done / total.toFloat(), p.accent, p.accent.copy(alpha = 0.6f))
        Subtitle("$done з $total" + if (word.danish !in repo.progress.value.cards) " · нове слово" else "", Modifier.padding(top = 6.dp), center = true)
        FlipCard(word, flipped, topicColor(repo, word.topic), repo.content.details[word.danish]?.examples?.firstOrNull()) { flipped = !flipped }
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center) { SpeakPair(word.display, big = true) }
        if (flipped) {
            SecondaryButton("Усі форми й приклади ›", Modifier.fillMaxWidth().padding(bottom = 8.dp)) { graph.navigator.open(Route.WordDetails(word.danish)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("🔁 Ще раз", Modifier.weight(1f), enabled = flipped, tint = TileColors.today.first) {
                repo.grade(word, correct = false)
                queue.add(queue.removeAt(0))
                flipped = false
                current = queue.first()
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
 * Danish on the front, translation on the back; it turns over like a real card.
 * The card has the colour of the word's topic group: lighter on the front, deeper on the back.
 */
@Composable
fun FlipCard(word: Word, flipped: Boolean, color: Color, example: LabeledExample? = null, onFlip: () -> Unit) {
    val turn by animateFloatAsState(if (flipped) HALF_TURN else 0f, tween(FLIP_MS), label = "flip")
    // Past the middle of the turn the back is showing; it is mirrored once more so its text reads normally.
    val backShowing = turn > HALF_TURN / 2
    val p = LocalPalette.current
    val shape = RoundedCornerShape(24.dp)
    // See-through like the home tiles: the card's glass with a wash of the topic colour, a little stronger on the back.
    val wash = if (backShowing) BACK_WASH else FRONT_WASH
    val colors = listOf(color.copy(alpha = wash / 2), p.glass, color.copy(alpha = wash))
    Box(
        Modifier
            .padding(top = 4.dp)
            .fillMaxWidth()
            .graphicsLayer {
                rotationY = turn
                cameraDistance = CAMERA_DISTANCE * density
                // The card lifts a little towards the learner in the middle of the turn.
                val lift = 1f + LIFT * sin(turn / HALF_TURN * PI.toFloat())
                scaleX = lift
                scaleY = lift
            }
            .clip(shape)
            .background(Brush.linearGradient(colors))
            .border(1.dp, color.copy(alpha = EDGE), shape)
            .clickable(onClickLabel = "Перевернути картку", onClick = onFlip)
            .padding(vertical = 48.dp, horizontal = 20.dp)
            .testTag("flip-card"),
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.graphicsLayer { rotationY = if (backShowing) HALF_TURN else 0f }, horizontalAlignment = Alignment.CenterHorizontally) {
            if (backShowing) {
                Text(word.ukrainian, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold, color = p.ink, textAlign = TextAlign.Center)
                Text(word.topic, color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                example?.let {
                    Text(it.danish, color = p.ink, fontSize = 15.sp, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 14.dp).testTag("card-example"))
                    Text(it.ukrainian, color = p.muted, fontSize = 13.sp, textAlign = TextAlign.Center)
                }
            } else {
                Text(word.display, fontSize = 36.sp, lineHeight = 45.sp, fontWeight = FontWeight.Bold, color = p.ink, textAlign = TextAlign.Center)
                Text("торкнись, щоб побачити переклад", color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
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
    ScreenColumn {
        Subtitle(s.title, Modifier.padding(bottom = 0.dp))
        LargeTitle(r.title)
        Glass(padding = 16.dp) {
            HighlightedText(r.body, modifier = Modifier.padding(bottom = 8.dp))
            r.examples.forEach { ExampleRow(it.danish, it.ukrainian) }
        }
        SecondaryButton("Усі правила розділу «${s.title}»", Modifier.fillMaxWidth().padding(top = 12.dp)) { graph.navigator.open(Route.GrammarSection(section)) }
        PrimaryButton("Потренуватися: встав слово", Modifier.fillMaxWidth().padding(top = 10.dp)) { graph.navigator.open(Route.Exercise(ExerciseType.GAP)) }
    }
}

private const val MAX_DUE = 30

private const val HALF_TURN = 180f
private const val LIFT = 0.06f
private const val FLIP_MS = 420
private const val CAMERA_DISTANCE = 14f
private const val FRONT_WASH = 0.22f
private const val BACK_WASH = 0.34f
private const val EDGE = 0.35f

/** Says when a streak freeze saved the streak today, or will save it once the learner does something today. */
@Composable
private fun FreezeNote(repo: app.danskly.core.learning.LearningRepository, progress: app.danskly.core.model.Progress) {
    val (saved, risk) = remember(progress) { repo.freezeSavedToday() to repo.daysToFreeze() }
    val text = when {
        saved -> "🧊 Заморозка врятувала твою серію! Нова — за кожні 7 днів поспіль."
        risk > 0 -> "🧊 Ти пропустив $risk дн. Виконай сьогодні всі завдання дня — і заморозка збереже серію."
        else -> null
    }
    text?.let { app.danskly.ui.components.Note(it, Modifier.padding(bottom = 12.dp).testTag("freeze-note")) }
}
