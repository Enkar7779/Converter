package com.example.engine

import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class SpeechCapabilities(
    val isSpeechAvailable: Boolean,
    val isOnDeviceAvailable: Boolean,
    val supportsAudioFileStream: Boolean,
)

class PersianSpeechController(
    private val context: Context,
    private val onPartialResult: (String) -> Unit,
    private val onFinalResult: (String) -> Unit,
    private val onRmsChanged: (Float) -> Unit,
    private val onStateChanged: (Boolean) -> Unit,
    private val onError: (String) -> Unit,
) {
    private var recognizer: SpeechRecognizer? = null
    private var isListening = false

    companion object {
        fun checkCapabilities(context: Context): SpeechCapabilities {
            val basic = SpeechRecognizer.isRecognitionAvailable(context)
            val onDevice = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)
            } else {
                false
            }
            return SpeechCapabilities(
                isSpeechAvailable = basic || onDevice,
                isOnDeviceAvailable = onDevice,
                supportsAudioFileStream = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && (onDevice || basic),
            )
        }
    }

    fun startListening(preferOffline: Boolean = true) {
        stopListening()
        val caps = checkCapabilities(context)
        if (!caps.isSpeechAvailable) {
            onError("سرویس تشخیص گفتار در این دستگاه در دسترس نیست. لطفاً سرویس Google Speech را فعال یا بسته آفلاین فارسی را نصب کنید.")
            return
        }

        val sr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && caps.isOnDeviceAvailable) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        } else {
            SpeechRecognizer.createSpeechRecognizer(context)
        }
        recognizer = sr

        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                onStateChanged(true)
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                onRmsChanged(normalized)
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                onRmsChanged(0f)
            }

            override fun onError(error: Int) {
                isListening = false
                onStateChanged(false)
                onRmsChanged(0f)
                val msg = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "خطا در دریافت صدا از میکروفون"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "دسترسی میکروفون داده نشده است"
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "بسته آفلاین زبان فارسی روی دستگاه نصب نیست. برای تبدیل کاملاً آفلاین، بسته فارسی را در تنظیمات گفتار گوگل دانلود کنید."
                    SpeechRecognizer.ERROR_NO_MATCH -> "صدایی تشخیص داده نشد، لطفاً دوباره واضح‌تر صحبت کنید."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "زمانی برای گفتار دریافت نشد."
                    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                        "زبان فارسی آفلاین در موتور گفتار دستگاه فعال نیست."
                    else -> "خطا در تشخیص گفتار (کد $error)"
                }
                onError(msg)
            }

            override fun onResults(results: Bundle?) {
                isListening = false
                onStateChanged(false)
                onRmsChanged(0f)
                val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = list?.firstOrNull().orEmpty().trim()
                if (text.isNotEmpty()) {
                    onFinalResult(text)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val list = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = list?.firstOrNull().orEmpty().trim()
                if (text.isNotEmpty()) {
                    onPartialResult(text)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "fa-IR")
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, true)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, preferOffline)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        sr.startListening(intent)
    }

    fun transcribeAudioFile(audioUri: Uri, onComplete: (Result<String>) -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            onComplete(
                Result.failure(
                    IllegalStateException("تبدیل مستقیم فایل صوتی به متن توسط سیستم‌عامل اندروید ۱۳ به بالا پشتیبانی می‌شود. در این نسخه می‌توانید از ضبط زنده میکروفون استفاده کنید.")
                )
            )
            return
        }
        val caps = checkCapabilities(context)
        if (!caps.isSpeechAvailable) {
            onComplete(Result.failure(IllegalStateException("سرویس تشخیص گفتار در دستگاه یافت نشد.")))
            return
        }

        val pipe = ParcelFileDescriptor.createPipe()
        val readFd = pipe[0]
        val writeFd = pipe[1]

        stopListening()
        val sr = if (caps.isOnDeviceAvailable) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        } else {
            SpeechRecognizer.createSpeechRecognizer(context)
        }
        recognizer = sr

        val collected = StringBuilder()
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { onStateChanged(true) }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                onStateChanged(false)
                runCatching { readFd.close() }
                if (collected.isNotBlank()) {
                    onComplete(Result.success(collected.toString().trim()))
                } else {
                    onComplete(Result.failure(IllegalStateException("تشخیص گفتار فایل با خطا مواجه شد (کد $error). مطمئن شوید بسته آفلاین فارسی نصب است.")))
                }
            }

            override fun onResults(results: Bundle?) {
                onStateChanged(false)
                runCatching { readFd.close() }
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (text.isNotBlank()) collected.append(text)
                onComplete(Result.success(collected.toString().trim()))
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (text.isNotBlank()) onPartialResult(text)
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, readFd)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, 16000)
        }
        sr.startListening(intent)

        Thread {
            runCatching {
                streamAudioAs16kMonoPcm(context, audioUri, writeFd)
            }
            runCatching { writeFd.close() }
        }.start()
    }

    private fun streamAudioAs16kMonoPcm(
        context: Context,
        uri: Uri,
        writeFd: ParcelFileDescriptor,
    ) {
        val extractor = MediaExtractor()
        extractor.setDataSource(context, uri, null)
        var trackIndex = -1
        var inputFormat: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val fmt = extractor.getTrackFormat(i)
            val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
            if (mime.startsWith("audio/")) {
                trackIndex = i
                inputFormat = fmt
                break
            }
        }
        if (trackIndex < 0 || inputFormat == null) {
            extractor.release()
            return
        }
        extractor.selectTrack(trackIndex)
        val mime = inputFormat.getString(MediaFormat.KEY_MIME)!!
        val codec = MediaCodec.createDecoderByType(mime)
        codec.configure(inputFormat, null, null, 0)
        codec.start()

        val fos = FileOutputStream(writeFd.fileDescriptor)
        val info = MediaCodec.BufferInfo()
        var sawInputEos = false
        var sawOutputEos = false
        var sampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        var channels = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

        while (!sawOutputEos) {
            if (!sawInputEos) {
                val inIdx = codec.dequeueInputBuffer(10_000)
                if (inIdx >= 0) {
                    val buf = codec.getInputBuffer(inIdx)!!
                    val sampleSize = extractor.readSampleData(buf, 0)
                    if (sampleSize < 0) {
                        codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        sawInputEos = true
                    } else {
                        codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }

            val outIdx = codec.dequeueOutputBuffer(info, 10_000)
            if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                val outFmt = codec.outputFormat
                if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                    sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                }
                if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                    channels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                }
            } else if (outIdx >= 0) {
                val outBuf = codec.getOutputBuffer(outIdx)
                if (outBuf != null && info.size > 0) {
                    val chunk = ByteArray(info.size)
                    outBuf.position(info.offset)
                    outBuf.get(chunk)
                    val resampled = downsampleTo16kMono(chunk, sampleRate, channels)
                    fos.write(resampled)
                }
                codec.releaseOutputBuffer(outIdx, false)
                if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                    sawOutputEos = true
                }
            }
        }
        fos.flush()
        codec.stop()
        codec.release()
        extractor.release()
    }

    private fun downsampleTo16kMono(pcm16: ByteArray, srcRate: Int, channels: Int): ByteArray {
        val shorts = ShortArray(pcm16.size / 2)
        ByteBuffer.wrap(pcm16).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(shorts)
        val frameCount = shorts.size / channels.coerceAtLeast(1)
        val mono = ShortArray(frameCount)
        for (i in 0 until frameCount) {
            var sum = 0
            for (c in 0 until channels) {
                sum += shorts[i * channels + c].toInt()
            }
            mono[i] = (sum / channels.coerceAtLeast(1)).toShort()
        }
        if (srcRate == 16000) {
            val out = ByteArray(mono.size * 2)
            ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(mono)
            return out
        }
        val ratio = srcRate.toDouble() / 16000.0
        val outLen = (mono.size / ratio).toInt().coerceAtLeast(1)
        val outShorts = ShortArray(outLen)
        for (i in 0 until outLen) {
            val srcIdx = (i * ratio).toInt().coerceIn(0, mono.size - 1)
            outShorts[i] = mono[srcIdx]
        }
        val out = ByteArray(outShorts.size * 2)
        ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(outShorts)
        return out
    }

    fun stopListening() {
        isListening = false
        onStateChanged(false)
        onRmsChanged(0f)
        runCatching {
            recognizer?.stopListening()
            recognizer?.destroy()
        }
        recognizer = null
    }
}
