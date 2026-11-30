package app.danskly.feature.exam

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.core.navigation.Route
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.Glass
import app.danskly.ui.components.GroupedList
import app.danskly.ui.components.LargeTitle
import app.danskly.ui.components.ListRow
import app.danskly.ui.components.SectionTitle
import app.danskly.ui.components.Subtitle
import app.danskly.ui.theme.LocalPalette
import app.danskly.ui.theme.TileColors

/** Everything for Prøve i Dansk 3 in one place: how the exam goes and practice for each part. */
@Composable
fun ExamScreen(graph: AppGraph) {
    val p = LocalPalette.current
    val color = TileColors.exam.first
    ScreenColumn {
        LargeTitle("Іспит PD3")
        Subtitle("Prøve i Dansk 3 — письмова й усна частини, як на справжньому іспиті")
        SectionTitle("Як проходить іспит")
        Glass(padding = 16.dp) {
            EXAM_PARTS.forEach { (title, text) ->
                Text(title, color = p.ink, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
                Text(text, color = p.muted, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
        SectionTitle("Тренування")
        GroupedList(listOf(0)) {
            ListRow("🎤", "Усна частина з ШІ", "Презентація теми й розмова за картинками", color) { graph.navigator.open(Route.Oral) }
        }
    }
}

/** The parts of the exam with their times, as the language schools describe them. */
private val EXAM_PARTS = listOf(
    "📖 Читання 1 · 25 хв" to "Збірка коротких текстів і 15 питань: швидко знайти потрібну інформацію.",
    "📖 Читання 2 · 65 хв" to "Три тексти: питання з вибором відповіді, 5 пропущених абзаців, 8 пропущених слів.",
    "✍️ Письмо · 2,5 год" to "Відповідь на лист і текст на 200+ слів: опис діаграми або коментар до тверджень з оцінкою.",
    "🎤 Усна частина" to "Презентація заздалегідь отриманої теми (≈2 хв + питання) і розмова за двома картинками (≈5 хв).",
)
