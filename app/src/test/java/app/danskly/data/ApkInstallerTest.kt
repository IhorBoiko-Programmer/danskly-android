package app.danskly.data

import android.app.Application
import android.content.Intent
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import app.danskly.core.content.AppRelease
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
class ApkInstallerTest {

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val server = MockWebServer()
    private val installer = ApkInstaller(app, OkHttpClient())
    private val progress = mutableListOf<Float>()

    @Before
    fun setUp() {
        server.start()
        shadowOf(app.packageManager).setCanRequestPackageInstalls(true)
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun release() = AppRelease(30, "1.2.0", server.url("/Danskly.apk").toString())

    @Test
    fun downloadsTheUpdateAndOpensTheSystemInstaller() = runBlocking {
        val bytes = ByteArray(200_000) { (it % 251).toByte() }
        server.enqueue(MockResponse.Builder().body(Buffer().write(bytes)).build())
        installer.install(release()) { progress += it }

        val saved = File(app.cacheDir, "updates/Danskly.apk")
        assertTrue(saved.readBytes().contentEquals(bytes))
        assertEquals(1f, progress.last())
        assertTrue(progress.size > 2)
        val intent = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("application/vnd.android.package-archive", intent.type)
        assertEquals("content", intent.data!!.scheme)
        assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }

    @Test
    fun firstTimeAsksToAllowInstallsFromDanskly() = runBlocking {
        shadowOf(app.packageManager).setCanRequestPackageInstalls(false)
        installer.install(release()) { progress += it }
        val intent = shadowOf(app).nextStartedActivity
        assertEquals(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, intent.action)
        assertEquals("package:${app.packageName}", intent.dataString)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun failedDownloadThrows() = runBlocking {
        server.enqueue(MockResponse.Builder().code(404).build())
        try {
            installer.install(release()) { progress += it }
            fail("expected an IOException")
        } catch (e: IOException) {
            assertEquals("HTTP 404", e.message)
        }
    }
}
