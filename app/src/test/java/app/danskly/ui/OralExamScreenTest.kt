package app.danskly.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.result.ActivityResult
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.performTextInput
import app.danskly.core.ai.AiErrorKind
import app.danskly.core.exam.ExamLevel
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

class OralExamScreenTest : UiTest() {


    private fun heard(text: String) {
        activityResults.answer = { ActivityResult(Activity.RESULT_OK, Intent().putStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS, arrayListOf(text))) }
    }

    private fun say(text: String) {
        tag("oral-answer").performTextInput(text)
        click("Відповісти")
    }

    @Test
    fun theExamIsUnderExercisesNotOnTheHomeScreen() {
        launch()
        assertTrue(!exists("Іспит PD3"))
        clickTag("tab:Завдання")
        assertEquals(Route.Exercises, graph.navigator.current)
        click("Іспит PD3")
        assertEquals(Route.Exam(ExamLevel.PD3), graph.navigator.current)
        assertTrue(exists("📖 Читання 1 · 25 хв"))
        click("Усна частина з ШІ")
        assertEquals(Route.Oral(ExamLevel.PD3), graph.navigator.current)
        assertTrue(exists("Sundhed og motion"))
        assertTrue(exists("Transport"))
    }

    @Test
    fun aPresentationWithFollowUpQuestionsEndsWithFeedback() {
        launch(Route.Oral(ExamLevel.PD3))
        click("Sundhed og motion")
        val topic = graph.repository.content.oralTopics.first()
        assertTrue(exists("Velkommen. Du skal fortælle om dit emne: ${topic.title}. Du har cirka to minutter. Værsgo."))
        assertTrue(speaker.last!!.startsWith("Velkommen."))
        text("Відповісти").assertIsNotEnabled()

        // The first part by voice, in two goes, then a correction by hand.
        heard("Jeg cykler hver dag")
        click("🎤 Говорити")
        heard("og jeg spiser sundt")
        click("🎤 Говорити")
        tag("oral-answer").assertTextContains("Jeg cykler hver dag og jeg spiser sundt", substring = true)
        click("Відповісти")
        val prompt = ai.requests.last().single().content
        assertTrue(prompt.contains(topic.title))
        assertTrue(prompt.endsWith("Кандидат: Jeg cykler hver dag og jeg spiser sundt"))
        assertTrue(exists("Hej! Jeg er din dansklærer."))
        assertEquals("Hej! Jeg er din dansklærer.", speaker.last)

        repeat(3) { say("Svar nummer $it.") }
        assertTrue(exists(OralExam.CLOSING))
        assertTrue(has("oral-feedback"))
        assertTrue(ai.requests.last().single().content.contains("12, 10, 7, 4, 02, 00, −3"))
        assertTrue(exists("Відгук екзаменатора"))
        assertTrue(has("report"))
        assertEquals(1, graph.repository.progress.value.history.values.sum())

        click("Ще раз")
        assertTrue(exists("Velkommen. Du skal fortælle om dit emne: ${topic.title}. Du har cirka to minutter. Værsgo."))
        assertTrue(!exists(OralExam.CLOSING))
        text("Відповісти").assertIsNotEnabled()
    }

    @Test
    fun aPictureTalkShowsBothPictures() {
        launch(Route.Oral(ExamLevel.PD3))
        val talk = graph.repository.content.pictureTalks.first()
        click(talk.title)
        assertTrue(has("picture:0") && has("picture:1"))
        // A scene in Ukrainian while talking — the Danish is the learner's job — and the Danish sample after.
        talk.pictures.forEach { assertTrue(exists(it.ukrainian)); assertFalse(exists(it.danish)) }
        assertFalse(has("peek:0"))
        repeat(5) { say("Svar $it.") }
        assertTrue(exists(OralExam.CLOSING))
        talk.pictures.forEach { assertTrue(exists(it.danish)) }
        click("Інша тема")
        assertTrue(exists("Sundhed og motion"))
    }

    @Test
    fun theExaminerThinksWithDots() {
        val slow = FakeAiClient.smart().apply { gate = CompletableDeferred() }
        launch(Route.Oral(ExamLevel.PD3), testGraph(ai = slow))
        click("Sundhed og motion")
        say("Jeg går ture.")
        assertTrue(has("typing"))
        slow.gate!!.complete(Unit)
        compose.waitForIdle()
        assertTrue(!has("typing"))
    }

    @Test
    fun theFeedbackIsAwaitedWithAThinkingNote() {
        launch(Route.Oral(ExamLevel.PD3))
        click("Sundhed og motion")
        repeat(3) { say("Svar $it.") }
        ai.gate = CompletableDeferred()
        say("Det sidste svar.")
        assertTrue(exists("Оцінюю відповіді"))
        ai.gate!!.complete(Unit)
        compose.waitForIdle()
        assertTrue(exists("Відгук екзаменатора"))
        assertTrue(!exists("Оцінюю відповіді"))
    }

    @Test
    fun aiErrorsCanBeRetriedForQuestionsAndForTheFeedback() {
        val fake = FakeAiClient(error = AiErrorKind.UNAVAILABLE)
        launch(Route.Oral(ExamLevel.PD3), testGraph(ai = fake))
        click("Sundhed og motion")
        say("Jeg går ture.")
        assertTrue(exists(AiErrorKind.UNAVAILABLE.message))
        fake.error = null
        fake.reply = { "Hvor ofte?" }
        click("Спробувати ще раз")
        assertTrue(exists("Hvor ofte?"))
        say("To gange.")
        say("Ja.")
        fake.error = AiErrorKind.UNAVAILABLE
        say("Nej.")
        assertTrue(exists(OralExam.CLOSING))
        assertTrue(exists(AiErrorKind.UNAVAILABLE.message))
        fake.error = null
        fake.reply = { "1) Добре." }
        click("Спробувати ще раз")
        assertTrue(exists("1) Добре."))
    }

    @Test
    fun withoutARecognizerOrAServer() {
        launch(Route.Oral(ExamLevel.PD3), testGraph(serverUrl = ""))
        assertTrue(exists("Щоб скласти усну частину з ШІ, вкажи сервер ШІ в Налаштуваннях."))
        click("Sundhed og motion")
        assertEquals(Route.Oral(ExamLevel.PD3), graph.navigator.current)
        assertTrue(!exists("Відповісти"))
    }

    @Test
    fun aPhoneWithoutSpeechRecognition() {
        launch(Route.Oral(ExamLevel.PD3))
        click("Sundhed og motion")
        activityResults.noApp = true
        click("🎤 Говорити")
        assertTrue(exists(NO_RECOGNIZER))
    }

    @Test
    fun theMicListensUntilThePhoneAnswers() {
        launch(Route.Oral(ExamLevel.PD3))
        click("Sundhed og motion")
        heard("Hej")
        activityResults.hold = true
        click("🎤 Говорити")
        assertTrue(has("listening"))
        activityResults.finish()
        compose.waitForIdle()
        assertTrue(!has("listening"))
        // A cancelled recognizer adds nothing.
        activityResults.hold = false
        activityResults.answer = { ActivityResult(Activity.RESULT_CANCELED, null) }
        click("🎤 Говорити")
        text("Відповісти").assertIsEnabled()
    }

    @Test
    fun pd2HasPersonalTopicsOnePictureAndAPairTalk() {
        launch(Route.Oral(ExamLevel.PD2))
        assertTrue(exists("Усна частина · PD2"))
        assertTrue(exists("Частина 2 · Розмова за картинкою"))
        assertTrue(exists("Частина 3 · Розмова в парі"))
        click("Min første tid i Danmark")
        assertTrue(exists("Velkommen. Du skal fortælle om dit emne: Min første tid i Danmark. Du har cirka halvandet minut. Værsgo."))
        say("Jeg kom til Danmark i 2022.")
        assertTrue(ai.requests.last().single().content.contains("Prøve i Dansk 2 (рівень A2–B1)"))
    }

    @Test
    fun pd2ShowsOnePicture() {
        launch(Route.Oral(ExamLevel.PD2))
        val talk = graph.repository.content.pictureTalks.first()
        click(talk.title)
        assertTrue(has("picture:0"))
        assertTrue(!has("picture:1"))
        assertTrue(exists("Частина 2 · Розмова за картинкою · відповідь 1 з 5"))
    }

    @Test
    fun aPairTalkWithTheAiAsTheOtherCandidate() {
        val slow = FakeAiClient.smart().apply { gate = CompletableDeferred() }
        launch(Route.Oral(ExamLevel.PD2), testGraph(ai = slow))
        val task = graph.repository.content.pairTasks.first()
        click(task.title)
        assertTrue(exists("${task.situation.danish} Du starter."))
        say("Skal vi holde festen på fredag?")
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("Партнер думає"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        slow.gate!!.complete(Unit)
        compose.waitForIdle()
        assertTrue(slow.requests.last().single().content.contains("другий кандидат"))
    }
}
