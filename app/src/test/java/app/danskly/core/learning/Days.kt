package app.danskly.core.learning

import app.danskly.core.model.DailyTask

/** Does every task of "Сьогодні", so today joins the streak. */
fun LearningRepository.finishDay() = DailyTask.entries.forEach { markDone(it) }
