package app.danskly.core.learning

import app.danskly.core.model.DailyTask

/** Does every task of "Сьогодні", so today joins the streak. */
fun LearningRepository.finishDay() = DailyTask.entries.forEach { markDone(it) }

/** Learns every word of [topic] and passes its test, so the topic is done (green). */
fun LearningRepository.learnTopic(topic: String) {
    wordsIn(topic).forEach { w -> repeat(3) { grade(w, true) } }
    passTopic(topic)
}
