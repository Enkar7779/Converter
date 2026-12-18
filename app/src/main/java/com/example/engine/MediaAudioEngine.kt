package com.example.engine

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.util.FileSaveHelper
import com.example.util.SavedOutputFile
import de.sciss.jump3r.Main as Jump3rMain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class AudioOutputFormat(
    val labelFa: String,
    val subtitleFa: String,
    val extension: String,
    val mimeType: String,
) {
    MP3("MP3", "سازگار با همه دستگاه‌ها", "mp3", "audio/mpeg"),
    M4A("M4A (AAC)", "کیفیت بالا و کم‌حجم", "m4a", "audio/mp4"),
    WAV("WAV", "صدای خام بدون افت کیفیت", "wav", "audio/wav"),
    AAC("AAC (ADTS)", "مناسب پیام‌رسان‌ها و پخش", "aac", "audio/aac"),
}

enum class VideoOutputFormat(
    val labelFa: String,
    val extension: String,
    val mimeType: String,
) {
    MP4("MP4 (H.264)", "mp4", "video/mp4"),
    WEBM("WebM (VP9)", "webm", "video/webm"),
}

enum class VideoResolutionPreset(val labelFa: String, val heightPx: Int?) {
    ORIGINAL("کیفیت اصلی", null),
    P1080("1080p فول‌اچ‌دی", 1080),
    P720("720p اچ‌دی", 720),
    P480("480p کم‌حجم", 480),
}

object MediaAudioEngine {

