package app.danskly.support

import app.danskly.AppGraph
import app.danskly.core.TestContent
import app.danskly.core.ai.AiClient
import app.danskly.core.ai.AiErrorKind
import app.danskly.core.ai.AiException
import app.danskly.core.ai.AiReply
import app.danskly.core.ai.ChatMessage
import app.danskly.core.ai.ServerHealth
import app.danskly.core.learning.LearningRepository
import app.danskly.core.navigation.Navigator
import app.danskly.core.progress.InMemoryProgressStore
import app.danskly.core.speech.Speaker
import app.danskly.core.speech.Voice
import app.danskly.core.time.FixedClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow

/** Records what would have been spoken. */
class FakeSpeaker(voices: List<Voice> = emptyList(), available: Boolean = true) : Speaker {
    val spoken = mutableListOf<Pair<String, Boolean>>()
    var stops = 0
    override val voices: StateFlow<List<Voice>> = MutableStateFlow(voices)
    override val isAvailable: StateFlow<Boolean> = MutableStateFlow(available)

    override fun speak(text: String, slow: Boolean) {
        spoken += text to slow
    }

    override fun stop() {
        stops++
    }

    val last: String? get() = spoken.lastOrNull()?.first
}

/**
 * Answers AI requests from [reply] (by prompt), or fails with [error].
 * Every request is recorded in [requests].
 */
class FakeAiClient(
    var reply: (String) -> String = { "Godt!" },
    var error: AiErrorKind? = null,
    var health: ServerHealth = ServerHealth(2, listOf("deepseek-v4.1-flash"), false),
    var model: String? = "deepseek-v4.1-flash",
    var streamParts: List<String>? = null,
) : AiClient {
    /** When set, every answer waits until it is completed, so a test can look at the waiting screen. */
    var gate: CompletableDeferred<Unit>? = null
    val requests = mutableListOf<List<ChatMessage>>()
    val reports = mutableListOf<Pair<String, String>>()
    override var lastModel: String? = null

    override suspend fun complete(messages: List<ChatMessage>, json: Boolean): AiReply {
        requests += messages
        gate?.await()
        error?.let { throw AiException(it) }
        lastModel = model
        return AiReply(reply(messages.last().content), model)
    }

    override fun stream(messages: List<ChatMessage>): Flow<String> = flow {
        requests += messages
        gate?.await()
        error?.let { throw AiException(it) }
        lastModel = model
        val parts = streamParts ?: listOf(reply(messages.last().content))
        var text = ""
        for (p in parts) {
            text += p
            emit(text)
        }
    }

    override suspend fun health(): ServerHealth {
        gate?.await()
        error?.let { throw AiException(it) }
        return health
    }

    override suspend fun report(content: String, reason: String) {
        error?.let { throw AiException(it) }
        reports += content to reason
    }

    companion object {
        /** Gap tasks for a rule: two good ones and one without a gap, which the app must drop. */
        const val RULE_TASKS_JSON =
            """[{"gap":"Jeg har ___ hund.","answer":"en","wrong":["et","den","de"],"uk":"У мене є собака.","why":"hund — спільного роду."},""" +
                """{"gap":"Vi bor i ___ hus.","answer":"et","wrong":["en","den"],"uk":"Ми живемо в будинку.","why":"hus — середнього роду."},""" +
                """{"gap":"Uden hul.","answer":"x","wrong":["a","b","c"]}]"""

        const val DETAILS_JSON =
            """{"pos":"іменник","usage":"Вживається в подорожах.","forms":[["Однина","en kuffert"],["Множина","kufferter"]],""" +
                """"examples":[{"label":"Аеропорт","da":"Min kuffert er tung.","uk":"Моя валіза важка."}],"phrases":[{"da":"pakke kufferten","uk":"пакувати валізу"}]}"""

        /** Replies like a well-behaved model for every prompt the app sends. */
        fun smart() = FakeAiClient(reply = { prompt ->
            when {
                prompt.contains("словникову статтю") -> DETAILS_JSON
                // Every listed word gets level 3 (B2+), so a test can see the pill appear.
                prompt.contains("Визнач рівень") -> prompt.lines().filter { it.startsWith("- ") }
                    .joinToString(",", "{", "}") { "\"" + it.removePrefix("- ").substringBefore(" (") + "\":3" }
                prompt.contains("розпізнаний з фото") -> FakeTextReader.SAMPLE
                prompt.contains("вибрав із данського тексту") -> """["en beboer|мешканець","en ulejlighed|незручність","at lukke|закривати"]"""
                prompt.contains("8 нових данських слів і 4 корисні вирази") -> """["en billetautomat|квитковий автомат","Hvor ligger gaten?|Де вихід на посадку?"]"""
                prompt.contains("ТІЛЬКИ на це правило") -> RULE_TASKS_JSON
                prompt.contains("одне коротке речення") -> """{"da":"Jeg læser en bog.","uk":"Я читаю книгу."}"""
                prompt.contains("Переклади українською") -> "Шановні слухачі курсів"
                else -> "Hej! Jeg er din dansklærer."
            }
        })
    }
}

/** A complete app graph with real content and progress in memory. */
fun testGraph(
    ai: FakeAiClient = FakeAiClient.smart(),
    // Speakers list voices best first, like AndroidSpeaker does.
    speaker: FakeSpeaker = FakeSpeaker(listOf(Voice("Magnus (Enhanced)", "da-DK"), Voice("Sara", "da-DK"))),
    serverUrl: String = "https://danskly.test",
    clock: FixedClock = FixedClock(20_000 * FixedClock.DAY_MILLIS),
    store: InMemoryProgressStore = InMemoryProgressStore(),
    onboarded: Boolean = true,
    level: app.danskly.core.model.Level = app.danskly.core.model.Level.DEFAULT,
    content: app.danskly.core.model.Content = TestContent.content,
    textReader: FakeTextReader = FakeTextReader(),
    reminders: app.danskly.core.reminder.ReminderAlarm = FakeReminderAlarm(),
    // Most tests turn cards over; [RecallCardTest] and the screenshots of it ask for the word.
    recallCards: Boolean = false,
): AppGraph = AppGraph(
    repository = LearningRepository(content, store, clock).apply {
        if (onboarded) updateSettings { it.copy(onboarded = true, level = level, recallCards = recallCards) }
    },
    speaker = speaker,
    ai = ai,
    builtInServerUrl = serverUrl,
    navigator = Navigator(),
    random = kotlin.random.Random(7),
    textReader = textReader,
    reminders = reminders,
)

/** Remembers every reminder time it was asked to set (null = cancelled). */
class FakeReminderAlarm : app.danskly.core.reminder.ReminderAlarm {
    val scheduled = mutableListOf<Int?>()

    override fun schedule(minutes: Int?) {
        scheduled += minutes
    }
}

/** "Reads" a photo by returning [text], or fails with [error]. Records which images it was asked to read. */
class FakeTextReader(var text: String = SAMPLE, var error: Exception? = null) : app.danskly.core.photo.TextReader {
    val images = mutableListOf<String>()

    override suspend fun read(image: String): String {
        images += image
        error?.let { throw it }
        return text
    }

    companion object {
        const val SAMPLE = "Kære beboere!\nPå mandag bliver vandet lukket fra kl. 8 til 12.\nVi beklager ulejligheden.\nMed venlig hilsen\nVicevært"
    }
}
