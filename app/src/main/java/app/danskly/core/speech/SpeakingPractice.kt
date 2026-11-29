package app.danskly.core.speech

import app.danskly.core.model.Progress
import app.danskly.core.model.Word
import app.danskly.core.text.TextTools
import kotlin.random.Random

/** How close the recognized speech was to the word the learner had to say. */
enum class Spoken { RIGHT, CLOSE, WRONG }

data class SpeakingCheck(val result: Spoken, val heard: String)

/** "Говоримо вголос": say a word or phrase; the phone's speech recognition (da-DK) hears it and we compare. */
object SpeakingPractice {
    const val LENGTH = 10
    private const val CLOSE = 0.75

    /** Words the learner has started first (they know them), then new ones, shuffled. */
    fun pick(words: List<Word>, progress: Progress, random: Random, count: Int = LENGTH): List<Word> {
        val (started, fresh) = words.partition { it.danish in progress.cards }
        return (started.shuffled(random) + fresh.shuffled(random)).take(count)
    }

    /** Lower case, no punctuation, no leading "at", "en" or "et" (people often leave them out). */
    fun normalize(text: String): String = text.lowercase()
        .replace(Regex("[^\\p{L}\\p{N} ]"), " ")
        .replace(Regex("\\s+"), " ").trim()
        .replace(Regex("^(at|en|et) "), "")

    /** 1 for the same text, 0 for nothing in common. */
    fun similarity(a: String, b: String): Double {
        val longest = maxOf(a.length, b.length)
        return if (longest == 0) 1.0 else 1.0 - TextTools.levenshtein(a, b).toDouble() / longest
    }

    /** Compares what was said ([heard], best guess first) with [target]. */
    fun check(target: String, heard: List<String>): SpeakingCheck {
        if (heard.isEmpty()) return SpeakingCheck(Spoken.WRONG, "")
        val goal = normalize(target)
        val best = heard.maxBy { similarity(goal, normalize(it)) }
        val said = normalize(best)
        val result = when {
            said == goal || " $said ".contains(" $goal ") -> Spoken.RIGHT
            similarity(goal, said) >= CLOSE -> Spoken.CLOSE
            else -> Spoken.WRONG
        }
        return SpeakingCheck(result, best)
    }
}
