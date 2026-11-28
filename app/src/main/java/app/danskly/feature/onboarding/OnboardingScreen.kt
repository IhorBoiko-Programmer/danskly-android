package app.danskly.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.core.learning.LearningRepository
import app.danskly.core.model.LearningGoal
import app.danskly.core.model.Level
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.AppBackground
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
            Text("Крок $step з 2", color = LocalPalette.current.muted, modifier = Modifier.padding(top = 24.dp).testTag("onboarding-step"))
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
            .background(if (selected) p.accent.copy(alpha = 0.12f) else p.glass)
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

private val LEVEL_COLORS = listOf(Color(0xFF30D158), Color(0xFF0A84FF), Color(0xFFBF5AF2))
