package app.danskly.core.exam

import app.danskly.core.ai.ChatMessage
import app.danskly.core.ai.Role
import app.danskly.core.model.OralTopic
import app.danskly.core.model.PictureTalk

/** The two parts of the oral exam of Prøve i Dansk 3. [answers] is how many times the learner speaks. */
enum class OralPart(val title: String, val subtitle: String, val answers: Int) {
    PRESENTATION("Частина 1 · Презентація", "Ти розповідаєш про тему ≈2 хв, потім екзаменатор ставить питання ≈2,5 хв", 4),
    PICTURES("Частина 2 · Розмова за картинками", "Опиши дві картинки, відповідай на питання й аргументуй свою думку ≈5 хв", 5),
}

/** One thing said in the exam: by the examiner or by the learner. */
data class OralTurn(val examiner: Boolean, val text: String)

/**
 * A practice oral exam with the AI as the examiner. Immutable: every step gives a new exam, so the screen
 * can keep it as state. The examiner's first and last lines are fixed; the questions in between come from the AI.
 */
data class OralExam(val part: OralPart, val title: String, private val brief: String, val turns: List<OralTurn>) {

    /** How many times the learner has spoken. */
    val answered: Int get() = turns.count { !it.examiner }

    /** All answers given: the examiner has said goodbye. */
    val isOver: Boolean get() = answered >= part.answers

    /** Whose turn it is: true while the examiner (the AI) still has to answer the learner. */
    val waitsForExaminer: Boolean get() = !isOver && turns.last().let { !it.examiner }

    /** The learner's answer; after the last one the examiner closes the exam. */
    fun answer(text: String): OralExam {
        val next = copy(turns = turns + OralTurn(false, text.trim()))
        return if (next.isOver) next.copy(turns = next.turns + OralTurn(true, CLOSING)) else next
    }

    fun examinerSays(text: String): OralExam = copy(turns = turns + OralTurn(true, text.trim()))

    /** The conversation for the AI examiner: its instructions, then the learner (user) and the examiner (assistant). */
    fun examinerMessages(): List<ChatMessage> {
        val talk = turns.drop(1)
        return talk.mapIndexed { i, t ->
            if (i == 0) ChatMessage(Role.USER, "${examinerPrompt()}\n\nКандидат: ${t.text}") else ChatMessage(if (t.examiner) Role.ASSISTANT else Role.USER, t.text)
        }
    }

    private fun examinerPrompt(): String =
        "Ти — екзаменатор усної частини іспиту Prøve i Dansk 3 (рівень B1–B2) у Данії. Говори тільки данською, природно й коротко: " +
            "1–2 речення й одне питання за раз. Без markdown, без емодзі, без перекладу. Не виправляй помилок і не хвали — це іспит. " +
            "Якщо відповідь коротка, попроси пояснити, навести приклад або сказати, чому кандидат так думає.\n$brief\n" +
            "Відповіді кандидата розпізнано з мовлення телефоном, тож у них можуть бути помилки розпізнавання. Постав наступне питання."

    /** Asks the AI for feedback on the whole exam, in Ukrainian, with a rough grade. */
    fun feedbackMessages(): List<ChatMessage> = listOf(
        ChatMessage(
            Role.USER,
            "Ти — досвідчений екзаменатор Prøve i Dansk 3. Оціни відповіді кандидата в цій пробній усній частині (${part.title}, тема «$title»). " +
                "Відповідай українською, коротко й по суті, без markdown (без зірочок і решіток), простим текстом з нумерованими пунктами:\n" +
                "1) Загальне враження: 2–3 речення про зміст, зв’язність і словник.\n" +
                "2) Що вдалося: 2–3 пункти.\n" +
                "3) Помилки: до 6 у форматі «фрагмент → виправлення → коротке пояснення».\n" +
                "4) Корисні слова й вирази для цієї теми: 3–5, данською з перекладом.\n" +
                "5) Орієнтовна оцінка за данською шкалою (12, 10, 7, 4, 02, 00, −3) і одне речення чому. Зазнач, що це лише орієнтир.\n" +
                "Текст кандидата розпізнано з мовлення телефоном: не оцінюй пунктуацію й не карай за очевидні помилки розпізнавання.\n\n" +
                turns.joinToString("\n") { (if (it.examiner) "Екзаменатор: " else "Кандидат: ") + it.text },
        ),
    )

    companion object {
        const val CLOSING = "Tak, det var det. Nu får du en vurdering."

        fun presentation(topic: OralTopic): OralExam = OralExam(
            OralPart.PRESENTATION,
            topic.title,
            "Частина 1: кандидат презентує тему «${topic.title}» (≈2 хвилини), а ти ставиш уточнювальні питання про його презентацію, " +
                "досвід і думку. Опорні питання теми: ${topic.points.joinToString(" ") { it.danish }}",
            listOf(OralTurn(true, "Velkommen. Du skal fortælle om dit emne: ${topic.title}. Du har cirka to minutter. Værsgo.")),
        )

        fun pictures(talk: PictureTalk): OralExam = OralExam(
            OralPart.PICTURES,
            talk.title,
            "Частина 2: розмова за двома картинками на тему «${talk.title}». " +
                talk.pictures.mapIndexed { i, p -> "Картинка ${i + 1}: ${p.danish}" }.joinToString(" ") +
                " Спершу кандидат описує картинки. Далі запитуй, що на них спільного й відмінного, як це в житті кандидата, " +
                "що він думає й чому; можеш м’яко не погодитися, щоб він аргументував. Можливі питання: ${talk.questions.joinToString(" ") { it.danish }}",
            listOf(OralTurn(true, "Nu skal vi tale om to billeder. Emnet er ${talk.title}. Se på billederne, og fortæl, hvad du ser.")),
        )
    }
}
