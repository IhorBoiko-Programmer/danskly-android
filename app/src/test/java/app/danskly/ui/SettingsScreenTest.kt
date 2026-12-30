package app.danskly.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import app.danskly.core.navigation.Route
import app.danskly.core.speech.Voice
import app.danskly.core.speech.VoiceSelector
import app.danskly.support.FakeSpeaker
import app.danskly.support.UiTest
import app.danskly.support.testGraph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsScreenTest : UiTest() {

    private val voices = listOf(Voice("Magnus (Enhanced)", "da-DK"), Voice("Sara", "da-DK"), Voice("da-dk-x-abc", "da-DK"))
    private val settings get() = graph.repository.progress.value.settings

    private fun setSlider(tag: String, value: Float) {
        tag(tag).scrollIfPossible().performSemanticsAction(SemanticsActions.SetProgress) { it(value) }
        compose.waitForIdle()
    }

    @Test
    fun theNumberOfNewWordsADayIsChosenHere() {
        launch(Route.Settings)
        clickTag("new-words:15")
        assertEquals(15, graph.repository.progress.value.settings.newWordsPerDay)
        assertEquals(15, graph.repository.newWordsToday().size)
    }

    @Test
    fun voiceRowOpensAListOfVoices() {
        launch(Route.Settings, testGraph(speaker = FakeSpeaker(voices)))
        assertFalse(exists("Жіночий"))
        assertFalse(exists("Чоловічий"))
        assertTrue(exists("Автоматично · чоловічий · якісний"))
        assertFalse(exists("Sara"))
        click("Magnus (Enhanced)")
        assertTrue(exists("▴"))
        assertTrue(exists("Найкращий голос на телефоні"))
        assertTrue(exists("жіночий"))
        assertTrue(exists("голос"))
        click("Sara")
        assertEquals("Sara", settings.voiceName)
        assertEquals(VoiceSelector.SAMPLE, speaker.last)
        assertFalse(exists("Найкращий голос на телефоні"))
        assertTrue(exists("жіночий"))
        click("Sara")
        click("Автоматично")
        assertNull(settings.voiceName)
        assertTrue(exists("Автоматично · чоловічий · якісний"))
    }

    @Test
    fun saysTheProgressIsBackedUpByItself() {
        launch(Route.Settings)
        assertTrue(has("auto-backup"))
    }

    @Test
    fun speedPresetsSlidersAndTest() {
        launch(Route.Settings)
        click("Швидко")
        assertEquals(1.25f, settings.speechRate)
        assertEquals(VoiceSelector.PREVIEW, speaker.last)
        assertTrue(exists("1,25×"))
        setSlider("rate-slider", 0.7f)
        assertEquals(0.7f, settings.speechRate, 0.001f)
        setSlider("volume-slider", 0.5f)
        assertEquals(0.5f, settings.volume, 0.001f)
        assertTrue(exists("50%"))
        click("Перевірити голос")
        assertEquals(VoiceSelector.SAMPLE, speaker.last)
    }

    @Test
    fun noVoicesExplainsHowToInstall() {
        launch(Route.Settings, testGraph(speaker = FakeSpeaker(emptyList())))
        assertTrue(exists("Данських голосів на телефоні не знайдено", substring = true))
    }

    @Test
    fun learningOptionsAndResetWithConfirmation() {
        val g = testGraph()
        g.repository.grade(g.repository.findWord("bog")!!, true)
        launch(Route.Settings, g)
        click("Автоозвучення в картках")
        assertTrue(settings.autoSpeak)
        assertTrue(exists("Увімкнено"))
        click("Очистити збережені приклади")
        click("Скинути прогрес")
        click("Скасувати")
        assertFalse(graph.repository.progress.value.cards.isEmpty())
        click("Скинути прогрес")
        click("Скинути")
        assertTrue(graph.repository.progress.value.cards.isEmpty())
    }

    @Test
    fun deletedWordsCanBeBroughtBack() {
        val g = testGraph()
        launch(Route.Settings, g)
        assertFalse(exists("Повернути видалені слова"))
        g.repository.deleteWord(g.repository.findWord("bog")!!)
        compose.waitForIdle()
        assertTrue(exists("Видалено слів: 1"))
        click("Повернути видалені слова")
        assertTrue(graph.repository.progress.value.removedWords.isEmpty())
        assertFalse(exists("Повернути видалені слова"))
    }

    private val reminders get() = graph.reminders as app.danskly.support.FakeReminderAlarm

    @Test
    fun dailyReminderAsksForNotificationsThenSetsTheTime() {
        launch(Route.Settings)
        activityResults.result = true
        clickTag("row:Щоденне нагадування")
        assertEquals(20 * 60, graph.repository.progress.value.settings.reminderMinutes)
        assertEquals(listOf<Int?>(20 * 60), reminders.scheduled)
        assertEquals(listOf<Any?>(android.Manifest.permission.POST_NOTIFICATIONS), activityResults.inputs)
        assertTrue(exists("Щодня о 20:00"))

        // Any time: the hour up and down, the minutes in fives, also by tapping the small times.
        clickTag("reminder-hour-down")
        assertEquals(21 * 60, graph.repository.progress.value.settings.reminderMinutes)
        clickTag("reminder-hour-up")
        clickTag("reminder-hour-up")
        assertEquals(19 * 60, graph.repository.progress.value.settings.reminderMinutes)
        clickTag("reminder-minute-up")
        assertEquals(19 * 60 + 55, graph.repository.progress.value.settings.reminderMinutes)
        clickTag("reminder-minute-down")
        clickTag("reminder-minute-down")
        assertEquals(19 * 60 + 5, graph.repository.progress.value.settings.reminderMinutes)
        // The small value under the big one moves it on too («10» is also a chip of new words a day, so by place).
        compose.onAllNodesWithText("10").filterToOne(androidx.compose.ui.test.hasClickAction() and !androidx.compose.ui.test.hasTestTag("new-words:10")).performScrollTo().performClick()
        assertTrue(exists("Щодня о 19:10"))
        click("18")
        click("05")
        assertEquals(18 * 60 + 5, graph.repository.progress.value.settings.reminderMinutes)

        clickTag("row:Щоденне нагадування")
        assertEquals(null, graph.repository.progress.value.settings.reminderMinutes)
        assertEquals(null, reminders.scheduled.last())
        assertTrue(exists("Вимкнено"))
    }

    @Test
    fun withoutNotificationPermissionTheLearnerIsTold() {
        launch(Route.Settings)
        activityResults.result = false
        clickTag("row:Щоденне нагадування")
        assertTrue(exists(app.danskly.feature.settings.NO_NOTIFICATIONS))
    }

    @Test
    fun withPermissionAlreadyGrantedNothingIsAsked() {
        org.robolectric.Shadows.shadowOf(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>())
            .grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        launch(Route.Settings)
        clickTag("row:Щоденне нагадування")
        assertTrue(activityResults.inputs.isEmpty())
        assertEquals(listOf<Int?>(20 * 60), reminders.scheduled)
    }

    private val resolver get() = org.robolectric.Shadows.shadowOf(
        androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>().contentResolver,
    )
    private val file = android.net.Uri.parse("content://app.danskly.test/backup.json")

    @Test
    fun progressIsSavedToAFile() {
        val out = java.io.ByteArrayOutputStream()
        resolver.registerOutputStream(file, out)
        launch(Route.Settings)
        graph.repository.grade(graph.repository.findWord("bog")!!, true)
        activityResults.result = file
        clickTag("row:Зберегти прогрес у файл")
        assertTrue(out.toString(Charsets.UTF_8).contains("\"bog\""))
        assertTrue((activityResults.inputs.single() as String).matches(Regex("danskly-\\d{4}-\\d{2}-\\d{2}\\.json")))
        assertTrue(exists(app.danskly.feature.settings.BACKUP_SAVED))
    }

    @Test
    fun progressIsRestoredFromAFile() {
        val saved = testGraph().repository.apply {
            grade(findWord("bog")!!, true)
            updateSettings { it.copy(reminderMinutes = 7 * 60) }
        }.backup()
        resolver.registerInputStream(file, java.io.ByteArrayInputStream(saved.toByteArray()))
        launch(Route.Settings)
        activityResults.result = file
        clickTag("row:Відновити прогрес з файлу")
        assertTrue(exists(app.danskly.feature.settings.BACKUP_RESTORED))
        assertEquals(7 * 60, graph.repository.progress.value.settings.reminderMinutes)
        assertEquals(listOf<Int?>(7 * 60), reminders.scheduled)
        assertTrue(graph.repository.progress.value.cards.containsKey("bog"))
    }

    @Test
    fun aFileThatIsNotABackupChangesNothing() {
        resolver.registerInputStream(file, java.io.ByteArrayInputStream("hello".toByteArray()))
        launch(Route.Settings)
        activityResults.result = file
        clickTag("row:Відновити прогрес з файлу")
        assertTrue(exists(app.danskly.feature.settings.NOT_A_BACKUP))
    }

    @Test
    fun brokenFilesAreReported() {
        val broken = object : java.io.InputStream() {
            override fun read(): Int = throw java.io.IOException("broken")
        }
        resolver.registerInputStream(file, broken)
        launch(Route.Settings)
        activityResults.result = file
        clickTag("row:Відновити прогрес з файлу")
        assertTrue(exists(app.danskly.feature.settings.BACKUP_FAILED))

        val full = object : java.io.OutputStream() {
            override fun write(b: Int) = throw java.io.IOException("disk full")
        }
        resolver.registerOutputStream(file, full)
        clickTag("row:Зберегти прогрес у файл")
        assertTrue(exists(app.danskly.feature.settings.BACKUP_FAILED))
    }

    @Test
    fun cancellingTheFilePickerChangesNothing() {
        launch(Route.Settings)
        activityResults.result = null
        clickTag("row:Зберегти прогрес у файл")
        clickTag("row:Відновити прогрес з файлу")
        assertFalse(hasTagged("backup-note"))
    }

    private fun hasTagged(tag: String) =
        compose.onAllNodes(androidx.compose.ui.test.hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
}
