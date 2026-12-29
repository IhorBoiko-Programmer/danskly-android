package app.danskly.feature.words

import android.app.Activity
import android.content.ActivityNotFoundException
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.core.exercise.AnswerChecker
import app.danskly.core.exercise.TypingQuestion
import app.danskly.core.exercise.Verdict
import app.danskly.core.learning.Recall
import app.danskly.core.model.LabeledExample
import app.danskly.core.model.Word
import app.danskly.core.text.TextTools
import app.danskly.feature.speaking.NO_RECOGNIZER
import app.danskly.feature.speaking.UKRAINIAN
import app.danskly.feature.speaking.recognizeIntent
import app.danskly.ui.components.LocalSpeaker
import app.danskly.ui.components.Note
import app.danskly.ui.components.PrimaryButton
import app.danskly.ui.components.SpeakPair
import app.danskly.ui.theme.LocalPalette

/** What a card asks: the word itself, with or without its article or «at». */
private fun recallQuestion(word: Word, form: String?) = TypingQuestion(
    tag = "",
    prompt = word.ukrainian,
    hint = null,
    accepted = listOf(word.display),
    // The form the text had counts as well as the dictionary one.
    alternatives = listOfNotNull(word.verbBase, form),
    speak = word.display,
    word = word,
)

/** The other way round: the Danish word is shown, any of its meanings is right. */
private fun meaningQuestion(word: Word) = TypingQuestion(
    tag = "",
    prompt = word.display,
    hint = null,
    accepted = listOf(word.ukrainian) + TextTools.meaningList(word.ukrainian),
    alternatives = emptyList(),
    speak = word.display,
    word = null,
)

/** The small line under the translation: what kind of word to give. */
private fun recallHint(word: Word): String? = when {
    word.article != null -> "іменник · en чи et?"
    word.isVerb -> "дієслово · з at"
    else -> null
}

/** «завтра», «через 3 дні» — when the word comes back after an answer. */
internal fun whenBack(days: Int): String = when (days) {
    0 -> "ще сьогодні"
    1 -> "завтра"
    else -> "через " + plural(days, "день", "дні", "днів")
}

private val RECALLS = listOf(Recall.HARD to "Важко", Recall.GOOD to "Добре", Recall.EASY to "Легко")

/**
 * A card that asks for the word: the translation is shown, the learner types or says the Danish word, then sees
 * whether it was right. Right: how easily it came decides when it comes back. Wrong or «Не пам'ятаю»: the
 * answer is shown and the word stays in today's cards. [onAnswer] gets the result once the learner moves on.
 */
