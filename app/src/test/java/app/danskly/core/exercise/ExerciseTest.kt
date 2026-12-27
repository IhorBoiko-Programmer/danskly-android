package app.danskly.core.exercise

import app.danskly.core.TestContent
import app.danskly.core.model.Article
import app.danskly.core.model.Word
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ExerciseGeneratorTest {

    private val content = TestContent.content
    private fun generator(seed: Int = 1, studied: (Word) -> Boolean = { false }, speech: Boolean = true) =
        ExerciseGenerator(content, { content.words }, studied, Random(seed), speech)

    @Test
    fun poolsAreBigEnough() {
        val g = generator()
        assertTrue(g.gapCount >= 60)
        assertTrue(g.sentenceCount >= 60)
    }

    /** Thousands of random questions: each one must be solvable with its own answer. */
    @Test
    fun everyGeneratedQuestionIsSolvable() {
        val g = generator()
        for (type in ExerciseType.entries) repeat(400) {
            when (val q = g.next(type)) {
                is ChoiceQuestion -> {
                    assertTrue(q.toString(), q.answer in q.options)
                    assertEquals(q.toString(), q.options.size, q.options.toSet().size)
                    assertTrue(q.options.size >= 2)
                    assertTrue(AnswerChecker.check(q, q.answer).correct)
                    assertFalse(q.prompt.contains('*'))
                }
                is TilesQuestion -> {
                    val pool = q.tiles.toMutableList()
                    assertTrue(q.answer.all { pool.remove(it) })
                    assertTrue(AnswerChecker.check(q, q.answer).correct)
                    assertTrue(q.answerText.endsWith(q.ending))
                    assertEquals(q.prompt, q.explanation)
                }
                is TypingQuestion -> assertTrue(AnswerChecker.check(q, q.accepted.first()).correct)
            }
        }
    }

    @Test
    fun gapOptionsAreTheAnswerAndItsHandPickedWrongWords() {
        val examples = TestContent.content.grammar.flatMap { it.rules }.flatMap { r -> r.examples.map { it to r } }
        val g = generator()
        repeat(300) {
            val q = g.next(ExerciseType.GAP) as ChoiceQuestion
            // The same sentence can serve two rules (Man må ikke ryge her.), so any of them may be the source.
            val sources = examples.filter { it.first.danish.replace("*", "") == q.speak }
            assertTrue(
                q.toString(),
                sources.any { (ex, rule) ->
                    (ex.wrong + q.answer).toSet() == q.options.toSet() && q.explanation!!.endsWith("Правило «${rule.title}»: ${rule.body}")
                },
            )
        }
    }

    @Test
    fun everyGapSentenceHasThreeWrongWordsThatDifferFromTheAnswer() {
        val marked = Regex("\\*([^*]+)\\*")
        val withWrong = TestContent.content.grammar.flatMap { it.rules }.flatMap { it.examples }.filter { it.wrong.isNotEmpty() }
        assertTrue(withWrong.size >= 250)
        for (ex in withWrong) {
            val answer = marked.find(ex.danish)!!.groupValues[1]
            assertEquals(ex.danish, 3, ex.wrong.toSet().size)
            assertFalse(ex.danish, answer in ex.wrong)
        }
    }

    @Test
    fun gapQuestionsHaveABlankAndTranslation() {
        val q = generator().next(ExerciseType.GAP) as ChoiceQuestion
        assertTrue(q.prompt.contains(ExerciseGenerator.GAP))
        assertTrue(q.hint!!.isNotBlank())
        assertFalse(q.speak.contains(ExerciseGenerator.GAP))
    }

    @Test
    fun writePrefersStudiedWordsAndGivesHints() {
        val studied = content.words.filter { it.article != null }.take(10).toSet()
        val g = generator(studied = { it in studied })
        repeat(30) {
            val q = g.next(ExerciseType.WRITE) as TypingQuestion
            assertTrue(q.word in studied)
            assertEquals("Іменник: напиши разом з en або et", q.hint)
        }
        val verbs = content.words.filter { it.isVerb }.take(10).toSet()
        val gv = generator(studied = { it in verbs })
        assertEquals("Дієслово: напиши з at", (gv.next(ExerciseType.WRITE) as TypingQuestion).hint)
        val other = content.words.filter { !it.isVerb && it.article == null && it.danish.split(" ").size == 1 }.take(10).toSet()
        assertNull((generator(studied = { it in other }).next(ExerciseType.WRITE) as TypingQuestion).hint)
    }

    @Test
    fun dictationProducesWordsAndSentencesAndIsHiddenWithoutSpeech() {
        val g = generator(seed = 3)
        val kinds = (1..60).map { (g.next(ExerciseType.DICTATION) as TypingQuestion).word != null }.toSet()
        assertEquals(setOf(true, false), kinds)
        assertFalse(ExerciseType.DICTATION in generator(speech = false).availableTypes())
        assertTrue(ExerciseType.DICTATION in generator().availableTypes())
        repeat(100) { assertFalse(generator(seed = it, speech = false).next(ExerciseType.MIX).tag == ExerciseType.DICTATION.title) }
    }

    @Test
    fun nounQuestionsCoverGenderAndPlural() {
        val g = generator(seed = 5)
        val tags = (1..60).map { g.next(ExerciseType.NOUN).tag }.toSet()
        assertEquals(setOf("Рід іменника", "Множина"), tags)
    }

    @Test
    fun nounFallsBackToGenderWhenNoPluralTablesMatch() {
        val only = listOf(Word("stol", "стілець", "T", Article.EN))
        val g = ExerciseGenerator(content, { only }, { false }, Random(1))
        repeat(10) { assertEquals("Рід іменника", g.next(ExerciseType.NOUN).tag) }
    }

    @Test
    fun everyExerciseWorksAtEveryLevel() {
        // The app gives the generator only the words of the learner's level; none of the types may run dry.
        (1..3).forEach { level ->
            val g = ExerciseGenerator(content, { content.words.filter { it.level == level } }, { true }, Random(level), true)
            ExerciseType.entries.forEach { type -> repeat(25) { assertNotNull("$type at level $level", g.next(type)) } }
        }
    }

    @Test
    fun levelThreeVerbsComeFromTheFormsTable() {
        val g = ExerciseGenerator(content, { content.words.filter { it.level == 3 } }, { false }, Random(4), true)
        val q = g.next(ExerciseType.VERB) as ChoiceQuestion
        assertTrue(q.prompt, q.prompt.startsWith("at "))
        assertTrue(q.answer in q.options)
        assertNotNull(q.hint)
    }

    @Test
    fun verbQuestionsAskAllThreeForms() {
        val g = generator(seed = 9)
        val asked = (1..120).map { (g.next(ExerciseType.VERB) as ChoiceQuestion).prompt.substringAfter("→ ") }.toSet()
        assertEquals(setOf("теперішній час", "минулий час", "перфект"), asked)
    }
}

