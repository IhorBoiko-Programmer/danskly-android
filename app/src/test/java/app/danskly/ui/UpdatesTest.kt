package app.danskly.ui

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import app.danskly.AppGraph
import app.danskly.core.TestContent
import app.danskly.core.content.AppInstaller
import app.danskly.core.content.AppVersion
import app.danskly.core.content.ContentUpdate
import app.danskly.core.content.ContentUpdater
import app.danskly.core.content.MemoryContentCache
import app.danskly.core.content.UpdateChecker
import app.danskly.core.navigation.Route
import app.danskly.support.UiTest
import app.danskly.support.testGraph
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The app checks the server once per start: new content for the next start, a newer app if there is one. */
class UpdatesTest : UiTest() {

    private val apk = "https://github.com/IhorBoiko-Programmer/danskly-android/releases/latest/download/Danskly.apk"

    private fun graphWithServer(
        newestApp: Int,
        offerAppUpdates: Boolean = true,
        contentVersion: String? = null,
        installer: AppInstaller? = null,
    ): AppGraph {
        val manifest = """{"version":"2026-11-28","schema":1,"app":{"versionCode":$newestApp,"versionName":"1.2.0","url":"$apk"}}"""
        val fetch: suspend (String) -> String = { name -> if (name == ContentUpdater.MANIFEST) manifest else TestContent.read(name) }
        val checker = UpdateChecker(ContentUpdater(fetch, MemoryContentCache()), AppVersion(5, "1.1.0"), contentVersion, offerAppUpdates)
        val g = testGraph()
        return AppGraph(g.repository, g.speaker, g.ai, g.builtInServerUrl, g.navigator, g.random, checker, installer)
    }

    @Test
    fun newerAppIsOfferedOnHome() {
        launch(g = graphWithServer(newestApp = 6))
        assertTrue(exists("🎉 Доступна нова версія 1.2.0 (збірка 6)"))
        click("Оновити")
        assertEquals(listOf(apk), openedLinks)
        click("Пізніше")
        assertFalse(exists("🎉 Доступна нова версія 1.2.0 (збірка 6)"))
    }

    @Test
    fun updateDownloadsInsideTheAppWithProgress() {
        val gate = CompletableDeferred<Unit>()
        val installed = mutableListOf<String>()
        val installer = AppInstaller { release, progress ->
            installed += release.url
            progress(0.42f)
            gate.await()
        }
        launch(g = graphWithServer(newestApp = 6, installer = installer))
        click("Оновити")
        assertEquals(listOf(apk), installed)
        tag("update-status").assertTextEquals("Завантажую… 42%")
        text("Оновити").assertIsNotEnabled()
        gate.complete(Unit)
        compose.waitForIdle()
        tag("update-status").assertTextEquals("Оновлення встановиться поверх цієї версії. Прогрес збережеться.")
        assertTrue(openedLinks.isEmpty())
    }

    @Test
    fun failedDownloadOffersTheBrowser() {
        launch(g = graphWithServer(newestApp = 6, installer = AppInstaller { _, _ -> throw IOException("offline") }))
        click("Оновити")
        assertTrue(exists("Не вдалося завантажити", substring = true))
        click("У браузері")
        assertEquals(listOf(apk), openedLinks)
    }

    @Test
    fun noBannerWhenUpToDateOrInstalledFromPlay() {
        launch(g = graphWithServer(newestApp = 5))
        assertFalse(exists("Оновити"))
    }

    @Test
    fun playBuildsLeaveUpdatesToPlay() {
        launch(g = graphWithServer(newestApp = 9, offerAppUpdates = false))
        assertFalse(exists("Оновити"))
    }

    @Test
    fun contentIsDownloadedOnStart() {
        val g = graphWithServer(newestApp = 5)
        launch(g = g)
        assertTrue(g.updates.lastResult is ContentUpdate.Updated)
    }

    @Test
    fun settingsShowVersions() {
        launch(Route.Settings, graphWithServer(newestApp = 5, contentVersion = "2026-11-27"))
        assertTrue(exists("1.1.0"))
        assertTrue(exists("оновлено · 2026-11-27"))
    }

    @Test
    fun settingsShowBundledContent() {
        launch(Route.Settings)
        assertTrue(exists("вбудовані"))
        assertFalse(exists("Нові слова, правила й тексти завантажуються автоматично", substring = true))
    }
}
