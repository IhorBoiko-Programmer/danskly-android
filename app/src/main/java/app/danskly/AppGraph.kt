package app.danskly

import android.content.Context
import app.danskly.core.ai.AiClient
import app.danskly.core.content.AppInstaller
import app.danskly.core.content.AppVersion
import app.danskly.core.content.ContentUpdater
import app.danskly.core.content.UpdateChecker
import app.danskly.core.exercise.ExerciseGenerator
import app.danskly.core.learning.LearningRepository
import app.danskly.core.learning.WordFormsBuilder
import app.danskly.core.learning.WordLookup
import app.danskly.core.learning.WordSearch
import app.danskly.core.navigation.Navigator
import app.danskly.core.photo.TextReader
import app.danskly.core.reminder.ReminderAlarm
import app.danskly.core.speech.Speaker
import app.danskly.core.time.SystemClock
import app.danskly.data.AndroidReminderAlarm
import app.danskly.data.AndroidSpeaker
import app.danskly.data.ApkInstaller
import app.danskly.data.AssetContent
import app.danskly.data.FileContentCache
import app.danskly.data.HttpAiClient
import app.danskly.data.HttpContentFetcher
import app.danskly.data.MlKitTextReader
import app.danskly.data.SharedPrefsProgressStore
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.random.Random
import okhttp3.OkHttpClient

/**
 * The app's dependencies in one place (manual dependency injection).
 * Screens receive the graph; tests build one with fakes.
 */
/** A review of kept mistakes that can be left and taken up again. */
class MistakeRun(val all: Boolean, val session: app.danskly.core.exercise.ExerciseSession)

class AppGraph(
    val repository: LearningRepository,
    val speaker: Speaker,
    val ai: AiClient,
    val builtInServerUrl: String = "",
    val navigator: Navigator = Navigator(),
    val random: Random = Random.Default,
    val updates: UpdateChecker = UpdateChecker.offline(),
    /** Null when the app cannot install updates itself; the "update" button then opens the download link. */
    val installer: AppInstaller? = null,
    /** Reads text from photos for "Слова з фото". */
    val textReader: TextReader = TextReader.NONE,
    /** Sets the daily reminder on the phone. */
    val reminders: ReminderAlarm = ReminderAlarm.NONE,
) {
    val forms = WordFormsBuilder(repository.content)
    val session = app.danskly.core.learning.DailySession(repository, navigator)
    val search = WordSearch({ repository.activeWords }, forms)
    val lookup = WordLookup({ repository.allWords }, forms, repository.content.details)

    /** The AI server address: the one set in Settings, else the one built into the app. */
    val serverUrl: String get() = repository.progress.value.settings.serverUrl.ifBlank { builtInServerUrl }

    val isAiConfigured: Boolean get() = serverUrl.isNotBlank()

    /**
     * The card on screen in each set of cards (by topic, "" for all words) and whether it is turned over, so
     * coming back from "Усі форми й приклади" shows the same card until it is answered.
     */
    val openCards: MutableMap<String, Pair<String, Boolean>> = mutableMapOf()

    /**
     * The «Мої помилки» review under way ([all] for «Повторити всі», else today's), kept when the learner
     * leaves in the middle, so it goes on from the same question.
     */
    var mistakeRun: MistakeRun? = null

    fun exerciseGenerator() = ExerciseGenerator(
        content = repository.content,
        // Exercises use words up to the learner's level.
        words = { repository.words },
        isStudied = { repository.progress.value.boxOf(it) >= 1 },
        random = random,
        speechAvailable = speaker.isAvailable.value,
    )

    companion object {
        fun create(context: Context): AppGraph {
            val store = SharedPrefsProgressStore(context)
            val cache = FileContentCache(File(context.filesDir, "content"))
            val (content, contentVersion) = ContentUpdater.load(cache) { AssetContent.load(context) }
            val repository = LearningRepository(content, store, SystemClock())
            val http = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .callTimeout(120, TimeUnit.SECONDS)
                .build()
            lateinit var graph: AppGraph
            val fetcher = HttpContentFetcher(http) { graph.serverUrl }
            val updates = UpdateChecker(
                ContentUpdater(fetcher::fetch, cache),
                AppVersion(BuildConfig.VERSION_CODE, "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"),
                contentVersion,
                offerAppUpdates = BuildConfig.SELF_UPDATE,
            )
            val ai = HttpAiClient(
                http = http,
                serverUrl = { graph.serverUrl },
                accessCode = { repository.progress.value.settings.accessCode },
                sessionId = store.sessionId(),
            )
            val speaker = AndroidSpeaker(context, settings = { repository.progress.value.settings })
            val installer = if (BuildConfig.SELF_UPDATE) ApkInstaller(context, http) else null
            graph = AppGraph(
                repository, speaker, ai, BuildConfig.AI_SERVER_URL,
                updates = updates, installer = installer, textReader = MlKitTextReader(context), reminders = AndroidReminderAlarm(context),
            )
            // Android forgets alarms when the app is force-stopped; setting it on every start keeps it alive.
            graph.reminders.schedule(repository.progress.value.settings.reminderMinutes)
            return graph
        }
    }
}
