package app.danskly.core.learning

import app.danskly.core.model.CardState
import app.danskly.core.model.DailyTask
import app.danskly.core.model.Progress
import app.danskly.core.model.Word
import app.danskly.core.progress.ProgressCodec

/** Does every task of "Сьогодні", so today joins the streak. */
fun LearningRepository.finishDay() = DailyTask.entries.forEach { markDone(it) }

/** Learns every word of [topic] and passes its test, so the topic is done (green). */
fun LearningRepository.learnTopic(topic: String) {
    know(wordsIn(topic))
    passTopic(topic)
}

/** Far in the future: a known word that is not due for years. */
const val LATER = 4_000_000_000_000L

/**
 * Sets [words] to level [box], as if they had been learned over days (a level climbs only once a day, so
 * answering many times in a test can't do it), due at [dueAt].
 */
fun LearningRepository.know(words: Iterable<Word>, box: Int = Progress.KNOWN_BOX, dueAt: Long = LATER) {
    val p = progress.value
    restore(ProgressCodec.encode(p.copy(cards = p.cards + words.associate { it.danish to CardState(box, dueAt) })))
}
