package app.danskly.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import app.danskly.core.content.AppInstaller
import app.danskly.core.content.AppRelease
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException

/**
 * Updates APKs shared outside Google Play: downloads the new build into the cache and opens the
 * system "update this app?" dialog. The first time, Android asks to allow installs from Danskly;
 * the learner allows it once in the settings screen we open, then taps "Оновити" again.
 */
class ApkInstaller(
    private val context: Context,
    private val http: OkHttpClient,
) : AppInstaller {

    override suspend fun install(release: AppRelease, progress: (Float) -> Unit) {
        if (!context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            return
        }
        val apk = download(release.url, progress)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, APK_TYPE)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    private suspend fun download(url: String, progress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val target = File(dir, "Danskly.apk")
        val partial = File(dir, "Danskly.apk.part")
        http.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = response.body
            val total = body.contentLength().takeIf { it > 0 }
            body.byteStream().use { input ->
                partial.outputStream().use { output ->
                    val buffer = ByteArray(BUFFER)
                    var done = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        if (total != null) progress((done.toFloat() / total).coerceAtMost(1f))
                    }
                }
            }
        }
        target.delete()
        if (!partial.renameTo(target)) throw IOException("Could not save the update")
        progress(1f)
        target
    }

    private companion object {
        const val APK_TYPE = "application/vnd.android.package-archive"
        const val BUFFER = 64 * 1024
    }
}
