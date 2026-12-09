package app.danskly.core.learning

import app.danskly.core.exam.ExamLevel
import app.danskly.core.exam.scoreKey
import app.danskly.core.exam.sheet

/** A badge for something achieved: [value] of [target] so far. */
data class Badge(val id: String, val icon: String, val title: String, val description: String, val value: Int, val target: Int) {
    val earned: Boolean get() = value >= target
}

/** All badges with the learner's progress towards each, earned ones included. Worked out from progress, never stored. */
object Badges {

    fun of(repo: LearningRepository): List<Badge> {
        val p = repo.progress.value
        val known = repo.allWords.count { p.isKnown(it) }
        val topics = repo.topics.count { repo.isTopicPassed(it.name) }
        return listOf(
            // Each badge says what the milestone means for real life, not just the number.
            Badge("streak3", "🔥", "3 дні поспіль", "Звичка почала складатися", p.bestStreak, 3),
            Badge("streak7", "🔥", "Тиждень поспіль", "Тиждень без пропусків — і заморозка серії в запас", p.bestStreak, 7),
            Badge("streak30", "🔥", "Місяць поспіль", "Данська стала щоденною звичкою", p.bestStreak, 30),
            Badge("streak100", "🔥", "100 днів поспіль", "Сто днів — це вже характер", p.bestStreak, 100),
            Badge("words50", "📚", "50 слів", "Привітатися, подякувати, замовити каву", known, 50),
            Badge("words200", "📚", "200 слів", "Прості розмови про себе й побут", known, 200),
            Badge("words500", "📚", "500 слів", "Магазин, лікар, комуна — без перекладача", known, 500),
            Badge("words1000", "📚", "1000 слів", "Розумієш більшість простих текстів і оголошень", known, 1000),
            Badge("topics1", "🏆", "Перша тема", "Тема вивчена й тест складено", topics, 1),
            Badge("topics5", "🏆", "5 тем", "Основа щоденного життя закрита", topics, 5),
            Badge("topics15", "🏆", "15 тем", "Третина всіх тем пройдена", topics, 15),
            Badge("topics30", "🏆", "30 тем", "Більше половини тем — ти вже далеко", topics, 30),
            Badge("reading5", "📖", "5 текстів", "Читаєш листи й оголошення з відповідями", p.readingScores.size, 5),
            Badge("reading15", "📖", "15 текстів", "Читання — твоя сильна сторона на іспиті", p.readingScores.size, 15),
            Badge("blitz10", "⚡", "Бліц: 10", "10 слів за хвилину — слова приходять самі", p.blitzBest, 10),
            Badge("blitz20", "⚡", "Бліц: 20", "20 слів за хвилину — швидко, як у розмові", p.blitzBest, 20),
            Badge("blitz30", "⚡", "Бліц: 30", "30 слів за хвилину — рівень майстра", p.blitzBest, 30),
            Badge("fixed10", "🩹", "10 виправлень", "10 помилок більше не повторюються", p.mistakesFixed, 10),
            Badge("fixed50", "🩹", "50 виправлень", "50 слабких місць перетворено на сильні", p.mistakesFixed, 50),
            Badge("exam", "🎓", "Перший пробний іспит", "Перше знайомство з форматом PD", p.examBest.size, 1),
        ) + ExamLevel.entries.flatMap { level ->
            // A badge for every reading part answered without a mistake.
            repo.content.mockExams[level.key]?.reading.orEmpty().mapIndexed { i, part ->
                val total = part.sheet().size
                val key = scoreKey(level, i)
                Badge("exam:$key", "🎓", "${level.short} · ${part.title} без помилок", "Усі $total відповідей правильно — ця частина іспиту під контролем", p.examBest[key] ?: 0, total)
            }
        }
    }
}
