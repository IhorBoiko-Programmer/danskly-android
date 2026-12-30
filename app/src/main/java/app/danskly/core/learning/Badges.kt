package app.danskly.core.learning

import app.danskly.core.exam.ExamLevel
import app.danskly.core.exam.scoreKey
import app.danskly.core.exam.sheet

/** A badge for something achieved: [value] of [target] so far. */
data class Badge(val id: String, val icon: String, val title: String, val value: Int, val target: Int) {
    val earned: Boolean get() = value >= target
}

/** All badges with the learner's progress towards each, earned ones included. Worked out from progress, never stored. */
object Badges {

    fun of(repo: LearningRepository): List<Badge> {
        val p = repo.progress.value
        val known = repo.allWords.count { p.isKnown(it) }
        val topics = repo.topics.count { repo.isTopicPassed(it.name) }
        return listOf(
            Badge("streak3", "🔥", "3 дні поспіль", p.bestStreak, 3),
            Badge("streak7", "🔥", "Тиждень поспіль", p.bestStreak, 7),
            Badge("streak30", "🔥", "Місяць поспіль", p.bestStreak, 30),
            Badge("streak100", "🔥", "100 днів поспіль", p.bestStreak, 100),
            Badge("words50", "📚", "50 слів", known, 50),
            Badge("words200", "📚", "200 слів", known, 200),
            Badge("words500", "📚", "500 слів", known, 500),
            Badge("words1000", "📚", "1000 слів", known, 1000),
            Badge("topics1", "🏆", "Перша тема", topics, 1),
            Badge("topics5", "🏆", "5 тем", topics, 5),
            Badge("topics15", "🏆", "15 тем", topics, 15),
            Badge("topics30", "🏆", "30 тем", topics, 30),
            Badge("reading5", "📖", "5 текстів", p.readingScores.size, 5),
            Badge("reading15", "📖", "15 текстів", p.readingScores.size, 15),
            Badge("blitz10", "⚡", "Бліц: 10", p.blitzBest, 10),
            Badge("blitz20", "⚡", "Бліц: 20", p.blitzBest, 20),
            Badge("blitz30", "⚡", "Бліц: 30", p.blitzBest, 30),
            Badge("fixed10", "🩹", "10 виправлень", p.mistakesFixed, 10),
            Badge("fixed50", "🩹", "50 виправлень", p.mistakesFixed, 50),
            Badge("exam", "🎓", "Перший пробний іспит", p.examBest.size, 1),
        ) + ExamLevel.entries.flatMap { level ->
            // A badge for every reading part answered without a mistake.
            repo.content.mockExams[level.key]?.reading.orEmpty().mapIndexed { i, part ->
                val total = part.sheet().size
                val key = scoreKey(level, i)
                Badge("exam:$key", "🎓", "${level.short} · ${part.title} — 100%", p.examBest[key] ?: 0, total)
            }
        }
    }
}
