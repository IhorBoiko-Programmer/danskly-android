package app.danskly.core.exam

import app.danskly.core.ai.ChatMessage
import app.danskly.core.ai.Role
import app.danskly.core.model.OralTopic
import app.danskly.core.model.PairTask
import app.danskly.core.model.PictureTalk
import app.danskly.core.model.ReadingText

/** The parts of the oral exam. [answers] is how many times the learner speaks. */
enum class OralPart(val answers: Int) {
    PRESENTATION(4),
    PICTURES(5),
    PAIR(5),
    /** A conversation topic from reading: describe its pictures, then answer its questions. */
    TOPIC(6),
    ;

    /** The heading for this part in [level]'s exam. */
    fun title(level: ExamLevel): String = when (this) {
        PRESENTATION -> "Частина 1 · Презентація"
        PICTURES -> if (level == ExamLevel.PD2) "Частина 2 · Розмова за картинкою" else "Частина 2 · Розмова за картинками"
        PAIR -> "Частина 3 · Розмова в парі"
        TOPIC -> "Розмова на тему"
    }

    /** What happens in this part of [level]'s exam and how long it takes. */
    fun subtitle(level: ExamLevel): String = when (this) {
        PRESENTATION -> if (level == ExamLevel.PD2) {
            "Розкажи про конкретну особисту тему ≈1,5 хв, потім екзаменатор ставить питання ≈3,5 хв"
        } else {
            "Ти розповідаєш про тему ≈2 хв, потім екзаменатор ставить питання ≈2,5 хв"
        }
        PICTURES -> if (level == ExamLevel.PD2) {
            "Опиши картинку, скажи свою думку й розкажи про свій досвід ≈6 хв"
        } else {
            "Опиши дві картинки, відповідай на питання й аргументуй свою думку ≈5 хв"
        }
        PAIR -> "Ви з іншим кандидатом разом обговорюєте ситуацію ≈4 хв. Другого кандидата грає ШІ"
        TOPIC -> "Опиши картинки, потім відповідай на питання екзаменатора й аргументуй свою думку"
    }
}

/** One thing said in the exam: by the examiner (or the AI partner) or by the learner. */
data class OralTurn(val examiner: Boolean, val text: String)

/**
 * A practice oral exam with the AI as the examiner, or as the other candidate in the pair talk. Immutable: every
 * step gives a new exam, so the screen can keep it as state. The first and last lines are fixed; the rest comes from the AI.
 */
