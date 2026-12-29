package app.danskly.feature.grammar

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.core.model.Comparison
import app.danskly.core.model.IrregularVerb
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.GroupedList
import app.danskly.ui.components.LargeTitle
import app.danskly.ui.components.SectionTitle
import app.danskly.ui.components.SpeakPair
import app.danskly.ui.components.Subtitle
import app.danskly.ui.theme.LocalPalette

private const val NBSP = '\u00A0'

/** «værre / dårligere» kept on one line. */
private fun keep(form: String) = form.replace(" / ", "${NBSP}/$NBSP")

/** Whether [text] has what the learner typed in the search field, in Danish or Ukrainian. */
private fun matches(query: String, vararg text: String) = query.isBlank() || text.any { it.contains(query.trim(), ignoreCase = true) }

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        shape = RoundedCornerShape(16.dp),
        value = query,
        onValueChange = onChange,
        placeholder = { Text("Пошук данською чи українською") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).testTag("table-search"),
    )
}

/**
 * The irregular verbs as a table: the infinitive with its meaning, then present · past · perfect. A row is
 * read aloud with all its forms.
 */
@Composable
fun VerbTableScreen(graph: AppGraph) {
    val verbs = graph.repository.content.tables.verbs
    var query by remember { mutableStateOf("") }
    val shown = verbs.filter { matches(query, it.infinitive, it.past, it.participle, it.ukrainian) }
    ScreenColumn {
        LargeTitle("Неправильні дієслова", danish = "Uregelmæssige verber")
        Subtitle("${verbs.size} дієслів. У кожному рядку: теперішній · минулий · перфект")
        SearchField(query) { query = it }
        if (shown.isEmpty()) {
            Text("Такого дієслова в таблиці немає", color = LocalPalette.current.muted, modifier = Modifier.testTag("table-empty"))
        } else {
            GroupedList(shown) { VerbRow(it) }
        }
    }
}

@Composable
private fun VerbRow(v: IrregularVerb) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).testTag("verb:${v.infinitive}"), verticalAlignment = Alignment.CenterVertically) {
        // The infinitive, its meaning under it, then the forms; «har gået» never splits across lines.
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text("at ${v.infinitive}", color = p.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(v.ukrainian, color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 1.dp))
            Text(
                "${v.present} · ${v.past} · ${v.auxiliary}$NBSP${v.participle}",
                color = p.accent,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        SpeakPair("at ${v.infinitive}, ${v.present}, ${v.past}, ${v.auxiliary.substringBefore('/')} ${v.participle}")
    }
}

/** Comparison of adjectives: the irregular ones first (god – bedre – bedst), then the rest. */
@Composable
fun ComparisonTableScreen(graph: AppGraph) {
    val all = graph.repository.content.tables.adjectives
    var query by remember { mutableStateOf("") }
    val shown = all.filter { matches(query, it.base, it.comparative, it.superlative, it.ukrainian) }
    ScreenColumn {
        LargeTitle("Ступені порівняння", danish = "Gradbøjning")
        Subtitle("Звичайно -ere і -est (billig – billigere – billigst), довгі слова — mere і mest. Але деякі треба просто запам’ятати")
        SearchField(query) { query = it }
        val (odd, usual) = shown.partition { it.irregular }
        if (shown.isEmpty()) Text("Такого прикметника в таблиці немає", color = LocalPalette.current.muted, modifier = Modifier.testTag("table-empty"))
        if (odd.isNotEmpty()) {
            SectionTitle("Неправильні")
            GroupedList(odd) { ComparisonRow(it) }
        }
        if (usual.isNotEmpty()) {
            SectionTitle("Інші")
            GroupedList(usual) { ComparisonRow(it) }
        }
    }
}

@Composable
private fun ComparisonRow(a: Comparison) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).testTag("adjective:${a.base}"), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text("${a.base} – ${keep(a.comparative)} – ${keep(a.superlative)}", color = p.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(a.ukrainian, color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
        }
        SpeakPair("${a.base}, ${a.comparative.substringBefore(" /")}, ${a.superlative.substringBefore(" /")}")
    }
}
