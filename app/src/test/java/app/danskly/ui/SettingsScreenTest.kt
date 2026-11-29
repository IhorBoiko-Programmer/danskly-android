package app.danskly.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import app.danskly.core.ai.AiErrorKind
import app.danskly.core.ai.ServerHealth
import app.danskly.core.navigation.Route
import app.danskly.core.speech.Voice
import app.danskly.core.speech.VoiceSelector
import app.danskly.support.FakeAiClient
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
    fun speedPresetsSlidersAndTest() {
        launch(Route.Settings)
        click("Швидко")
        assertEquals(1.25f, settings.speechRate)
        assertEquals(VoiceSelector.PREVIEW, speaker.last)
        assertTrue(exists("1.25×"))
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
    fun aiSettingsAndConnectionCheck() {
        launch(Route.Settings)
        tag("server-url").performTextInput("https://my.server")
        tag("access-code").performTextInput("kode")
        assertEquals("https://my.server", settings.serverUrl)
        assertEquals("kode", settings.accessCode)
        click("Перевірити з’єднання")
        assertTrue(exists("✓ Працює. Ключів: 2. Модель deepseek-v4.1-flash", substring = true))
    }

    @Test
    fun connectionCheckReportsMissingKeysAndErrors() {
        val fake = FakeAiClient(health = ServerHealth(0, emptyList(), false))
        launch(Route.Settings, testGraph(ai = fake))
        click("Перевірити з’єднання")
        assertTrue(exists("ключі ще не додані", substring = true))
        fake.error = AiErrorKind.NETWORK
        click("Перевірити з’єднання")
        assertTrue(exists("✗ ${AiErrorKind.NETWORK.message}"))
        fake.error = null
        fake.health = ServerHealth(1, listOf("m"), false)
        fake.model = null
        click("Перевірити з’єднання")
        assertTrue(exists("Модель ? відповіла", substring = true))
    }

    @Test
    fun learningOptionsAndResetWithConfirmation() {
        val g = testGraph()
        g.repository.grade(g.repository.findWord("bog")!!, true)
        launch(Route.Settings, g)
        click("Автоозвучення в картках")
        assertTrue(settings.autoSpeak)
        assertTrue(exists("Увімкнено"))
        click("Очистити збережені приклади ШІ")
        click("Скинути прогрес")
        click("Скасувати")
        assertFalse(graph.repository.progress.value.cards.isEmpty())
        click("Скинути прогрес")
        click("Скинути")
        assertTrue(graph.repository.progress.value.cards.isEmpty())
    }

    @Test
    fun placeholderUsesBuiltInServer() {
        launch(Route.Settings, testGraph(serverUrl = ""))
        clickTag("server-url") // Material 3 shows the placeholder once the field is focused
        assertTrue(exists("https://danskly.….workers.dev"))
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

        clickTag("reminder:07:00")
        assertEquals(7 * 60, graph.repository.progress.value.settings.reminderMinutes)
        assertTrue(exists("Щодня о 07:00"))

        clickTag("row:Щоденне нагадування")
        assertEquals(null, graph.repository.progress.value.settings.reminderMinutes)
        assertEquals(listOf<Int?>(20 * 60, 7 * 60, null), reminders.scheduled)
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
