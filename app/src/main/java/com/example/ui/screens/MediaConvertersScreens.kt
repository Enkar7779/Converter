package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.engine.AudioOutputFormat
import com.example.engine.VideoOutputFormat
import com.example.engine.VideoResolutionPreset
import com.example.ui.ConversionUiState
import com.example.ui.SpeechUiState
import com.example.ui.components.ConversionStatusSection
import com.example.ui.components.ToolScreenScaffold
import com.example.util.FileSaveHelper
import com.example.util.PersianUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoToAudioScreen(
    isAudioOnlyMode: Boolean,
    defaultBitrateKbps: Int,
    conversionState: ConversionUiState,
    onConvert: (Uri, AudioOutputFormat, Int, Int?, Int?, String) -> Unit,
    onResetState: () -> Unit,
    onOpenPro: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var selectedName by remember { mutableStateOf("") }
    var selectedSize by remember { mutableStateOf(0L) }
    var selectedFormat by remember { mutableStateOf(AudioOutputFormat.MP3) }
    var bitrateKbps by remember { mutableIntStateOf(defaultBitrateKbps) }
    var trimStartSec by remember { mutableStateOf("") }
    var trimEndSec by remember { mutableStateOf("") }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let {
            selectedUri = it
            selectedName = FileSaveHelper.getFileDisplayName(context, it)
            selectedSize = FileSaveHelper.getFileSize(context, it)
            onResetState()
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            selectedUri = it
            selectedName = FileSaveHelper.getFileDisplayName(context, it)
            selectedSize = FileSaveHelper.getFileSize(context, it)
            onResetState()
        }
    }

    ToolScreenScaffold(
        title = if (isAudioOnlyMode) "تبدیل فرمت صدا" else "تبدیل ویدیو به MP3 و صدا",
        subtitle = if (isAudioOnlyMode) "تبدیل آفلاین MP3، M4A، WAV و AAC" else "استخراج سریع صدا از ویدیو با کیفیت دلخواه",
        onBack = onBack,
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = if (isAudioOnlyMode) "۱. انتخاب فایل صوتی" else "۱. انتخاب فایل ویدیویی",
                    style = MaterialTheme.typography.titleMedium,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!isAudioOnlyMode) {
                        FilledTonalButton(
                            onClick = {
                                videoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("pick_video_button"),
                        ) {
                            Icon(Icons.Rounded.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("انتخاب ویدیو از گالری")
                        }
                    } else {
                        FilledTonalButton(
                            onClick = {
                                audioPicker.launch(arrayOf("audio/*"))
                            },
                            modifier = Modifier.weight(1f).testTag("pick_audio_button"),
                        ) {
                            Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("انتخاب فایل صوتی")
                        }
                    }
                }

                if (!isAudioOnlyMode) {
                    OutlinedButton(
                        onClick = { audioPicker.launch(arrayOf("video/*", "audio/*")) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("انتخاب از مدیریت فایل (MKV، AVI، MOV...)")
                    }
                }

                if (selectedUri != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(selectedName, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (selectedSize > 0) {
                                    Text(
                                        PersianUtils.formatFileSize(selectedSize),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("۲. فرمت و کیفیت خروجی", style = MaterialTheme.typography.titleMedium)

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AudioOutputFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = selectedFormat == fmt,
                            onClick = { selectedFormat = fmt },
                            label = { Text(fmt.labelFa) },
                            modifier = Modifier.testTag("audio_format_${fmt.extension}"),
                        )
                    }
                }

                Text(
                    text = selectedFormat.subtitleFa,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (selectedFormat != AudioOutputFormat.WAV) {
                    Text("کیفیت صدا (بیت‌ریت):", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(128, 192, 320).forEach { kbps ->
                            FilterChip(
                                selected = bitrateKbps == kbps,
                                onClick = { bitrateKbps = kbps },
                                label = { Text("${PersianUtils.toPersianDigits(kbps)} kbps") },
                            )
                        }
                    }
                }

                Text("برش زمانی اختیاری (بر حسب ثانیه):", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = trimStartSec,
                        onValueChange = { trimStartSec = it.filter(Char::isDigit) },
                        label = { Text("شروع (ثانیه)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = trimEndSec,
                        onValueChange = { trimEndSec = it.filter(Char::isDigit) },
                        label = { Text("پایان (ثانیه)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Button(
            onClick = {
                selectedUri?.let { uri ->
                    onConvert(
                        uri,
                        selectedFormat,
                        bitrateKbps,
                        trimStartSec.toIntOrNull(),
                        trimEndSec.toIntOrNull(),
                        if (isAudioOnlyMode) "تبدیل صدا" else "ویدیو به صدا",
                    )
                }
            },
            enabled = selectedUri != null && conversionState !is ConversionUiState.Converting,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("start_audio_convert_button"),
            shape = MaterialTheme.shapes.medium,
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("شروع تبدیل به ${selectedFormat.labelFa}")
        }

        ConversionStatusSection(
            state = conversionState,
            onDismiss = onResetState,
            onOpenPro = onOpenPro,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoConverterScreen(
    conversionState: ConversionUiState,
    onConvertVideo: (Uri, VideoOutputFormat, VideoResolutionPreset, Boolean) -> Unit,
    onResetState: () -> Unit,
    onOpenPro: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var selectedName by remember { mutableStateOf("") }
    var selectedSize by remember { mutableStateOf(0L) }
    var format by remember { mutableStateOf(VideoOutputFormat.MP4) }
    var resolution by remember { mutableStateOf(VideoResolutionPreset.P720) }
    var removeAudio by remember { mutableStateOf(false) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let {
            selectedUri = it
            selectedName = FileSaveHelper.getFileDisplayName(context, it)
            selectedSize = FileSaveHelper.getFileSize(context, it)
            onResetState()
        }
    }

    ToolScreenScaffold(
        title = "تبدیل و فشرده‌سازی ویدیو",
        subtitle = "تغییر فرمت به MP4 / WebM و کاهش حجم آفلاین",
        onBack = onBack,
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("۱. انتخاب ویدیو", style = MaterialTheme.typography.titleMedium)
                FilledTonalButton(
                    onClick = {
                        videoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("pick_video_convert_button"),
                ) {
                    Icon(Icons.Rounded.VideoLibrary, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("انتخاب ویدیو از گالری")
                }

                if (selectedUri != null) {
                    Text(
                        text = "$selectedName (${PersianUtils.formatFileSize(selectedSize)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("۲. تنظیمات خروجی ویدیو", style = MaterialTheme.typography.titleMedium)

                Text("فرمت ویدیو:", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VideoOutputFormat.entries.forEach { f ->
                        FilterChip(
                            selected = format == f,
                            onClick = { format = f },
                            label = { Text(f.labelFa) },
                        )
                    }
                }

                Text("رزولوشن و کاهش حجم:", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    VideoResolutionPreset.entries.forEach { res ->
                        FilterChip(
                            selected = resolution == res,
                            onClick = { resolution = res },
                            label = { Text(res.labelFa) },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("حذف صدای ویدیو (بی‌صدا)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "حذف ترک صوتی برای کاهش بیشتر حجم",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = removeAudio,
                        onCheckedChange = { removeAudio = it },
                    )
                }
            }
        }

        Button(
            onClick = {
                selectedUri?.let { onConvertVideo(it, format, resolution, removeAudio) }
            },
            enabled = selectedUri != null && conversionState !is ConversionUiState.Converting,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("start_video_convert_button"),
            shape = MaterialTheme.shapes.medium,
        ) {
            Text("شروع تبدیل ویدیو")
        }

        ConversionStatusSection(
            state = conversionState,
            onDismiss = onResetState,
            onOpenPro = onOpenPro,
        )
    }
}

@Composable
fun SpeechToTextScreen(
    speechState: SpeechUiState,
    conversionState: ConversionUiState,
    onToggleListen: () -> Unit,
    onTranscribeFile: (Uri) -> Unit,
    onTextChanged: (String) -> Unit,
    onClearText: () -> Unit,
    onExportTxt: () -> Unit,
    onExportPdf: () -> Unit,
    onResetConversionState: () -> Unit,
    onOpenPro: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onToggleListen()
        } else {
            Toast.makeText(context, "برای تبدیل صدا به متن، دسترسی میکروفون لازم است.", Toast.LENGTH_LONG).show()
        }
    }

    val audioFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { onTranscribeFile(it) }
    }

    val animatedRms by animateFloatAsState(
        targetValue = if (speechState.isListening) speechState.rmsLevel.coerceIn(0.15f, 1f) else 0.08f,
        animationSpec = tween(120),
        label = "rms_anim",
    )

    ToolScreenScaffold(
        title = "تبدیل صدا به متن فارسی",
        subtitle = "تشخیص گفتار آفلاین فارسی و خروجی TXT / PDF",
        onBack = onBack,
    ) {
        // Microphone Card with Custom Waveform Canvas
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    color = if (speechState.capabilities.isOnDeviceAvailable) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        text = if (speechState.capabilities.isOnDeviceAvailable) {
                            "موتور تشخیص گفتار آفلاین روی دستگاه آماده است"
                        } else {
                            "زبان تشخیص گفتار: فارسی (fa-IR) با اولویت آفلاین"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }

                // Waveform Visualizer
                val waveColor = if (speechState.isListening) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outline
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                ) {
                    val barCount = 24
                    val spacing = size.width / barCount
                    val barW = spacing * 0.48f
                    for (i in 0 until barCount) {
                        val centerWeight = 1f - kotlin.math.abs(i - barCount / 2f) / (barCount / 2f)
                        val factor = (animatedRms * (0.4f + 0.6f * centerWeight)).coerceIn(0.1f, 1f)
                        val barH = size.height * factor
                        val x = i * spacing + (spacing - barW) / 2f
                        val y = (size.height - barH) / 2f
                        drawRoundRect(
                            color = waveColor,
                            topLeft = Offset(x, y),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted || speechState.isListening) {
                                onToggleListen()
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (speechState.isListening) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        ),
                        shape = CircleShape,
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("speech_mic_button"),
                    ) {
                        Icon(
                            imageVector = if (speechState.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = stringResource(R.string.cd_mic),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (speechState.isListening) "توقف ضبط" else "شروع صحبت فارسی")
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        FilledTonalButton(
                            onClick = { audioFileLauncher.launch(arrayOf("audio/*")) },
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("speech_file_button"),
                        ) {
                            Icon(Icons.Rounded.AudioFile, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("فایل صوتی")
                        }
                    }
                }

                if (speechState.partialText.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = speechState.partialText,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }

                speechState.errorMessage?.let { err ->
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
            }
        }

        // Editable Transcription Result
        OutlinedTextField(
            value = speechState.finalText,
            onValueChange = onTextChanged,
            label = { Text("متن فارسی تبدیل‌شده (قابل ویرایش)") },
            placeholder = { Text("اینجا متن گفتار شما ظاهر می‌شود...") },
            minLines = 6,
            maxLines = 12,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("speech_result_input"),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalButton(
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("TabdilYar", speechState.finalText))
                    Toast.makeText(context, "متن در حافظه کپی شد", Toast.LENGTH_SHORT).show()
                },
                enabled = speechState.finalText.isNotBlank(),
                modifier = Modifier.weight(1f).testTag("copy_speech_button"),
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.cd_copy), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("کپی")
            }

            OutlinedButton(
                onClick = onClearText,
                enabled = speechState.finalText.isNotBlank(),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("پاک کردن")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = onExportTxt,
                enabled = speechState.finalText.isNotBlank(),
                modifier = Modifier.weight(1f).height(48.dp).testTag("export_speech_txt"),
            ) {
                Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("ذخیره TXT")
            }
            Button(
                onClick = onExportPdf,
                enabled = speechState.finalText.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                modifier = Modifier.weight(1f).height(48.dp).testTag("export_speech_pdf"),
            ) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("ذخیره PDF")
            }
        }

        ConversionStatusSection(
            state = conversionState,
            onDismiss = onResetConversionState,
            onOpenPro = onOpenPro,
        )
    }
}
