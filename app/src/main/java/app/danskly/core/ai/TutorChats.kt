package app.danskly.core.ai

/** A conversation with the AI tutor, kept so the learner can come back to it. [id] is when it started. */
data class SavedChat(val id: Long, val messages: List<ChatMessage>) {
    /** The learner's first message, shortened: what the chat was about. */
    val title: String
        get() = messages.firstOrNull { it.role == Role.USER }?.content.orEmpty().lineSequence().first().let {
            if (it.length > TITLE) it.take(TITLE).trimEnd() + "…" else it
        }

    private companion object {
        const val TITLE = 48
    }
}

/** The tutor's history: the newest chat first, a limited number of chats and messages so the saved progress stays small. */
object TutorChats {
    const val MAX_CHATS = 20
    const val MAX_MESSAGES = 60

    /** [chat] saved: put first (replacing the same id), without empty answers, the oldest dropped past the limits. */
    fun save(chats: List<SavedChat>, chat: SavedChat): List<SavedChat> {
        val kept = chat.copy(messages = chat.messages.filter { it.content.isNotBlank() }.takeLast(MAX_MESSAGES))
        if (kept.messages.none { it.role == Role.USER }) return chats
        return (listOf(kept) + chats.filter { it.id != chat.id }).take(MAX_CHATS)
    }

    fun delete(chats: List<SavedChat>, id: Long): List<SavedChat> = chats.filter { it.id != id }
}
