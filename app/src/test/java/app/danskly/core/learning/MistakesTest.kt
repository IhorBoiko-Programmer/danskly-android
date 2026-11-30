package app.danskly.core.learning

import app.danskly.core.TestContent
import app.danskly.core.exercise.ChoiceQuestion
import app.danskly.core.exercise.ExerciseSession
import app.danskly.core.exercise.ExerciseType
import app.danskly.core.exercise.ListSource
import app.danskly.core.exercise.QuizMode
import app.danskly.core.exercise.QuizQuestion
import app.danskly.core.exercise.TilesQuestion
import app.danskly.core.exercise.TypingQuestion
import app.danskly.core.exercise.asChoice
import app.danskly.core.json.Json
import app.danskly.core.json.json
import app.danskly.core.json.obj
import app.danskly.core.model.Word
import app.danskly.core.progress.InMemoryProgressStore
import app.danskly.core.progress.ProgressCodec
import app.danskly.core.time.FixedClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MistakesTest {

    private val clock = FixedClock(20_000 * FixedClock.DAY_MILLIS)
    private val store = InMemoryProgressStore()
    private val repo = LearningRepository(TestContent.content, store, clock)

    private val choice = ChoiceQuestion("Встав слово", "Hun ___ tre sprog.", "Вона знає три мови.", listOf("kan", "ved", "kender", "véd"), "kan", "Hun kan tre sprog.", "Правило")
    private val tiles = TilesQuestion("Збери речення", "Я живу в Данії", listOf("Danmark", "bor", "i", "Jeg"), listOf("Jeg", "bor", "i", "Danmark"), ".", "Jeg bor i Danmark.")
    private val typing = TypingQuestion(
        "Напиши данською", "книга", "іменник", listOf("en bog"), listOf("bog"), "en bog", word = Word("bog", "книга", "Освіта"), explanation = "en bog – bogen",
    )
    private val dictation = TypingQuestion("Диктант", "Послухай і запиши", null, listOf("Jeg bor her."), speak = "Jeg bor her.", audio = "Jeg bor her.")

    @Test
    fun aMistakeComesBackTomorrowThenAfterThreeAndSevenDaysAndIsThenGone() {
        repo.recordMistake(choice)
        assertTrue(repo.dueMistakes().isEmpty())
        assertEquals(1L, repo.daysUntil(repo.progress.value.mistakeLog.single()))
        clock.advanceDays(1)
        assertEquals(listOf(choice), repo.dueMistakes().map { it.question })
        assertEquals(0L, repo.daysUntil(repo.dueMistakes().single()))

        repo.reviewMistake(choice, correct = true)
        assertEquals(1, repo.progress.value.mistakeLog.single().step)
        clock.advanceDays(2)
        assertTrue(repo.dueMistakes().isEmpty())
        clock.advanceDays(1)
        repo.reviewMistake(choice, correct = true)
        assertEquals(2, repo.progress.value.mistakeLog.single().step)
        clock.advanceDays(7)
        repo.reviewMistake(choice, correct = true)
        assertTrue(repo.progress.value.mistakeLog.isEmpty())
    }

    @Test
    fun aWrongReviewStartsAgainFromOneDay() {
        repo.recordMistake(choice)
        clock.advanceDays(1)
        repo.reviewMistake(choice, correct = true)
        clock.advanceDays(3)
        repo.reviewMistake(choice, correct = false)
        val e = repo.progress.value.mistakeLog.single()
        assertEquals(0, e.step)
        assertEquals(1L, repo.daysUntil(e))
    }

    @Test
    fun theSameQuestionIsKeptOnceAndStartsAgain() {
        repo.recordMistake(choice)
        clock.advanceDays(1)
        repo.reviewMistake(choice, correct = true)
        repo.recordMistake(choice)
        val e = repo.progress.value.mistakeLog.single()
        assertEquals(0, e.step)
    }

    @Test
    fun reviewingAQuestionThatIsNotKeptChangesNothing() {
        repo.recordMistake(choice)
        val before = repo.progress.value
        repo.reviewMistake(tiles, correct = true)
        assertEquals(before, repo.progress.value)
    }

    @Test
    fun onlyTheNewestMistakesAreKept() {
        repeat(LearningRepository.MAX_MISTAKES + 5) { i -> repo.recordMistake(choice.copy(prompt = "Q$i")) }
        val log = repo.progress.value.mistakeLog
        assertEquals(LearningRepository.MAX_MISTAKES, log.size)
        assertEquals("Q5", (log.first().question as ChoiceQuestion).prompt)
    }

    @Test
    fun dueMistakesComeOldestFirst() {
        repo.recordMistake(choice)
        clock.advanceDays(1)
        repo.recordMistake(tiles)
        clock.advanceDays(2)
        assertEquals(listOf(choice, tiles), repo.dueMistakes().map { it.question })
    }

    @Test
    fun everyKindOfQuestionIsSavedAndLoaded() {
        listOf(choice, tiles, typing, dictation).forEach { repo.recordMistake(it) }
        val loaded = ProgressCodec.decode(store.load()).mistakeLog.map { it.question }
        // The dictionary word is not kept: a review does not grade the word's card.
        assertEquals(listOf(choice, tiles, typing.copy(word = null), dictation), loaded)
        assertEquals(repo.progress.value.mistakeLog.map { it.due }, ProgressCodec.decode(store.load()).mistakeLog.map { it.due })
    }

    @Test
    fun damagedOrUnknownSavedQuestionsAreSkipped() {
        assertNull(ProgressCodec.decodeQuestion(json("type" to "drawing")))
        assertNull(ProgressCodec.decodeQuestion(json("type" to "choice", "tag" to "x")))
        assertNull(ProgressCodec.decodeQuestion(json()))
        val text = """{"version":1,"cards":{},"review":[1,{"q":{"type":"?"}},{"step":1},{"q":${Json.write(ProgressCodec.encodeQuestion(choice))},"step":2,"due":5}]}"""
        val log = ProgressCodec.decode(text).mistakeLog
        assertEquals(1, log.size)
        assertEquals(2, log.single().step)
        assertEquals(5L, log.single().due)
        assertEquals(choice, ProgressCodec.decodeQuestion(Json.parse(Json.write(ProgressCodec.encodeQuestion(choice))).obj()))
    }

    @Test
    fun aListOfMistakesFeedsASessionInTurn() {
        val source = ListSource(listOf(choice, tiles))
        assertEquals(listOf(choice, tiles, choice), List(3) { source.next(ExerciseType.MIX) })
        val session = ExerciseSession(ExerciseType.MIX, ListSource(listOf(choice, tiles)), 2)
        assertEquals(choice, session.question)
        session.answerChoice("ved")
        session.next()
        assertEquals(tiles, session.question)
    }

    @Test
    fun aDictationIsListedByItsTaskNotItsSentence() {
        assertEquals("Послухай і запиши", ExerciseSession.titleOf(dictation))
        assertEquals("книга", ExerciseSession.titleOf(typing))
        assertEquals("Hun ___ tre sprog.", ExerciseSession.titleOf(choice))
    }

    @Test
    fun aTopicTestQuestionBecomesAnExercise() {
        val bog = Word("bog", "книга", "Освіта")
        val translate = QuizQuestion(bog, QuizMode.TRANSLATE, "bog", listOf("книга", "стіл"), "книга").asChoice()
        assertEquals("bog", translate.prompt)
        assertEquals("Тест теми", translate.tag)
        assertEquals(QuizMode.TRANSLATE.label, translate.hint)
        assertEquals("bog", translate.speak)
        val listen = QuizQuestion(bog, QuizMode.LISTEN, "🔊", listOf("книга", "стіл"), "книга").asChoice()
        assertEquals("bog", listen.prompt)
    }
}
