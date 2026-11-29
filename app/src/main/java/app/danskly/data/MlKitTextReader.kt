package app.danskly.data

import android.content.Context
import android.net.Uri
import app.danskly.core.photo.TextReader
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reads text from a photo on the phone itself with Google's ML Kit (Latin script covers æ, ø and å).
 * Nothing is uploaded, and the recognition model is built into the app, so it works at once, offline,
 * without waiting for Google Play services to download it.
 */
class MlKitTextReader(private val context: Context) : TextReader {

    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    override suspend fun read(image: String): String = withContext(Dispatchers.IO) {
        Tasks.await(recognizer.process(InputImage.fromFilePath(context, Uri.parse(image)))).text
    }
}
