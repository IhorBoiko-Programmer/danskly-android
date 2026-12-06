package app.danskly.feature.stats

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.core.learning.Badge
import app.danskly.core.learning.Badges
import app.danskly.core.learning.LearningRepository
import app.danskly.core.navigation.Route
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
        // The three tiles are one height; in each the icon, the number and its label stand centred, one above the other.
        Row(Modifier.padding(top = 12.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatBox({ Flame(streak, 20.sp) }, streak, "", "дн. поспіль")
            StatBox({ Text("📚", fontSize = 20.sp, lineHeight = 24.sp) }, known, "", "слів вивчено")
            StatBox({ Text("🎯", fontSize = 20.sp, lineHeight = 24.sp) }, quiz, "%", "правильно в тестах")
        }

        SectionTitle("Останні 7 днів", "De sidste 7 dage")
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
            "🧊 Заморозки серії: ${progress.freezes} з ${LearningRepository.MAX_FREEZES} · нова за кожні ${LearningRepository.FREEZE_EVERY} днів поспіль. " +
                "Заморозка рятує серію, якщо пропустиш день. Найдовша серія: ${progress.bestStreak} дн.",
            Modifier.padding(top = 10.dp).testTag("freezes"),
            color = p.muted,
            fontSize = 13.sp,
        )

        SectionTitle("Нагороди · ${badges.count { it.earned }} з ${badges.size}", "Mærker")
        BadgeGrid(badges)

        SectionTitle("Слова твого рівня", "Ord på dit niveau")
        Glass(Modifier.fillMaxWidth(), padding = 16.dp) {
            ProgressLine(if (words.isEmpty()) 0f else known / words.size.toFloat(), TileColors.words.first, TileColors.words.second)
            Text("Вивчено $known з ${words.size} · почато $started", Modifier.padding(top = 8.dp), color = p.ink)
            Text("Тексти: прочитано ${progress.readingScores.size} з ${repo.content.reading.size}", Modifier.padding(top = 4.dp), color = p.muted, fontSize = 13.sp)
        }

        SectionTitle("Важкі слова", "Svære ord")
        if (hard.isEmpty()) {
            EmptyState("🌱", "Поки що важких слів немає", "Сюди потрапляють слова, у яких ти помиляєшся, доки ти їх не вивчиш.")
        } else {
            PrimaryButton("Повторити важкі слова (${hard.size})", Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                graph.navigator.open(Route.Cards(LearningRepository.HARD_WORDS))
            }
            GroupedList(hard.take(MAX_HARD_SHOWN).withIndex().toList()) { (i, w) ->
                val misses = progress.mistakes[w.danish] ?: 0
                ListRow("❗", w.display, "${w.ukrainian} · помилок: $misses", TileColors.quiz.first) {
                    graph.navigator.open(Route.WordDetails(w.danish))
                }
            }
        }
    }
}

@Composable
private fun RowScope.StatBox(icon: @Composable () -> Unit, value: Int?, unit: String, label: String) {
    val p = LocalPalette.current
    Glass(Modifier.weight(1f).fillMaxHeight().testTag("stat:$label"), padding = 12.dp) {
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
                    Glass(Modifier.weight(1f).fillMaxHeight().alpha(if (b.earned) 1f else LOCKED_ALPHA).testTag("badge:${b.id}"), padding = 10.dp) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(BADGE_ICON.dp).clip(CircleShape).background(p.accent.copy(alpha = ICON_TINT)), contentAlignment = Alignment.Center) {
                                Text(b.icon, fontSize = 20.sp, lineHeight = 24.sp, textAlign = TextAlign.Center)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(b.title, color = p.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp, textAlign = TextAlign.Center, minLines = 2, maxLines = 2)
                            Spacer(Modifier.height(4.dp))
                            Text(if (b.earned) "✓ Отримано" else "${minOf(b.value, b.target)} / ${b.target}", color = if (b.earned) p.ok else p.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(4.dp))
                            Text(b.description, color = p.muted, fontSize = 11.sp, lineHeight = 14.sp, textAlign = TextAlign.Center)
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
