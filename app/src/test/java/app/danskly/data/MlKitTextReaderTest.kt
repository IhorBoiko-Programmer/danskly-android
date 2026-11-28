package app.danskly.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The recognizer itself needs a real phone; on the JVM we check that a photo that cannot be opened fails cleanly. */
@RunWith(RobolectricTestRunner::class)
class MlKitTextReaderTest {

    private val app: Application = ApplicationProvider.getApplicationContext()

    @Test
    fun missingPhotoFailsInsteadOfHanging() {
        val reader = MlKitTextReader(app)
        val error = runCatching { runBlocking { reader.read("content://app.danskly.missing/photo.jpg") } }.exceptionOrNull()
        assertNotNull(error)
    }
}
