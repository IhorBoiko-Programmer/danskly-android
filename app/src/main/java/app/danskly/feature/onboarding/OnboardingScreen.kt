package app.danskly.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.core.learning.LearningRepository
import app.danskly.core.learning.LevelCheck
import app.danskly.core.model.LearningGoal
import app.danskly.core.model.Level
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.AppBackground
import app.danskly.ui.components.Glass
import app.danskly.ui.components.LargeTitle
import app.danskly.ui.components.PrimaryButton
import app.danskly.ui.components.SecondaryButton
import app.danskly.ui.components.Subtitle
import app.danskly.ui.theme.LocalPalette
import app.danskly.ui.theme.TileColors

/** First start: the learner picks why they learn Danish and their level. Both can be changed later in Settings. */
@Composable
fun OnboardingScreen(repository: LearningRepository) {
    var goal by rememberSaveable { mutableStateOf<LearningGoal?>(null) }
    var level by rememberSaveable { mutableStateOf<Level?>(null) }
    var step by rememberSaveable { mutableStateOf(1) }

    AppBackground {
        ScreenColumn {
            Text("Крок ${minOf(step, 2)} з 2", color = LocalPalette.current.muted, modifier = Modifier.padding(top = 24.dp).testTag("onboarding-step"))
            if (step == LEVEL_TEST) {
                LevelCheckSteps(repository, onPick = { level = it }, onStart = { repository.completeOnboarding(goal!!, it) }, onSelf = { step = 2 })
                return@ScreenColumn
            }
            if (step == 1) {
                LargeTitle("Для чого ти вчиш данську?")
                Subtitle("Покажемо найпотрібніші теми першими")
                LearningGoal.entries.forEachIndexed { i, g ->
                    Choice(g.emoji, g.title, null, TileColors.list[i % TileColors.list.size], selected = goal == g) { goal = g }
                }
                PrimaryButton("Далі", Modifier.fillMaxWidth().padding(top = 16.dp), enabled = goal != null) { step = 2 }
            } else {
                LargeTitle("Твій рівень данської")
                Subtitle("Слова, тести й вправи підберемо під нього")
                // Not sure? A five-minute test finds the level instead.
                Glass(Modifier.padding(bottom = 6.dp), padding = 16.dp) {
                    Text("Не знаєш свого рівня?", color = LocalPalette.current.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text("16 коротких питань — слова й граматика. Займе близько 5 хвилин.", color = LocalPalette.current.muted, fontSize = 14.sp, lineHeight = 20.sp)
                    PrimaryButton("Пройти тест рівня", Modifier.fillMaxWidth().padding(top = 12.dp).testTag("level-test")) { step = LEVEL_TEST }
                }
                Level.entries.forEachIndexed { i, l ->
                    Choice("${l.number}", "${l.label} · ${l.title}", l.description, LEVEL_COLORS[i], selected = level == l) { level = l }
                }
                Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton("Назад", Modifier.weight(1f)) { step = 1 }
                    PrimaryButton("Почати", Modifier.weight(1f), enabled = level != null) {
                        repository.completeOnboarding(goal!!, level!!)
                    }
                }
            }
            Text(
                "Змінити це можна будь-коли в Налаштуваннях.",
                color = LocalPalette.current.muted,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 16.dp, bottom = 24.dp),
            )
        }
    }
}

@Composable
private fun Choice(icon: String, title: String, description: String?, color: Color, selected: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .padding(top = 10.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(p.glass)
            .border(if (selected) 2.dp else 1.dp, if (selected) p.accent else p.line, shape)
            .clickable(role = Role.RadioButton, onClickLabel = title, onClick = onClick)
            .padding(14.dp)
            .testTag("choice:$title"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(color), contentAlignment = Alignment.Center) {
            Text(icon, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
        Column(Modifier.padding(start = 14.dp).weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, color = p.ink)
            if (description != null) Text(description, color = p.muted, fontSize = 13.sp)
        }
        Text(if (selected) "✓" else "", color = p.accent, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

private const val LEVEL_TEST = 3

/** The level test, question by question, then what it found with the choice to start on that level. */
@Composable
private fun LevelCheckSteps(repository: LearningRepository, onPick: (Level) -> Unit, onStart: (Level) -> Unit, onSelf: () -> Unit) {
    val p = LocalPalette.current
    val check = remember { LevelCheck(repository.content) }
    var answered by remember { mutableIntStateOf(0) }
    val q = remember(answered) { check.current }
    if (q == null) {
        val result = remember { check.result() }
        LargeTitle("Твій рівень: ${result.level.number}")
        Subtitle("${result.level.cefr} · ${result.level.title}")
        Glass(padding = 18.dp) {
            ResultBar("Слова", result.words)
            ResultBar("Граматика", result.grammar)
            Text(
                if (result.grammar < result.words) "Граматика трохи слабша — почнемо з неї в щоденних сесіях." else "Слова поки слабші за граматику — більше карток на початку.",
                Modifier.padding(top = 12.dp),
                color = p.muted,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
        }
        PrimaryButton("Почати з рівнем ${result.level.number}", Modifier.fillMaxWidth().padding(top = 16.dp).testTag("level-start")) { onStart(result.level) }
        SecondaryButton("Вибрати рівень самому", Modifier.fillMaxWidth().padding(top = 10.dp)) {
            onPick(result.level)
            onSelf()
        }
        return
    }
    LargeTitle("Перевіримо твій рівень")
    Subtitle("Правильна відповідь — питання складніше, помилка — простіше.")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(50)).background(p.line)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(answered / LevelCheck.LENGTH.toFloat()).clip(RoundedCornerShape(50)).background(p.accent))
        }
        Text("${answered + 1} / ${LevelCheck.LENGTH}", Modifier.padding(start = 10.dp), color = p.muted, fontSize = 13.sp)
    }
    Glass(Modifier.padding(top = 16.dp), padding = 18.dp) {
        Text(
            if (q.grammar) "ГРАМАТИКА" else "СЛОВА · РІВЕНЬ ${q.level}",
            color = p.accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
        )
        Text(q.prompt, Modifier.padding(top = 8.dp).testTag("level-prompt"), color = p.ink, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
        q.hint?.let { Text(it, Modifier.padding(top = 4.dp), color = p.muted, fontSize = 14.sp) }
        q.options.chunked(2).forEach { row ->
            Row(Modifier.padding(top = 10.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { option ->
                    val shape = RoundedCornerShape(14.dp)
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 52.dp)
                            .clip(shape)
                            .border(1.dp, p.line, shape)
                            .clickable(role = Role.Button, onClickLabel = option) {
                                check.answer(option)
                                answered++
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("level-option"),
                        contentAlignment = Alignment.Center,
                    ) { Text(option, color = p.ink, fontSize = 16.sp, textAlign = TextAlign.Center) }
                }
            }
        }
    }
    TextButton(onClick = onSelf, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) { Text("Вибрати рівень самому", color = p.accent) }
}

@Composable
private fun ResultBar(name: String, percent: Int) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Text(name, Modifier.weight(1f), color = p.ink, fontSize = 15.sp)
        Text("$percent%", color = p.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
    Box(Modifier.padding(top = 5.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(p.line)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(percent / PERCENT).clip(RoundedCornerShape(50)).background(p.accent))
    }
}

private const val PERCENT = 100f

private val LEVEL_COLORS = listOf(Color(0xFF30D158), Color(0xFF0A84FF), Color(0xFFBF5AF2))
