package app.danskly.feature.listening

import android.app.Activity
import android.content.ActivityNotFoundException
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import app.danskly.core.exercise.ShadowCheck
import app.danskly.core.exercise.Shadowing
import app.danskly.core.exercise.SoundDrill
import app.danskly.core.learning.Skill
import app.danskly.core.model.Level
import app.danskly.core.navigation.Route
import app.danskly.core.speech.Spoken
import app.danskly.feature.exercises.OptionButton
import app.danskly.feature.exercises.OptionState
import app.danskly.feature.speaking.NO_RECOGNIZER
import app.danskly.feature.speaking.recognizeIntent
import app.danskly.feature.words.plural
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.Glass
import app.danskly.ui.components.GroupedList
import app.danskly.ui.components.LargeTitle
import app.danskly.ui.components.ListRow
import app.danskly.ui.components.ListeningMic
import app.danskly.ui.components.LocalSpeaker
import app.danskly.ui.components.Note
import app.danskly.ui.components.PrimaryButton
import app.danskly.ui.components.ProgressLine
import app.danskly.ui.components.SecondaryButton
import app.danskly.ui.components.SectionTitle
import app.danskly.ui.components.SpeakButton
import app.danskly.ui.components.SpeakPair
import app.danskly.ui.components.Subtitle
import app.danskly.ui.theme.LocalPalette
import app.danskly.ui.theme.TileColors

/** «Що ти почув?»: the phone says one of a few words that sound alike; the learner taps the one heard. */
@Composable
fun HearScreen(graph: AppGraph) {
    val repo = graph.repository
    val p = LocalPalette.current
    val speaker = LocalSpeaker.current
    var round by remember { mutableIntStateOf(0) }
    val rounds = remember(round) { SoundDrill.rounds(repo.content.listening.pairs, graph.random) }
    var index by remember(round) { mutableIntStateOf(0) }
    var right by remember(round) { mutableIntStateOf(0) }
    var picked by remember(round) { mutableStateOf<String?>(null) }
    val item = rounds.getOrNull(index)

    // Every new word is said straight away.
    LaunchedEffect(round, index) { item?.let { speaker.speak(it.said.danish) } }

    ScreenColumn {
        LargeTitle("Що прозвучало?", danish = "Hvad hørte du?")
        if (item == null) {
            RoundResult(right, rounds.size, "Добрий результат, ці звуки ти вже розрізняєш.", "Слухай повільно й порівнюй голосні: саме вони тут різні.")
            PrimaryButton("Ще раз", Modifier.fillMaxWidth().padding(top = 12.dp)) { round++ }
            return@ScreenColumn
        }
        Subtitle("Ці слова звучать схоже. Послухай і вибери те, що прозвучало.")
        ProgressLine(index / rounds.size.toFloat(), p.accent, p.accent.copy(alpha = 0.6f), Modifier.padding(top = 10.dp))
        Text("${index + 1} з ${rounds.size}", color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        Glass(Modifier.fillMaxWidth().padding(top = 10.dp), padding = 20.dp) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { SpeakPair(item.said.danish, big = true) }
            Text("Натисни, щоб послухати ще раз", Modifier.fillMaxWidth().padding(top = 10.dp), color = p.muted, fontSize = 13.sp, textAlign = TextAlign.Center)
        }
        Column(Modifier.padding(top = 10.dp)) {
            item.options.forEach { option ->
                val state = when {
                    picked == null -> OptionState.OPEN
                    option == item.said -> OptionState.RIGHT
                    option.danish == picked -> OptionState.WRONG
                    else -> OptionState.DIMMED
                }
                OptionButton(option.danish, state) {
                    picked = option.danish
                    val ok = option == item.said
                    if (ok) right++
                    repo.recordSkill(Skill.LISTENING, ok)
                    repo.recordAction()
                }
            }
        }
        if (picked != null) {
            Glass(Modifier.fillMaxWidth().padding(top = 10.dp).testTag("hear-words"), padding = 16.dp) {
                item.options.forEach { o ->
                    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        SpeakButton(o.danish)
                        Text(o.danish, color = p.ink, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, modifier = Modifier.padding(start = 12.dp))
                        Text(" — ${o.ukrainian}", color = p.muted, fontSize = 15.sp)
                    }
                }
            }
            val last = index + 1 == rounds.size
            SecondaryButton(if (last) "Підсумок ›" else "Далі ›", Modifier.fillMaxWidth().padding(top = 12.dp)) {
                picked = null
                index++
            }
        }
    }
}

