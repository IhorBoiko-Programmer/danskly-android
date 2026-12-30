package app.danskly.core.progress

import app.danskly.core.ai.ChatMessage
import app.danskly.core.ai.Role
import app.danskly.core.ai.SavedChat
import app.danskly.core.exercise.ChoiceQuestion
import app.danskly.core.exercise.Question
import app.danskly.core.exercise.TilesQuestion
import app.danskly.core.exercise.TypingQuestion
import app.danskly.core.json.Json
import app.danskly.core.json.JsonException
import app.danskly.core.json.JsonValue
import app.danskly.core.json.bool
import app.danskly.core.json.child
import app.danskly.core.json.double
import app.danskly.core.json.int
import app.danskly.core.json.json
import app.danskly.core.json.list
import app.danskly.core.json.long
import app.danskly.core.json.obj
import app.danskly.core.json.str
import app.danskly.core.json.strOrNull
import app.danskly.core.json.strings
import app.danskly.core.model.AccentColor
import app.danskly.core.model.Article
import app.danskly.core.model.CardState
import app.danskly.core.model.DailyPlan
import app.danskly.core.model.DailyTask
import app.danskly.core.model.DayLog
import app.danskly.core.model.Example
import app.danskly.core.model.LabeledExample
import app.danskly.core.model.LearningGoal
import app.danskly.core.model.Level
import app.danskly.core.model.MistakeEntry
import app.danskly.core.model.OrdleDay
import app.danskly.core.model.Progress
import app.danskly.core.model.Settings
import app.danskly.core.model.ThemeMode
import app.danskly.core.model.Word
import app.danskly.core.model.WordDetails
import app.danskly.core.text.TextTools

/** Converts [Progress] to and from JSON. Unknown or missing fields fall back to defaults. */
object ProgressCodec {

    private const val VERSION = 1

    fun encode(p: Progress): String = Json.write(
        json(
            "version" to VERSION,
            "cards" to p.cards.mapValues { (_, c) -> card(c) },
            "rules" to p.rules.mapValues { (_, c) -> card(c) },
            "ruleLog" to p.ruleLog,
            "contexts" to p.contexts,
            "streak" to p.streak,
            "lastActive" to p.lastActiveDate,
            "day" to p.day?.let { json("date" to it.date, "actions" to it.actions, "done" to it.done.map { t -> t.name }) },
            "plan" to p.plan?.let { json("date" to it.date, "words" to it.newWords, "review" to it.review, "reviewed" to it.reviewed, "rule" to it.rule) },
            "quizCorrect" to p.quizCorrect,
            "quizTotal" to p.quizTotal,
            "reading" to p.readingScores.mapKeys { it.key.toString() },
            "custom" to p.customWords.map { json("da" to it.danish, "uk" to it.ukrainian, "topic" to it.topic, "article" to it.article?.text, "level" to it.level.takeIf { _ -> it.hasLevel }) },
            "details" to p.wordDetails.mapValues { (_, d) -> encodeDetails(d) },
            "examples" to p.exampleSentences.mapValues { (_, e) -> json("da" to e.danish, "uk" to e.ukrainian) },
            "history" to p.history,
            "mistakes" to p.mistakes,
            "passed" to p.passedTopics,
            "passedWords" to p.passedWords.mapValues { (_, v) -> v.sorted() },
            "blitz" to p.blitzBest,
            "games" to p.gameBest,
            "cardPlace" to p.cardPlace,
            "ordle" to p.ordle?.let { mapOf("day" to it.day, "guesses" to it.guesses, "hint" to it.hint, "letters" to it.letters) },
            "review" to p.mistakeLog.map { json("q" to encodeQuestion(it.question), "step" to it.step, "due" to it.due) },
            "freezes" to p.freezes,
            "bestStreak" to p.bestStreak,
            "frozeOn" to p.freezeUsedOn,
            "fixed" to p.mistakesFixed,
            "exam" to p.examBest,
            "goalDays" to p.goalDays.sorted(),
            "removed" to p.removedWords.sorted(),
            "skills" to p.skillLog,
            "chats" to p.chats.map { c -> json("id" to c.id, "m" to c.messages.map { m -> json("r" to m.role.wire, "t" to m.content) }) },
            "settings" to p.settings.let {
                json(
                    "voice" to it.voiceName,
                    "rate" to it.speechRate,
                    "volume" to it.volume,
                    "auto" to it.autoSpeak,
                    "shuffle" to it.shuffleCards,
                    "recall" to it.recallCards,
                    "fromDa" to it.cardsFromDanish,
                    "newWords" to it.newWordsPerDay,
                    "code" to it.accessCode,
                    "server" to it.serverUrl,
                    "level" to it.level.number,
                    "goal" to it.goal?.name,
                    "onboarded" to it.onboarded,
                    "reminder" to it.reminderMinutes,
                    "tips" to it.tipsSeen,
                    "theme" to it.theme.name,
                    "accent" to it.accent.name,
                    "haptics" to it.haptics,
                    "textSize" to it.readingSize,
                )
            },
        ),
    )

