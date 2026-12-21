package app.danskly.data

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import app.danskly.core.model.Settings
import app.danskly.core.speech.Speaker
import app.danskly.core.speech.Voice
import app.danskly.core.speech.VoiceSelector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/** Speaks Danish with the phone's text-to-speech engine, using the voice and speed from [settings]. */
class AndroidSpeaker(
    context: Context,
    private val settings: () -> Settings,
    private val engineFactory: (Context, TextToSpeech.OnInitListener) -> TextToSpeech = { c, l -> TextToSpeech(c, l) },
) : Speaker {

    private val appContext: Context = context.applicationContext

    private val voiceList = MutableStateFlow<List<Voice>>(emptyList())
    override val voices: StateFlow<List<Voice>> = voiceList.asStateFlow()

    private val available = MutableStateFlow(true)
    override val isAvailable: StateFlow<Boolean> = available.asStateFlow()

    private var ready = false
    private var constructing = false
    private var pendingStatus: Int? = null
    /** Which engine is current; a late answer from an engine that was replaced is ignored. */
    private var generation = 0
    /** Asked to speak before the engine was ready: said as soon as it is. */
    private var waiting: Pair<String, Boolean>? = null
    private lateinit var engine: TextToSpeech

    init {
        start()
    }

    private fun start() {
        val mine = ++generation
        ready = false
        constructing = true
        engine = engineFactory(appContext) { status -> if (mine == generation) onInit(status) }
        constructing = false
        // Some engines report readiness while still being constructed.
        pendingStatus?.let {
            pendingStatus = null
            onInit(it)
        }
    }

    internal fun onInit(status: Int) {
        if (constructing) {
            pendingStatus = status
            return
        }
        if (status != TextToSpeech.SUCCESS) {
            available.value = false
            return
        }
        ready = true
        available.value = true
        refreshVoices()
        waiting?.let { (text, slow) ->
            waiting = null
            speak(text, slow)
        }
    }

    /**
     * The app comes to the front. The engine may have been started in the background (for the widget or the
     * reminder) and never connected, or lost its voices: then it is started again. Otherwise the voices are
     * read again, so a voice the learner just installed shows up.
     */
    fun wake() {
        if (ready && voiceList.value.isNotEmpty()) refreshVoices() else restart()
    }

    private fun restart() {
        runCatching { engine.shutdown() }
        start()
    }

    /** Re-reads the installed voices, e.g. after the learner downloads a new one. */
    fun refreshVoices() {
        val installed = engine.voices.orEmpty().map { v ->
            Voice(
                name = v.name,
                languageTag = v.locale.toLanguageTag(),
                highQuality = v.quality >= android.speech.tts.Voice.QUALITY_HIGH,
                features = v.features.orEmpty(),
            )
        }
        voiceList.value = VoiceSelector.danishVoices(installed)
    }

    override fun speak(text: String, slow: Boolean) {
        if (!ready) {
            // Not connected (yet): say it once the engine is ready, and start it again if it gave up.
            waiting = text to slow
            if (!available.value) restart()
            return
        }
        val s = settings()
        val chosen = VoiceSelector.choose(voiceList.value, s)
        val native = chosen?.let { c -> engine.voices.orEmpty().firstOrNull { it.name == c.name } }
        if (native != null) engine.voice = native else engine.language = DANISH
        engine.setSpeechRate(VoiceSelector.rate(s, slow))
        val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, s.volume) }
        // Slow: two words at a time with a short pause between, on top of the lower rate.
        // A break (a letter, then its word): a longer silence between the stretches.
        var i = 0
        VoiceSelector.stretches(text).forEachIndexed { s, stretch ->
            if (s > 0) engine.playSilentUtterance(VoiceSelector.BREAK_MS, TextToSpeech.QUEUE_ADD, "danskly-break-$s")
            val parts = VoiceSelector.utterances(stretch).flatMap { if (slow) VoiceSelector.slowParts(it) else listOf(it) }
            parts.forEach { part ->
                engine.speak(part, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, params, "danskly-$i")
                if (slow) engine.playSilentUtterance(VoiceSelector.SLOW_PAUSE_MS, TextToSpeech.QUEUE_ADD, "danskly-pause-$i")
                i++
            }
        }
    }

    override fun stop() {
        engine.stop()
    }

    fun shutdown() {
        engine.shutdown()
    }

    private companion object {
        private val DANISH: Locale = Locale.forLanguageTag("da-DK")
    }
}
