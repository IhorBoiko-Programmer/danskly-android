package app.danskly.core.exercise

import app.danskly.core.model.Example
import app.danskly.core.model.ShadowSentence
import app.danskly.core.speech.SpeakingPractice
import app.danskly.core.speech.Spoken
import kotlin.random.Random

/** One question of «Що ти почув?»: the phone says [said]; the learner picks it among [options]. */
data class SoundRound(val said: Example, val options: List<Example>)

/** «Що ти почув?»: words that sound alike (by / bi / bo). Listen and tap the one you heard. */
object SoundDrill {
    const val LENGTH = 10

    /** [count] questions from different groups, each with the group's words in a random order. */
    fun rounds(groups: List<List<Example>>, random: Random, count: Int = LENGTH): List<SoundRound> =
        groups.filter { it.size > 1 }.shuffled(random).take(count).map { group ->
            SoundRound(group.random(random), group.shuffled(random))
        }
}

/** A word of the sentence and whether it was heard when the learner repeated it. */
data class ShadowWord(val word: String, val heard: Boolean)

data class ShadowCheck(val words: List<ShadowWord>, val heard: String) {
    /** Share of the sentence's words that were heard, 0–100. */
    val score: Int get() = if (words.isEmpty()) 0 else words.count { it.heard } * 100 / words.size

    val result: Spoken get() = when {
        score == 100 -> Spoken.RIGHT
        score >= CLOSE -> Spoken.CLOSE
        else -> Spoken.WRONG
    }

    private companion object {
        const val CLOSE = 60
    }
}

/** «Повтори за диктором»: listen to a sentence, say it, and see which words the phone understood. */
object Shadowing {
    const val LENGTH = 8

    /** Sentences up to the learner's [level] first, shuffled; harder ones only if there are too few. */
    fun pick(sentences: List<ShadowSentence>, level: Int, random: Random, count: Int = LENGTH): List<ShadowSentence> {
        val (fits, harder) = sentences.partition { it.level <= level }
        return (fits.shuffled(random) + harder.shuffled(random)).take(count)
    }

    /** Marks each word of [target] as heard or not, using the best of the recognizer's guesses. */
    fun check(target: String, guesses: List<String>): ShadowCheck {
        val shown = target.split(" ").filter { it.isNotBlank() }
        if (guesses.isEmpty()) return ShadowCheck(shown.map { ShadowWord(it, false) }, "")
        val marked = guesses.map { guess -> guess to mark(shown, guess) }
        val (heard, words) = marked.maxBy { (_, words) -> words.count { it.heard } }
        return ShadowCheck(words, heard)
    }

    /** A word counts as heard if the guess has it (or one a letter away), each spoken word used once. */
    private fun mark(shown: List<String>, guess: String): List<ShadowWord> {
        val left = words(guess).toMutableList()
        return shown.map { word ->
            val goal = words(word).joinToString(" ")
            val match = left.indexOfFirst { it == goal || (goal.length > SHORT && SpeakingPractice.similarity(goal, it) >= NEAR) }
            if (match >= 0) left.removeAt(match)
            ShadowWord(word, match >= 0)
        }
    }

    /** Lower-case words without punctuation. */
    private fun words(text: String): List<String> =
        text.lowercase().replace(Regex("[^\\p{L}\\p{N} ]"), " ").split(" ").filter { it.isNotEmpty() }

    private const val SHORT = 3
    private const val NEAR = 0.8
}