    /** Reads saved progress. Returns fresh progress if the text is missing or damaged. */
    fun decode(text: String?): Progress {
        if (text.isNullOrBlank()) return Progress()
        return try {
            decodeObject(Json.parse(text).obj())
        } catch (e: JsonException) {
            Progress()
        }
    }

    /** Reads a backup file; null when the text is not a Danskly backup (so nothing is overwritten by mistake). */
    fun decodeBackup(text: String): Progress? = try {
        val o = Json.parse(text).obj()
        if (o.child("cards") == null || o.int("version") == 0) null else decodeObject(o)
    } catch (e: JsonException) {
        null
    }

    private fun decodeObject(o: JsonValue.Obj): Progress {
        return Progress(
            cards = cards(o.child("cards")),
            rules = cards(o.child("rules")),
            ruleLog = strings(o.child("ruleLog")),
            contexts = strings(o.child("contexts")),
            streak = o.int("streak"),
            lastActiveDate = o.strOrNull("lastActive"),
            day = o.child("day")?.let { d ->
                DayLog(d.str("date"), d.int("actions"), d.strings("done").mapNotNull { name -> DailyTask.entries.firstOrNull { it.name == name } }.toSet())
            },
            plan = o.child("plan")?.let { DailyPlan(it.str("date"), it.strings("words"), it.strings("review"), it.strings("reviewed"), it.strOrNull("rule")) },
            quizCorrect = o.int("quizCorrect"),
            quizTotal = o.int("quizTotal"),
            readingScores = scores(o.child("reading")),
            customWords = o.list("custom").map { it.obj() }.map {
                Word(it.str("da"), TextTools.meanings(it.str("uk")), it.str("topic"), Article.fromText(it.strOrNull("article")), isCustom = true, level = it.int("level", 0))
            },
            wordDetails = o.child("details")?.fields.orEmpty().mapValues { (_, v) -> decodeDetails(v.obj()) },
            exampleSentences = o.child("examples")?.fields.orEmpty().mapValues { (_, v) -> v.obj().let { Example(it.str("da"), it.str("uk")) } },
            history = counts(o.child("history")),
            mistakes = counts(o.child("mistakes")),
            passedTopics = counts(o.child("passed")),
            passedWords = o.child("passedWords")?.let { w -> w.fields.keys.associateWith { w.strings(it).toSet() } }.orEmpty(),
            blitzBest = o.int("blitz"),
            gameBest = counts(o.child("games")),
            ordle = o.child("ordle")?.let { OrdleDay(it.str("day"), it.list("guesses").map { g -> (g as JsonValue.Str).value }, it.bool("hint"), it.list("letters").map { n -> (n as JsonValue.Num).value.toInt() }) },
            cardPlace = o.child("cardPlace")?.let { c -> c.fields.keys.associateWith { c.str(it) } }.orEmpty(),
            mistakeLog = o.list("review").mapNotNull { e ->
                val x = e as? JsonValue.Obj ?: return@mapNotNull null
                val q = x.child("q")?.let { decodeQuestion(it) } ?: return@mapNotNull null
                MistakeEntry(q, x.int("step"), x.long("due"))
            },
            freezes = o.int("freezes"),
            bestStreak = maxOf(o.int("bestStreak"), o.int("streak")),
            freezeUsedOn = o.strOrNull("frozeOn"),
            mistakesFixed = o.int("fixed"),
            // Scores saved before PD2 was added were PD3's, kept by part name.
            examBest = counts(o.child("exam")).mapKeys { (k, _) -> LEGACY_EXAM_KEYS[k] ?: k },
            goalDays = o.strings("goalDays").toSet(),
            removedWords = o.strings("removed").toSet(),
            skillLog = strings(o.child("skills")),
            chats = o.list("chats").mapNotNull { c ->
                val x = c as? JsonValue.Obj ?: return@mapNotNull null
                SavedChat(
                    x.long("id"),
                    x.list("m").mapNotNull { m ->
                        val y = m as? JsonValue.Obj ?: return@mapNotNull null
                        ChatMessage(if (y.str("r") == Role.USER.wire) Role.USER else Role.ASSISTANT, y.str("t"))
                    },
                )
            },
            settings = o.child("settings")?.let { s ->
                Settings(
                    voiceName = s.strOrNull("voice"),
                    // 0.95 was the default before 1×: it becomes the new default, a speed the learner chose stays.
                    speechRate = s.double("rate", Settings().speechRate.toDouble()).toFloat().let { if (it == OLD_DEFAULT_RATE) Settings().speechRate else it },
                    volume = s.double("volume", 1.0).toFloat(),
                    autoSpeak = s.bool("auto"),
                    shuffleCards = s.bool("shuffle"),
                    recallCards = s.bool("recall", true),
                    cardsFromDanish = s.bool("fromDa", false),
                    newWordsPerDay = s.int("newWords", Settings().newWordsPerDay),
                    accessCode = s.strOrNull("code").orEmpty(),
                    serverUrl = s.strOrNull("server").orEmpty(),
                    level = Level.of(s.int("level", Level.DEFAULT.number)),
                    goal = LearningGoal.entries.firstOrNull { it.name == s.strOrNull("goal") },
                    onboarded = s.bool("onboarded"),
                    reminderMinutes = s.int("reminder", -1).takeIf { it >= 0 },
                    tipsSeen = s.bool("tips"),
                    theme = ThemeMode.entries.firstOrNull { it.name == s.strOrNull("theme") } ?: ThemeMode.DARK,
                    accent = AccentColor.entries.firstOrNull { it.name == s.strOrNull("accent") } ?: AccentColor.RED,
                    haptics = s.bool("haptics", true),
                    readingSize = s.double("textSize", 1.0).toFloat(),
                )
            } ?: Settings(),
        )
    }

