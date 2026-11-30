package app.danskly.core.model

/** A learner's level. Every word belongs to one of them. */
enum class Level(val number: Int, val cefr: String, val title: String, val description: String) {
    BEGINNER(1, "A1–A2", "Початківець", "Перші слова й фрази на щодень"),
    INTERMEDIATE(2, "A2–B1", "Середній", "Робота, комуна, лікар — підготовка до Prøve i Dansk 3"),
    ADVANCED(3, "B2+", "Просунутий", "Складніші теми, суспільство, абстрактні слова"),
    ;

    val label: String get() = "Рівень $number · $cefr"

    companion object {
        val DEFAULT = INTERMEDIATE

        fun of(number: Int): Level = entries.firstOrNull { it.number == number } ?: DEFAULT
    }
}

/** Why the learner studies Danish. Its topics come first on the words screen. */
enum class LearningGoal(val emoji: String, val title: String, val topics: List<String>) {
    EXAM("🎓", "Іспит Prøve i Dansk", listOf("Думка й аргументи", "Листи й повідомлення", "Прохання й проблеми", "Освіта", "Суспільство й держава")),
    WORK("💼", "Робота", listOf("Робота й навчання", "Професії", "Листи й повідомлення", "Телефон і запис", "Техніка й інтернет")),
    LIFE("🏡", "Життя в Данії", listOf("Щоденні розмови", "Прохання й проблеми", "Дім і побут", "Покупки й гроші", "Здоров’я")),
    STUDY("📚", "Навчання", listOf("Освіта", "Мова й думки", "Техніка й інтернет", "Сім’я й люди", "Дні й дати")),
    TRAVEL("✈️", "Подорожі й відпочинок", listOf("Подорожі", "Транспорт", "Ресторан", "Місто", "Дозвілля й спорт")),
}
