package app.danskly.core.exam

import app.danskly.core.model.CitizenQuestion
import kotlin.random.Random

/** «Medborgerskabsprøven»: 25 questions in 30 minutes; 20 right answers pass. */
object CitizenExam {
    const val QUESTIONS = 25
    const val PASS = 20
    const val MINUTES = 30
    const val PRACTICE = 10

    /** Where the best mock-test score is kept. */
    const val SCORE_KEY = "citizen"

    /** A mock test: [QUESTIONS] questions taken in turn from every topic, so all four parts are covered. */
    fun mock(questions: List<CitizenQuestion>, random: Random): List<CitizenQuestion> {
        val byTopic = questions.groupBy { it.topic }.values.map { it.shuffled(random).toMutableList() }
        val picked = mutableListOf<CitizenQuestion>()
        while (picked.size < QUESTIONS && byTopic.any { it.isNotEmpty() }) {
            byTopic.filter { it.isNotEmpty() }.forEach { if (picked.size < QUESTIONS) picked += it.removeAt(0) }
        }
        return picked.shuffled(random).map { it.mixed(random) }
    }

    /** [PRACTICE] questions of one topic. */
    fun practice(questions: List<CitizenQuestion>, topic: String, random: Random): List<CitizenQuestion> =
        questions.filter { it.topic == topic }.shuffled(random).take(PRACTICE).map { it.mixed(random) }

    /** Right answers in [chosen] (the option picked for each question, or null). */
    fun score(questions: List<CitizenQuestion>, chosen: List<Int?>): Int = questions.indices.count { chosen.getOrNull(it) == questions[it].answer }

    fun passed(score: Int): Boolean = score >= PASS
}