/** «Повтори за диктором»: listen to a sentence, say it after the speaker and see which words were understood. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShadowScreen(graph: AppGraph) {
    val repo = graph.repository
    val p = LocalPalette.current
    var round by remember { mutableIntStateOf(0) }
    val sentences = remember(round) { Shadowing.pick(repo.content.listening.shadow, repo.level.number, graph.random) }
    var index by remember(round) { mutableIntStateOf(0) }
    var right by remember(round) { mutableIntStateOf(0) }
    var check by remember(round) { mutableStateOf<ShadowCheck?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    var listening by remember { mutableStateOf(false) }
    val sentence = sentences.getOrNull(index)

    val listen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        listening = false
        val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS).orEmpty()
        if (result.resultCode == Activity.RESULT_OK && sentence != null) {
            val checked = Shadowing.check(sentence.danish, heard)
            // Only the first try counts; trying again is for practice.
            if (check == null) {
                if (checked.result == Spoken.RIGHT) right++
                repo.recordSkill(Skill.SPEAKING, checked.result == Spoken.RIGHT)
                repo.recordAction()
            }
            check = checked
        }
    }

    ScreenColumn {
        LargeTitle("Повтори за диктором", danish = "Sig det efter")
        if (sentence == null) {
            RoundResult(right, sentences.size, "Добрий результат, тебе добре зрозуміло.", "Слухай речення кілька разів і повторюй разом із диктором.")
            PrimaryButton("Ще ${Shadowing.LENGTH} речень", Modifier.fillMaxWidth().padding(top = 12.dp)) { round++ }
            return@ScreenColumn
        }
        Subtitle("Послухай речення і скажи його так само. Зелені слова телефон зрозумів.")
        ProgressLine(index / sentences.size.toFloat(), p.accent, p.accent.copy(alpha = 0.6f), Modifier.padding(top = 10.dp))
        Text("${index + 1} з ${sentences.size}", color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        Glass(Modifier.fillMaxWidth().padding(top = 10.dp), padding = 20.dp) {
            val c = check
            if (c == null) {
                Text(sentence.danish, Modifier.fillMaxWidth(), color = p.ink, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            } else {
                FlowRow(Modifier.fillMaxWidth().testTag("shadow-words"), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                    c.words.forEach { w ->
                        Text(w.word, color = if (w.heard) p.ok else p.bad, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Text(sentence.ukrainian, Modifier.fillMaxWidth().padding(top = 6.dp), color = p.muted, fontSize = 15.sp, textAlign = TextAlign.Center)
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.Center) { SpeakPair(sentence.danish, big = true) }
        }
        if (listening) {
            Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                ListeningMic(TileColors.pronunciation.first)
                Text("Слухаю… повторюй данською", color = p.muted, fontSize = 14.sp)
            }
        } else {
            val say = if (check == null) "Повторити" else "Ще раз"
            PrimaryButton(say, Modifier.fillMaxWidth().padding(top = 14.dp)) {
                note = null
                listening = true
                try {
                    listen.launch(recognizeIntent(sentence.danish))
                } catch (e: ActivityNotFoundException) {
                    listening = false
                    note = NO_RECOGNIZER
                }
            }
        }
        note?.let { Note(it, Modifier.padding(top = 10.dp)) }
        check?.let { c ->
            Note(shadowFeedback(c), Modifier.padding(top = 10.dp).testTag("shadow-result"))
            SecondaryButton(if (index + 1 < sentences.size) "Далі ›" else "Підсумок ›", Modifier.fillMaxWidth().padding(top = 10.dp)) {
                index++
                check = null
            }
        }
    }
}

fun shadowFeedback(c: ShadowCheck): String = when {
    c.heard.isBlank() -> "Нічого не почуто. Говори трохи голосніше й спробуй ще раз."
    c.result == Spoken.RIGHT -> "✓ Чудово! Зрозуміло все речення."
    c.result == Spoken.CLOSE -> "Майже! Зрозуміло ${c.score}%. Червоні слова послухай ще раз."
    else -> "Зрозуміло ${c.score}%. Послухай повільно й повтори частинами."
}

/** The list of dialogues to listen to. */
@Composable
fun DialoguesScreen(graph: AppGraph) {
    val dialogues = graph.repository.content.listening.dialogues
    ScreenColumn {
        LargeTitle("Діалоги на слух", danish = "Samtaler")
        Subtitle("Послухай розмову й дай відповідь на питання. Текст відкриється після відповідей.")
        // By level, the learner's own level first.
        val mine = graph.repository.level.number
        dialogues.withIndex().groupBy { it.value.level }.toList().sortedBy { (level, _) -> if (level == mine) 0 else level }.forEach { (level, list) ->
            SectionTitle(Level.of(level).let { "${it.title} · ${it.cefr}" } + if (level == mine) " · твій рівень" else "")
            GroupedList(list) { (i, d) ->
                ListRow(R.drawable.ic_section_reading, d.ukrainian, "${d.title} · ${plural(d.questions.size, "питання", "питання", "питань")}", TileColors.exercises.first) {
                    graph.navigator.open(Route.Dialogue(i))
                }
            }
        }
    }
}

