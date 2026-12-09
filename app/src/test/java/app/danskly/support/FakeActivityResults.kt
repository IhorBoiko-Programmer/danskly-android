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
    /** When true, launches wait for [finish] instead of being answered at once, like an app that is still open. */
    var hold = false
    /** When true, every launch comes back cancelled, as if the learner closed the camera or said no. */
    var cancel = false
    val inputs = mutableListOf<Any?>()
    private var waiting: (() -> Unit)? = null

    override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
        if (noApp) throw ActivityNotFoundException()
        inputs += input
        val reply: () -> Unit = {
            if (cancel) dispatchResult(requestCode, contract.parseResult(android.app.Activity.RESULT_CANCELED, null))
            else dispatchResult(requestCode, answer?.invoke(input) ?: result)
        }
        if (hold) waiting = reply else reply()
    }

    /** Answers the launch that [hold] kept waiting. */
    fun finish() {
        waiting?.invoke()
        waiting = null
    }
}
