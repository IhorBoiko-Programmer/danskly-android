package app.danskly.support

import android.content.ActivityNotFoundException
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.contract.ActivityResultContract
import androidx.core.app.ActivityOptionsCompat

/**
 * Stands in for the camera and the photo picker: every launch is answered at once with [result]
 * (true/false for the camera, a Uri or null for the gallery), or fails when [noApp] is set.
 */
class FakeActivityResults : ActivityResultRegistry() {
    var result: Any? = null
    /** When set, answers each launch from its input instead of [result]. */
    var answer: ((Any?) -> Any?)? = null
    var noApp = false
    val inputs = mutableListOf<Any?>()

    override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
        if (noApp) throw ActivityNotFoundException()
        inputs += input
        dispatchResult(requestCode, answer?.invoke(input) ?: result)
    }
}