@Composable
internal fun RecallCard(graph: AppGraph, word: Word, example: LabeledExample?, fromDanish: Boolean, onAnswer: (Recall) -> Unit) {
    val p = LocalPalette.current
    val speaker = LocalSpeaker.current
    val repo = graph.repository
    // A word added from a text is asked in its sentence there, with a gap.
    val context = remember(word) { repo.progress.value.contexts[word.danish] }
    val cloze = remember(context, fromDanish) { context?.takeIf { !fromDanish }?.let { TextTools.gap(it) } }
    val question = remember(word, fromDanish) { if (fromDanish) meaningQuestion(word) else recallQuestion(word, cloze?.second) }
    var typed by remember(word) { mutableStateOf(TextFieldValue("")) }
    var verdict by remember(word) { mutableStateOf<Verdict?>(null) }
    var listening by remember(word) { mutableStateOf(false) }
    var note by remember(word) { mutableStateOf<String?>(null) }
    fun check(text: String) {
        if (text.isNotBlank()) verdict = AnswerChecker.check(question, text)
    }
    val listen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        listening = false
        val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (result.resultCode == Activity.RESULT_OK && !heard.isNullOrBlank()) {
            typed = TextFieldValue(heard, TextRange(heard.length))
            check(heard)
        }
    }
    val shown = verdict
    if (shown != null) LaunchedEffect(shown) { speaker.speak(word.display) }

    val shape = RoundedCornerShape(24.dp)
    val edge = when {
        shown == null -> p.accent.copy(alpha = EDGE_ALPHA)
        shown.correct -> p.ok
        else -> p.bad
    }
    Column(
        Modifier
            .padding(top = 4.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(p.glass)
            .border(1.5.dp, edge, shape)
            .padding(vertical = 32.dp, horizontal = 20.dp)
            .testTag("recall-card"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (shown == null) {
            if (word.hasLevel) Box(Modifier.padding(bottom = 12.dp)) { LevelPill(word.level) }
            Text(
                question.prompt,
                fontSize = 32.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.Bold,
                color = p.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp).testTag("recall-prompt"),
            )
            // Danish shown: it can be heard at once; Ukrainian shown: what kind of Danish word to give.
            if (fromDanish) {
                Row(Modifier.padding(top = 12.dp)) { SpeakPair(word.display) }
            } else {
                recallHint(word)?.let { Text(it, color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp)) }
            }
            cloze?.let { (sentence, _) ->
                Text(sentence, color = p.ink, fontSize = 16.sp, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 14.dp).testTag("recall-cloze"))
            }
        } else {
            Text(
                if (shown.correct) "Правильно" else "Правильна відповідь",
                color = if (shown.correct) p.ok else p.bad,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                modifier = Modifier.testTag("recall-verdict"),
            )
            Text(word.display, fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, color = p.ink, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
            Text(word.ukrainian, color = p.muted, fontSize = 15.sp, textAlign = TextAlign.Center)
            shown.note?.let { Text(it, color = p.muted, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp)) }
            // The sentence from the text, whole again; otherwise the word's example.
            if (context != null) {
                Text(context.replace("*", ""), color = p.ink, fontSize = 15.sp, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 14.dp).testTag("card-example"))
            } else {
                example?.let {
                    Text(it.danish, color = p.ink, fontSize = 15.sp, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 14.dp).testTag("card-example"))
                    Text(it.ukrainian, color = p.muted, fontSize = 13.sp, textAlign = TextAlign.Center)
                }
            }
            Row(Modifier.padding(top = 14.dp)) { SpeakPair(word.display) }
        }
    }

    when {
        shown == null -> {
            OutlinedTextField(
                value = typed,
                onValueChange = { typed = it },
                singleLine = true,
                placeholder = { Text(if (fromDanish) "Напиши українською" else "Напиши данською", color = p.muted) },
                trailingIcon = {
                    // Or say it: the phone's speech recognition fills the answer in.
                    IconButton(
                        onClick = {
                            note = null
                            listening = true
                            try {
                                listen.launch(if (fromDanish) recognizeIntent("Скажи українською", UKRAINIAN) else recognizeIntent("Скажи слово данською"))
                            } catch (e: ActivityNotFoundException) {
                                listening = false
                                note = NO_RECOGNIZER
                            }
                        },
                        modifier = Modifier.testTag("recall-speak").semantics { contentDescription = "Сказати" },
                    ) { MicIcon(p.accent) }
                },
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { check(typed.text) }),
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp).testTag("recall-input"),
            )
            note?.let { Note(it, Modifier.padding(top = 8.dp)) }
            PrimaryButton("Перевірити", Modifier.fillMaxWidth().padding(top = 12.dp).testTag("recall-check"), enabled = typed.text.isNotBlank() && !listening) { check(typed.text) }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    "Не пам’ятаю",
                    Modifier
                        .padding(top = 14.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable(role = Role.Button) { verdict = Verdict(false, question.accepted.first()) }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .testTag("recall-reveal"),
                    color = p.muted,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        shown.correct -> {
            Text(
                "Наскільки легко згадалося?",
                color = p.ink,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 10.dp),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RECALLS.forEach { (recall, label) ->
                    val color = when (recall) {
                        Recall.HARD -> p.bad
                        Recall.EASY -> p.ok
                        else -> p.accent
                    }
                    RecallButton(label, whenBack(repo.daysUntilNext(word, recall)), color, Modifier.weight(1f).testTag("recall:${recall.name}")) { onAnswer(recall) }
                }
            }
        }
        else -> PrimaryButton("Далі", Modifier.fillMaxWidth().padding(top = 18.dp).testTag("recall-next")) { onAnswer(Recall.WRONG) }
    }
}

/** A small microphone, drawn so the field needs no icon set. */
@Composable
private fun MicIcon(color: Color) {
    Canvas(Modifier.size(22.dp)) {
        val w = size.width
        val stroke = Stroke(width = w * MIC_STROKE, cap = StrokeCap.Round)
        drawRoundRect(color, topLeft = Offset(w * 0.34f, w * 0.06f), size = Size(w * 0.32f, w * 0.52f), cornerRadius = CornerRadius(w * 0.16f))
        drawArc(color, startAngle = 0f, sweepAngle = 180f, useCenter = false, topLeft = Offset(w * 0.2f, w * 0.2f), size = Size(w * 0.6f, w * 0.56f), style = stroke)
        drawLine(color, Offset(w / 2, w * 0.76f), Offset(w / 2, w * 0.92f), strokeWidth = w * MIC_STROKE, cap = StrokeCap.Round)
    }
}

private const val MIC_STROKE = 0.09f

/** One of «Важко / Добре / Легко», with when the word comes back under it. */
@Composable
private fun RecallButton(label: String, hint: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .clip(shape)
            .background(p.glass)
            .border(1.5.dp, color.copy(alpha = EDGE_ALPHA), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, color = color, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(hint, color = p.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
    }
}

private const val EDGE_ALPHA = 0.55f
