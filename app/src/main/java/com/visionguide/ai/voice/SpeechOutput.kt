package com.visionguide.ai.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class SpeechOutput(context: Context) : TextToSpeech.OnInitListener {
    private var engine: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var ready = false
    private var pendingText: String? = null
    private var languageTag: String = "en-IN"

    override fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
        if (ready) {
            applyLanguage()
            pendingText?.let {
                pendingText = null
                speak(it)
            }
        }
    }

    fun setLanguage(tag: String) {
        languageTag = tag
        if (ready) applyLanguage()
    }

    private fun applyLanguage() {
        val result = engine?.setLanguage(Locale.forLanguageTag(languageTag))
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine?.setLanguage(Locale.US)
        }
        engine?.setSpeechRate(0.95f)
    }

    fun speak(text: String, interrupt: Boolean = true) {
        if (!ready) {
            pendingText = text
            return
        }
        engine?.speak(
            text,
            if (interrupt) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD,
            null,
            "visionguide-${System.currentTimeMillis()}"
        )
    }

    fun stop() {
        engine?.stop()
        pendingText = null
    }

    fun close() {
        engine?.stop()
        engine?.shutdown()
        engine = null
    }
}
