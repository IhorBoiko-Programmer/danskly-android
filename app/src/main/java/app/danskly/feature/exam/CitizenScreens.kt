package app.danskly.feature.exam

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.R
import app.danskly.core.exam.CitizenExam
import app.danskly.core.model.CitizenQuestion
import app.danskly.core.navigation.Route
import app.danskly.feature.exercises.OptionButton
import app.danskly.feature.exercises.OptionState
import app.danskly.feature.words.plural
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.Glass
import app.danskly.ui.components.GroupedList
import app.danskly.ui.components.LargeTitle
import app.danskly.ui.components.ListRow
import app.danskly.ui.components.Note
import app.danskly.ui.components.PrimaryButton
import app.danskly.ui.components.ProgressLine
import app.danskly.ui.components.SecondaryButton
import app.danskly.ui.components.SectionTitle
import app.danskly.ui.components.Subtitle
import app.danskly.ui.theme.LocalPalette
import app.danskly.ui.theme.TileColors

/** «Medborgerskabsprøven»: what the test is, practice by topic and a timed mock test. */
@Composable
fun CitizenScreen(graph: AppGraph) {
    val p = LocalPalette.current
    val citizen = graph.repository.content.citizen
    val best = graph.repository.progress.value.examBest[CitizenExam.SCORE_KEY]
    ScreenColumn {
        LargeTitle("Тест про Данію", danish = "Medborgerskabsprøven")
        Subtitle("Потрібен для постійного проживання (permanent ophold). Питання данською про суспільство, повсякдення, культуру й історію.")
        Glass(Modifier.fillMaxWidth().padding(top = 12.dp), padding = 16.dp) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Fact("${CitizenExam.QUESTIONS}", "питань")
                Fact("${CitizenExam.MINUTES}", "хвилин")
                Fact("${CitizenExam.PASS}", "треба правильних")
            }
            best?.let {
                Text(
                    "Найкращий результат: $it з ${CitizenExam.QUESTIONS}" + if (CitizenExam.passed(it)) " · складено ✓" else "",
                    Modifier.fillMaxWidth().padding(top = 12.dp).testTag("citizen-best"),
                    color = if (CitizenExam.passed(it)) p.ok else p.muted,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                )
            }
            PrimaryButton("Пробний тест · ${CitizenExam.MINUTES} хв", Modifier.fillMaxWidth().padding(top = 14.dp)) {
                graph.navigator.open(Route.CitizenTest(null))
            }
        }
        SectionTitle("Тренування за темами")
        GroupedList(citizen.topics) { t ->
            val count = citizen.questions.count { it.topic == t.key }
            ListRow(R.drawable.ic_flag, t.title, "${t.danish} · ${plural(count, "питання", "питання", "питань")}", TileColors.exam.first) { graph.navigator.open(Route.CitizenTest(t.key)) }
        }
        Note("Питання складені Danskly за темами офіційного матеріалу «Læremateriale til Medborgerskabsprøven». Перед іспитом перечитай його: справжні питання беруться звідти.", Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun Fact(value: String, label: String) {
    val p = LocalPalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = p.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(label, color = p.muted, fontSize = 13.sp)
    }
}

/** A topic's practice ([topic] set) or the timed mock test ([topic] null). */
@Composable
fun CitizenTestScreen(graph: AppGraph, topic: String?) {
    if (topic == null) CitizenMock(graph) else CitizenPractice(graph, topic)
}

