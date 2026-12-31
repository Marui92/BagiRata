package com.bagirata.app.audio

import android.content.Context
import android.content.Intent
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.io.File

/**
 * Lightweight AAC/M4A audio recorder for capturing spoken table orders.
 * Produces compact MPEG-4/AAC files (~0.5 MB/min) ready for Gemini multimodal audio input.
 */
class OrderAudioRecorder {
  private var recorder: MediaRecorder? = null
  private var currentOutputFile: File? = null

  val isRecording: Boolean
    get() = recorder != null

  fun start(context: Context): Result<File> = runCatching {
    stopAndDiscard()
    val audioDir = File(context.cacheDir, "audio").apply { mkdirs() }
    val outFile = File(audioDir, "order_${System.currentTimeMillis()}.m4a")

    val mr =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        MediaRecorder(context)
      } else {
        @Suppress("DEPRECATION")
        MediaRecorder()
      }

    mr.apply {
      runCatching { setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION) }
        .onFailure { setAudioSource(MediaRecorder.AudioSource.MIC) }
      setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
      setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
      setAudioSamplingRate(44100)
      setAudioEncodingBitRate(96_000)
      setAudioChannels(1)
      setOutputFile(outFile.absolutePath)
      prepare()
      start()
    }

    recorder = mr
    currentOutputFile = outFile
    outFile
  }

  fun stop(): File? {
    val mr = recorder ?: return null
    val file = currentOutputFile
    recorder = null
    currentOutputFile = null
    return runCatching {
      mr.stop()
      mr.release()
      file?.takeIf { it.exists() && it.length() > 0L }
    }.getOrElse {
      runCatching { mr.release() }
      file?.delete()
      null
    }
  }

  fun stopAndDiscard() {
    val mr = recorder
    val file = currentOutputFile
    recorder = null
    currentOutputFile = null
    if (mr != null) {
      runCatching { mr.stop() }
      runCatching { mr.release() }
    }
    file?.delete()
  }

  fun currentAmplitude(): Int {
    return runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
  }
}

/**
 * Fallback on-device Speech-to-Text helper (Indonesian `id-ID`) when Gemini API Key is not configured.
 */
class OfflineSpeechHelper(private val context: Context) {
  private var speechRecognizer: SpeechRecognizer? = null

  fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

  fun startListening(
    onPartialText: (String) -> Unit,
    onFinalResult: (String) -> Unit,
    onError: (String) -> Unit,
  ) {
    stop()
    if (!isAvailable()) {
      onError("Pengenalan suara offline tidak tersedia di perangkat ini. Atur API Key Gemini / OpenRouter untuk rekam audio AI.")
      return
    }

    val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
    speechRecognizer = recognizer

    recognizer.setRecognitionListener(
      object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit

        override fun onError(error: Int) {
          val msg =
            when (error) {
              SpeechRecognizer.ERROR_NO_MATCH -> "Suara tidak terbaca jelas. Coba ucapkan lebih dekat ke mikrofon."
              SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Tidak ada suara terdeteksi."
              SpeechRecognizer.ERROR_AUDIO -> "Gagal mengakses mikrofon."
              SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Izin mikrofon belum diberikan."
              SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                "Layanan suara offline gagal (butuh koneksi atau paket bahasa Indonesia)."
              else -> "Gagal mengenali suara (kode $error)."
            }
          stop()
          onError(msg)
        }

        override fun onResults(results: Bundle?) {
          val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim()
          stop()
          if (text.isNotBlank()) {
            onFinalResult(text)
          } else {
            onError("Tidak ada teks yang terbaca dari suara.")
          }
        }

        override fun onPartialResults(partialResults: Bundle?) {
          val partial =
            partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim()
          if (partial.isNotBlank()) onPartialText(partial)
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
      }
    )

    val intent =
      Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
      }
    recognizer.startListening(intent)
  }

  fun stopListening() {
    runCatching { speechRecognizer?.stopListening() }
  }

  fun stop() {
    runCatching {
      speechRecognizer?.cancel()
      speechRecognizer?.destroy()
    }
    speechRecognizer = null
  }
}
