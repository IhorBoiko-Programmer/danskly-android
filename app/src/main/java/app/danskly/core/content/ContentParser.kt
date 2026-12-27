package app.danskly.core.content

import app.danskly.core.json.Json
import app.danskly.core.json.JsonException
import app.danskly.core.json.JsonValue
import app.danskly.core.json.arr
import app.danskly.core.json.bool
import app.danskly.core.json.child
import app.danskly.core.json.int
import app.danskly.core.json.list
import app.danskly.core.json.obj
import app.danskly.core.json.str
import app.danskly.core.json.strOrNull
import app.danskly.core.json.strings
import app.danskly.core.model.AdjectiveEntry
import app.danskly.core.model.Article
import app.danskly.core.model.Citizen
import app.danskly.core.model.CitizenQuestion
import app.danskly.core.model.CitizenTopic
import app.danskly.core.model.Comparison
import app.danskly.core.model.Content
import app.danskly.core.model.Dialogue
import app.danskly.core.model.DialogueLine
import app.danskly.core.model.ExamQuestion
import app.danskly.core.model.ExamText
import app.danskly.core.model.ExamWriting
import app.danskly.core.model.Example
import app.danskly.core.model.GapTask
import app.danskly.core.model.GapText
import app.danskly.core.model.GrammarRule
import app.danskly.core.model.GrammarSection
import app.danskly.core.model.GrammarTables
import app.danskly.core.model.IrregularVerb
import app.danskly.core.model.KeyWord
import app.danskly.core.model.Letter
import app.danskly.core.model.Level
import app.danskly.core.model.ListenQuestion
import app.danskly.core.model.Listening
import app.danskly.core.model.MockExam
import app.danskly.core.model.NounEntry
import app.danskly.core.model.OralTopic
import app.danskly.core.model.PairTask
import app.danskly.core.model.Picture
import app.danskly.core.model.PictureTalk
import app.danskly.core.model.QuestionsTask
import app.danskly.core.model.ReadingPart
import app.danskly.core.model.ReadingQuestion
import app.danskly.core.model.ReadingTask
import app.danskly.core.model.ReadingText
import app.danskly.core.model.ShadowSentence
import app.danskly.core.model.SoundTopic
import app.danskly.core.model.TalkQuestion
import app.danskly.core.model.Topic
import app.danskly.core.model.VerbEntry
import app.danskly.core.model.Word
import app.danskly.core.model.WritingPart
import app.danskly.core.model.WritingSlot
import app.danskly.core.model.WritingTask
import app.danskly.core.progress.ProgressCodec
import app.danskly.core.text.TextTools

/** Names of the bundled content files (in `assets/content/`). */
object ContentFiles {
    const val WORDS = "words.json"
    const val GRAMMAR = "grammar.json"
    const val WRITING = "writing.json"
    const val READING = "reading.json"
    const val FORMS = "forms.json"
    const val PRONUNCIATION = "pronunciation.json"
    const val DETAILS = "details.json"
    const val ORAL = "oral.json"
    const val EXAM = "exam.json"
    const val LISTENING = "listening.json"
    const val CITIZEN = "citizen.json"
    val ALL = listOf(WORDS, GRAMMAR, WRITING, READING, FORMS, PRONUNCIATION, DETAILS, ORAL, EXAM, LISTENING, CITIZEN)
}

/** Turns the bundled JSON files into a [Content] model. `read` returns a file's text by name. */
object ContentParser {