    private fun counts(o: JsonValue.Obj?): Map<String, Int> =
        o?.fields.orEmpty().mapValues { (_, v) -> (v as? JsonValue.Num)?.value?.toInt() ?: 0 }

    private fun card(c: CardState) = json("box" to c.box, "due" to c.dueAt, "step" to c.stepDay)

    private fun cards(o: JsonValue.Obj?): Map<String, CardState> =
        o?.fields.orEmpty().mapValues { (_, v) -> v.obj().let { CardState(it.int("box"), it.long("due"), it.long("step", CardState.NEVER)) } }

    private fun strings(o: JsonValue.Obj?): Map<String, String> = o?.fields.orEmpty().mapNotNull { (k, v) -> (v as? JsonValue.Str)?.let { k to it.value } }.toMap()

    private fun scores(o: JsonValue.Obj?): Map<Int, Int> = o?.fields.orEmpty().mapNotNull { (k, v) ->
        val index = k.toIntOrNull() ?: return@mapNotNull null
        index to ((v as? JsonValue.Num)?.value?.toInt() ?: 0)
    }.toMap()

    /** A question as saved in the mistake log. The word a typing question practises is not kept. */
    fun encodeQuestion(q: Question): JsonValue.Obj = when (q) {
        is ChoiceQuestion -> json("type" to "choice", "tag" to q.tag, "prompt" to q.prompt, "hint" to q.hint, "options" to q.options, "answer" to q.answer, "speak" to q.speak, "explanation" to q.explanation, "rule" to q.rule)
        is TilesQuestion -> json("type" to "tiles", "tag" to q.tag, "prompt" to q.prompt, "tiles" to q.tiles, "answer" to q.answer, "ending" to q.ending, "speak" to q.speak, "rule" to q.rule)
        is TypingQuestion -> json(
            "type" to "typing", "tag" to q.tag, "prompt" to q.prompt, "hint" to q.hint, "accepted" to q.accepted,
            "alternatives" to q.alternatives, "speak" to q.speak, "audio" to q.audio, "explanation" to q.explanation,
        )
    }