class AnswerCheckerTest {

    private val noun = TypingQuestion("t", "книга", null, listOf("en bog"), listOf("bog"), "en bog", word = Word("bog", "книга", "T", Article.EN))
    private val verb = TypingQuestion("t", "йти", null, listOf("at gå"), listOf("gå"), "at gå", word = Word("at gå", "йти", "T"))

    @Test
    fun exactAnswersIgnoreCaseAndPunctuation() {
        assertEquals(Verdict(true, "en bog"), AnswerChecker.check(noun, " En Bog. "))
    }

    @Test
    fun missingArticleOrAtIsForgivenWithANote() {
        assertEquals("Не забудь артикль: en bog.", AnswerChecker.check(noun, "bog").note)
        assertEquals("Повна форма: at gå.", AnswerChecker.check(verb, "gå").note)
    }

    @Test
    fun oneTypoIsForgivenInLongerAnswers() {
        val v = AnswerChecker.check(noun, "en bok")
        assertTrue(v.correct)
        assertEquals("Маленька помилка. Правильно: en bog.", v.note)
        assertFalse(AnswerChecker.check(TypingQuestion("t", "", null, listOf("hus"), speak = "hus"), "hes").correct)
    }

    @Test
    fun wrongAndEmptyAnswersFail() {
        assertEquals(Verdict(false, "en bog"), AnswerChecker.check(noun, "et hus"))
        assertFalse(AnswerChecker.check(noun, "").correct)
    }

