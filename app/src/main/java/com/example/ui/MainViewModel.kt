package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppSettings
import com.example.data.ConversionDatabase
import com.example.data.ConversionRecord
import com.example.data.ConversionRepository
import com.example.data.SettingsRepository
import com.example.data.ThemeMode
import com.example.data.TrialManager
import com.example.data.TrialState
import com.example.engine.ArchiveEngine
import com.example.engine.AudioOutputFormat
import com.example.engine.ImageOutputFormat
import com.example.engine.ImagePdfEngine
import com.example.engine.MediaAudioEngine
import com.example.engine.PdfPageSize
import com.example.engine.PersianSpeechController
import com.example.engine.SpeechCapabilities
import com.example.engine.VideoOutputFormat
import com.example.engine.VideoResolutionPreset
import com.example.util.FileSaveHelper
import com.example.util.SavedOutputFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

sealed interface ConversionUiState {
    data object Idle : ConversionUiState
    data class Converting(val progress: Float, val message: String) : ConversionUiState
    data class Success(val outputs: List<SavedOutputFile>, val summary: String) : ConversionUiState
    data class Error(val message: String) : ConversionUiState
    data object QuotaExceeded : ConversionUiState
}

data class SpeechUiState(
    val capabilities: SpeechCapabilities = SpeechCapabilities(false, false, false),
    val isListening: Boolean = false,
    val rmsLevel: Float = 0f,
    val partialText: String = "",
    val finalText: String = "",
    val errorMessage: String? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val trialManager = TrialManager(appContext)
    private val settingsRepository = SettingsRepository(appContext)
    private val conversionRepository = ConversionRepository(
        ConversionDatabase.getInstance(appContext).conversionDao()
    )

    val trialState: StateFlow<TrialState> = trialManager.state

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppSettings(),
    )

    val historyRecords: StateFlow<List<ConversionRecord>> = conversionRepository.allRecords.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    private val _conversionState = MutableStateFlow<ConversionUiState>(ConversionUiState.Idle)
    val conversionState: StateFlow<ConversionUiState> = _conversionState.asStateFlow()

    private val _speechState = MutableStateFlow(
        SpeechUiState(capabilities = PersianSpeechController.checkCapabilities(appContext))
    )
    val speechState: StateFlow<SpeechUiState> = _speechState.asStateFlow()

    private var speechController: PersianSpeechController? = null

    init {
        viewModelScope.launch {
            trialManager.initialize()
        }
    }

    fun resetConversionState() {
        _conversionState.value = ConversionUiState.Idle
    }

    fun refreshTrialStatus() {
        viewModelScope.launch {
            trialManager.refreshStatus()
        }
    }

    private suspend fun ensureQuotaAvailable(): Boolean {
        trialManager.refreshStatus()
        if (!trialState.value.canPerformConversion) {
            _conversionState.value = ConversionUiState.QuotaExceeded
            return false
        }
        return true
    }

    private suspend fun onConversionSucceeded(
        toolType: String,
        outputFormat: String,
        outputs: List<SavedOutputFile>,
        summary: String,
    ) {
        trialManager.recordSuccessfulConversion()
        outputs.forEach { out ->
            conversionRepository.insert(
                ConversionRecord(
                    title = out.displayName,
                    toolType = toolType,
                    outputFormat = outputFormat,
                    filePath = out.internalFile.absolutePath,
                    mimeType = out.mimeType,
                    fileSizeBytes = out.sizeBytes,
                )
            )
        }
        _conversionState.value = ConversionUiState.Success(outputs, summary)
    }

    fun convertVideoOrAudioToAudio(
        inputUri: Uri,
        format: AudioOutputFormat,
        bitrateKbps: Int,
        trimStartSec: Int?,
        trimEndSec: Int?,
        toolTitle: String,
    ) {
        viewModelScope.launch {
            if (!ensureQuotaAvailable()) return@launch
            _conversionState.value = ConversionUiState.Converting(0.05f, "در حال آماده‌سازی فایل صوتی...")
            val startMs = trimStartSec?.takeIf { it > 0 }?.let { it * 1000L }
            val endMs = trimEndSec?.takeIf { it > 0 }?.let { it * 1000L }
            val result = MediaAudioEngine.convertToAudio(
                context = appContext,
                inputUri = inputUri,
                format = format,
                bitrateKbps = bitrateKbps,
                trimStartMs = startMs,
                trimEndMs = endMs,
                onProgress = { p ->
                    _conversionState.value = ConversionUiState.Converting(p, "در حال تبدیل به ${format.labelFa}...")
                },
            )
            result.fold(
                onSuccess = { out ->
                    onConversionSucceeded(
                        toolType = toolTitle,
                        outputFormat = format.extension.uppercase(),
                        outputs = listOf(out),
                        summary = "فایل صوتی ${format.labelFa} با موفقیت ساخته و ذخیره شد.",
                    )
                },
                onFailure = { e ->
                    _conversionState.value = ConversionUiState.Error(
                        e.localizedMessage ?: "خطا در تبدیل فایل رسانه‌ای."
                    )
                },
            )
        }
    }

    fun convertVideo(
        inputUri: Uri,
        format: VideoOutputFormat,
        resolution: VideoResolutionPreset,
        removeAudio: Boolean,
    ) {
        viewModelScope.launch {
            if (!ensureQuotaAvailable()) return@launch
            _conversionState.value = ConversionUiState.Converting(0.05f, "در حال رمزگذاری ویدیو...")
            val result = MediaAudioEngine.convertVideo(
                context = appContext,
                inputUri = inputUri,
                format = format,
                resolution = resolution,
                removeAudio = removeAudio,
                onProgress = { p ->
                    _conversionState.value = ConversionUiState.Converting(p, "در حال پردازش ویدیو (${(p * 100).toInt()}٪)...")
                },
            )
            result.fold(
                onSuccess = { out ->
                    onConversionSucceeded(
                        toolType = "تبدیل ویدیو",
                        outputFormat = format.extension.uppercase(),
                        outputs = listOf(out),
                        summary = "ویدیو با فرمت ${format.labelFa} و کیفیت ${resolution.labelFa} آماده شد.",
                    )
                },
                onFailure = { e ->
                    _conversionState.value = ConversionUiState.Error(
                        e.localizedMessage ?: "خطا در تبدیل فرمت ویدیو."
                    )
                },
            )
        }
    }

    fun convertImagesToPdf(
        uris: List<Uri>,
        pageSize: PdfPageSize,
        marginPx: Int,
        quality: Int,
        fileName: String,
    ) {
        viewModelScope.launch {
            if (!ensureQuotaAvailable()) return@launch
            _conversionState.value = ConversionUiState.Converting(0.05f, "در حال ساخت صفحات PDF...")
            val result = ImagePdfEngine.imagesToPdf(
                context = appContext,
                imageUris = uris,
                pageSize = pageSize,
                marginPx = marginPx,
                quality = quality,
                outputBaseName = fileName,
                onProgress = { p ->
                    _conversionState.value = ConversionUiState.Converting(p, "در حال افزودن تصاویر به PDF...")
                },
            )
            result.fold(
                onSuccess = { out ->
                    onConversionSucceeded(
                        toolType = "عکس به PDF",
                        outputFormat = "PDF",
                        outputs = listOf(out),
                        summary = "سند PDF با ${uris.size} تصویر با موفقیت ایجاد شد.",
                    )
                },
                onFailure = { e ->
                    _conversionState.value = ConversionUiState.Error(e.localizedMessage ?: "خطا در ساخت PDF.")
                },
            )
        }
    }

    fun convertPdfToImages(
        pdfUri: Uri,
        format: ImageOutputFormat,
        dpiScale: Float,
        quality: Int,
        bundleAsZip: Boolean,
    ) {
        viewModelScope.launch {
            if (!ensureQuotaAvailable()) return@launch
            _conversionState.value = ConversionUiState.Converting(0.05f, "در حال رندر صفحات PDF...")
            val result = ImagePdfEngine.pdfToImages(
                context = appContext,
                pdfUri = pdfUri,
                format = format,
                dpiScale = dpiScale,
                quality = quality,
                bundleAsZip = bundleAsZip,
                onProgress = { p ->
                    _conversionState.value = ConversionUiState.Converting(p, "در حال تبدیل صفحات به ${format.labelFa}...")
                },
            )
            result.fold(
                onSuccess = { outs ->
                    onConversionSucceeded(
                        toolType = "PDF به عکس",
                        outputFormat = if (bundleAsZip) "ZIP" else format.extension.uppercase(),
                        outputs = outs,
                        summary = if (bundleAsZip) {
                            "همه صفحات PDF در یک فایل ZIP ذخیره شدند."
                        } else {
                            "${outs.size} تصویر با موفقیت از PDF استخراج شد."
                        },
                    )
                },
                onFailure = { e ->
                    _conversionState.value = ConversionUiState.Error(e.localizedMessage ?: "خطا در تبدیل PDF به عکس.")
                },
            )
        }
    }

    fun convertImages(
        uris: List<Uri>,
        format: ImageOutputFormat,
        quality: Int,
        scalePercent: Int,
    ) {
        viewModelScope.launch {
            if (!ensureQuotaAvailable()) return@launch
            _conversionState.value = ConversionUiState.Converting(0.05f, "در حال تبدیل فرمت تصاویر...")
            val result = ImagePdfEngine.convertImages(
                context = appContext,
                imageUris = uris,
                targetFormat = format,
                quality = quality,
                scalePercent = scalePercent,
                onProgress = { p ->
                    _conversionState.value = ConversionUiState.Converting(p, "در حال تبدیل به ${format.labelFa}...")
                },
            )
            result.fold(
                onSuccess = { outs ->
                    onConversionSucceeded(
                        toolType = "تبدیل عکس",
                        outputFormat = format.extension.uppercase(),
                        outputs = outs,
                        summary = "${outs.size} تصویر به فرمت ${format.labelFa} تبدیل شد.",
                    )
                },
                onFailure = { e ->
                    _conversionState.value = ConversionUiState.Error(e.localizedMessage ?: "خطا در تبدیل تصویر.")
                },
            )
        }
    }

    fun convertPersianTextToPdf(title: String, body: String, fontSizePt: Float, fileName: String) {
        viewModelScope.launch {
            if (!ensureQuotaAvailable()) return@launch
            _conversionState.value = ConversionUiState.Converting(0.4f, "در حال صفحه‌بندی فارسی با فونت وزیرمتن...")
            val result = ImagePdfEngine.persianTextToPdf(appContext, title, body, fontSizePt, fileName)
            result.fold(
                onSuccess = { out ->
                    onConversionSucceeded(
                        toolType = "متن به PDF",
                        outputFormat = "PDF",
                        outputs = listOf(out),
                        summary = "فایل PDF فارسی با فونت وزیرمتن ساخته شد.",
                    )
                },
                onFailure = { e ->
                    _conversionState.value = ConversionUiState.Error(e.localizedMessage ?: "خطا در ساخت PDF متنی.")
                },
            )
        }
    }

    fun createZip(uris: List<Uri>, archiveName: String) {
        viewModelScope.launch {
            if (!ensureQuotaAvailable()) return@launch
            _conversionState.value = ConversionUiState.Converting(0.1f, "در حال فشرده‌سازی فایل‌ها...")
            val result = ArchiveEngine.createZipFromUris(appContext, uris, archiveName) { p ->
                _conversionState.value = ConversionUiState.Converting(p, "در حال افزودن فایل‌ها به ZIP...")
            }
            result.fold(
                onSuccess = { out ->
                    onConversionSucceeded(
                        toolType = "ساخت ZIP",
                        outputFormat = "ZIP",
                        outputs = listOf(out),
                        summary = "آرشیو ZIP شامل ${uris.size} فایل با موفقیت ساخته شد.",
                    )
                },
                onFailure = { e ->
                    _conversionState.value = ConversionUiState.Error(e.localizedMessage ?: "خطا در ساخت فایل ZIP.")
                },
            )
        }
    }

    fun extractZip(zipUri: Uri) {
        viewModelScope.launch {
            if (!ensureQuotaAvailable()) return@launch
            _conversionState.value = ConversionUiState.Converting(0.2f, "در حال استخراج فایل‌های ZIP...")
            val result = ArchiveEngine.extractZipUri(appContext, zipUri) { p ->
                _conversionState.value = ConversionUiState.Converting(p, "در حال بازکردن آرشیو...")
            }
            result.fold(
                onSuccess = { outs ->
                    onConversionSucceeded(
                        toolType = "استخراج ZIP",
                        outputFormat = "FOLDER",
                        outputs = outs,
                        summary = "${outs.size} فایل با موفقیت استخراج شد.",
                    )
                },
                onFailure = { e ->
                    _conversionState.value = ConversionUiState.Error(e.localizedMessage ?: "خطا در استخراج ZIP.")
                },
            )
        }
    }

    // Speech-to-Text Actions
    private fun getOrCreateSpeechController(): PersianSpeechController {
        val existing = speechController
        if (existing != null) return existing
        val created = PersianSpeechController(
            context = appContext,
            onPartialResult = { partial ->
                _speechState.value = _speechState.value.copy(partialText = partial, errorMessage = null)
            },
            onFinalResult = { finalSegment ->
                val prev = _speechState.value.finalText
                val combined = if (prev.isBlank()) finalSegment else "$prev\n$finalSegment"
                _speechState.value = _speechState.value.copy(
                    finalText = combined,
                    partialText = "",
                    errorMessage = null,
                )
            },
            onRmsChanged = { rms ->
                _speechState.value = _speechState.value.copy(rmsLevel = rms)
            },
            onStateChanged = { listening ->
                _speechState.value = _speechState.value.copy(isListening = listening)
            },
            onError = { err ->
                _speechState.value = _speechState.value.copy(errorMessage = err, isListening = false)
            },
        )
        speechController = created
        return created
    }

    fun toggleSpeechListening() {
        viewModelScope.launch {
            if (_speechState.value.isListening) {
                speechController?.stopListening()
            } else {
                if (!ensureQuotaAvailable()) return@launch
                _speechState.value = _speechState.value.copy(errorMessage = null, partialText = "")
                getOrCreateSpeechController().startListening(preferOffline = settings.value.preferOfflineSpeech)
            }
        }
    }

    fun transcribeAudioFileToPersianText(audioUri: Uri) {
        viewModelScope.launch {
            if (!ensureQuotaAvailable()) return@launch
            _speechState.value = _speechState.value.copy(errorMessage = null, partialText = "در حال پردازش فایل صوتی...")
            getOrCreateSpeechController().transcribeAudioFile(audioUri) { res ->
                res.fold(
                    onSuccess = { text ->
                        val prev = _speechState.value.finalText
                        val combined = if (prev.isBlank()) text else "$prev\n$text"
                        _speechState.value = _speechState.value.copy(
                            finalText = combined,
                            partialText = "",
                            errorMessage = null,
                        )
                        viewModelScope.launch { trialManager.recordSuccessfulConversion() }
                    },
                    onFailure = { e ->
                        _speechState.value = _speechState.value.copy(
                            partialText = "",
                            errorMessage = e.localizedMessage ?: "خطا در تبدیل فایل صوتی به متن",
                        )
                    },
                )
            }
        }
    }

    fun updateSpeechText(newText: String) {
        _speechState.value = _speechState.value.copy(finalText = newText)
    }

    fun clearSpeechText() {
        _speechState.value = _speechState.value.copy(finalText = "", partialText = "", errorMessage = null)
    }

    fun exportSpeechAsTxt() {
        val text = _speechState.value.finalText.trim()
        if (text.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            if (!ensureQuotaAvailable()) return@launch
            val outDir = FileSaveHelper.getConvertedDir(appContext, "text")
            val file = File(outDir, "speech_${System.currentTimeMillis() % 100000}.txt")
            FileOutputStream(file).use { it.write(text.toByteArray(Charsets.UTF_8)) }
            val saved = FileSaveHelper.saveToPublicCollection(appContext, file, "text/plain", isImage = false)
            onConversionSucceeded(
                toolType = "صدا به متن",
                outputFormat = "TXT",
                outputs = listOf(saved),
                summary = "متن فارسی در فایل TXT ذخیره شد.",
            )
        }
    }

    fun exportSpeechAsPdf() {
        val text = _speechState.value.finalText.trim()
        if (text.isEmpty()) return
        convertPersianTextToPdf(
            title = "متن استخراج‌شده از گفتار فارسی",
            body = text,
            fontSizePt = 13f,
            fileName = "speech_${System.currentTimeMillis() % 100000}",
        )
    }

    // Pro & Settings
    suspend fun activateProWithCode(code: String): Result<Unit> = trialManager.activateWithLicenseCode(code)

    fun deleteHistoryItem(record: ConversionRecord) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { File(record.filePath).delete() }
            conversionRepository.deleteById(record.id)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            conversionRepository.clearAll()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDynamicColor(enabled) }
    }

    fun setAudioBitrate(kbps: Int) {
        viewModelScope.launch { settingsRepository.setAudioBitrate(kbps) }
    }

    fun setImageQuality(quality: Int) {
        viewModelScope.launch { settingsRepository.setImageQuality(quality) }
    }

    fun setAutoSaveToGallery(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoSaveToGallery(enabled) }
    }

    fun setPreferOfflineSpeech(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setPreferOfflineSpeech(enabled) }
    }

    override fun onCleared() {
        speechController?.stopListening()
        super.onCleared()
    }
}