    fun parse(read: (String) -> String): Content {
        val words = Json.parse(read(ContentFiles.WORDS)).obj()
        val writing = Json.parse(read(ContentFiles.WRITING)).obj()
        val forms = Json.parse(read(ContentFiles.FORMS)).obj()
        val pronunciation = Json.parse(read(ContentFiles.PRONUNCIATION)).obj()
        val oral = Json.parse(read(ContentFiles.ORAL)).obj()
        return Content(
            topics = words.list("topics").map {
                it.obj().let { o ->
                    val group = o.strOrNull("group").orEmpty()
                    val danishGroup = words.child("groups")?.strOrNull(group).orEmpty()
                    Topic(o.str("name"), o.str("icon"), group, o.strOrNull("da").orEmpty(), danishGroup, o.strOrNull("grammar").orEmpty())
                }
            },
            words = words.list("words").map { it.obj().toWord() },
            grammar = Json.parse(read(ContentFiles.GRAMMAR)).arr().map { it.obj().toSection() },
            writingTasks = writing.list("tasks").map {
                it.obj().let { o ->
                    WritingTask(o.str("title"), o.str("task"), o.str("sample"), o.str("tips"), o.strOrNull("icon") ?: "📝", o.int("level", Level.DEFAULT.number), o.strOrNull("titleDa").orEmpty())
                }
            },
            writingPhrases = writing.strings("phrases"),
            reading = Json.parse(read(ContentFiles.READING)).arr().map { it.obj().toReading() },
            verbs = forms.list("verbs").map { it.obj().toVerb() }.associateBy { it.infinitive },
            nouns = forms.list("nouns").map { it.obj().toNoun() }.associateBy { it.singular },
            adjectives = forms.list("adjectives").map { it.obj().toAdjective() }.associateBy { it.base },
            // Content bundled with an older version may have no tables yet.
            tables = (forms.child("tables") ?: JsonValue.Obj(emptyMap())).let { t ->
                GrammarTables(
                    t.list("verbs").map { it.obj() }.map { IrregularVerb(it.str("inf"), it.str("present"), it.str("past"), it.str("participle"), it.str("aux"), TextTools.meanings(it.str("uk"))) },
                    t.list("adjectives").map { it.obj() }.map { Comparison(it.str("base"), it.str("comparative"), it.str("superlative"), TextTools.meanings(it.str("uk")), it.bool("irregular")) },
                )
            },
            alphabet = pronunciation.list("alphabet").map {
                it.obj().let { o -> Letter(o.str("letter"), o.str("word"), o.str("uk")) }
            },
            sounds = pronunciation.list("sounds").map {
                it.obj().let { o -> SoundTopic(o.str("title"), o.str("body"), o.examples()) }
            },
            details = Json.parse(read(ContentFiles.DETAILS)).obj().fields.mapValues { (_, v) -> ProgressCodec.decodeDetails(v.obj()) },
            oralTopics = oral.list("topics").map { it.obj().let { o -> OralTopic(o.str("icon"), o.str("title"), o.str("uk"), o.pairs("points")) } },
            pd2Topics = oral.list("pd2Topics").map { it.obj().let { o -> OralTopic(o.str("icon"), o.str("title"), o.str("uk"), o.pairs("points")) } },
            pairTasks = oral.list("pairs").map { it.obj().let { o -> PairTask(o.str("icon"), o.str("title"), o.str("uk"), o.part("situation").let { s -> Example(s.str("da"), s.str("uk")) }) } },
            pictureTalks = oral.list("talks").map {
                it.obj().let { o ->
                    PictureTalk(
                        o.str("icon"), o.str("title"), o.str("uk"),
                        o.list("pictures").map { pic -> pic.obj().let { x -> Picture(x.str("emoji"), x.str("da"), x.str("uk")) } },
                        o.pairs("questions"),
                    )
                }
            },
            mockExams = Json.parse(read(ContentFiles.EXAM)).obj().fields.mapValues { (key, exam) -> exam.obj().toMockExam(key) },
            listening = Json.parse(read(ContentFiles.LISTENING)).obj().toListening(),
            citizen = Json.parse(read(ContentFiles.CITIZEN)).obj().toCitizen(),
        )
    }

    private fun JsonValue.Obj.toCitizen() = Citizen(
        topics = list("topics").map { it.obj().let { o -> CitizenTopic(o.str("key"), o.str("icon"), o.str("title"), o.str("da")) } },
        questions = list("questions").map {
            it.obj().let { o -> CitizenQuestion(o.str("topic"), o.str("da"), o.str("uk"), o.pairs("options"), o.int("answer"), o.str("why")) }
        },
    )

    private fun JsonValue.Obj.toListening() = Listening(
        pairs = list("pairs").map { group -> group.arr().map { it.obj().let { o -> Example(o.str("da"), o.str("uk")) } } },
        shadow = list("shadow").map { it.obj().let { o -> ShadowSentence(o.str("da"), o.str("uk"), o.int("level", 1)) } },
        dialogues = list("dialogues").map {
            it.obj().let { o ->
                Dialogue(
                    o.str("icon"), o.str("title"), o.str("uk"), o.int("level", 1),
                    o.list("lines").map { l -> l.obj().let { x -> DialogueLine(x.str("who"), x.str("da"), x.str("uk")) } },
                    o.list("questions").map { q -> q.obj().let { x -> ListenQuestion(x.str("q"), x.strings("options"), x.int("answer")) } },
                )
            }
        },
    )