/** Ten questions of one topic, one at a time, with the translation and an explanation after each answer. */
@Composable
private fun CitizenPractice(graph: AppGraph, topic: String) {
    val p = LocalPalette.current
    val repo = graph.repository
    val citizen = repo.content.citizen
    val title = citizen.topics.firstOrNull { it.key == topic }
    var round by remember { mutableIntStateOf(0) }
    val questions = remember(round) { CitizenExam.practice(citizen.questions, topic, graph.random) }
    var index by remember(round) { mutableIntStateOf(0) }
    var right by remember(round) { mutableIntStateOf(0) }
    var picked by remember(round) { mutableStateOf<Int?>(null) }
    val q = questions.getOrNull(index)

    ScreenColumn {
        LargeTitle(title?.title ?: "Тест про Данію", danish = title?.danish.orEmpty())
        if (q == null) {
            Glass(Modifier.fillMaxWidth().padding(top = 12.dp).testTag("citizen-practice-result"), padding = 20.dp) {
                Text("$right з ${questions.size}", Modifier.fillMaxWidth(), color = if (right == questions.size) p.ok else p.ink, fontSize = 34.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(if (right * 10 >= questions.size * 8) "Чудово, цю тему ти знаєш!" else "Повтори пояснення й спробуй ще раз.", Modifier.fillMaxWidth().padding(top = 6.dp), color = p.muted, textAlign = TextAlign.Center)
            }
            PrimaryButton("Ще раз", Modifier.fillMaxWidth().padding(top = 12.dp)) { round++ }
            return@ScreenColumn
        }
        ProgressLine(index / questions.size.toFloat(), p.accent, p.accent.copy(alpha = 0.6f), Modifier.padding(top = 8.dp))
        Text("${index + 1} з ${questions.size}", color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        Glass(Modifier.fillMaxWidth().padding(top = 10.dp), padding = 16.dp) {
            Text(q.danish, color = p.ink, fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold)
            Text(q.ukrainian, color = p.muted, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
        }
        Column(Modifier.padding(top = 8.dp)) {
            q.options.forEachIndexed { o, option ->
                OptionButton(option.danish, if (picked == null) OptionState.OPEN else graded(picked, o, q.answer)) {
                    picked = o
                    if (o == q.answer) right++
                    repo.recordAction()
                }
            }
        }
        picked?.let { chosen ->
            val answer = q.options[q.answer]
            Note((if (chosen == q.answer) "✓ " else "✗ Правильно: ${answer.danish} — ${answer.ukrainian}. ") + q.why, Modifier.padding(top = 8.dp).testTag("citizen-why"))
            SecondaryButton(if (index + 1 < questions.size) "Далі ›" else "Підсумок ›", Modifier.fillMaxWidth().padding(top = 10.dp)) {
                picked = null
                index++
            }
        }
    }
}

/** The mock test as on paper: all questions on one page, the real time limit, then the answers with explanations. */
@Composable
private fun CitizenMock(graph: AppGraph) {
    val p = LocalPalette.current
    val repo = graph.repository
    var round by remember { mutableIntStateOf(0) }
    val questions = remember(round) { CitizenExam.mock(repo.content.citizen.questions, graph.random) }
    val chosen = remember(round) { mutableStateListOf<Int?>().apply { repeat(questions.size) { add(null) } } }
    var started by remember(round) { mutableStateOf(false) }
    var handedIn by remember(round) { mutableStateOf(false) }
    var timeUp by remember(round) { mutableStateOf(false) }
    var left by remember(round) { mutableIntStateOf(CitizenExam.MINUTES * 60) }
    val score = CitizenExam.score(questions, chosen)

    fun handIn(late: Boolean) {
        timeUp = late
        handedIn = true
        // Counted now, from the answers as they are, not from the last drawn screen (the clock calls this too).
        repo.saveExamScore(CitizenExam.SCORE_KEY, CitizenExam.score(questions, chosen))
    }
    Countdown(started && !handedIn, left, onTick = { left-- }, onTimeUp = { handIn(true) })

    ScreenColumn {
        LargeTitle("Пробний тест", danish = "Medborgerskabsprøven")
        if (!started) {
            Subtitle("${CitizenExam.QUESTIONS} питань данською, ${CitizenExam.MINUTES} хвилин, без словника. Щоб скласти, потрібно щонайменше ${CitizenExam.PASS} правильних відповідей.")
            Note("Переклад і пояснення з’являться після того, як здаси роботу.", Modifier.padding(top = 10.dp))
            PrimaryButton("Почати · ${CitizenExam.MINUTES} хв", Modifier.fillMaxWidth().padding(top = 14.dp)) { started = true }
            return@ScreenColumn
        }
        if (handedIn) {
            val passed = CitizenExam.passed(score)
            Glass(Modifier.fillMaxWidth().padding(top = 8.dp).testTag("citizen-result"), padding = 20.dp) {
                if (timeUp) Text("Час вийшов, роботу здано автоматично.", Modifier.fillMaxWidth(), color = p.bad, fontSize = 14.sp, textAlign = TextAlign.Center)
                Text("$score з ${questions.size}", Modifier.fillMaxWidth(), color = if (passed) p.ok else p.bad, fontSize = 34.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(
                    if (passed) "Складено! Потрібно щонайменше ${CitizenExam.PASS} правильних." else "Поки не складено: потрібно ${CitizenExam.PASS} правильних. Перечитай пояснення нижче.",
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    color = p.muted,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            ClockBar(left, "${chosen.count { it != null }} з ${questions.size} відповідей")
        }
        questions.forEachIndexed { i, q ->
            Glass(Modifier.fillMaxWidth().padding(top = 10.dp), padding = 14.dp) {
                Text("${i + 1}. ${q.danish}", color = p.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                if (handedIn) Text(q.ukrainian, color = p.muted, fontSize = 13.sp)
                q.options.forEachIndexed { o, option ->
                    val state = if (handedIn) graded(chosen[i], o, q.answer) else if (chosen[i] == o) OptionState.SELECTED else OptionState.OPEN
                    OptionButton(option.danish, state, tag = "cq:$i:${option.danish}") { chosen[i] = o }
                }
                if (handedIn) Text(why(q), color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
        if (handedIn) {
            PrimaryButton("Ще раз", Modifier.fillMaxWidth().padding(top = 14.dp)) { round++ }
        } else {
            PrimaryButton("Здати роботу", Modifier.fillMaxWidth().padding(top = 14.dp)) { handIn(false) }
        }
    }
}

/** An answered option: the right one green, a wrong pick red, the rest faded (also when nothing was picked). */
private fun graded(picked: Int?, option: Int, answer: Int): OptionState = when {
    option == answer -> OptionState.RIGHT
    option == picked -> OptionState.WRONG
    else -> OptionState.DIMMED
}

private fun why(q: CitizenQuestion): String {
    val answer = q.options[q.answer]
    return "${answer.danish} — ${answer.ukrainian}. ${q.why}"
}