    suspend fun convertToAudio(
        context: Context,
        inputUri: Uri,
        format: AudioOutputFormat,
        bitrateKbps: Int,
        trimStartMs: Long? = null,
        trimEndMs: Long? = null,
        onProgress: (Float) -> Unit,
    ): Result<SavedOutputFile> {
        val baseName = FileSaveHelper.stripExtension(FileSaveHelper.getFileDisplayName(context, inputUri))
        val outDir = FileSaveHelper.getConvertedDir(context, "audio")
        val outFile = File(outDir, "${baseName}_${System.currentTimeMillis() % 10000}.${format.extension}")

        return when (format) {
            AudioOutputFormat.M4A -> {
                val res = runMedia3AudioExtract(
                    context = context,
                    inputUri = inputUri,
                    outputFile = outFile,
                    trimStartMs = trimStartMs,
                    trimEndMs = trimEndMs,
                    onProgress = onProgress,
                )
                res.map {
                    FileSaveHelper.saveToPublicCollection(context, outFile, format.mimeType, isImage = false)
                }
            }
            AudioOutputFormat.WAV -> {
                withContext(Dispatchers.IO) {
                    runCatching {
                        decodeToWav(
                            context = context,
                            inputUri = inputUri,
                            wavFile = outFile,
                            trimStartMs = trimStartMs,
                            trimEndMs = trimEndMs,
                            onProgress = onProgress,
                        )
                        FileSaveHelper.saveToPublicCollection(context, outFile, format.mimeType, isImage = false)
                    }
                }
            }
            AudioOutputFormat.MP3 -> {
                withContext(Dispatchers.IO) {
                    runCatching {
                        val tempWav = File(context.cacheDir, "temp_mp3_${System.currentTimeMillis()}.wav")
                        try {
                            decodeToWav(
                                context = context,
                                inputUri = inputUri,
                                wavFile = tempWav,
                                trimStartMs = trimStartMs,
                                trimEndMs = trimEndMs,
                                onProgress = { p -> onProgress(p * 0.65f) },
                            )
                            val args = arrayOf(
                                "-q", "2",
                                "-b", bitrateKbps.coerceIn(64, 320).toString(),
                                tempWav.absolutePath,
                                outFile.absolutePath,
                            )
                            val code = Jump3rMain().run(args)
                            if (code != 0 || !outFile.exists() || outFile.length() == 0L) {
                                throw IllegalStateException("خطا در کدگذاری فایل MP3 (کد $code)")
                            }
                            onProgress(1f)
                            FileSaveHelper.saveToPublicCollection(context, outFile, format.mimeType, isImage = false)
                        } finally {
                            tempWav.delete()
                        }
                    }
                }
            }
            AudioOutputFormat.AAC -> {
                withContext(Dispatchers.IO) {
                    runCatching {
                        val tempWav = File(context.cacheDir, "temp_aac_${System.currentTimeMillis()}.wav")
                        try {
                            decodeToWav(
                                context = context,
                                inputUri = inputUri,
                                wavFile = tempWav,
                                trimStartMs = trimStartMs,
                                trimEndMs = trimEndMs,
                                onProgress = { p -> onProgress(p * 0.6f) },
                            )
                            encodeWavToAdtsAac(tempWav, outFile, bitrateKbps * 1000) { p ->
                                onProgress(0.6f + p * 0.4f)
                            }
                            onProgress(1f)
                            FileSaveHelper.saveToPublicCollection(context, outFile, format.mimeType, isImage = false)
                        } finally {
                            tempWav.delete()
                        }
                    }
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    private suspend fun runMedia3AudioExtract(
        context: Context,
        inputUri: Uri,
        outputFile: File,
        trimStartMs: Long?,
        trimEndMs: Long?,
        onProgress: (Float) -> Unit,
    ): Result<File> = withContext(Dispatchers.Main) {
        runCatching {
            if (outputFile.exists()) outputFile.delete()
            val mediaItemBuilder = MediaItem.Builder().setUri(inputUri)
            if (trimStartMs != null || trimEndMs != null) {
                val clipBuilder = MediaItem.ClippingConfiguration.Builder()
                if (trimStartMs != null && trimStartMs > 0) clipBuilder.setStartPositionMs(trimStartMs)
                if (trimEndMs != null && trimEndMs > 0) clipBuilder.setEndPositionMs(trimEndMs)
                mediaItemBuilder.setClippingConfiguration(clipBuilder.build())
            }
            val edited = EditedMediaItem.Builder(mediaItemBuilder.build())
                .setRemoveVideo(true)
                .build()

            suspendCancellableCoroutine { cont ->
                var progressJob: Job? = null
                val transformer = Transformer.Builder(context)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            progressJob?.cancel()
                            onProgress(1f)
                            if (cont.isActive) cont.resume(outputFile)
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException,
                        ) {
                            progressJob?.cancel()
                            if (cont.isActive) cont.resumeWithException(exportException)
                        }
                    })
                    .build()

                transformer.start(edited, outputFile.absolutePath)

                val holder = ProgressHolder()
                progressJob = CoroutineScope(Dispatchers.Main).launch {
                    while (isActive) {
                        val state = transformer.getProgress(holder)
                        if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                            onProgress((holder.progress / 100f).coerceIn(0f, 0.99f))
                        }
                        delay(150)
                    }
                }

                cont.invokeOnCancellation {
                    progressJob?.cancel()
                    Handler(Looper.getMainLooper()).post { transformer.cancel() }
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    suspend fun convertVideo(
        context: Context,
        inputUri: Uri,
        format: VideoOutputFormat,
        resolution: VideoResolutionPreset,
        removeAudio: Boolean,
        onProgress: (Float) -> Unit,
    ): Result<SavedOutputFile> = withContext(Dispatchers.Main) {
        runCatching {
            val baseName = FileSaveHelper.stripExtension(FileSaveHelper.getFileDisplayName(context, inputUri))
            val outDir = FileSaveHelper.getConvertedDir(context, "video")
            val outFile = File(outDir, "${baseName}_${System.currentTimeMillis() % 10000}.${format.extension}")
            if (outFile.exists()) outFile.delete()

            val effects = if (resolution.heightPx != null) {
                Effects(emptyList(), listOf(Presentation.createForHeight(resolution.heightPx)))
            } else {
                Effects.EMPTY
            }

            val edited = EditedMediaItem.Builder(MediaItem.fromUri(inputUri))
                .setRemoveAudio(removeAudio)
                .setEffects(effects)
                .build()

            suspendCancellableCoroutine { cont ->
                var progressJob: Job? = null
                val builder = Transformer.Builder(context)
                if (format == VideoOutputFormat.WEBM) {
                    builder.setVideoMimeType(MimeTypes.VIDEO_VP9)
                    if (!removeAudio) builder.setAudioMimeType(MimeTypes.AUDIO_OPUS)
                } else {
                    builder.setVideoMimeType(MimeTypes.VIDEO_H264)
                    if (!removeAudio) builder.setAudioMimeType(MimeTypes.AUDIO_AAC)
                }

                val transformer = builder
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            progressJob?.cancel()
                            onProgress(1f)
                            if (cont.isActive) cont.resume(Unit)
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException,
                        ) {
                            progressJob?.cancel()
                            if (cont.isActive) cont.resumeWithException(exportException)
                        }
                    })
                    .build()

                transformer.start(edited, outFile.absolutePath)

                val holder = ProgressHolder()
                progressJob = CoroutineScope(Dispatchers.Main).launch {
                    while (isActive) {
                        val state = transformer.getProgress(holder)
                        if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                            onProgress((holder.progress / 100f).coerceIn(0f, 0.99f))
                        }
                        delay(150)
                    }
                }

                cont.invokeOnCancellation {
                    progressJob?.cancel()
                    Handler(Looper.getMainLooper()).post { transformer.cancel() }
                }
            }

            FileSaveHelper.saveToPublicCollection(context, outFile, format.mimeType, isImage = false)
        }
    }

