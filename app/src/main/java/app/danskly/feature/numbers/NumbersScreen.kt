package app.danskly.feature.numbers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.core.exercise.NumberDrill
import app.danskly.core.exercise.NumberKind
import app.danskly.core.learning.Skill
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.Chip
import app.danskly.ui.components.Glass
import app.danskly.ui.components.LargeTitle
import app.danskly.ui.components.LocalSpeaker
import app.danskly.ui.components.PrimaryButton
import app.danskly.ui.components.ProgressLine
import app.danskly.ui.components.SecondaryButton
import app.danskly.ui.components.SpeakPair
import app.danskly.ui.components.Subtitle
import app.danskly.ui.theme.LocalPalette
import app.danskly.ui.theme.TileColors

/**
 * «Числа на слух»: the app says a number, price, time, date, phone number or year in Danish and the
 * learner types it in digits. Ten in a round.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NumbersScreen(graph: AppGraph) {
    val p = LocalPalette.current
    val speaker = LocalSpeaker.current
    val drill = remember { NumberDrill(graph.random) }
    var kind by remember { mutableStateOf<NumberKind?>(null) }
    var item by remember { mutableStateOf(drill.next(kind)) }
    // Counts the numbers said, so the same number twice in a row is still said again.
    var serial by remember { mutableIntStateOf(0) }
    var typed by remember { mutableStateOf("") }
    var verdict by remember { mutableStateOf<Boolean?>(null) }
    var done by remember { mutableIntStateOf(0) }
    var right by remember { mutableIntStateOf(0) }
    val colors = TileColors.exercises

    fun newRound(k: NumberKind?) {
        kind = k
        item = drill.next(k)
        serial++
        typed = ""
        verdict = null
        done = 0
        right = 0
    }
    fun check() {
        val ok = NumberDrill.isRight(item, typed)
        verdict = ok
        done++
        if (ok) right++
        graph.repository.recordSkill(Skill.LISTENING, ok)
        graph.repository.recordAction()
    }

    // Every new number is said straight away.
    LaunchedEffect(serial) { speaker.speak(item.spoken) }

    ScreenColumn {
        LargeTitle("Числа на слух", danish = "Tal på dansk")
        Subtitle("Слухай і пиши цифрами. Данці рахують двадцятками: halvtreds — 50, firs — 80.")
        // All kinds visible at once, wrapping onto a second line on narrow screens.
        FlowRow(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Усе", selected = kind == null, modifier = Modifier.testTag("kind:all")) { newRound(null) }
            NumberKind.entries.forEach { k -> Chip(k.title, selected = kind == k, modifier = Modifier.testTag("kind:${k.name}")) { newRound(k) } }
        }
        val v = verdict
        if (done == ROUND && v == null) {
            Glass(Modifier.fillMaxWidth().testTag("numbers-result"), padding = 16.dp) {
                Text("Результат: $right з $ROUND", color = if (right == ROUND) p.ok else p.ink, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text(if (right >= GOOD) "Чудово! Данські числа тобі вже не страшні." else "Тренуйся ще: послухай повільно й зверни увагу на кінець слова.", color = p.muted)
            }
            PrimaryButton("Ще раз", Modifier.fillMaxWidth().padding(top = 12.dp)) { newRound(kind) }
        } else {
            ProgressLine(done / ROUND.toFloat(), colors.first, colors.second, Modifier.padding(top = 6.dp))
            Text("${if (v == null) done + 1 else done} з $ROUND · ${item.kind.title}", color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
            Glass(Modifier.fillMaxWidth().padding(top = 10.dp), padding = 16.dp) {
                SpeakPair(item.spoken, big = true)
                Text(item.kind.hint, color = p.muted, fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp))
                OutlinedTextField(
                    shape = RoundedCornerShape(16.dp),
                    value = typed,
                    onValueChange = { typed = it },
                    placeholder = { Text("Відповідь", color = p.muted) },
                    singleLine = true,
                    enabled = v == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (typed.isNotBlank()) check() }),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("number-answer"),
                )
            }
            if (v == null) {
                PrimaryButton("Перевірити", Modifier.fillMaxWidth().padding(top = 12.dp), enabled = typed.isNotBlank()) { check() }
            } else {
                Glass(Modifier.fillMaxWidth().padding(top = 12.dp).testTag("number-verdict"), padding = 16.dp) {
                    Text(if (v) "✓ Правильно!" else "✗ Правильно: ${item.written}", color = if (v) p.ok else p.bad, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    // The words, so the learner sees what they heard.
                    Text(item.spoken, color = p.ink, fontSize = 16.sp, modifier = Modifier.padding(top = 6.dp))
                }
                val last = done == ROUND
                SecondaryButton(if (last) "Подивитися результат" else "Далі", Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    verdict = null
                    typed = ""
                    if (!last) {
                        item = drill.next(kind)
                        serial++
                    }
                }
            }
        }
    }
}

private const val ROUND = 10
private const val GOOD = 8
