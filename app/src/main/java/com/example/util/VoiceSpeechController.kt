package com.example.util

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import java.util.Locale

class VoiceSpeechController(
  private val context: Context,
  private val onPartialOrFinalText: (text: String, isFinal: Boolean) -> Unit,
  private val onListeningChanged: (Boolean) -> Unit,
  private val onError: (String) -> Unit,
) {
  private var speechRecognizer: SpeechRecognizer? = null
  private var textToSpeech: TextToSpeech? = null
  private var ttsReady = false

  init {
    textToSpeech =
      TextToSpeech(context.applicationContext) { status ->
        if (status == TextToSpeech.SUCCESS) {
          val iraqLocale = Locale("ar", "IQ")
          val res = textToSpeech?.setLanguage(iraqLocale)
          if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            textToSpeech?.setLanguage(Locale("ar"))
          }
          ttsReady = true
        }
      }
  }

  fun startListening() {
    if (!SpeechRecognizer.isRecognitionAvailable(context)) {
      onError("خدمة التعرف على الصوت غير متوفرة على هذا الجهاز. يمكنك كتابة الأمر بالأسفل.")
      return
    }
    stopListening()

    val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
    speechRecognizer = recognizer
    recognizer.setRecognitionListener(
      object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
          onListeningChanged(true)
        }

        override fun onBeginningOfSpeech() {}

        override fun onRmsChanged(rmsdB: Float) {}

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
          onListeningChanged(false)
        }

        override fun onError(error: Int) {
          onListeningChanged(false)
          val msg =
            when (error) {
              SpeechRecognizer.ERROR_AUDIO -> "مشكلة في تسجيل الصوت."
              SpeechRecognizer.ERROR_NO_MATCH -> "لم أفهم الكلام، حاول مرة ثانية أو اكتب الأمر."
              SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "لم يتم سماع أي صوت."
              SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "يرجى منح صلاحية المايكروفون."
              else -> "تعذر التعرف على الصوت، يمكنك كتابة الأمر مباشرة."
            }
          onError(msg)
        }

        override fun onResults(results: Bundle?) {
          onListeningChanged(false)
          val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
          val best = matches?.firstOrNull().orEmpty()
          if (best.isNotBlank()) {
            onPartialOrFinalText(best, true)
          }
        }

        override fun onPartialResults(partialResults: Bundle?) {
          val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
          val best = matches?.firstOrNull().orEmpty()
          if (best.isNotBlank()) {
            onPartialOrFinalText(best, false)
          }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
      }
    )

    val intent =
      Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-IQ")
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
      }
    recognizer.startListening(intent)
  }

  fun stopListening() {
    speechRecognizer?.stopListening()
    speechRecognizer?.destroy()
    speechRecognizer = null
    onListeningChanged(false)
  }

  fun speakArabic(text: String) {
    if (ttsReady) {
      textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "debt_query_tts")
    }
  }

  fun release() {
    stopListening()
    textToSpeech?.stop()
    textToSpeech?.shutdown()
    textToSpeech = null
  }
}