    private fun JsonValue.Obj.toMockExam(key: String): MockExam {
        val writing = part("writing")
        return MockExam(
            key = key,
            title = str("title"),
            about = pairs("about"),
            reading = list("reading").map { it.obj().let { r -> ReadingPart(r.str("title"), r.int("minutes"), r.str("summary"), r.str("rules"), r.list("tasks").map { t -> t.obj().toReadingTask() }) } },
            writing = WritingPart(
                writing.int("minutes"), writing.str("summary"), writing.str("rules"),
                writing.list("slots").map { it.obj().let { s -> WritingSlot(s.str("title"), s.list("choices").map { c -> c.obj().toExamWriting() }) } },
            ),
        )
    }

    private fun JsonValue.Obj.toReadingTask(): ReadingTask {
        if (str("type") == "gaps") {
            val text = part("text")
            val bank = pairs("bank")
            // With a bank every gap picks from it; the answers are indexes into the bank.
            val gaps = if (bank.isNotEmpty()) list("answers").map { a -> ExamQuestion("", "", bank.map { it.danish }, (a as JsonValue.Num).value.toInt()) }
                else list("gaps").map { it.obj().let { g -> ExamQuestion("", "", g.strings("options"), g.int("answer", 0)) } }
            return GapTask(str("title"), str("instruction"), GapText(text.str("title"), text.str("uk"), text.strings("parts"), gaps), bank)
        }
        val texts = list("texts").map { it.obj().toExamText() }
        val ids = texts.map { it.id }
        // Without options of its own a question is answered by a text's letter.
        val questions = list("questions").map {
            it.obj().let { q ->
                if (q.fields["options"] == null) ExamQuestion(q.str("da"), q.str("uk"), ids, ids.indexOf(q.str("answer")))
                else ExamQuestion(q.str("da"), q.str("uk"), q.strings("options"), q.int("answer", 0))
            }
        }
        return QuestionsTask(str("title"), str("instruction"), texts, questions)
    }

    private fun JsonValue.Obj.part(key: String) = child(key) ?: throw JsonException("Missing object '$key'")

    private fun JsonValue.Obj.toExamText() = ExamText(str("id"), str("title"), str("da"), str("uk"))

    private fun JsonValue.Obj.toExamWriting() = ExamWriting(
        str("title"), str("da"), str("uk"), int("minWords", 0),
        short = strOrNull("short").orEmpty(),
        chart = list("chart").map { it.obj().let { c -> c.str("label") to c.int("value", 0) } },
        statements = pairs("statements"),
    )

    private fun JsonValue.Obj.toWord() =
        Word(danish = str("da"), ukrainian = TextTools.meanings(str("uk")), topic = str("topic"), article = Article.fromText(strOrNull("article")), level = int("level", Level.DEFAULT.number), rank = int("rank", 0))

    private fun JsonValue.Obj.pairs(name: String) = list(name).map { it.obj().let { o -> Example(o.str("da"), o.str("uk")) } }

    private fun JsonValue.Obj.examples() = list("examples").map { it.obj().let { o -> Example(o.str("da"), o.str("uk"), o.strings("wrong")) } }

    private fun JsonValue.Obj.toSection() = GrammarSection(
        title = str("title"),
        icon = str("icon"),
        rules = list("rules").map { it.obj().let { r -> GrammarRule(r.str("title"), r.str("body"), r.examples(), r.strOrNull("da").orEmpty(), r.int("level", Level.DEFAULT.number)) } },
        danish = strOrNull("da").orEmpty(),
    )

    private fun JsonValue.Obj.toReading() = ReadingText(
        level = int("level", Level.DEFAULT.number),
        title = str("title"),
        kind = str("kind"),
        icon = str("icon"),
        titleDanish = strOrNull("titleDa").orEmpty(),
        danish = str("da"),
        ukrainian = str("uk"),
        questions = list("questions").map {
            it.obj().let { q -> ReadingQuestion(q.str("question"), q.str("hint"), q.strings("options")) }
        },
        words = list("words").map { it.obj().let { o -> KeyWord(o.str("da"), o.str("uk"), o.strOrNull("topic").orEmpty()) } },
        talk = list("talk").map { it.obj().let { o -> TalkQuestion(o.str("da"), o.str("uk"), Example(o.str("answer"), o.str("answerUk"))) } },
        pictures = list("pictures").map { it.obj().let { o -> Picture(o.str("emoji"), o.str("da"), o.str("uk")) } },
    )

    private fun JsonValue.Obj.toVerb() =
        VerbEntry(str("infinitive"), str("present"), str("past"), str("participle"), str("auxiliary"))

    private fun JsonValue.Obj.toNoun() = NounEntry(str("singular"), str("definite"), str("plural"), str("pluralDefinite"))

    private fun JsonValue.Obj.toAdjective() =
        AdjectiveEntry(str("base"), str("neuter"), str("plural"), str("comparative"), str("superlative"))
}
