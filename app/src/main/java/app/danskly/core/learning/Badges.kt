package app.danskly.core.learning

import app.danskly.core.exam.ExamPart

/** A badge for something achieved: [value] of [target] so far. */
data class Badge(val id: String, val icon: String, val title: String, val description: String, val value: Int, val target: Int) {
    val earned: Boolean get() = value >= target
}

/** All badges with the learner's progress towards each, earned ones included. Worked out from progress, never stored. */
object Badges {

    fun of(repo: LearningRepository): List<Badge> {
        val p = repo.progress.value
        val known = repo.allWords.count { p.isKnown(it) }
        val topics = repo.topics.count { repo.isTopicDone(it.name) }
        val r1 = p.examBest[ExamPart.READING1.name]
        val r2 = p.examBest[ExamPart.READING2.name]
        return listOf(
            Badge("streak3", "🔥", "3 дні поспіль", "Займайся 3 дні поспіль", p.bestStreak, 3),
            Badge("streak7", "🔥", "Тиждень поспіль", "Займайся 7 днів поспіль", p.bestStreak, 7),
            Badge("streak30", "🔥", "Місяць поспіль", "Займайся 30 днів поспіль", p.bestStreak, 30),
            Badge("streak100", "🔥", "100 днів поспіль", "Займайся 100 днів поспіль", p.bestStreak, 100),
            Badge("words50", "📚", "50 слів", "Вивчи 50 слів", known, 50),
            Badge("words200", "📚", "200 слів", "Вивчи 200 слів", known, 200),
            Badge("words500", "📚", "500 слів", "Вивчи 500 слів", known, 500),
            Badge("words1000", "📚", "1000 слів", "Вивчи 1000 слів", known, 1000),
            Badge("topics1", "🏆", "Перша тема", "Пройди тест однієї теми", topics, 1),
            Badge("topics5", "🏆", "5 тем", "Пройди тести 5 тем", topics, 5),
            Badge("topics15", "🏆", "15 тем", "Пройди тести 15 тем", topics, 15),
            Badge("topics30", "🏆", "30 тем", "Пройди тести 30 тем", topics, 30),
            Badge("reading5", "📖", "5 текстів", "Прочитай 5 текстів і дай відповіді", p.readingScores.size, 5),
            Badge("reading15", "📖", "15 текстів", "Прочитай 15 текстів і дай відповіді", p.readingScores.size, 15),
            Badge("blitz10", "⚡", "Бліц: 10", "Набери 10 у Бліці", p.blitzBest, 10),
            Badge("blitz20", "⚡", "Бліц: 20", "Набери 20 у Бліці", p.blitzBest, 20),
            Badge("blitz30", "⚡", "Бліц: 30", "Набери 30 у Бліці", p.blitzBest, 30),
            Badge("fixed10", "🩹", "10 виправлених помилок", "Виправ 10 помилок у «Мої помилки»", p.mistakesFixed, 10),
            Badge("fixed50", "🩹", "50 виправлених помилок", "Виправ 50 помилок у «Мої помилки»", p.mistakesFixed, 50),
            Badge("exam", "🎓", "Перший пробний іспит", "Здай будь-яку частину пробного читання", p.examBest.size, 1),
            Badge("exam1", "🎓", "Читання 1 без помилок", "Усі 15 відповідей у «Читанні 1»", r1 ?: 0, 15),
            Badge("exam2", "🎓", "Читання 2 без помилок", "Усі 16 відповідей у «Читанні 2»", r2 ?: 0, 16),
        )
    }
}
