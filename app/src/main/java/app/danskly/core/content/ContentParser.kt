package app.danskly.core.content

import app.danskly.core.json.Json
import app.danskly.core.json.JsonValue
import app.danskly.core.json.JsonException
import app.danskly.core.json.arr
import app.danskly.core.json.child
import app.danskly.core.json.int
import app.danskly.core.json.list
import app.danskly.core.json.obj
import app.danskly.core.json.str
import app.danskly.core.json.strOrNull
import app.danskly.core.json.strings
import app.danskly.core.model.AdjectiveEntry
import app.danskly.core.model.Article
import app.danskly.core.model.Content
import app.danskly.core.model.Example
import app.danskly.core.model.ExamQuestion
import app.danskly.core.model.ExamText
import app.danskly.core.model.ExamWriting
import app.danskly.core.model.GapText
import app.danskly.core.model.MockExam
import app.danskly.core.model.GrammarRule
import app.danskly.core.model.GrammarSection
import app.danskly.core.model.Letter
import app.danskly.core.model.OralTopic
import app.danskly.core.model.Picture
import app.danskly.core.model.PictureTalk
import app.danskly.core.model.Level
import app.danskly.core.model.NounEntry
import app.danskly.core.model.ReadingQuestion
import app.danskly.core.model.ReadingText
import app.danskly.core.model.SoundTopic
import app.danskly.core.model.Topic
import app.danskly.core.model.VerbEntry
import app.danskly.core.model.Word
import app.danskly.core.model.WritingTask
import app.danskly.core.progress.ProgressCodec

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
    val ALL = listOf(WORDS, GRAMMAR, WRITING, READING, FORMS, PRONUNCIATION, DETAILS, ORAL, EXAM)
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
            topics = words.list("topics").map { it.obj().let { o -> Topic(o.str("name"), o.str("icon"), o.strOrNull("group").orEmpty()) } },
            words = words.list("words").map { it.obj().toWord() },
            grammar = Json.parse(read(ContentFiles.GRAMMAR)).arr().map { it.obj().toSection() },
            writingTasks = writing.list("tasks").map {
                it.obj().let { o ->
                    WritingTask(o.str("title"), o.str("task"), o.str("sample"), o.str("tips"), o.strOrNull("icon") ?: "📝", o.int("level", Level.DEFAULT.number))
                }
            },
            writingPhrases = writing.strings("phrases"),
            reading = Json.parse(read(ContentFiles.READING)).arr().map { it.obj().toReading() },
            verbs = forms.list("verbs").map { it.obj().toVerb() }.associateBy { it.infinitive },
            nouns = forms.list("nouns").map { it.obj().toNoun() }.associateBy { it.singular },
            adjectives = forms.list("adjectives").map { it.obj().toAdjective() }.associateBy { it.base },
            alphabet = pronunciation.list("alphabet").map {
                it.obj().let { o -> Letter(o.str("letter"), o.str("word"), o.str("uk")) }
            },
            sounds = pronunciation.list("sounds").map {
                it.obj().let { o -> SoundTopic(o.str("title"), o.str("body"), o.examples()) }
            },
            details = Json.parse(read(ContentFiles.DETAILS)).obj().fields.mapValues { (_, v) -> ProgressCodec.decodeDetails(v.obj()) },
            oralTopics = oral.list("topics").map { it.obj().let { o -> OralTopic(o.str("icon"), o.str("title"), o.str("uk"), o.pairs("points")) } },
            pictureTalks = oral.list("talks").map {
                it.obj().let { o ->
                    PictureTalk(
                        o.str("icon"), o.str("title"), o.str("uk"),
                        o.list("pictures").map { pic -> pic.obj().let { x -> Picture(x.str("emoji"), x.str("da"), x.str("uk")) } },
                        o.pairs("questions"),
                    )
                }
            },
            mockExam = Json.parse(read(ContentFiles.EXAM)).obj().toMockExam(),
        )
    }

    private fun JsonValue.Obj.toMockExam(): MockExam {
        val r1 = part("reading1")
        val r2 = part("reading2")
        val writing = part("writing")
        val texts = r1.list("texts").map { it.obj().toExamText() }
        val ids = texts.map { it.id }
        val paragraphs = r2.part("paragraphs")
        val options = paragraphs.pairs("options")
        val words = r2.part("words")
        return MockExam(
            booklet = r1.str("title"),
            texts = texts,
            findQuestions = r1.list("questions").map { it.obj().let { q -> ExamQuestion(q.str("da"), q.str("uk"), ids, ids.indexOf(q.str("answer"))) } },
            article = r2.part("article").toExamText(),
            articleQuestions = r2.list("questions").map { it.obj().let { q -> ExamQuestion(q.str("da"), q.str("uk"), q.strings("options"), q.int("answer", 0)) } },
            paragraphs = GapText(
                paragraphs.str("title"), paragraphs.str("uk"), paragraphs.strings("parts"),
                paragraphs.list("answers").map { a -> ExamQuestion("", "", options.map { it.danish }, (a as JsonValue.Num).value.toInt()) },
            ),
            paragraphOptions = options,
            words = GapText(
                words.str("title"), words.str("uk"), words.strings("parts"),
                words.list("gaps").map { it.obj().let { g -> ExamQuestion("", "", g.strings("options"), g.int("answer", 0)) } },
            ),
            email = writing.part("email").toExamWriting(),
            taskA = writing.part("a").toExamWriting(),
            taskB = writing.part("b").toExamWriting(),
        )
    }

    private fun JsonValue.Obj.part(key: String) = child(key) ?: throw JsonException("Missing object '$key'")

    private fun JsonValue.Obj.toExamText() = ExamText(str("id"), str("title"), str("da"), str("uk"))

    private fun JsonValue.Obj.toExamWriting() = ExamWriting(
        str("title"), str("da"), str("uk"), int("minWords", 0),
        chart = list("chart").map { it.obj().let { c -> c.str("label") to c.int("value", 0) } },
        statements = pairs("statements"),
    )

    private fun JsonValue.Obj.toWord() =
        Word(danish = str("da"), ukrainian = str("uk"), topic = str("topic"), article = Article.fromText(strOrNull("article")), level = int("level", Level.DEFAULT.number))

    private fun JsonValue.Obj.pairs(name: String) = list(name).map { it.obj().let { o -> Example(o.str("da"), o.str("uk")) } }

    private fun JsonValue.Obj.examples() = list("examples").map { it.obj().let { o -> Example(o.str("da"), o.str("uk"), o.strings("wrong")) } }

    private fun JsonValue.Obj.toSection() = GrammarSection(
        title = str("title"),
        icon = str("icon"),
        rules = list("rules").map { it.obj().let { r -> GrammarRule(r.str("title"), r.str("body"), r.examples()) } },
    )

    private fun JsonValue.Obj.toReading() = ReadingText(
        level = int("level", Level.DEFAULT.number),
        title = str("title"),
        kind = str("kind"),
        icon = str("icon"),
        danish = str("da"),
        ukrainian = str("uk"),
        questions = list("questions").map {
            it.obj().let { q -> ReadingQuestion(q.str("question"), q.str("hint"), q.strings("options")) }
        },
    )

    private fun JsonValue.Obj.toVerb() =
        VerbEntry(str("infinitive"), str("present"), str("past"), str("participle"), str("auxiliary"))

    private fun JsonValue.Obj.toNoun() = NounEntry(str("singular"), str("definite"), str("plural"), str("pluralDefinite"))

    private fun JsonValue.Obj.toAdjective() =
        AdjectiveEntry(str("base"), str("neuter"), str("plural"), str("comparative"), str("superlative"))
}
