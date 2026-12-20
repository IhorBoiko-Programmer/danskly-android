package app.danskly.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.result.ActivityResult
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.performTextInput
import app.danskly.AppGraph
import app.danskly.core.ai.AiErrorKind
import app.danskly.core.exam.OralExam
import app.danskly.core.navigation.Route
import app.danskly.feature.speaking.NO_RECOGNIZER
import app.danskly.support.FakeAiClient
import app.danskly.support.UiTest
import app.danskly.support.testGraph
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The conversation topics in reading: key words, pictures, sample answers, checking an answer and the AI examiner. */
class TopicTalkTest : UiTest() {

    private val texts = testGraph().repository.content.reading
    private val index = texts.indexOfFirst { it.title == "Молодь і алкоголь" }
    private val topic = texts[index]

    private fun openTalk(g: AppGraph = testGraph()) {
        launch(Route.TopicSpeak(index), g)
    }

    @Test
    fun eachKeyWordGoesIntoItsOwnTopic() {
        launch(Route.Reading(index))
        val repo = graph.repository
        val (known, fresh) = topic.words.withIndex().partition { repo.dictionaryWord(it.value) != null }
        // "at fejre" is a word of the dictionary already.
        assertTrue(known.any { it.value.danish == "at fejre" })
        known.forEach { tag("word-added:${it.index}").assertTextEquals("✓ Уже є в словнику") }
        val (i, first) = fresh.first()
        tag("add-word:$i").assertTextEquals("+ ${first.topic}")
        clickTag("add-word:$i")
        tag("word-added:$i").assertTextEquals("✓ У темі «${first.topic}»")
        assertTrue(repo.wordsIn(first.topic).any { it.isCustom })
        // The rest at once, each into its own topic.
        clickTag("add-topic-words")
        assertFalse(has("add-topic-words"))
        fresh.forEach { (n, w) -> tag("word-added:$n").assertTextEquals("✓ У темі «${w.topic}»") }
        assertEquals(fresh.map { it.value.topic }.toSet(), repo.progress.value.customWords.map { it.topic }.toSet())
        assertTrue(fresh.map { it.value.topic }.toSet().size > 1)
    }

    @Test
    fun wordsAlreadyLearnedNeedNoButton() {
        val g = testGraph()
        g.repository.addTopicWords(topic.words)
        launch(Route.Reading(index), g)
        assertFalse(has("add-topic-words"))
        assertFalse(has("add-word:0"))
    }

    @Test
    fun thePicturesAreAnExerciseOfTheirOwn() {
        openTalk()
        // Not inside the text's page: a way to their own screen.
        assertFalse(has("describe"))
        click("Опиши картинки")
        assertEquals(Route.TopicPictures(index), graph.navigator.current)
        assertTrue(exists("${topic.icon} ${topic.title}"))
        // The scene is in Ukrainian; how to say it in Danish is a sample behind a tap.
        topic.pictures.forEach { assertTrue(exists(it.ukrainian)); assertFalse(exists(it.danish)) }
        clickTag("peek:0")
        tag("picture-da:0").assertExists()
        assertTrue(exists(topic.pictures[0].danish))
        assertFalse(exists(topic.pictures[1].danish))
        assertTrue(exists("Сховати ▴"))
        clickTag("peek:0")
        assertFalse(has("picture-da:0"))
        assertTrue(exists("På billedet kan jeg se …"))
        assertTrue(exists("На картинці я бачу …"))
        tag("describe").assertExists()
    }

    @Test
    fun everyQuestionHasASampleAnswer() {
        openTalk()
        assertFalse(has("sample-answer:0"))
        clickTag("sample:0")
        tag("sample-answer:0").assertExists()
        assertTrue(exists(topic.talk[0].answer.danish))
        assertTrue(exists(topic.talk[0].answer.ukrainian))
        assertTrue(exists("💡 Приклад відповіді ▴"))
        clickTag("sample:0")
        assertFalse(has("sample-answer:0"))
    }