    @Test
    fun choiceAndTiles() {
        val c = ChoiceQuestion("t", "p", null, listOf("a", "b"), "a", "a")
        assertTrue(AnswerChecker.check(c, "a").correct)
        assertFalse(AnswerChecker.check(c, "b").correct)
        val t = TilesQuestion("t", "p", listOf("b", "a"), listOf("a", "b"), ".", "a b.")
        assertEquals(Verdict(true, "a b."), AnswerChecker.check(t, listOf("a", "b")))
        assertFalse(AnswerChecker.check(t, listOf("b", "a")).correct)
    }
}

class ExerciseSessionTest {

    private val content = TestContent.content
    private fun session(type: ExerciseType, seed: Int = 1, length: Int = 3) =
        ExerciseSession(type, ExerciseGenerator(content, { content.words }, { false }, Random(seed)), length)

    @Test
    fun scoresAndCollectsMistakesUntilFinished() {
        val s = session(ExerciseType.GAP)
        val first = s.question as ChoiceQuestion
        assertTrue(s.answerChoice(first.answer).correct)
        assertTrue(s.isAnswered)
        s.next()
        val second = s.question as ChoiceQuestion
        assertTrue(ExerciseSession.promptOf(second) != ExerciseSession.promptOf(first))
        assertFalse(s.answerChoice(second.options.first { it != second.answer }).correct)
        s.next()
        assertTrue(s.isLast)
        s.answerChoice((s.question as ChoiceQuestion).answer)
        s.next()
        assertTrue(s.isFinished)
        assertEquals(2, s.score)
        assertEquals(listOf(Mistake(second.prompt, second.answer)), s.mistakes)
        assertEquals(3, s.length)
        assertEquals(ExerciseType.GAP, s.type)
        val state = s.state()
        assertTrue(state.isFinished && state.isLast)
        assertEquals(2, state.score)
        assertEquals(2, state.index)
        assertEquals(s.mistakes, state.mistakes)
        assertEquals(ExerciseType.GAP, state.type)
        assertEquals(3, state.length)
        assertEquals(s.verdict, state.verdict)
        assertEquals(s.question, state.question)
    }

    @Test
    fun tilesAndTypingAnswers() {
        val tiles = session(ExerciseType.BUILD)
        assertTrue(tiles.answerTiles((tiles.question as TilesQuestion).answer).correct)
        val typing = session(ExerciseType.WRITE)
        assertTrue(typing.answerTyped((typing.question as TypingQuestion).accepted.first()).correct)
        val dict = session(ExerciseType.DICTATION, seed = 2)
        assertEquals((dict.question as TypingQuestion).audio, ExerciseSession.promptOf(dict.question))
    }

    @Test(expected = IllegalStateException::class)
    fun cannotSkipUnanswered() {
        session(ExerciseType.GAP).next()
    }

    @Test(expected = IllegalStateException::class)
    fun cannotAnswerTwice() {
        val s = session(ExerciseType.GAP)
        val q = s.question as ChoiceQuestion
        s.answerChoice(q.answer)
        s.answerChoice(q.answer)
    }

    @Test
    fun avoidsRepeatingTheSamePromptWhenPossible() {
        val tiny = content.copy(grammar = content.grammar.take(1).map { it.copy(rules = it.rules.take(1)) })
        val s = ExerciseSession(ExerciseType.NOUN, ExerciseGenerator(tiny, { listOf(Word("hus", "дім", "T", Article.ET)) }, { false }, Random(1)), 3)
        s.answerChoice("et")
        s.next()
        assertEquals("hus", (s.question as ChoiceQuestion).prompt)
        assertEquals(ExerciseSession.DEFAULT_LENGTH, 10)
    }

