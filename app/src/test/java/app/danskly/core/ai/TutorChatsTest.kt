package app.danskly.core.ai

import app.danskly.core.progress.ProgressCodec
import app.danskly.core.model.Progress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TutorChatsTest {

    private fun user(t: String) = ChatMessage(Role.USER, t)
    private fun bot(t: String) = ChatMessage(Role.ASSISTANT, t)

    @Test
    fun theNewestComesFirstAndTheSameIdIsReplaced() {
        var chats = TutorChats.save(emptyList(), SavedChat(1, listOf(user("Hej"), bot("Hej!"))))
        chats = TutorChats.save(chats, SavedChat(2, listOf(user("Tak"))))
        assertEquals(listOf(2L, 1L), chats.map { it.id })
        chats = TutorChats.save(chats, SavedChat(1, listOf(user("Hej"), bot("Hej!"), user("Mere"), bot(""))))
        assertEquals(listOf(1L, 2L), chats.map { it.id })
        // An empty answer (still typing) is not kept.
        assertEquals(3, chats.first().messages.size)
        assertEquals(listOf(2L), TutorChats.delete(chats, 1).map { it.id })
    }

    @Test
    fun limitsKeepTheProgressSmall() {
        var chats = emptyList<SavedChat>()
        repeat(TutorChats.MAX_CHATS + 5) { chats = TutorChats.save(chats, SavedChat(it.toLong(), listOf(user("$it")))) }
        assertEquals(TutorChats.MAX_CHATS, chats.size)
        assertEquals((TutorChats.MAX_CHATS + 4).toLong(), chats.first().id)
        val long = SavedChat(1, List(TutorChats.MAX_MESSAGES + 10) { user("m$it") })
        assertEquals(TutorChats.MAX_MESSAGES, TutorChats.save(emptyList(), long).single().messages.size)
        // A chat without any message of the learner is not saved.
        assertTrue(TutorChats.save(chats, SavedChat(99, listOf(bot("Hej")))).none { it.id == 99L })
    }

    @Test
    fun titleIsTheFirstQuestion() {
        assertEquals("Hvordan siger man", SavedChat(1, listOf(bot("Hej"), user("Hvordan siger man\nmere tekst"))).title)
        val long = "a".repeat(60)
        assertEquals("a".repeat(48) + "…", SavedChat(1, listOf(user(long))).title)
        assertEquals("", SavedChat(1, emptyList()).title)
    }

    @Test
    fun chatsAreKeptWithTheProgress() {
        val p = Progress(chats = listOf(SavedChat(5, listOf(user("Hej"), bot("Hej, hvordan går det?")))))
        assertEquals(p.chats, ProgressCodec.decode(ProgressCodec.encode(p)).chats)
    }
}
