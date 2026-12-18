package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shop
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppSettings
import com.example.data.ConversionRecord
import com.example.data.ThemeMode
import com.example.data.TrialState
import com.example.ui.theme.LocalTabdilYarColors
import com.example.util.FileSaveHelper
import com.example.util.PersianUtils
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun HistoryScreen(
    records: List<ConversionRecord>,
    onDeleteRecord: (ConversionRecord) -> Unit,
    onClearAll: () -> Unit,
) {
    val context = LocalContext.current

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        if (records.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(42.dp),
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "هنوز تبدیلی ثبت نشده است",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "فایل‌های تبدیل‌شده شما اینجا با تاریخ شمسی و امکان اشتراک سریع ذخیره می‌شوند.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "تاریخچه تبدیل‌ها",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${PersianUtils.toPersianDigits(records.size)} فایل ذخیره شده",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(
                            onClick = onClearAll,
                            modifier = Modifier.testTag("clear_history_button"),
                        ) {
                            Text("پاک‌سازی لیست")
                        }
                    }
                }

                items(records, key = { it.id }) { record ->
                    val file = File(record.filePath)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text(
                                    text = record.outputFormat,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = record.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${record.toolType} • ${PersianUtils.formatFileSize(record.fileSizeBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = PersianUtils.formatShamsiDate(record.createdAtMs, includeTime = true),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            IconButton(
                                onClick = { FileSaveHelper.openFile(context, file, record.mimeType) },
                                enabled = file.exists(),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = stringResource(R.string.cd_open_file),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                            IconButton(
                                onClick = { FileSaveHelper.shareFiles(context, listOf(file), record.mimeType) },
                                enabled = file.exists(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = stringResource(R.string.cd_share),
                                    tint = MaterialTheme.colorScheme.secondary,
                                )
                            }
                            IconButton(onClick = { onDeleteRecord(record) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.cd_delete),
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProScreen(
    trialState: TrialState,
    onActivateCode: suspend (String) -> Result<Unit>,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val customColors = LocalTabdilYarColors.current
    var licenseInput by remember { mutableStateOf("") }
    var activationError by remember { mutableStateOf<String?>(null) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 700.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(customColors.proGoldStart, customColors.proGoldEnd, customColors.heroStart)
                                )
                            )
                            .padding(22.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WorkspacePremium,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(34.dp),
                                )
                                Text(
                                    text = if (trialState.isPro) "نسخه پرو تبدیل‌یار فعال است" else "نسخه حرفه‌ای (پرو) تبدیل‌یار",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                )
                            }
                            Text(
                                text = when {
                                    trialState.isPro -> "سپاسگزاریم! تمامی قابلیت‌های نامحدود روی این دستگاه برای همیشه باز است."
                                    trialState.isInSevenDayTrial ->
                                        "شما در دوره ۷ روزه تست رایگان کامل هستید (${PersianUtils.toPersianDigits(trialState.trialRemainingDays)} روز و ${PersianUtils.toPersianDigits(trialState.trialRemainingHours)} ساعت مانده). پس از ۷ روز فقط ۲ تبدیل رایگان خواهید داشت."
                                    else ->
                                        "دوره ۷ روزه رایگان به پایان رسیده است. تبدیل‌های رایگان باقی‌مانده: ${PersianUtils.toPersianDigits(trialState.postTrialConversionsRemaining)} از ۲"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.94f),
                            )
                        }
                    }
                }
            }

            item {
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
                            text = "مزایای نسخه پرو دائمی",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        ProBenefitRow(Icons.Rounded.AllInclusive, "تبدیل نامحدود ویدیو، صدا، عکس، PDF و گفتار به متن")
                        ProBenefitRow(Icons.Rounded.Speed, "پردازش دسته‌ای سریع با حداکثر کیفیت ۳۲۰kbps و چاپ ۳۰۰ DPI")
                        ProBenefitRow(Icons.Rounded.Security, "۱۰۰٪ آفلاین و بدون ارسال فایل‌های شخصی به اینترنت")
                        ProBenefitRow(Icons.Rounded.VerifiedUser, "حفاظت ضد پاک‌کردن دیتا — یک‌بار خرید برای همیشه")
                    }
                }
            }

            if (!trialState.isPro) {
                item {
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
                                text = "خرید و فعال‌سازی نسخه پرو",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )

                            Button(
                                onClick = {
                                    val pkg = context.packageName
                                    val myketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("myket://details?id=$pkg")).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    val fallbackWeb = Intent(Intent.ACTION_VIEW, Uri.parse("https://myket.ir/app/$pkg")).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    runCatching { context.startActivity(myketIntent) }
                                        .onFailure { runCatching { context.startActivity(fallbackWeb) } }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("open_myket_pro_button"),
                            ) {
                                Icon(Icons.Rounded.Shop, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("خرید از صفحه مایکت")
                            }

                            HorizontalDivider()

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text("کد دستگاه شما:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(trialState.deviceCode, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("DeviceCode", trialState.deviceCode))
                                        Toast.makeText(context, "کد دستگاه کپی شد", Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("کپی کد")
                                }
                            }

                            OutlinedTextField(
                                value = licenseInput,
                                onValueChange = { licenseInput = it; activationError = null },
                                label = { Text("وارد کردن کد لایسنس آفلاین (TBY-...)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("pro_license_input"),
                            )

                            activationError?.let { err ->
                                Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }

                            Button(
                                onClick = {
                                    scope.launch {
                                        val res = onActivateCode(licenseInput)
                                        res.fold(
                                            onSuccess = {
                                                Toast.makeText(context, "نسخه پرو با موفقیت فعال شد!", Toast.LENGTH_LONG).show()
                                            },
                                            onFailure = { e ->
                                                activationError = e.localizedMessage
                                            },
                                        )
                                    }
                                },
                                enabled = licenseInput.isNotBlank(),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("activate_pro_code_button"),
                            ) {
                                Icon(Icons.Rounded.Key, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("فعال‌سازی کد لایسنس")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProBenefitRow(icon: ImageVector, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Text(text = text, style = MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    trialState: TrialState,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetAudioBitrate: (Int) -> Unit,
    onSetImageQuality: (Int) -> Unit,
    onSetAutoSave: (Boolean) -> Unit,
    onSetOfflineSpeech: (Boolean) -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 700.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    text = "تنظیمات برنامه",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
            }

            // Appearance
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("ظاهر و نمایش", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.themeMode == mode,
                                    onClick = { onSetThemeMode(mode) },
                                    label = { Text(mode.labelFa) },
                                    modifier = Modifier.testTag("theme_chip_${mode.name}"),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("رنگ پویا (Material You)", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "هماهنگی رنگ‌های برنامه با تصویر زمینه اندروید ۱۲+",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(checked = settings.dynamicColor, onCheckedChange = onSetDynamicColor)
                        }
                    }
                }
            }

            // Conversion Defaults
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("پیش‌فرض‌های تبدیل", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                        Text("بیت‌ریت پیش‌فرض صوتی:", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(128, 192, 320).forEach { kbps ->
                                FilterChip(
                                    selected = settings.defaultAudioBitrateKbps == kbps,
                                    onClick = { onSetAudioBitrate(kbps) },
                                    label = { Text("${PersianUtils.toPersianDigits(kbps)} kbps") },
                                )
                            }
                        }

                        Text(
                            "کیفیت پیش‌فرض عکس و PDF: ${PersianUtils.toPersianDigits(settings.defaultImageQuality)}٪",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Slider(
                            value = settings.defaultImageQuality.toFloat(),
                            onValueChange = { onSetImageQuality(it.toInt()) },
                            valueRange = 50f..100f,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("ذخیره خودکار در گالری و دانلودها", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "ذخیره خروجی‌ها در پوشه TabdilYar برای دسترسی آسان",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(checked = settings.autoSaveToGallery, onCheckedChange = onSetAutoSave)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("اولویت تشخیص گفتار کاملاً آفلاین", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "استفاده از بسته گفتار فارسی آفلاین دستگاه",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(checked = settings.preferOfflineSpeech, onCheckedChange = onSetOfflineSpeech)
                        }
                    }
                }
            }

            // Anti-Tamper & Trial Diagnostics
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = LocalTabdilYarColors.current.success)
                            Text("وضعیت دوره آزمایشی و امنیت لایسنس", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }

                        Text(
                            text = "تاریخ اولین نصب ثبت‌شده: ${PersianUtils.formatShamsiDate(trialState.installTimeMs, includeTime = true)}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            text = "تاریخ پایان هفته رایگان: ${PersianUtils.formatShamsiDate(trialState.trialEndsAtMs, includeTime = true)}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            text = "تبدیل‌های رایگان پس از هفته اول: ${PersianUtils.toPersianDigits(trialState.postTrialConversionsUsed)} از ۲ استفاده شده",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            text = "شناسه دستگاه: ${trialState.deviceCode}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            text = "حفاظت ضد پاک‌کردن دیتا و تغییر ساعت فعال است. پاک‌کردن حافظه برنامه (Clear Data) یا نصب مجدد، دوره ۷ روزه را بازنشانی نمی‌کند.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