    private fun decodeToWav(
        context: Context,
        inputUri: Uri,
        wavFile: File,
        trimStartMs: Long?,
        trimEndMs: Long?,
        onProgress: (Float) -> Unit,
    ) {
        val extractor = MediaExtractor()
        extractor.setDataSource(context, inputUri, null)
        var audioTrack = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val fmt = extractor.getTrackFormat(i)
            val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
            if (mime.startsWith("audio/")) {
                audioTrack = i
                format = fmt
                break
            }
        }
        require(audioTrack >= 0 && format != null) { "این فایل دارای ترک صوتی قابل استخراج نیست." }

        extractor.selectTrack(audioTrack)
        val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
            format.getLong(MediaFormat.KEY_DURATION)
        } else {
            0L
        }
        val startUs = (trimStartMs ?: 0L) * 1000L
        val endUs = trimEndMs?.let { it * 1000L }
        if (startUs > 0L) {
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
        }

        val mime = format.getString(MediaFormat.KEY_MIME)!!
        val decoder = MediaCodec.createDecoderByType(mime)
        decoder.configure(format, null, null, 0)
        decoder.start()

        var sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        var totalPcmBytes = 0L

        FileOutputStream(wavFile).use { fos ->
            // Placeholder 44-byte WAV header
            fos.write(ByteArray(44))

            val info = MediaCodec.BufferInfo()
            var sawInputEos = false
            var sawOutputEos = false

            while (!sawOutputEos) {
                if (!sawInputEos) {
                    val inIdx = decoder.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val buf = decoder.getInputBuffer(inIdx)!!
                        val sampleTime = extractor.sampleTime
                        val sampleSize = extractor.readSampleData(buf, 0)
                        if (sampleSize < 0 || (endUs != null && sampleTime > endUs)) {
                            decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            sawInputEos = true
                        } else {
                            decoder.queueInputBuffer(inIdx, 0, sampleSize, sampleTime, 0)
                            extractor.advance()
                            if (durationUs > 0L) {
                                val effectiveDuration = (endUs ?: durationUs) - startUs
                                if (effectiveDuration > 0L) {
                                    onProgress(((sampleTime - startUs).toFloat() / effectiveDuration.toFloat()).coerceIn(0f, 0.99f))
                                }
                            }
                        }
                    }
                }

                val outIdx = decoder.dequeueOutputBuffer(info, 10_000)
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val outFmt = decoder.outputFormat
                    if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    }
                    if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        channels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                } else if (outIdx >= 0) {
                    val outBuf = decoder.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0) {
                        val pcm = ByteArray(info.size)
                        outBuf.position(info.offset)
                        outBuf.get(pcm)
                        fos.write(pcm)
                        totalPcmBytes += pcm.size
                    }
                    decoder.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        sawOutputEos = true
                    }
                }
            }
        }

        decoder.stop()
        decoder.release()
        extractor.release()

        // Patch 44-byte RIFF/WAV header
        writeWavHeader(wavFile, totalPcmBytes, sampleRate, channels, 16)
        onProgress(1f)
    }

    private fun writeWavHeader(
        wavFile: File,
        totalAudioLen: Long,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int,
    ) {
        val byteRate = sampleRate.toLong() * channels * bitsPerSample / 8
        val blockAlign = (channels * bitsPerSample / 8).toShort()
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt((totalAudioLen + 36).toInt())
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1)
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate.toInt())
            putShort(blockAlign)
            putShort(bitsPerSample.toShort())
            put("data".toByteArray())
            putInt(totalAudioLen.toInt())
        }.array()

        RandomAccessFile(wavFile, "rw").use { raf ->
            raf.seek(0)
            raf.write(header)
        }
    }

    private fun encodeWavToAdtsAac(
        wavFile: File,
        aacFile: File,
        bitrateBps: Int,
        onProgress: (Float) -> Unit,
    ) {
        val header = ByteArray(44)
        RandomAccessFile(wavFile, "r").use { it.readFully(header) }
        val bb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        val channels = bb.getShort(22).toInt().coerceIn(1, 2)
        val sampleRate = bb.getInt(24).coerceIn(8000, 48000)

        val encFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, channels).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrateBps.coerceIn(64_000, 256_000))
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }
        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        encoder.configure(encFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        encoder.start()

        val freqIdx = sampleRateToAdtsIndex(sampleRate)
        val totalLen = (wavFile.length() - 44L).coerceAtLeast(1L)
        var bytesReadTotal = 0L

        wavFile.inputStream().use { fis ->
            fis.skip(44L)
            FileOutputStream(aacFile).use { fos ->
                val info = MediaCodec.BufferInfo()
                val buf = ByteArray(4096)
                var sawInputEos = false
                var sawOutputEos = false
                var presentationTimeUs = 0L

                while (!sawOutputEos) {
                    if (!sawInputEos) {
                        val inIdx = encoder.dequeueInputBuffer(10_000)
                        if (inIdx >= 0) {
                            val inBuf = encoder.getInputBuffer(inIdx)!!
                            inBuf.clear()
                            val read = fis.read(buf, 0, minOf(buf.size, inBuf.remaining()))
                            if (read <= 0) {
                                encoder.queueInputBuffer(inIdx, 0, 0, presentationTimeUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                sawInputEos = true
                            } else {
                                inBuf.put(buf, 0, read)
                                val samples = read / (2 * channels)
                                encoder.queueInputBuffer(inIdx, 0, read, presentationTimeUs, 0)
                                presentationTimeUs += (samples * 1_000_000L) / sampleRate
                                bytesReadTotal += read
                                onProgress((bytesReadTotal.toFloat() / totalLen.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    }

                    val outIdx = encoder.dequeueOutputBuffer(info, 10_000)
                    if (outIdx >= 0) {
                        val outBuf = encoder.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0 && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                            val frameLen = info.size + 7
                            val adts = ByteArray(7)
                            adts[0] = 0xFF.toByte()
                            adts[1] = 0xF9.toByte()
                            adts[2] = (((2 - 1) shl 6) + (freqIdx shl 2) + (channels shr 2)).toByte()
                            adts[3] = (((channels and 3) shl 6) + (frameLen shr 11)).toByte()
                            adts[4] = ((frameLen and 0x7FF) shr 3).toByte()
                            adts[5] = (((frameLen and 7) shl 5) + 0x1F).toByte()
                            adts[6] = 0xFC.toByte()
                            fos.write(adts)
                            val aacData = ByteArray(info.size)
                            outBuf.position(info.offset)
                            outBuf.get(aacData)
                            fos.write(aacData)
                        }
                        encoder.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            sawOutputEos = true
                        }
                    }
                }
            }
        }
        encoder.stop()
        encoder.release()
    }

    private fun sampleRateToAdtsIndex(sampleRate: Int): Int = when (sampleRate) {
        96000 -> 0
        88200 -> 1
        64000 -> 2
        48000 -> 3
        44100 -> 4
        32000 -> 5
        24000 -> 6
        22050 -> 7
        16000 -> 8
        12000 -> 9
        11025 -> 10
        8000 -> 11
        else -> 4
    }
}
