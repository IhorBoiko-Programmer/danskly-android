package app.danskly.feature.reading

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.core.ai.AiException
import app.danskly.core.ai.AiTasks
import app.danskly.core.ai.ChatMessage
import app.danskly.core.ai.Role as ChatRole
import app.danskly.core.learning.AddWordResult
import app.danskly.core.learning.LearningRepository
import app.danskly.core.learning.TextPiece
import app.danskly.core.learning.WordLookup
import app.danskly.core.model.Word
import app.danskly.core.navigation.Route
import app.danskly.ui.components.PrimaryButton
import app.danskly.ui.components.SecondaryButton
import app.danskly.ui.components.SpeakButton
import app.danskly.ui.components.Thinking
import app.danskly.ui.theme.LocalPalette
import app.danskly.ui.theme.TileColors
import kotlinx.coroutines.launch

/** Which word of the text the learner tapped: the line it is on, its place in the line and the bare word. */
data class Tap(val line: Int, val piece: Int, val word: String)

/**
 * A Danish text where every word can be tapped. The card for the tapped word opens right under its line,
 * so it is always next to the word, even in a long text.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TappableText(text: String, tapped: Tap?, onTap: (Tap) -> Unit, scale: Float = 1f, card: @Composable (Tap) -> Unit) {
    val lines = remember(text) { text.split('\n').map { WordLookup.pieces(it) } }
    Column(Modifier.fillMaxWidth().testTag("reading-text")) {
        lines.forEachIndexed { li, pieces ->
            if (pieces.isEmpty()) {
                Spacer(Modifier.height(10.dp))
            } else {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    pieces.forEachIndexed { pi, piece -> PieceText(piece, tapped?.line == li && tapped.piece == pi, scale, Modifier.testTag("w:$li:$pi")) { onTap(Tap(li, pi, it)) } }
                }
            }
            tapped?.takeIf { it.line == li }?.let { card(it) }
        }
    }
}

@Composable
private fun PieceText(piece: TextPiece, selected: Boolean, scale: Float, modifier: Modifier, onTap: (String) -> Unit) {
    val p = LocalPalette.current
    val word = piece.word
    // A name or a number takes its own taps, so they do not open the word next to it (a tap counts for any
    // tappable word within the finger's reach).
    val tappable = if (word == null) Modifier.pointerInput(Unit) { detectTapGestures { } } else Modifier.clickable(role = Role.Button, onClickLabel = "Переклад слова") { onTap(word) }
    Text(
        piece.text,
        modifier
            .clip(RoundedCornerShape(5.dp))
            .background(if (selected) TileColors.reading.first.copy(alpha = 0.28f) else Color.Transparent)
            .then(tappable)
            .padding(horizontal = 1.dp),
        color = p.ink,
        fontSize = 17.sp * scale,
        lineHeight = 26.sp * scale,
        fontWeight = if (piece.isSpeaker) FontWeight.Bold else FontWeight.Normal,
    )
}

/**
 * The card for a tapped word: its dictionary form and translation, with a way to its page; for a word the
 * dictionary does not have, the AI translates it in the sense of the text and it can go to «Мої слова».
 */
@Composable
fun WordCard(graph: AppGraph, tapped: Tap, context: String, onClose: () -> Unit) {
    val p = LocalPalette.current
    val repo = graph.repository
    val result = remember(tapped) { graph.lookup.lookUp(tapped.word) }
    val known = result?.word
    var proposal by remember(tapped) { mutableStateOf<Word?>(null) }
    var busy by remember(tapped) { mutableStateOf(false) }
    var message by remember(tapped) { mutableStateOf<String?>(null) }
    var added by remember(tapped) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(TileColors.reading.first.copy(alpha = 0.12f))
            .padding(14.dp)
            .testTag("word-card"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                val shown = known ?: proposal
                if (shown != null) {
                    val form = if (shown.danish.equals(tapped.word, ignoreCase = true) || shown.verbBase.equals(tapped.word, ignoreCase = true)) "" else "${tapped.word} → "
                    Text("$form${shown.display}", color = p.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(shown.ukrainian, color = p.ink, fontSize = 16.sp)
                    // Found only by its ending: say so, the guess can be wrong.
                    if (result?.sure == false) Text("Мабуть, це форма цього слова", color = p.muted, fontSize = 13.sp)
                } else {
                    Text(tapped.word, color = p.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("Цього слова немає в словнику", color = p.muted, fontSize = 14.sp)
                }
            }
            SpeakButton((known ?: proposal)?.display ?: tapped.word)
            Text(
                "✕",
                Modifier.clip(CircleShape).clickable(onClickLabel = "Закрити") { onClose() }.padding(12.dp).testTag("close-card"),
                color = p.muted,
            )
        }
        if (known != null) {
            SecondaryButton("Сторінка слова ›", Modifier.fillMaxWidth().padding(top = 10.dp), tint = TileColors.reading.first) {
                graph.navigator.open(Route.WordDetails(known.danish))
            }
            return@Column
        }
        val found = proposal
        when {
            busy -> Thinking("Перекладаю", Modifier.padding(top = 10.dp))
            found != null -> {
                // The word is offered to the topic it fits; «Мої слова» stays one tap away.
                val fits = if (found.topic != LearningRepository.MY_WORDS) found.topic else repo.suggestTopic(found.danish, found.ukrainian)
                val add = { topicName: String ->
                    added = true
                    message = when (val r = repo.addCustomWord(found.copy(topic = topicName))) {
                        is AddWordResult.Added -> "Додано в «$topicName» ✓"
                        is AddWordResult.Duplicate -> "Це слово вже є в словнику: ${r.existing.display}"
                    }
                    proposal = null
                }
                // Side by side, so the card stays as short as before and both choices are in view.
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(if (fits == LearningRepository.MY_WORDS) "➕ Додати в «$fits»" else "➕ В «$fits»", Modifier.weight(1f), fill = TileColors.reading.first) { add(fits) }
                    if (fits != LearningRepository.MY_WORDS) {
                        SecondaryButton("В «${LearningRepository.MY_WORDS}»", Modifier.weight(1f)) { add(LearningRepository.MY_WORDS) }
                    }
                }
            }
            added -> Unit
            !graph.isAiConfigured -> Text("Щоб перекласти незнайоме слово, вкажи сервер ШІ в Налаштуваннях.", color = p.muted, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
            else -> SecondaryButton(if (message == null) "✨ Перекласти з ШІ" else "✨ Спробувати ще раз", Modifier.fillMaxWidth().padding(top = 10.dp), tint = TileColors.reading.first) {
                busy = true
                message = null
                scope.launch {
                    message = try {
                        val topics = repo.wordTopics()
                        val reply = graph.ai.complete(listOf(ChatMessage(ChatRole.USER, AiTasks.photoWordsPrompt(listOf(tapped.word), context, topics))), json = true)
                        proposal = AiTasks.parseNewWords(reply.text, LearningRepository.MY_WORDS, topics).firstOrNull()
                        if (proposal == null) NOTHING_FOUND else null
                    } catch (e: AiException) {
                        e.message
                    }
                    busy = false
                }
            }
        }
        message?.let { Text(it, color = p.muted, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp).testTag("card-message")) }
    }
}

const val NOTHING_FOUND = "ШІ не зміг перекласти це слово. Спробуй ще раз."
