package app.danskly.core.learning

import app.danskly.core.model.CardState
import app.danskly.core.time.FixedClock

/** Where a word stands (see [LearningRepository.levelPlan]). */
data class LevelPlan(val box: Int, val nextDay: java.time.LocalDate?, val countedToday: Boolean, val today: java.time.LocalDate) {
    companion object {
        /** Days between one level and the next: level 2 a day after level 1, then 3, 7 and 21 days. */
        val GAPS = listOf(0, 1, 3, 7)
    }
}

/** How an answer went: wrong, or right and how easily it came. */
enum class Recall { WRONG, HARD, GOOD, EASY }

/**
 * Spaced repetition with honest levels. A word climbs one level only when it is due and only once a day, so a
 * level means days of remembering, not taps in a row: 1 → 3 → 7 → 21 days between them. A mistake takes one
 * level away (never all of them) and keeps the word in today's review; the level can't come back the same day.
 */
class SpacedRepetition(private val intervalsDays: List<Int> = DEFAULT_INTERVALS) {

    init {
        require(intervalsDays.isNotEmpty()) { "At least one interval is needed" }
    }

    val maxBox: Int get() = intervalsDays.lastIndex

    /** [recall] for a word whose card is [current] (null: never answered) at [nowMillis], on day [today] (an epoch day). */
    fun grade(current: CardState?, recall: Recall, nowMillis: Long, today: Long): CardState {
        val box = current?.box ?: 0
        if (recall == Recall.WRONG) return CardState(maxOf(0, box - 1), nowMillis, today)
        if (current != null && current.dueAt > nowMillis) return current
        // Already moved today (a mistake, then right): no level back until tomorrow, and out of today's review.
        if (current?.stepDay == today) return current.copy(dueAt = nowMillis + FixedClock.DAY_MILLIS)
        return when (recall) {
            Recall.HARD -> CardState(box, nowMillis + FixedClock.DAY_MILLIS, today)
            Recall.EASY -> up(box, nowMillis, today, EASY_FACTOR)
            else -> up(box, nowMillis, today, 1)
        }
    }

    private fun up(box: Int, nowMillis: Long, today: Long, factor: Int): CardState {
        val next = minOf(maxBox, box + 1)
        return CardState(next, nowMillis + intervalsDays[next] * factor * FixedClock.DAY_MILLIS, today)
    }

    /** Days until the word comes back after [recall] from [box] (for the buttons' hints). */
    fun daysAfter(box: Int, recall: Recall): Int = when (recall) {
        Recall.WRONG -> 0
        Recall.HARD -> 1
        Recall.EASY -> intervalsDays[minOf(maxBox, box + 1)] * EASY_FACTOR
        else -> intervalsDays[minOf(maxBox, box + 1)]
    }

    fun isDue(state: CardState, nowMillis: Long): Boolean = state.dueAt <= nowMillis

    private companion object {
        /** Days until the next review for levels 0..4. */
        private val DEFAULT_INTERVALS = listOf(0, 1, 3, 7, 21)
        private const val EASY_FACTOR = 2
    }
}
