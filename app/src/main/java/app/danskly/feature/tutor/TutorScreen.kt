package app.danskly.feature.tutor

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.danskly.AppGraph
import app.danskly.R
import app.danskly.core.ai.AiException
import app.danskly.core.ai.AiTasks
import app.danskly.core.ai.ChatMessage
import app.danskly.core.ai.Role
import app.danskly.feature.words.plural
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.GroupedList
import app.danskly.ui.components.ICON_TINT
import app.danskly.ui.components.LargeTitle
import app.danskly.ui.components.ListRow
import app.danskly.ui.components.Note
import app.danskly.ui.components.ReportAi
import app.danskly.ui.components.SectionTitle
import app.danskly.ui.components.Subtitle
import app.danskly.ui.components.TypingDots
import app.danskly.ui.components.tileEdge
import app.danskly.ui.theme.LocalPalette
import app.danskly.ui.theme.TileColors
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/** Chat with the AI teacher. Answers stream in as they are written. */
@Composable
fun TutorScreen(graph: AppGraph) {
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    val messages = remember { mutableStateListOf<ChatMessage>() }
    val failed = remember { mutableStateListOf<Int>() }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var allChats by remember { mutableStateOf(false) }
    // The saved chat this one continues (null until the first answer of a new chat is saved).
    var chatId by remember { mutableStateOf<Long?>(null) }
    val chats = graph.repository.progress.collectAsState().value.chats

    fun send(text: String) {
        if (text.isBlank() || busy) return
        messages += ChatMessage(Role.USER, text.trim())
        val history = AiTasks.chat(messages.toList())
        // Empty until the first words arrive; drawn as typing dots meanwhile.
        messages += ChatMessage(Role.ASSISTANT, "")
        busy = true
        scope.launch {
            graph.ai.stream(history)
                .catch { e ->
                    failed += messages.lastIndex
                    messages[messages.lastIndex] = ChatMessage(Role.ASSISTANT, (e as? AiException)?.message ?: e.message.orEmpty())
                }
                .collect { messages[messages.lastIndex] = ChatMessage(Role.ASSISTANT, it) }
            // Kept after every answer, so the learner can come back to it; failed answers are not kept.
            chatId = graph.repository.saveChat(chatId, messages.filterIndexed { i, _ -> i !in failed })
            busy = false
        }
    }

    ScreenColumn {
        LargeTitle("ШІ-тренер", danish = "AI-træner")
        if (!graph.isAiConfigured) {
            Note("ШІ-тренер запрацює, коли в Налаштуваннях буде вказано сервер ШІ.")
            return@ScreenColumn
        }
        if (messages.isEmpty()) {
            Subtitle("Пиши данською чи українською — тренер відповість, виправить і пояснить")
            if (chats.isNotEmpty()) {
                // Earlier chats, the latest first: tap to go on where you stopped.
                SectionTitle("Продовжити розмову")
                GroupedList(if (allChats) chats else chats.take(SHOWN_CHATS)) { chat ->
                    ListRow(R.drawable.ic_chat, chat.title.replaceFirstChar { it.uppercase() }, plural(chat.messages.size, "повідомлення", "повідомлення", "повідомлень"), p.accent) {
                        messages.clear()
                        messages.addAll(chat.messages)
                        failed.clear()
                        chatId = chat.id
                    }
                }
                if (chats.size > SHOWN_CHATS && !allChats) {
                    Text(
                        "Усі розмови (${chats.size}) ›",
                        Modifier.padding(top = 8.dp).clip(RoundedCornerShape(50)).clickable { allChats = true }.padding(horizontal = 6.dp, vertical = 4.dp).testTag("all-chats"),
                        color = p.accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            SectionTitle("З чого почати")
            // The ready-made starters as even cards, two by two, each saying what will happen.
            AiTasks.chatStarters.zip(STARTER_LOOKS).withIndex().chunked(2).forEach { row ->
                Row(Modifier.padding(bottom = 10.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { (i, pair) ->
                        val (starter, look) = pair
                        StarterCard(look.first, starter.first, look.second, TileColors.list[i % TileColors.list.size]) { send(starter.second) }
                    }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.End) {
                // A saved chat can be deleted from the history.
                chatId?.let { id ->
                    Text(
                        "Видалити",
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(enabled = !busy, role = androidx.compose.ui.semantics.Role.Button) {
                                graph.repository.deleteChat(id)
                                messages.clear()
                                failed.clear()
                                chatId = null
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("delete-chat"),
                        color = p.bad,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    "Нова розмова",
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(enabled = !busy, role = androidx.compose.ui.semantics.Role.Button) {
                            messages.clear()
                            failed.clear()
                            chatId = null
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("new-chat"),
                    color = p.accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        messages.forEachIndexed { i, m ->
            val mine = m.role == Role.USER
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
                verticalAlignment = Alignment.Bottom,
            ) {
                if (!mine) {
                    Box(Modifier.padding(end = 8.dp).size(30.dp).clip(CircleShape).background(p.accent.copy(alpha = ICON_TINT)), contentAlignment = Alignment.Center) {
                        Icon(painterResource(R.drawable.ic_section_tutor), contentDescription = null, tint = p.accent, modifier = Modifier.size(16.dp))
                    }
                }
                // Mine on the right in the accent colour, the tutor's on the left on glass, each with one sharper corner.
                val shape = if (mine) RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp) else RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)
                val bubble = Modifier
                    .widthIn(max = 300.dp)
                    .clip(shape)
                    .background(if (mine) p.accent else p.glass)
                    .border(1.dp, if (mine) p.accent else p.line, shape)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("message:$i")
                if (m.content.isEmpty()) {
                    Box(bubble.padding(vertical = 5.dp)) { TypingDots("ШІ-тренер пише") }
                } else {
                    Text(m.content, bubble, color = if (mine) Color.White else p.ink, lineHeight = 21.sp)
                }
            }
            val finishedAnswer = !mine && !(busy && i == messages.lastIndex) && i !in failed
            if (finishedAnswer) ReportAi(m.content, graph.ai, Modifier.padding(start = 38.dp))
        }
        // The message field and a round send button side by side, like a messenger.
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Напиши повідомлення…") },
                shape = RoundedCornerShape(24.dp),
                maxLines = 5,
                modifier = Modifier.weight(1f).testTag("chat-input"),
            )
            val canSend = !busy && input.isNotBlank()
            Box(
                Modifier
                    .padding(start = 8.dp)
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(if (canSend) p.accent else p.line)
                    .clickable(enabled = canSend, onClickLabel = "Надіслати", role = androidx.compose.ui.semantics.Role.Button) {
                        send(input)
                        input = ""
                    }
                    .semantics { contentDescription = "Надіслати" }
                    .testTag("send"),
                contentAlignment = Alignment.Center,
            ) { Text("↑", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

/** A line icon and a short line for each ready-made starter, in the order of [AiTasks.chatStarters]. */
private val STARTER_LOOKS = listOf(
    R.drawable.ic_chat to "Питання по одному, з виправленнями",
    R.drawable.ic_repeat to "5 речень про роботу, потім перевірка",
    R.drawable.ic_section_grammar to "Де ставити ikke простими словами",
    R.drawable.ic_mic to "Коротке інтерв’ю, як на іспиті",
)

@Composable
private fun RowScope.StarterCard(@DrawableRes icon: Int, title: String, note: String, color: Color, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(shape)
            .background(p.glass)
            .border(1.dp, tileEdge(), shape)
            .clickable(onClickLabel = title, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Centred like every tile: a round icon, the name and what will happen.
        Box(Modifier.size(52.dp).clip(CircleShape).background(color.copy(alpha = ICON_TINT)), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
        }
        Text(title, Modifier.padding(top = 12.dp), color = p.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp, textAlign = TextAlign.Center)
        Text(note, Modifier.padding(top = 4.dp), color = p.muted, fontSize = 12.sp, lineHeight = 16.sp, textAlign = TextAlign.Center)
    }
}

/** How many earlier chats show before «Усі розмови». */
private const val SHOWN_CHATS = 3