    @Test
    fun aSpokenAnswerIsCheckedByTheAi() {
        openTalk()
        clickTag("mine:1")
        activityResults.answer = { ActivityResult(Activity.RESULT_OK, Intent().putStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS, arrayListOf("Jeg synes"))) }
        activityResults.hold = true
        clickTag("speak-answer:1")
        assertTrue(exists("Слухаю… говори данською"))
        activityResults.hold = false
        activityResults.finish()
        compose.waitForIdle()
        assertFalse(exists("Слухаю… говори данською"))
        activityResults.answer = { ActivityResult(Activity.RESULT_OK, Intent().putStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS, arrayListOf("det er godt"))) }
        clickTag("speak-answer:1")
        tag("my-answer:1").assertTextContains("Jeg synes det er godt", substring = true)
        val before = graph.repository.progress.value.history.values.sum()
        clickTag("check-answer:1")
        val prompt = ai.requests.last().single().content
        assertTrue(prompt.contains("Питання: ${topic.talk[1].danish}"))
        assertTrue(prompt.endsWith("Відповідь студента: Jeg synes det er godt"))
        tag("answer-feedback:1").assertExists()
        assertEquals(before + 1, graph.repository.progress.value.history.values.sum())
        clickTag("mine:1")
        assertFalse(has("my-answer:1"))
    }

    @Test
    fun checkingShowsThatTheAiIsThinkingAndItsErrors() {
        val fake = FakeAiClient.smart().apply { gate = CompletableDeferred() }
        openTalk(testGraph(ai = fake))
        clickTag("mine:0")
        tag("my-answer:0").performTextInput("Jeg er enig")
        val before = graph.repository.progress.value.history.values.sum()
        clickTag("check-answer:0")
        assertTrue(exists("Перевіряю відповідь"))
        fake.gate!!.complete(Unit)
        compose.waitForIdle()
        tag("answer-feedback:0").assertExists()

        fake.error = AiErrorKind.UNAVAILABLE
        clickTag("check-answer:0")
        tag("answer-error:0").assertExists()
        assertEquals(before + 1, graph.repository.progress.value.history.values.sum())
    }

    @Test
    fun withoutSpeechRecognitionTheLearnerTypes() {
        openTalk()
        clickTag("mine:0")
        activityResults.noApp = true
        clickTag("speak-answer:0")
        assertTrue(exists(NO_RECOGNIZER))
    }

    @Test
    fun withoutAnAiServerTheTalkExplainsWhatToSetUp() {
        openTalk(testGraph(serverUrl = ""))
        clickTag("mine:0")
        assertTrue(exists("Щоб говорити з ШІ й перевіряти відповіді, вкажи сервер ШІ в Налаштуваннях."))
        assertFalse(has("my-answer:0"))
        clickTag("talk-with-ai")
        assertEquals(Route.TopicTalk(index), graph.navigator.current)
        assertTrue(exists("Щоб говорити з ШІ й перевіряти відповіді, вкажи сервер ШІ в Налаштуваннях."))
    }

    @Test
    fun theAiExaminerTalksAboutThePicturesThenTheQuestions() {
        openTalk()
        clickTag("talk-with-ai")
        assertEquals(Route.TopicTalk(index), graph.navigator.current)
        assertTrue(exists("Nu skal vi tale om emnet unge og alkohol. Se på billederne, og fortæl, hvad du ser."))
        topic.pictures.forEach { assertTrue(exists(it.ukrainian)); assertFalse(exists(it.danish)) }
        repeat(6) {
            tag("oral-answer").performTextInput("Svar nummer $it.")
            click("Відповісти")
        }
        topic.pictures.forEach { assertTrue(exists(it.danish)) }
        assertTrue(exists(OralExam.CLOSING))
        assertTrue(ai.requests.last().single().content.contains("Розмова на тему"))
        assertTrue(exists("Відгук екзаменатора"))
        click("До теми")
        assertEquals(Route.TopicSpeak(index), graph.navigator.current)
    }

    @Test
    fun thePicturesAreDescribedAndCheckedByTheAi() {
        launch(Route.TopicPictures(index))
        tag("describe").assertExists()
        tag("my-answer:pictures").performTextInput("Jeg kan se en fest og en lastbil.")
        clickTag("check-answer:pictures")
        val prompt = ai.requests.last().single().content
        assertTrue(prompt.contains("Питання: Se på billederne, og fortæl, hvad du ser. Billede 1: ${topic.pictures[0].danish} Billede 2: ${topic.pictures[1].danish}"))
        assertTrue(prompt.endsWith("Відповідь студента: Jeg kan se en fest og en lastbil."))
        tag("answer-feedback:pictures").assertExists()
    }
}
