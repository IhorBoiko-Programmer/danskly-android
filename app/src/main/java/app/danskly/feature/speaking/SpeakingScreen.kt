package app.danskly.feature.speaking

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import app.danskly.core.learning.Skill
import app.danskly.core.speech.SpeakingCheck
import app.danskly.core.speech.SpeakingPractice
import app.danskly.core.speech.Spoken
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.Glass
import app.danskly.ui.components.LargeTitle
import app.danskly.ui.components.ListeningMic
import app.danskly.ui.components.Note
import app.danskly.ui.components.PrimaryButton
import app.danskly.ui.components.ProgressLine
import app.danskly.ui.components.SecondaryButton
import app.danskly.ui.components.SpeakPair
import app.danskly.ui.components.Subtitle
import app.danskly.ui.theme.LocalPalette
import app.danskly.ui.theme.TileColors

/**
 * "Говоримо вголос": the learner listens to a word or phrase, says it, and the phone's speech
 * recognition (Danish) tells whether it understood. A recognizer that understands you is a good sign
 * that a Dane will too.
 */
@Composable
fun SpeakingScreen(graph: AppGraph) {
    val repo = graph.repository
    val p = LocalPalette.current
    var round by remember { mutableIntStateOf(0) }
    val words = remember(round) { SpeakingPractice.pick(repo.words, repo.progress.value, graph.random) }
    var index by remember(round) { mutableIntStateOf(0) }
    var right by remember(round) { mutableIntStateOf(0) }
    var check by remember(round) { mutableStateOf<SpeakingCheck?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    var listening by remember { mutableStateOf(false) }
    val word = words.getOrNull(index)

    val listen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        listening = false
        val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS).orEmpty()
        if (result.resultCode == Activity.RESULT_OK && word != null) {
            val checked = SpeakingPractice.check(word.display, heard)
            if (check == null && checked.result == Spoken.RIGHT) right++
            if (check == null) repo.recordSkill(Skill.SPEAKING, checked.result == Spoken.RIGHT)
            if (check == null) repo.recordAction()
            check = checked
        }
    }

    ScreenColumn {
        LargeTitle("Говоримо вголос", danish = "Tal højt")
        if (word == null) {
            Subtitle("Готово! Без помилок вимовлено $right з ${words.size}.")
            PrimaryButton("Ще ${SpeakingPractice.LENGTH} слів", Modifier.fillMaxWidth().padding(top = 12.dp)) { round++ }
            return@ScreenColumn
        }
        Subtitle("${index + 1} з ${words.size} · послухай і скажи данською")
        ProgressLine(index / words.size.toFloat(), TileColors.pronunciation.first, TileColors.pronunciation.second, Modifier.padding(vertical = 8.dp))
        Glass(Modifier.fillMaxWidth().padding(top = 8.dp), padding = 20.dp) {
            Text(word.display, Modifier.fillMaxWidth(), color = p.ink, fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(word.ukrainian, Modifier.fillMaxWidth().padding(top = 4.dp), color = p.muted, fontSize = 16.sp, textAlign = TextAlign.Center)
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                SpeakPair(word.display, big = true)
            }
        }
        if (listening) {
            Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                ListeningMic(TileColors.pronunciation.first)
                Text("Слухаю… говори данською", color = p.muted, fontSize = 14.sp)
            }
        } else {
            PrimaryButton("🎤 Сказати", Modifier.fillMaxWidth().padding(top = 14.dp)) {
                note = null
                listening = true
                try {
                    listen.launch(recognizeIntent(word.display))
                } catch (e: ActivityNotFoundException) {
                    listening = false
                    note = NO_RECOGNIZER
                }
            }
        }
        note?.let { Note(it, Modifier.padding(top = 10.dp)) }
        check?.let { c ->
            Note(feedback(c), Modifier.padding(top = 10.dp).testTag("speaking-result"))
            SecondaryButton(if (index + 1 < words.size) "Далі ›" else "Підсумок ›", Modifier.fillMaxWidth().padding(top = 10.dp)) {
                index++
                check = null
            }
        }
    }
}

/** Asks the phone's speech recognition to listen for Danish. */
fun recognizeIntent(prompt: String, language: String = DANISH): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language)
    .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, MAX_GUESSES)
    .putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)

fun feedback(c: SpeakingCheck): String = when {
    c.heard.isBlank() -> "Нічого не почуто. Говори трохи голосніше й спробуй ще раз."
    c.result == Spoken.RIGHT -> "✓ Чудово! Почуто: «${c.heard}»"
    c.result == Spoken.CLOSE -> "Майже! Почуто: «${c.heard}». Послухай ще раз і повтори."
    else -> "Не зовсім. Почуто: «${c.heard}». Послухай повільно (🐢) і спробуй ще."
}

const val DANISH = "da-DK"
const val UKRAINIAN = "uk-UA"
private const val MAX_GUESSES = 5
const val NO_RECOGNIZER = "На телефоні немає розпізнавання мовлення. Встанови або увімкни застосунок Google, щоб тренувати вимову вголос."
