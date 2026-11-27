package com.example.device

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.data.local.AssistantLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

enum class VoiceState {
  IDLE,
  WAKE_STANDBY,
  LISTENING,
  SPEAKING,
}

class VoiceAssistantManager(
  private val context: Context,
  private val onCommandRecognized: (String) -> Unit,
  private val onWakeWordDetected: () -> Unit,
  private val onStatusMessage: (String) -> Unit,
) {
  private val mainHandler = Handler(Looper.getMainLooper())
  private var speechRecognizer: SpeechRecognizer? = null
  private var textToSpeech: TextToSpeech? = null
  private var ttsReady = false

  private var currentLanguage: AssistantLanguage = AssistantLanguage.AUTO
  private var wakeModeEnabled = false
  private var isListeningActiveCommand = false
  private var isDestroyed = false

  private val _voiceState = MutableStateFlow(VoiceState.IDLE)
  val voiceState: StateFlow<VoiceState> = _voiceState.asStateFlow()

  private val _rmsLevel = MutableStateFlow(0f)
  val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

  private val _partialTranscript = MutableStateFlow("")
  val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

  init {
    initTextToSpeech()
  }

  private fun initTextToSpeech() {
    textToSpeech =
      TextToSpeech(context.applicationContext) { status ->
        if (status == TextToSpeech.SUCCESS) {
          ttsReady = true
          textToSpeech?.setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_ASSISTANT)
              .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
              .build()
          )
          textToSpeech?.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
              override fun onStart(utteranceId: String?) {
                _voiceState.value = VoiceState.SPEAKING
              }

              override fun onDone(utteranceId: String?) {
                mainHandler.post {
                  _voiceState.value =
                    if (wakeModeEnabled) VoiceState.WAKE_STANDBY else VoiceState.IDLE
                  if (wakeModeEnabled && !isDestroyed) {
                    scheduleWakeListening(delayMs = 450)
                  }
                }
              }

              @Deprecated("Deprecated in Java")
              override fun onError(utteranceId: String?) {
                mainHandler.post {
                  _voiceState.value =
                    if (wakeModeEnabled) VoiceState.WAKE_STANDBY else VoiceState.IDLE
                }
              }
            }
          )
          applyLanguageToTts(currentLanguage)
        }
      }
  }

  fun updateLanguage(language: AssistantLanguage) {
    currentLanguage = language
    if (ttsReady) {
      applyLanguageToTts(language)
    }
  }

  private fun applyLanguageToTts(language: AssistantLanguage, textHint: String = "") {
    val tts = textToSpeech ?: return
    val targetLocale =
      when (language) {
        AssistantLanguage.HINDI -> Locale.Builder().setLanguage("hi").setRegion("IN").build()
        AssistantLanguage.SAMBALPURI -> {
          val oria = Locale.Builder().setLanguage("or").setRegion("IN").build()
          if (tts.isLanguageAvailable(oria) >= TextToSpeech.LANG_AVAILABLE) oria
          else Locale.Builder().setLanguage("hi").setRegion("IN").build()
        }
        AssistantLanguage.ENGLISH -> Locale.Builder().setLanguage("en").setRegion("IN").build()
        AssistantLanguage.AUTO -> {
          when {
            textHint.any { it in '\u0B00'..'\u0B7F' } -> {
              val oria = Locale.Builder().setLanguage("or").setRegion("IN").build()
              if (tts.isLanguageAvailable(oria) >= TextToSpeech.LANG_AVAILABLE) oria
              else Locale.Builder().setLanguage("hi").setRegion("IN").build()
            }
            textHint.any { it in '\u0900'..'\u097F' } ->
              Locale.Builder().setLanguage("hi").setRegion("IN").build()
            else -> Locale.Builder().setLanguage("en").setRegion("IN").build()
          }
        }
      }

    val availability = tts.setLanguage(targetLocale)
    if (availability == TextToSpeech.LANG_MISSING_DATA ||
      availability == TextToSpeech.LANG_NOT_SUPPORTED
    ) {
      tts.setLanguage(Locale.US)
    } else {
      val bestVoice =
        tts.voices
          ?.filter { it.locale.language == targetLocale.language && !it.isNetworkConnectionRequired }
          ?.maxByOrNull { it.quality }
      if (bestVoice != null) {
        tts.voice = bestVoice
      }
    }
  }

  fun speak(text: String, rate: Float = 1.0f, pitch: Float = 1.0f) {
    if (text.isBlank()) return
    val tts = textToSpeech
    if (tts == null || !ttsReady) return

    mainHandler.post {
      stopListeningInternal()
      applyLanguageToTts(currentLanguage, text)
      tts.setSpeechRate(rate.coerceIn(0.6f, 1.6f))
      tts.setPitch(pitch.coerceIn(0.7f, 1.4f))
      val cleanSpeech =
        text
          .replace(Regex("\\*\\*|__|`|#"), "")
          .replace(Regex("https?://\\S+"), "")
          .trim()
      if (cleanSpeech.isNotBlank()) {
        val utteranceId = UUID.randomUUID().toString()
        tts.speak(cleanSpeech, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
      }
    }
  }

  fun stopSpeaking() {
    mainHandler.post {
      textToSpeech?.stop()
      _voiceState.value = if (wakeModeEnabled) VoiceState.WAKE_STANDBY else VoiceState.IDLE
      if (wakeModeEnabled && !isDestroyed) {
        scheduleWakeListening(delayMs = 300)
      }
    }
  }

  fun setWakeWordMode(enabled: Boolean) {
    if (wakeModeEnabled == enabled) return
    wakeModeEnabled = enabled
    mainHandler.post {
      if (enabled) {
        if (!PermissionHelper.hasRecordAudio(context)) {
          onStatusMessage("Microphone permission required for \"Hey Baby\" wake word.")
          wakeModeEnabled = false
          _voiceState.value = VoiceState.IDLE
          return@post
        }
        if (_voiceState.value != VoiceState.LISTENING && _voiceState.value != VoiceState.SPEAKING) {
          _voiceState.value = VoiceState.WAKE_STANDBY
          scheduleWakeListening(delayMs = 200)
        }
      } else {
        if (_voiceState.value == VoiceState.WAKE_STANDBY) {
          stopListeningInternal()
          _voiceState.value = VoiceState.IDLE
        }
      }
    }
  }

  fun startCommandListening() {
    mainHandler.post {
      if (!PermissionHelper.hasRecordAudio(context)) {
        onStatusMessage("Microphone permission is needed to listen.")
        return@post
      }
      if (!SpeechRecognizer.isRecognitionAvailable(context)) {
        onStatusMessage(
          "On-device Speech Recognition service is unavailable on this device. Please type your command."
        )
        return@post
      }
      textToSpeech?.stop()
      isListeningActiveCommand = true
      _partialTranscript.value = ""
      _voiceState.value = VoiceState.LISTENING
      startRecognizer(forWakeWord = false)
    }
  }

  fun stopListening() {
    mainHandler.post {
      isListeningActiveCommand = false
      stopListeningInternal()
      _rmsLevel.value = 0f
      _partialTranscript.value = ""
      _voiceState.value = if (wakeModeEnabled) VoiceState.WAKE_STANDBY else VoiceState.IDLE
      if (wakeModeEnabled && !isDestroyed) {
        scheduleWakeListening(delayMs = 500)
      }
    }
  }

  private fun scheduleWakeListening(delayMs: Long) {
    mainHandler.removeCallbacksAndMessages(null)
    mainHandler.postDelayed(
      {
        if (wakeModeEnabled &&
          !isDestroyed &&
          !isListeningActiveCommand &&
          _voiceState.value != VoiceState.SPEAKING
        ) {
          if (SpeechRecognizer.isRecognitionAvailable(context) &&
            PermissionHelper.hasRecordAudio(context)
          ) {
            _voiceState.value = VoiceState.WAKE_STANDBY
            startRecognizer(forWakeWord = true)
          }
        }
      },
      delayMs,
    )
  }

  private fun startRecognizer(forWakeWord: Boolean) {
    stopListeningInternal()
    val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
    speechRecognizer = recognizer

    recognizer.setRecognitionListener(
      object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}

        override fun onBeginningOfSpeech() {}

        override fun onRmsChanged(rmsdB: Float) {
          val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
          _rmsLevel.value = normalized
        }

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
          _rmsLevel.value = 0f
        }

        override fun onError(error: Int) {
          _rmsLevel.value = 0f
          if (forWakeWord) {
            if (wakeModeEnabled && !isDestroyed && !isListeningActiveCommand) {
              val retryDelay =
                if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 1200L else 600L
              scheduleWakeListening(delayMs = retryDelay)
            }
          } else {
            isListeningActiveCommand = false
            _partialTranscript.value = ""
            _voiceState.value = if (wakeModeEnabled) VoiceState.WAKE_STANDBY else VoiceState.IDLE
            val msg =
              when (error) {
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Didn't catch that. Tap mic and try again."
                SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                  "Microphone permission is required."
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                  "Speech recognition network timeout."
                else -> "Voice input stopped (code $error)."
              }
            onStatusMessage(msg)
            if (wakeModeEnabled && !isDestroyed) {
              scheduleWakeListening(delayMs = 800)
            }
          }
        }

        override fun onResults(results: Bundle?) {
          _rmsLevel.value = 0f
          val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
          val text = matches?.firstOrNull()?.trim().orEmpty()

          if (forWakeWord) {
            handleWakeResult(text)
          } else {
            isListeningActiveCommand = false
            _partialTranscript.value = ""
            _voiceState.value = if (wakeModeEnabled) VoiceState.WAKE_STANDBY else VoiceState.IDLE
            if (text.isNotBlank()) {
              onCommandRecognized(text)
            }
          }
        }

        override fun onPartialResults(partialResults: Bundle?) {
          val partial =
            partialResults
              ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
              ?.firstOrNull()
              ?.trim()
              .orEmpty()
          if (!forWakeWord && partial.isNotBlank()) {
            _partialTranscript.value = partial
          } else if (forWakeWord && containsWakeWord(partial)) {
            // Fast wake trigger on partial match if full phrase has trailing words
          }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
      }
    )

    val intent =
      Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, currentLanguage.speechLocaleTag)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
      }
    try {
      recognizer.startListening(intent)
    } catch (_: Exception) {
      isListeningActiveCommand = false
      _voiceState.value = VoiceState.IDLE
    }
  }

  private fun containsWakeWord(transcript: String): Boolean {
    val lower = transcript.lowercase()
    return lower.contains("hey baby") ||
      lower.contains("hi baby") ||
      lower.contains("ok baby") ||
      lower.contains("okay baby") ||
      lower.contains("हे बेबी") ||
      lower.contains("बेबी एआई") ||
      lower == "baby"
  }

  private fun stripWakeWord(transcript: String): String {
    val patterns =
      listOf(
        Regex("^(hey|hi|ok|okay)\\s+baby\\s*[,:-]?\\s*", RegexOption.IGNORE_CASE),
        Regex("^हे\\s*बेबी\\s*[,:-]?\\s*"),
        Regex("^baby\\s*[,:-]?\\s*", RegexOption.IGNORE_CASE),
      )
    var result = transcript.trim()
    for (pattern in patterns) {
      result = result.replace(pattern, "").trim()
    }
    return result
  }

  private fun handleWakeResult(transcript: String) {
    if (transcript.isNotBlank() && containsWakeWord(transcript)) {
      onWakeWordDetected()
      val remainder = stripWakeWord(transcript)
      if (remainder.isNotBlank()) {
        onCommandRecognized(remainder)
      } else {
        startCommandListening()
      }
    } else if (wakeModeEnabled && !isDestroyed && !isListeningActiveCommand) {
      scheduleWakeListening(delayMs = 400)
    }
  }

  private fun stopListeningInternal() {
    try {
      speechRecognizer?.stopListening()
      speechRecognizer?.cancel()
      speechRecognizer?.destroy()
    } catch (_: Exception) {}
    speechRecognizer = null
  }

  fun destroy() {
    isDestroyed = true
    wakeModeEnabled = false
    mainHandler.removeCallbacksAndMessages(null)
    stopListeningInternal()
    try {
      textToSpeech?.stop()
      textToSpeech?.shutdown()
    } catch (_: Exception) {}
    textToSpeech = null
  }
}
