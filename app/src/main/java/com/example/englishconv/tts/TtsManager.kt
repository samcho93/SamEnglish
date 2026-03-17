package com.example.englishconv.tts

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

class TtsManager(context: Context) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech = TextToSpeech(context, this)
    private var isReady = false
    private var pendingOnDone: (() -> Unit)? = null

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                pendingOnDone?.invoke()
                pendingOnDone = null
            }
            @Deprecated("Deprecated in API")
            override fun onError(utteranceId: String?) {
                pendingOnDone?.invoke()
                pendingOnDone = null
            }
        })
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts.language = Locale.US
            tts.setSpeechRate(0.85f)
            tts.setPitch(1.05f)
            isReady = true
        }
    }

    fun speak(text: String, onDone: () -> Unit = {}) {
        if (!isReady) {
            onDone()
            return
        }
        pendingOnDone = onDone
        val params = Bundle()
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, "utt_${System.currentTimeMillis()}")
    }

    fun stop() {
        tts.stop()
        pendingOnDone = null
    }

    fun shutdown() {
        stop()
        tts.shutdown()
    }
}
