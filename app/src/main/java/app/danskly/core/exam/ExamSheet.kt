package app.danskly.core.exam

import app.danskly.core.ai.ChatMessage
import app.danskly.core.ai.Role
import app.danskly.core.model.ExamQuestion
import app.danskly.core.model.ExamWriting
import app.danskly.core.model.ReadingPart

/** The two state exams the app prepares for. [key] finds the exam in the content. */
enum class ExamLevel(val key: String, val short: String, val title: String, val cefr: String) {
    PD2("pd2", "PD2", "Prøve i Dansk 2", "A2–B1"),
    PD3("pd3", "PD3", "Prøve i Dansk 3", "B1–B2"),
    ;

    companion object {
        fun of(key: String): ExamLevel = entries.first { it.key == key }
    }
}

/** A question of the mock exam with a key that stays the same while the learner answers. */
data class SheetQuestion(val key: String, val question: ExamQuestion)

/** All questions of a reading part, task after task. */
fun ReadingPart.sheet(): List<SheetQuestion> =
    tasks.flatMapIndexed { t, task -> task.questions.mapIndexed { i, q -> SheetQuestion("t$t:$i", q) } }

/** Where the best score of a reading part is kept in progress. */
fun scoreKey(level: ExamLevel, part: Int): String = "${level.key}:$part"

/** The learner's answer sheet: the option picked for each question. */
data class ExamSheet(val picks: Map<String, Int> = emptyMap()) {
    fun pick(key: String, option: Int): ExamSheet = copy(picks = picks + (key to option))

    fun picked(key: String): Int? = picks[key]

    fun isRight(q: SheetQuestion): Boolean = picks[q.key] == q.question.answer

    fun score(questions: List<SheetQuestion>): Int = questions.count { isRight(it) }

    fun unanswered(questions: List<SheetQuestion>): Int = questions.count { it.key !in picks }
}

/** Letters for options shown as A, B, C… */
fun letter(index: Int): String = ('A' + index).toString()

/** A time limit as people say it: 25 хв, 65 хв, 1,5 год, 2 год, 2,5 год. */
fun minutesText(minutes: Int): String =
    if (minutes <= 60 || minutes % 30 != 0) "$minutes хв" else "${minutes / 60}${if (minutes % 60 == 0) "" else ",5"} год"

/** A countdown as the exam room clock shows it: 24:59, or 2:29:59 for the writing part. */
fun clockText(seconds: Int): String {
    val s = seconds.coerceAtLeast(0)
    val h = s / 3600
    val m = s / 60 % 60
    val rest = (s % 60).toString().padStart(2, '0')
    return if (h > 0) "$h:${m.toString().padStart(2, '0')}:$rest" else "$m:$rest"
}

/** Counts words the way a teacher would: anything between spaces that has a letter or a digit. */
fun wordCount(text: String): Int = text.split(Regex("\\s+")).count { w -> w.any { it.isLetterOrDigit() } }

/** Asks the AI to grade a written answer like an examiner of [level], in Ukrainian. */
fun gradeMessages(level: ExamLevel, task: ExamWriting, text: String): List<ChatMessage> {
    val extra = buildString {
        if (task.chart.isNotEmpty()) append("Дані діаграми: ${task.chart.joinToString { (label, value) -> "$label $value %" }}.\n")
        if (task.statements.isNotEmpty()) append("Твердження: ${task.statements.joinToString(" ") { "«${it.danish}»" }}\n")
        if (task.minWords > 0) append("Мінімум ${task.minWords} слів; у тексті кандидата ${wordCount(text)} слів.\n")
    }
    return listOf(
        ChatMessage(
            Role.USER,
            "Ти — досвідчений екзаменатор письмової частини ${level.title} (рівень ${level.cefr}). Оціни текст кандидата за завданням нижче. " +
                "Відповідай українською, коротко й по суті, без markdown (без зірочок і решіток), простим текстом з нумерованими пунктами:\n" +
                "1) Виконання завдання: чи розкрито всі пункти завдання; якщо щось пропущено — що саме.\n" +
                "2) Зв’язність і структура: абзаци, сполучники, логіка.\n" +
                "3) Словник і граматика: до 8 помилок у форматі «фрагмент → виправлення → коротке пояснення».\n" +
                "4) Як покращити: 2–3 конкретні поради й 3 корисні вирази данською з перекладом.\n" +
                "5) Орієнтовна оцінка за данською шкалою (12, 10, 7, 4, 02, 00, −3) і одне речення чому. Зазнач, що це лише орієнтир.\n\n" +
                "Завдання (${task.title}):\n${task.danish}\n$extra\nТекст кандидата:\n$text",
        ),
    )
}
