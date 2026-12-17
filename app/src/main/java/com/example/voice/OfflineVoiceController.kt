package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.data.repo.AssistantLanguage
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class VoiceState {
  IDLE,
  LISTENING,
  WAKE_STANDBY,
  SPEAKING,
  ERROR,
}

data class VoiceUiStatus(
  val voiceState: VoiceState = VoiceState.IDLE,
  val rmsLevel: Float = 0f,
  val partialTranscript: String = "",
  val ttsReady: Boolean = false,
  val ttsLanguageSupported: Boolean = true,
  val speechRecognizerAvailable: Boolean = true,
  val lastError: String? = null,
)

class OfflineVoiceController(private val context: Context) {

  private val mainHandler = Handler(Looper.getMainLooper())
  private var speechRecognizer: SpeechRecognizer? = null
  private var textToSpeech: TextToSpeech? = null
  private var currentLanguage: AssistantLanguage = AssistantLanguage.ENGLISH
  private var onFinalTranscript: ((String) -> Unit)? = null
  private var onListeningFinished: (() -> Unit)? = null
  private var isWakeMode = false

  private val _status = MutableStateFlow(
    VoiceUiStatus(
      speechRecognizerAvailable = SpeechRecognizer.isRecognitionAvailable(context)
    )
  )
  val status: StateFlow<VoiceUiStatus> = _status.asStateFlow()

  init {
    initTts()
  }

  private fun initTts() {
    textToSpeech = TextToSpeech(context.applicationContext) { initStatus ->
      if (initStatus == TextToSpeech.SUCCESS) {
        applyTtsLanguage(currentLanguage)
        textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
          override fun onStart(utteranceId: String?) {
            _status.update { it.copy(voiceState = VoiceState.SPEAKING, rmsLevel = 0.55f) }
          }

          override fun onDone(utteranceId: String?) {
            _status.update {
              it.copy(
                voiceState = if (isWakeMode) VoiceState.WAKE_STANDBY else VoiceState.IDLE,
                rmsLevel = 0f,
              )
            }
          }

          @Deprecated("Deprecated in Java")
          override fun onError(utteranceId: String?) {
            _status.update { it.copy(voiceState = VoiceState.IDLE, rmsLevel = 0f) }
          }
        })
        _status.update { it.copy(ttsReady = true) }
      } else {
        _status.update { it.copy(ttsReady = false) }
      }
    }
  }

  fun setLanguage(language: AssistantLanguage) {
    currentLanguage = language
    applyTtsLanguage(language)
  }

  private fun applyTtsLanguage(language: AssistantLanguage) {
    val tts = textToSpeech ?: return
    val locale = Locale.forLanguageTag(language.ttsLanguageTag)
    val result = tts.setLanguage(locale)
    val supported = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
    _status.update { it.copy(ttsLanguageSupported = supported) }
  }

  fun speak(text: String) {
    val tts = textToSpeech ?: return
    if (!_status.value.ttsReady || text.isBlank()) return
    val clean = text
      .replace("•", ",")
      .replace("\n", ". ")
      .take(1200)
    tts.speak(clean, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
  }

  fun stopSpeaking() {
    textToSpeech?.stop()
    _status.update {
      it.copy(
        voiceState = if (isWakeMode) VoiceState.WAKE_STANDBY else VoiceState.IDLE,
        rmsLevel = 0f,
      )
    }
  }

  fun startListening(
    language: AssistantLanguage,
    wakeMode: Boolean = false,
    onResult: (String) -> Unit,
    onEnded: (() -> Unit)? = null,
  ) {
    currentLanguage = language
    isWakeMode = wakeMode
    onFinalTranscript = onResult
    onListeningFinished = onEnded

    mainHandler.post {
      if (!SpeechRecognizer.isRecognitionAvailable(context)) {
        _status.update {
          it.copy(
            speechRecognizerAvailable = false,
            voiceState = VoiceState.ERROR,
            lastError = "Android Speech Recognition service is unavailable on this device.",
          )
        }
        onEnded?.invoke()
        return@post
      }

      stopSpeaking()
      destroyRecognizerInternal()

      val recognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
      speechRecognizer = recognizer
      recognizer.setRecognitionListener(object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
          _status.update {
            it.copy(
              voiceState = if (wakeMode) VoiceState.WAKE_STANDBY else VoiceState.LISTENING,
              partialTranscript = "",
              lastError = null,
            )
          }
        }

        override fun onBeginningOfSpeech() {
          _status.update { it.copy(voiceState = VoiceState.LISTENING) }
        }

        override fun onRmsChanged(rmsdB: Float) {
          // Typical SpeechRecognizer RMS ranges roughly from -2 dB to 10 dB
          val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
          _status.update { it.copy(rmsLevel = normalized) }
        }

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
          _status.update { it.copy(rmsLevel = 0f) }
        }

        override fun onError(error: Int) {
          val msg = mapSpeechError(error)
          val shouldClearError = wakeMode && (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
          _status.update {
            it.copy(
              voiceState = if (wakeMode) VoiceState.WAKE_STANDBY else if (shouldClearError) VoiceState.IDLE else VoiceState.ERROR,
              rmsLevel = 0f,
              partialTranscript = "",
              lastError = if (shouldClearError) null else msg,
            )
          }
          onListeningFinished?.invoke()
        }

        override fun onResults(results: Bundle?) {
          val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
          val best = matches?.firstOrNull()?.trim().orEmpty()
          _status.update {
            it.copy(
              voiceState = if (wakeMode) VoiceState.WAKE_STANDBY else VoiceState.IDLE,
              rmsLevel = 0f,
              partialTranscript = "",
            )
          }
          if (best.isNotEmpty()) {
            onFinalTranscript?.invoke(best)
          }
          onListeningFinished?.invoke()
        }

        override fun onPartialResults(partialResults: Bundle?) {
          val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            ?.firstOrNull()
            .orEmpty()
          if (partial.isNotBlank()) {
            _status.update { it.copy(partialTranscript = partial) }
          }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
      })

      val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.sttLocaleTag)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.sttLocaleTag)
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
      }
      recognizer.startListening(intent)
    }
  }

  fun stopListening() {
    isWakeMode = false
    mainHandler.post {
      destroyRecognizerInternal()
      _status.update {
        it.copy(
          voiceState = VoiceState.IDLE,
          rmsLevel = 0f,
          partialTranscript = "",
        )
      }
    }
  }

  fun clearError() {
    _status.update {
      it.copy(
        lastError = null,
        voiceState = if (it.voiceState == VoiceState.ERROR) VoiceState.IDLE else it.voiceState,
      )
    }
  }

  fun openOfflineTtsInstaller() {
    val intent = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
  }

  private fun destroyRecognizerInternal() {
    runCatching {
      speechRecognizer?.stopListening()
      speechRecognizer?.cancel()
      speechRecognizer?.destroy()
    }
    speechRecognizer = null
  }

  fun shutdown() {
    mainHandler.post { destroyRecognizerInternal() }
    runCatching { textToSpeech?.stop() }
    runCatching { textToSpeech?.shutdown() }
    textToSpeech = null
  }

  private fun mapSpeechError(error: Int): String = when (error) {
    SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error."
    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
    SpeechRecognizer.ERROR_NO_MATCH -> "No speech recognized. Try speaking closer to the mic."
    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out."
    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
    SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
      "Offline speech pack for ${currentLanguage.displayName} isn't installed in Android System Settings."
    SpeechRecognizer.ERROR_NETWORK,
    SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
      "Offline speech pack missing on device. Download offline voice pack in Android Settings -> Voice Input."
    else -> "Voice recognition unavailable (code $error)."
  }
}