data class OralExam(
    val level: ExamLevel,
    val part: OralPart,
    val title: String,
    private val brief: String,
    val turns: List<OralTurn>,
) {

    /** How many times the learner has spoken. */
    val answered: Int get() = turns.count { !it.examiner }

    /** All answers given: the examiner has said goodbye. */
    val isOver: Boolean get() = answered >= part.answers

    /** Whose turn it is: true while the AI still has to answer the learner. */
    val waitsForExaminer: Boolean get() = !isOver && turns.last().let { !it.examiner }

    /** The learner's answer; after the last one the examiner closes the exam. */
    fun answer(text: String): OralExam {
        val next = copy(turns = turns + OralTurn(false, text.trim()))
        return if (next.isOver) next.copy(turns = next.turns + OralTurn(true, CLOSING)) else next
    }

    fun examinerSays(text: String): OralExam = copy(turns = turns + OralTurn(true, text.trim()))

    /** The conversation for the AI: its instructions, then the learner (user) and the AI (assistant). */
    fun examinerMessages(): List<ChatMessage> {
        val talk = turns.drop(1)
        return talk.mapIndexed { i, t ->
            if (i == 0) ChatMessage(Role.USER, "${prompt()}\n\nКандидат: ${t.text}") else ChatMessage(if (t.examiner) Role.ASSISTANT else Role.USER, t.text)
        }
    }

    private fun prompt(): String {
        val who = if (part == OralPart.PAIR) {
            "Ти — другий кандидат на усній частині іспиту ${level.title} (рівень ${level.cefr}) у Данії, а не екзаменатор. " +
                "Говори тільки данською, простими реченнями, як дружній учень цього рівня: 1–2 речення за раз. " +
                "Відповідай на слова партнера, пропонуй свої ідеї, іноді м’яко не погоджуйся і став партнерові одне питання, щоб розмова йшла далі. " +
                "Без markdown, без емодзі, без перекладу. Не виправляй помилок партнера."
        } else {
            "Ти — екзаменатор усної частини іспиту ${level.title} (рівень ${level.cefr}) у Данії. Говори тільки данською, природно й коротко: " +
                "1–2 речення й одне питання за раз${if (level == ExamLevel.PD2) ", простими словами" else ""}. " +
                "Без markdown, без емодзі, без перекладу. Не виправляй помилок і не хвали — це іспит. " +
                "Якщо відповідь коротка, попроси пояснити, навести приклад або сказати, чому кандидат так думає."
        }
        return "$who\n$brief\n" +
            "Відповіді кандидата розпізнано з мовлення телефоном, тож у них можуть бути помилки розпізнавання. Продовж розмову."
    }

    /** Asks the AI for feedback on the whole exam, in Ukrainian, with a rough grade. */
    fun feedbackMessages(): List<ChatMessage> = listOf(
        ChatMessage(
            Role.USER,
            "Ти — досвідчений екзаменатор ${level.title} (рівень ${level.cefr}). Оціни відповіді кандидата в цій пробній усній частині (${part.title(level)}, тема «$title»). " +
                "Відповідай українською, коротко й по суті, без markdown (без зірочок і решіток), простим текстом з нумерованими пунктами:\n" +
                "1) Загальне враження: 2–3 речення про зміст, зв’язність і словник.\n" +
                "2) Що вдалося: 2–3 пункти.\n" +
                "3) Помилки: до 6 у форматі «фрагмент → виправлення → коротке пояснення».\n" +
                "4) Корисні слова й вирази для цієї теми: 3–5, данською з перекладом.\n" +
                "5) Орієнтовна оцінка за данською шкалою (12, 10, 7, 4, 02, 00, −3) і одне речення чому. Зазнач, що це лише орієнтир.\n" +
                "Текст кандидата розпізнано з мовлення телефоном: не оцінюй пунктуацію й не карай за очевидні помилки розпізнавання.\n\n" +
                turns.joinToString("\n") { (if (it.examiner) "${speaker()}: " else "Кандидат: ") + it.text },
        ),
    )

    private fun speaker(): String = if (part == OralPart.PAIR) "Партнер" else "Екзаменатор"

    companion object {
        const val CLOSING = "Tak, det var det. Nu får du en vurdering."

        fun presentation(topic: OralTopic, level: ExamLevel): OralExam = OralExam(
            level,
            OralPart.PRESENTATION,
            topic.title,
            "Частина 1: кандидат презентує тему «${topic.title}» (≈${if (level == ExamLevel.PD2) "1,5" else "2"} хвилини), а ти ставиш уточнювальні питання про його презентацію, " +
                "досвід і думку. Опорні питання теми: ${topic.points.joinToString(" ") { it.danish }}",
            listOf(OralTurn(true, "Velkommen. Du skal fortælle om dit emne: ${topic.title}. Du har cirka ${if (level == ExamLevel.PD2) "halvandet minut" else "to minutter"}. Værsgo.")),
        )

        /** In PD3 the learner gets both pictures; in PD2 one of them. */
        fun pictures(talk: PictureTalk, level: ExamLevel): OralExam {
            val shown = if (level == ExamLevel.PD2) talk.pictures.take(1) else talk.pictures
            val task = if (level == ExamLevel.PD2) {
                " Спершу кандидат описує картинку. Далі запитуй, що він думає про тему, і про його власний досвід."
            } else {
                " Спершу кандидат описує картинки. Далі запитуй, що на них спільного й відмінного, як це в житті кандидата, " +
                    "що він думає й чому; можеш м’яко не погодитися, щоб він аргументував."
            }
            val opening = if (level == ExamLevel.PD2) "Se på billedet, og fortæl, hvad du ser." else "Se på billederne, og fortæl, hvad du ser."
            return OralExam(
                level,
                OralPart.PICTURES,
                talk.title,
                "Частина 2: розмова на тему «${talk.title}». " +
                    shown.mapIndexed { i, p -> "Картинка ${i + 1}: ${p.danish}" }.joinToString(" ") + task +
                    " Можливі питання: ${talk.questions.joinToString(" ") { it.danish }}",
                listOf(OralTurn(true, "Nu skal vi tale om emnet ${talk.title}. $opening")),
            )
        }

        /**
         * A conversation topic from reading, as in part 2 of the PD3 oral exam: the learner describes the topic's
         * pictures, then the examiner goes through its questions, asking why and for examples.
         */
        fun topic(text: ReadingText): OralExam = OralExam(
            ExamLevel.PD3,
            OralPart.TOPIC,
            text.title,
            "Розмова на тему «${text.titleDanish}». " +
                text.pictures.mapIndexed { i, p -> "Картинка ${i + 1}: ${p.danish}" }.joinToString(" ") +
                " Спершу кандидат описує картинки. Далі став по одному ці питання, своїми словами й у цьому порядку, " +
                "а якщо відповідь коротка — запитай чому або попроси приклад: ${text.talk.joinToString(" ") { it.danish }}",
            listOf(OralTurn(true, "Nu skal vi tale om emnet ${text.titleDanish.lowercase()}. Se på billederne, og fortæl, hvad du ser.")),
        )

        /** PD2 part 3: the AI is the other candidate; the learner starts. */
        fun pair(task: PairTask): OralExam = OralExam(
            ExamLevel.PD2,
            OralPart.PAIR,
            task.title,
            "Частина 3: розмова в парі. Ситуація: ${task.situation.danish}",
            listOf(OralTurn(true, "${task.situation.danish} Du starter.")),
        )
    }
}
