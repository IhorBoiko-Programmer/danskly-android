package app.danskly.core.learning

import app.danskly.core.exercise.ChoiceQuestion
import app.danskly.core.exercise.ExerciseGenerator
import app.danskly.core.exercise.ExerciseType
import app.danskly.core.model.Content
import app.danskly.core.model.Level
import kotlin.random.Random

/** One question of the level test: a word's translation on a given level, or a grammar gap. */
data class PlacementQuestion(val grammar: Boolean, val level: Int, val prompt: String, val hint: String?, val options: List<String>, val answer: String)

/** What the level test found: the level to start on and how words and grammar went, in percent. */
data class PlacementResult(val level: Level, val words: Int, val grammar: Int)

/**
 * A five-minute level test that adapts: word questions start on level 2, go up a level after a right answer and
 * down after a wrong one; every fourth question is grammar. The level is the highest one answered mostly right.
 */
class LevelCheck(content: Content, private val random: Random = Random.Default) {
    private val byLevel = content.words.groupBy { it.level }
    private val grammar = ExerciseGenerator(content, { content.words }, { false }, random, speechAvailable = false)
    private val asked = mutableListOf<Pair<PlacementQuestion, Boolean>>()
    private var level = START_LEVEL

    /** The question now on screen, or null once the test is over. */
    var current: PlacementQuestion? = make()
        private set

    val answered: Int get() = asked.size

    /** Records an answer and moves on; returns whether it was right. */
    fun answer(option: String): Boolean {
        val q = current ?: return false
        val right = option == q.answer
        asked += q to right
        if (!q.grammar) level = (level + if (right) 1 else -1).coerceIn(1, MAX_LEVEL)
        current = make()
        return right
    }

    fun result(): PlacementResult {
        val words = asked.filter { !it.first.grammar }
        val found = (MAX_LEVEL downTo 1).firstOrNull { l ->
            val at = words.filter { it.first.level == l }
            at.size >= MIN_AT_LEVEL && at.count { it.second } * 1f / at.size >= PASS
        } ?: 1
        return PlacementResult(Level.entries.first { it.number == found }, percent(words), percent(asked.filter { it.first.grammar }))
    }

    private fun percent(list: List<Pair<PlacementQuestion, Boolean>>) = if (list.isEmpty()) 0 else list.count { it.second } * PERCENT / list.size

    private fun make(): PlacementQuestion? {
        if (asked.size >= LENGTH) return null
        return if ((asked.size + 1) % GRAMMAR_EVERY == 0) gap() else word()
    }

    private fun word(): PlacementQuestion {
        val pool = byLevel.getValue(level)
        val w = pool.random(random)
        val wrong = pool.asSequence().map { it.ukrainian }.filter { it != w.ukrainian }.distinct().shuffled(random).take(WRONG).toList()
        return PlacementQuestion(false, level, w.display, null, (wrong + w.ukrainian).shuffled(random), w.ukrainian)
    }

    private fun gap(): PlacementQuestion {
        val q = grammar.next(ExerciseType.GAP) as ChoiceQuestion
        return PlacementQuestion(true, level, q.prompt, q.hint, q.options, q.answer)
    }

    companion object {
        const val LENGTH = 16
        private const val START_LEVEL = 2
        private const val MAX_LEVEL = 3
        private const val GRAMMAR_EVERY = 4
        private const val MIN_AT_LEVEL = 2
        private const val PASS = 0.6f
        private const val WRONG = 3
        private const val PERCENT = 100
    }
}