    /** The question saved by [encodeQuestion]; null when it is damaged or of an unknown kind. */
    fun decodeQuestion(o: JsonValue.Obj): Question? = try {
        when (o.strOrNull("type")) {
            "choice" -> ChoiceQuestion(o.str("tag"), o.str("prompt"), o.strOrNull("hint"), o.strings("options"), o.str("answer"), o.str("speak"), o.strOrNull("explanation"), o.strOrNull("rule"))
            "tiles" -> TilesQuestion(o.str("tag"), o.str("prompt"), o.strings("tiles"), o.strings("answer"), o.str("ending"), o.str("speak"), o.strOrNull("rule"))
            "typing" -> TypingQuestion(
                o.str("tag"), o.str("prompt"), o.strOrNull("hint"), o.strings("accepted"), o.strings("alternatives"), o.str("speak"),
                audio = o.strOrNull("audio"), explanation = o.strOrNull("explanation"),
            )
            else -> null
        }
    } catch (e: JsonException) {
        null
    }

    fun encodeDetails(d: WordDetails): JsonValue.Obj = json(
        "pos" to d.partOfSpeech,
        "usage" to d.usage,
        "forms" to d.forms.map { listOf(it.first, it.second) },
        "examples" to d.examples.map { json("label" to it.label, "da" to it.danish, "uk" to it.ukrainian) },
        "phrases" to d.phrases.map { json("da" to it.danish, "uk" to it.ukrainian) },
    )

    fun decodeDetails(o: JsonValue.Obj): WordDetails = WordDetails(
        partOfSpeech = o.strOrNull("pos").orEmpty(),
        usage = o.strOrNull("usage").orEmpty(),
        forms = o.list("forms").mapNotNull { f ->
            val pair = (f as? JsonValue.Arr)?.items?.mapNotNull { (it as? JsonValue.Str)?.value }
            if (pair != null && pair.size == 2 && pair[1].isNotBlank()) pair[0] to pair[1] else null
        },
        examples = o.list("examples").mapNotNull { e ->
            val x = e as? JsonValue.Obj ?: return@mapNotNull null
            val da = x.strOrNull("da")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val uk = x.strOrNull("uk")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            LabeledExample(x.strOrNull("label").orEmpty(), da, uk)
        },
        phrases = o.list("phrases").mapNotNull { e ->
            val x = e as? JsonValue.Obj ?: return@mapNotNull null
            val da = x.strOrNull("da")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val uk = x.strOrNull("uk")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            // Older entries from the AI may still split meanings with «;» or « / ».
            Example(da, TextTools.tidyMeaning(uk))
        },
    )

    private val LEGACY_EXAM_KEYS = mapOf("READING1" to "pd3:0", "READING2" to "pd3:1")
}

/** Where progress is kept between app launches. */
interface ProgressStore {
    fun load(): String?
    fun save(text: String)
}

/** Keeps progress in memory only. Used by tests and previews. */
class InMemoryProgressStore(private var text: String? = null) : ProgressStore {
    override fun load(): String? = text
    override fun save(text: String) {
        this.text = text
    }
}

private const val OLD_DEFAULT_RATE = 0.95f
