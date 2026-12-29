package app.danskly.feature.exam

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.R
import app.danskly.core.exam.ExamLevel
import app.danskly.core.exam.minutesText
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

/** Everything for one exam in one place: how it goes and practice for each part. */
@Composable
fun ExamScreen(graph: AppGraph, level: ExamLevel) {
    val p = LocalPalette.current
    val color = TileColors.exam.first
    val exam = graph.repository.content.mockExams[level.key] ?: return
    ScreenColumn {
        LargeTitle("Іспит ${level.short}", danish = level.title)
        Subtitle("${level.title} (${level.cefr}) — письмова й усна частини, як на справжньому іспиті")
        SectionTitle("Як проходить іспит")
        Glass(padding = 16.dp) {
            exam.about.forEach {
                Text(it.danish, color = p.ink, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
                Text(it.ukrainian, color = p.muted, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
        SectionTitle("Пробний іспит")
        // The reading parts by their index, then the writing part after them.
        val parts = exam.reading.map { r -> Triple(R.drawable.ic_section_words, r.title, "${r.summary} · ${minutesText(r.minutes)}") } +
            Triple(R.drawable.ic_section_writing, "Письмо", "${exam.writing.summary} · ${minutesText(exam.writing.minutes)}")
        GroupedList(parts.withIndex().toList()) { (i, row) ->
            val (icon, title, text) = row
            ListRow(icon, title, text, color) { graph.navigator.open(Route.MockExam(level, i)) }
        }
        SectionTitle("Усна частина")
        GroupedList(listOf(0)) {
            val text = if (level == ExamLevel.PD2) "Презентація, розмова за картинкою й розмова в парі" else "Презентація теми й розмова за картинками"
            ListRow(R.drawable.ic_mic, "Усна частина з ШІ", text, color) { graph.navigator.open(Route.Oral(level)) }
        }
    }
}
