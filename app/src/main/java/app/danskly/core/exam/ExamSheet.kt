package app.danskly.core.exam

import app.danskly.core.ai.ChatMessage
import app.danskly.core.ai.Role
import app.danskly.core.model.ExamQuestion
import app.danskly.core.model.ExamWriting
import app.danskly.core.model.MockExam

/** The parts of the written exam and their real time limits. */
enum class ExamPart(val title: String, val minutes: Int) {
    READING1("Читання 1", 25),
    READING2("Читання 2", 65),
    WRITING("Письмо", 150),
}

/** A question of the mock exam with a key that stays the same while the learner answers. */
data class SheetQuestion(val key: String, val question: ExamQuestion)

/** Reading 1: find the text that says it. */
fun MockExam.reading1(): List<SheetQuestion> = findQuestions.mapIndexed { i, q -> SheetQuestion("find:$i", q) }

/** Reading 2: three questions on the article, five missing paragraphs and eight missing words. */
fun MockExam.reading2(): List<SheetQuestion> =
    articleQuestions.mapIndexed { i, q -> SheetQuestion("mc:$i", q) } +
        paragraphs.gaps.mapIndexed { i, q -> SheetQuestion("par:$i", q) } +
        words.gaps.mapIndexed { i, q -> SheetQuestion("gap:$i", q) }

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

/** Asks the AI to grade a written answer like a PD3 examiner, in Ukrainian. */
fun gradeMessages(task: ExamWriting, text: String): List<ChatMessage> {
    val extra = buildString {
        if (task.chart.isNotEmpty()) append("Дані діаграми: ${task.chart.joinToString { (label, value) -> "$label $value %" }}.\n")
        if (task.statements.isNotEmpty()) append("Твердження: ${task.statements.joinToString(" ") { "«${it.danish}»" }}\n")
        if (task.minWords > 0) append("Мінімум ${task.minWords} слів; у тексті кандидата ${wordCount(text)} слів.\n")
    }
    return listOf(
        ChatMessage(
            Role.USER,
            "Ти — досвідчений екзаменатор письмової частини Prøve i Dansk 3 (рівень B1–B2). Оціни текст кандидата за завданням нижче. " +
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
