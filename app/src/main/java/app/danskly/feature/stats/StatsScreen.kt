package app.danskly.feature.stats

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.R
import app.danskly.core.learning.Badge
import app.danskly.core.learning.Badges
import app.danskly.core.learning.LearningRepository
import app.danskly.core.learning.Skills
import app.danskly.core.navigation.Route
import app.danskly.core.text.TextTools
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.EmptyState
import app.danskly.ui.components.Flame
import app.danskly.ui.components.Glass
import app.danskly.ui.components.GroupedList
import app.danskly.ui.components.ICON_TINT
import app.danskly.ui.components.LargeTitle
import app.danskly.ui.components.ListRow
import app.danskly.ui.components.PrimaryButton
import app.danskly.ui.components.ProgressLine
import app.danskly.ui.components.SectionTitle
import app.danskly.ui.components.Subtitle
import app.danskly.ui.components.countUp
import app.danskly.ui.theme.LocalPalette
import app.danskly.ui.theme.TileColors
import java.time.LocalDate

/** "Мій прогрес": streak, the last seven days, words of the learner's level and their hard words. */
@Composable
fun StatsScreen(graph: AppGraph) {
    val repo = graph.repository
    val progress by repo.progress.collectAsState()
    val p = LocalPalette.current
    val week = repo.lastDays()
    val words = repo.words
    val known = words.count { progress.isKnown(it) }
    val started = words.count { it.danish in progress.cards }
    val hard = repo.hardWords()
    val goalDays = progress.goalDays
    val quiz = if (progress.quizTotal == 0) null else progress.quizCorrect * PERCENT / progress.quizTotal
    val streak = remember(progress) { repo.currentStreak() }
    val badges = remember(progress) { Badges.of(repo) }

    ScreenColumn {
        LargeTitle("Мій прогрес", danish = "Mine fremskridt")
        Subtitle(repo.level.label)
        if (progress.isFresh()) {
            // Nothing done yet: one calm message instead of zeros and dashes.
            EmptyState(R.drawable.ic_section_progress, "Тут з’явиться твій прогрес", "Після перших карток, вправ чи тестів.", Modifier.padding(top = 24.dp))
            PrimaryButton("Почати заняття", Modifier.fillMaxWidth().padding(top = 8.dp)) { graph.navigator.open(Route.Today) }
            return@ScreenColumn
        }
        // The three tiles are one height; in each the icon, the number and its label stand centred, one above the other.
        Row(Modifier.padding(top = 12.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatBox({ Flame(streak, 20.sp) }, streak, "", "днів поспіль")
            StatBox({ Icon(painterResource(R.drawable.ic_section_words), contentDescription = null, tint = LocalPalette.current.accent, modifier = Modifier.size(24.dp)) }, known, "", "слів вивчено")
            StatBox({ Icon(painterResource(R.drawable.ic_target), contentDescription = null, tint = LocalPalette.current.accent, modifier = Modifier.size(24.dp)) }, quiz, "%", "правильно в тестах")
        }

        SkillsCard(graph, progress)
        WeakRules(graph, remember(progress) { repo.weakRules() })

        SectionTitle("Останні 7 днів")
        Glass(Modifier.fillMaxWidth(), padding = 16.dp) {
            WeekChart(week, goalDays)
            Text(
                "Разом ${week.sumOf { it.second }} дій · мету дня виконано ${week.count { it.first.toString() in goalDays }} з 7 днів",
                Modifier.padding(top = 10.dp),
                color = p.muted,
                fontSize = 13.sp,
            )
        }

        Text(
            "Заморозки: ${progress.freezes} з ${LearningRepository.MAX_FREEZES} · рекорд: ${TextTools.days(progress.bestStreak)}",
            Modifier.padding(top = 10.dp).testTag("freezes"),
            color = p.muted,
            fontSize = 13.sp,
        )

        SectionTitle("Нагороди · ${badges.count { it.earned }} з ${badges.size}")
        BadgeGrid(badges)

        SectionTitle("Слова")
        Glass(Modifier.fillMaxWidth(), padding = 16.dp) {
            ProgressLine(if (words.isEmpty()) 0f else known / words.size.toFloat(), p.accent, p.accent.copy(alpha = 0.6f))
            Text("Вивчено $known з ${words.size} · почато $started", Modifier.padding(top = 8.dp), color = p.ink)
            Text("Тексти: прочитано ${progress.readingScores.size} з ${repo.content.reading.size}", Modifier.padding(top = 4.dp), color = p.muted, fontSize = 13.sp)
        }

        SectionTitle("Важкі слова")
        if (hard.isEmpty()) {
            EmptyState(R.drawable.ic_section_words, "Поки що важких слів немає", "Слова з помилками, поки їх не вивчено.")
        } else {
            PrimaryButton("Повторити важкі слова (${hard.size})", Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                graph.navigator.open(Route.Cards(LearningRepository.HARD_WORDS))
            }
            GroupedList(hard.take(MAX_HARD_SHOWN).withIndex().toList()) { (i, w) ->
                val misses = progress.mistakes[w.danish] ?: 0
                ListRow(R.drawable.ic_repeat, w.display, "${w.ukrainian} · помилок: $misses", TileColors.quiz.first) {
                    graph.navigator.open(Route.WordDetails(w.danish))
                }
            }
        }
    }
}

/** True before the first card, answer, test or text. */
private fun app.danskly.core.model.Progress.isFresh(): Boolean =
    listOf(cards, rules, ruleLog, skillLog, readingScores, history, mistakes, examBest, gameBest).all { it.isEmpty() } &&
        quizTotal == 0 && blitzBest == 0 && bestStreak == 0

/**
 * «Мої навички»: the six skills as bars from the recent answers in cards, exercises, tests and texts, an overall
 * ring, and the two that need work most, each one tap away from practice.
 */
@Composable
private fun SkillsCard(graph: AppGraph, progress: app.danskly.core.model.Progress) {
    val p = LocalPalette.current
    val scores = remember(progress) { Skills.scores(progress) }
    val overall = Skills.overall(scores)
    SectionTitle("Мої навички")
    Glass(Modifier.fillMaxWidth().testTag("skills"), radius = 24.dp, padding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = Stroke(10.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(p.line, 0f, FULL_TURN, false, style = stroke)
                    drawArc(p.accent, START_ANGLE, FULL_TURN * (overall ?: 0) / PERCENT, false, style = stroke)
                }
                Text(overall?.let { "$it%" } ?: "—", color = p.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.padding(start = 16.dp).weight(1f)) {
                Text("Загалом", color = p.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (overall == null) "Картина з’явиться після карток чи вправ" else "З останніх відповідей у картках, вправах, тестах і текстах",
                    color = p.muted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
            }
        }
        scores.forEach { s ->
            Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Text(s.skill.title, Modifier.weight(1f), color = p.ink, fontSize = 15.sp)
                Text(s.percent?.let { "$it%" } ?: "—", color = if (s.percent == null) p.muted else p.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
            Box(Modifier.padding(top = 5.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(p.line).testTag("skill:${s.skill.name}")) {
                Box(Modifier.fillMaxHeight().fillMaxWidth((s.percent ?: 0) / PERCENT.toFloat()).clip(RoundedCornerShape(50)).background(skillColor(s.percent, p)))
            }
        }
    }
    SectionTitle("Чого бракує найбільше")
    GroupedList(Skills.weakest(scores)) { s ->
        ListRow(
            R.drawable.ic_target,
            "${s.skill.title} · ${s.skill.practice}",
            if (s.percent == null) "Ще без результатів" else "${s.percent}% правильно останнім часом",
            TileColors.stats.first,
        ) { graph.navigator.open(s.skill.route) }
    }
}

/** Rules that often go wrong lately, each with its bar and one tap to its practice. Not shown until there are some. */
@Composable
private fun WeakRules(graph: AppGraph, weak: List<app.danskly.core.learning.WeakRule>) {
    if (weak.isEmpty()) return
    val p = LocalPalette.current
    SectionTitle("Слабкі місця")
    Glass(Modifier.fillMaxWidth().testTag("weak-rules"), radius = 24.dp, padding = 18.dp) {
        weak.forEachIndexed { i, w ->
            val rule = graph.repository.content.grammar[w.section].rules[w.rule]
            Column(Modifier.padding(top = if (i == 0) 0.dp else 16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(rule.title, Modifier.weight(1f), color = p.ink, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${w.percent}%", color = p.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(Modifier.padding(top = 5.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(p.line)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(w.percent / PERCENT.toFloat()).clip(RoundedCornerShape(50)).background(skillColor(w.percent, p)))
                }
                Text(
                    "Потренувати",
                    Modifier
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable { graph.navigator.open(Route.RulePractice(w.section, w.rule)) }
                        .padding(vertical = 2.dp)
                        .testTag("weak-rule:$i"),
                    color = p.accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

/** Green from 75%, amber from 50%, red below: the bar says at a glance how a skill is going. */
private fun skillColor(percent: Int?, p: app.danskly.ui.theme.Palette) = when {
    percent == null -> p.line
    percent >= GOOD -> p.ok
    percent >= FAIR -> FAIR_COLOR
    else -> p.bad
}

private const val GOOD = 75
private const val FAIR = 50
private val FAIR_COLOR = androidx.compose.ui.graphics.Color(0xFFD18A00)
private const val FULL_TURN = 360f
private const val START_ANGLE = -90f

@Composable
private fun RowScope.StatBox(icon: @Composable () -> Unit, value: Int?, unit: String, label: String) {
    val p = LocalPalette.current
    Glass(Modifier.weight(1f).fillMaxHeight().testTag("stat:$label"), padding = 12.dp, tile = true) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            // The same circle as the badges below, so every icon sits at one size and place.
            Box(Modifier.size(BADGE_ICON.dp).clip(CircleShape).background(p.accent.copy(alpha = ICON_TINT)), contentAlignment = Alignment.Center) {
                icon()
            }
            // The number counts up from zero when the screen opens.
            Text(value?.let { "${countUp(it)}$unit" } ?: "—", Modifier.padding(top = 6.dp), color = p.ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(label, color = p.muted, fontSize = 12.sp, lineHeight = 15.sp, textAlign = TextAlign.Center)
        }
    }
}

/** Seven bars, one per day; full-coloured on days the daily goal was met. */
@Composable
private fun WeekChart(week: List<Pair<LocalDate, Int>>, goalDays: Set<String>) {
    val p = LocalPalette.current
    val top = maxOf(MIN_TOP, week.maxOf { it.second })
    // The bars grow from the bottom when the screen opens.
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, tween(GROW_MS)) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        week.forEach { (day, actions) ->
            Column(
                Modifier.weight(1f).semantics { contentDescription = "${DAYS[day.dayOfWeek.value - 1]}: $actions" },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("$actions", color = p.muted, fontSize = 11.sp)
                // The bars stand in a box of fixed height, so labels of any font size fit above and below.
                Box(Modifier.fillMaxWidth().height(BAR_HEIGHT.dp), contentAlignment = Alignment.BottomCenter) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height((BAR_HEIGHT * actions / top * grow.value).coerceAtLeast(MIN_BAR.toFloat()).dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (day.toString() in goalDays) p.ok else TileColors.stats.second.copy(alpha = 0.5f)),
                    )
                }
                Text(DAYS[day.dayOfWeek.value - 1], color = p.ink, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

private val DAYS = listOf("пн", "вт", "ср", "чт", "пт", "сб", "нд")
private const val PERCENT = 100
private const val MAX_HARD_SHOWN = 10
private const val BAR_HEIGHT = 80
private const val MIN_BAR = 3

// The chart's scale starts at 20 actions, so a quiet day does not look like a full bar.
private const val MIN_TOP = 20
private const val GROW_MS = 800

/** Badges three in a row: earned ones in colour, the rest faded with how far along the learner is. */
@Composable
private fun BadgeGrid(badges: List<Badge>) {
    val p = LocalPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        badges.chunked(BADGES_PER_ROW).forEach { row ->
            // Every tile in a row is as tall as the tallest one, and its lines sit at the same heights.
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { b ->
                    Glass(Modifier.weight(1f).fillMaxHeight().alpha(if (b.earned) 1f else LOCKED_ALPHA).testTag("badge:${b.id}"), padding = 10.dp, tile = true) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(BADGE_ICON.dp).clip(CircleShape).background(p.accent.copy(alpha = ICON_TINT)), contentAlignment = Alignment.Center) {
                                Text(b.icon, fontSize = 20.sp, lineHeight = 24.sp, textAlign = TextAlign.Center)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(b.title, color = p.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp, textAlign = TextAlign.Center, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(4.dp))
                            Text(if (b.earned) "✓ Отримано" else "${minOf(b.value, b.target)} / ${b.target}", color = if (b.earned) p.ok else p.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
                        }
                    }
                }
                // Keeps the last row's badges as wide as the others.
                repeat(BADGES_PER_ROW - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

private const val BADGES_PER_ROW = 3
private const val BADGE_ICON = 40
private const val LOCKED_ALPHA = 0.55f