    @Test
    fun neverAsksTheSameWordTwiceInOneSession() {
        fun q(prompt: String, speak: String) = ChoiceQuestion("Множина", prompt, null, listOf("a", "b"), "a", speak)
        // The 1st and the 3rd question of a session used to be the same; the same word with another prompt counts too.
        val source = ListSource(listOf(q("et menneske → множина", "menneske"), q("et hus → множина", "hus"), q("et menneske → означена", "menneske"), q("en bog → множина", "bog")))
        val s = ExerciseSession(ExerciseType.NOUN, source, 3)
        val asked = (1..3).map {
            val prompt = (s.question as ChoiceQuestion).prompt
            s.answerChoice("a")
            s.next()
            prompt
        }
        assertEquals(listOf("et menneske → множина", "et hus → множина", "en bog → множина"), asked)
        assertTrue(s.isFinished)
    }

    @Test
    fun dictationAsksOnlyForNounsAndVerbsNotLittleWords() {
        val words = listOf(
            Word("nej da", "та ні", "T"), Word("ja", "так", "T"), Word("her", "тут", "T"), Word("hende", "її", "T"), Word("glad", "радий", "T"),
            Word("bog", "книга", "T", Article.EN), Word("hus", "дім", "T", Article.ET), Word("at arbejde", "працювати", "T"), Word("at glæde sig", "радіти", "T"),
        )
        val g = ExerciseGenerator(content.copy(grammar = emptyList()), { words }, { false }, Random(3))
        val asked = (1..30).map { (g.next(ExerciseType.DICTATION) as TypingQuestion).accepted.single() }.toSet()
        assertEquals(setOf("en bog", "et hus", "at arbejde"), asked)
        // With no such word at all, any word is still better than no dictation.
        val tiny = ExerciseGenerator(content.copy(grammar = emptyList()), { listOf(Word("ja", "так", "T")) }, { false }, Random(3))
        assertEquals("ja", (tiny.next(ExerciseType.DICTATION) as TypingQuestion).accepted.single())
    }

    @Test
    fun practiceOfOneRuleUsesOnlyItsOwnSentences() {
        val g = ExerciseGenerator(content, { content.words }, { false }, Random(1))
        val rule = content.grammar[0].rules[0]
        val questions = g.forRule(rule)
        assertTrue(questions.isNotEmpty())
        val own = rule.examples.map { it.danish.replace("*", "").trim() }.toSet()
        assertTrue(questions.all { it.speak in own })
        assertEquals(questions.size, questions.map { it.speak }.toSet().size)
        // A rule of tables only has nothing of its own.
        assertTrue(content.grammar.flatMap { it.rules }.any { g.forRule(it).isEmpty() })
        assertTrue(questions.any { it is ChoiceQuestion } || questions.any { it is TilesQuestion })
        // Each question names its rule, so answers count for the rule's level and weak spots.
        assertTrue(questions.all { it.rule == "Іменники › ${rule.title}" })
    }

    @Test
    fun verbAndNounQuestionsNameTheirRules() {
        val g = ExerciseGenerator(content, { content.words }, { false }, Random(5))
        val verbs = (1..40).map { g.next(ExerciseType.VERB).rule }.toSet()
        assertEquals(setOf("Дієслова › Теперішній час", "Дієслова › Минулий час", "Дієслова › Перфект: har/er + дієприкметник"), verbs)
        val nouns = (1..40).map { g.next(ExerciseType.NOUN).rule }.toSet()
        assertEquals(setOf("Іменники › Рід: en чи et", "Іменники › Множина"), nouns)
        // Writing a word practises no rule.
        assertEquals(null, g.next(ExerciseType.WRITE).rule)
        // Content without those rules: no rule named.
        val bare = ExerciseGenerator(content.copy(grammar = emptyList()), { content.words }, { false }, Random(5))
        assertEquals(setOf(null), (1..10).map { bare.next(ExerciseType.NOUN).rule }.toSet())
    }
}