/** One dialogue: listen, answer three questions, then read the text with its translation. */
@Composable
fun DialogueScreen(graph: AppGraph, index: Int) {
    val repo = graph.repository
    val p = LocalPalette.current
    val speaker = LocalSpeaker.current
    val dialogues = repo.content.listening.dialogues
    val d = dialogues.getOrNull(index) ?: return ScreenColumn { Subtitle("Діалог не знайдено.") }
    val questions = remember(index) { d.questions.map { it.mixed(graph.random) } }
    val answers = remember(index) { mutableStateListOf<Int?>().apply { repeat(questions.size) { add(null) } } }
    val done = answers.all { it != null }
    val right = questions.indices.count { answers[it] == questions[it].answer }
    val all = d.lines.joinToString(" ") { it.danish }

    ScreenColumn {
        LargeTitle(d.ukrainian, danish = d.title)
        Subtitle("Рівень ${d.level} · послухай розмову, можна кілька разів")
        Glass(Modifier.fillMaxWidth().padding(top = 10.dp), padding = 16.dp) {
            PrimaryButton("Прослухати діалог", Modifier.fillMaxWidth().testTag("play-dialogue")) { speaker.speak(all) }
            SecondaryButton("Повільно", Modifier.fillMaxWidth().padding(top = 8.dp)) { speaker.speak(all, slow = true) }
        }
        SectionTitle("Питання")
        questions.forEachIndexed { qi, q ->
            Glass(Modifier.fillMaxWidth().padding(bottom = 10.dp), padding = 16.dp) {
                Text("${qi + 1}. ${q.question}", color = p.ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.padding(bottom = 6.dp))
                q.options.forEachIndexed { oi, option ->
                    val chosen = answers[qi]
                    val state = when {
                        chosen == null -> OptionState.OPEN
                        oi == q.answer -> OptionState.RIGHT
                        oi == chosen -> OptionState.WRONG
                        else -> OptionState.DIMMED
                    }
                    OptionButton(option, state) {
                        answers[qi] = oi
                        if (answers.all { it != null }) {
                            repo.recordSkill(Skill.LISTENING, questions.indices.count { answers[it] == questions[it].answer }, questions.size)
                            repo.recordAction()
                        }
                    }
                }
            }
        }
        if (!done) {
            Note("Текст розмови з перекладом з’явиться після відповідей на всі питання.", Modifier.padding(top = 4.dp))
            return@ScreenColumn
        }
        Note(if (right == d.questions.size) "✓ Усе правильно — $right з ${d.questions.size}!" else "Правильно $right з ${d.questions.size}. Прочитай текст і послухай ще раз.", Modifier.padding(top = 4.dp).testTag("dialogue-result"))
        SectionTitle("Текст")
        Glass(Modifier.fillMaxWidth().testTag("dialogue-text"), padding = 16.dp) {
            d.lines.forEach { line ->
                Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
                    SpeakButton(line.danish)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text("${line.who}: ${line.danish}", color = p.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(line.ukrainian, color = p.muted, fontSize = 14.sp)
                    }
                }
            }
        }
        if (index + 1 < dialogues.size) {
            PrimaryButton("Наступний діалог  ›", Modifier.fillMaxWidth().padding(top = 14.dp)) { graph.navigator.replace(Route.Dialogue(index + 1)) }
        } else {
            SecondaryButton("До списку діалогів", Modifier.fillMaxWidth().padding(top = 14.dp)) { graph.navigator.back() }
        }
    }
}

/** The end of a round: the score and a line of encouragement. */
@Composable
private fun RoundResult(right: Int, total: Int, good: String, more: String) {
    val p = LocalPalette.current
    Glass(Modifier.fillMaxWidth().padding(top = 12.dp).testTag("listening-result"), padding = 20.dp) {
        Text("$right з $total", Modifier.fillMaxWidth(), color = if (right == total) p.ok else p.ink, fontWeight = FontWeight.Bold, fontSize = 34.sp, textAlign = TextAlign.Center)
        Text(if (right * 10 >= total * 8) good else more, Modifier.fillMaxWidth().padding(top = 6.dp), color = p.muted, textAlign = TextAlign.Center)
    }
}
