package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.engine.ImageOutputFormat
import com.example.engine.PdfPageSize
import com.example.ui.ConversionUiState
import com.example.ui.components.ConversionStatusSection
import com.example.ui.components.ToolScreenScaffold
import com.example.util.FileSaveHelper
import com.example.util.PersianUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImagesToPdfScreen(
    defaultQuality: Int,
    conversionState: ConversionUiState,
    onCreatePdf: (List<Uri>, PdfPageSize, Int, Int, String) -> Unit,
    onResetState: () -> Unit,
    onOpenPro: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var selectedImages by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var pageSize by remember { mutableStateOf(PdfPageSize.A4) }
    var marginDp by remember { mutableIntStateOf(24) }
    var quality by remember { mutableFloatStateOf(defaultQuality.toFloat()) }
    var fileName by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(30)
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedImages = selectedImages + uris
            onResetState()
        }
    }

    ToolScreenScaffold(
        title = "تبدیل عکس به PDF",
        subtitle = "انتخاب چند تصویر، مرتب‌سازی و ساخت فایل PDF آفلاین",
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("۱. انتخاب تصاویر", style = MaterialTheme.typography.titleMedium)
                    if (selectedImages.isNotEmpty()) {
                        Text(
                            text = "${PersianUtils.toPersianDigits(selectedImages.size)} تصویر",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                FilledTonalButton(
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth().testTag("pick_images_for_pdf_button"),
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (selectedImages.isEmpty()) "انتخاب عکس‌ها از گالری" else "افزودن عکس‌های بیشتر")
                }

                selectedImages.forEachIndexed { index, uri ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AsyncImage(
                                model = uri,
                                contentDescription = "صفحه ${index + 1}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                            )
                            Text(
                                text = "صفحه ${PersianUtils.toPersianDigits(index + 1)}",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = {
                                    if (index > 0) {
                                        val mutable = selectedImages.toMutableList()
                                        val item = mutable.removeAt(index)
                                        mutable.add(index - 1, item)
                                        selectedImages = mutable
                                    }
                                },
                                enabled = index > 0,
                            ) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "انتقال به بالا", modifier = Modifier.size(20.dp))
                            }
                            IconButton(
                                onClick = {
                                    if (index < selectedImages.lastIndex) {
                                        val mutable = selectedImages.toMutableList()
                                        val item = mutable.removeAt(index)
                                        mutable.add(index + 1, item)
                                        selectedImages = mutable
                                    }
                                },
                                enabled = index < selectedImages.lastIndex,
                            ) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "انتقال به پایین", modifier = Modifier.size(20.dp))
                            }
                            IconButton(
                                onClick = {
                                    selectedImages = selectedImages.toMutableList().also { it.removeAt(index) }
                                }
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_delete), modifier = Modifier.size(20.dp))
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
                Text("۲. تنظیمات سند PDF", style = MaterialTheme.typography.titleMedium)

                Text("ابعاد صفحه:", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PdfPageSize.entries.forEach { size ->
                        FilterChip(
                            selected = pageSize == size,
                            onClick = { pageSize = size },
                            label = { Text(size.labelFa) },
                        )
                    }
                }

                Text("حاشیه صفحه:", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "بدون حاشیه", 24 to "متوسط", 48 to "زیاد").forEach { (m, lbl) ->
                        FilterChip(
                            selected = marginDp == m,
                            onClick = { marginDp = m },
                            label = { Text(lbl) },
                        )
                    }
                }

                Text(
                    text = "کیفیت فشرده‌سازی تصاویر: ${PersianUtils.toPersianDigits(quality.toInt())}٪",
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(
                    value = quality,
                    onValueChange = { quality = it },
                    valueRange = 40f..100f,
                )

                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    label = { Text("نام فایل خروجی (اختیاری)") },
                    placeholder = { Text("مثلاً: جزوه_درسی") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Button(
            onClick = {
                onCreatePdf(selectedImages, pageSize, marginDp, quality.toInt(), fileName.trim())
            },
            enabled = selectedImages.isNotEmpty() && conversionState !is ConversionUiState.Converting,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("create_pdf_button"),
            shape = MaterialTheme.shapes.medium,
        ) {
            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("ساخت فایل PDF")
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
fun PdfToImagesScreen(
    defaultQuality: Int,
    conversionState: ConversionUiState,
    onConvertPdf: (Uri, ImageOutputFormat, Float, Int, Boolean) -> Unit,
    onResetState: () -> Unit,
    onOpenPro: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var pdfUri by remember { mutableStateOf<Uri?>(null) }
    var pdfName by remember { mutableStateOf("") }
    var pdfSize by remember { mutableStateOf(0L) }
    var format by remember { mutableStateOf(ImageOutputFormat.PNG) }
    var dpiScale by remember { mutableFloatStateOf(1.5f) }
    var quality by remember { mutableFloatStateOf(defaultQuality.toFloat()) }
    var bundleAsZip by remember { mutableStateOf(false) }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            pdfUri = it
            pdfName = FileSaveHelper.getFileDisplayName(context, it)
            pdfSize = FileSaveHelper.getFileSize(context, it)
            onResetState()
        }
    }

    ToolScreenScaffold(
        title = "تبدیل PDF به عکس",
        subtitle = "استخراج صفحات PDF با وضوح بالا به PNG / JPG / WebP",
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
                Text("۱. انتخاب فایل PDF", style = MaterialTheme.typography.titleMedium)
                FilledTonalButton(
                    onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                    modifier = Modifier.fillMaxWidth().testTag("pick_pdf_button"),
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("انتخاب فایل PDF")
                }

                if (pdfUri != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                        ) {
                            Text(pdfName, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(PersianUtils.formatFileSize(pdfSize), style = MaterialTheme.typography.bodySmall)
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
                Text("۲. تنظیمات خروجی تصاویر", style = MaterialTheme.typography.titleMedium)

                Text("فرمت عکس:", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(ImageOutputFormat.PNG, ImageOutputFormat.JPG, ImageOutputFormat.WEBP).forEach { fmt ->
                        FilterChip(
                            selected = format == fmt,
                            onClick = { format = fmt },
                            label = { Text(fmt.labelFa) },
                        )
                    }
                }

                Text("وضوح رندر صفحات (DPI):", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1.0f to "معمولی", 1.5f to "باکیفیت", 2.0f to "چاپ (خیلی بالا)").forEach { (scale, label) ->
                        FilterChip(
                            selected = dpiScale == scale,
                            onClick = { dpiScale = scale },
                            label = { Text(label) },
                        )
                    }
                }

                if (format != ImageOutputFormat.PNG) {
                    Text(
                        "کیفیت خروجی: ${PersianUtils.toPersianDigits(quality.toInt())}٪",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Slider(value = quality, onValueChange = { quality = it }, valueRange = 50f..100f)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("بسته‌بندی در فایل ZIP", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "ذخیره همه تصاویر خروجی در یک فایل زیپ واحد",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = bundleAsZip, onCheckedChange = { bundleAsZip = it })
                }
            }
        }

        Button(
            onClick = {
                pdfUri?.let { onConvertPdf(it, format, dpiScale, quality.toInt(), bundleAsZip) }
            },
            enabled = pdfUri != null && conversionState !is ConversionUiState.Converting,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("start_pdf_to_images_button"),
            shape = MaterialTheme.shapes.medium,
        ) {
            Icon(Icons.Rounded.Image, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("تبدیل صفحات PDF به عکس")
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
fun ImageConverterScreen(
    defaultQuality: Int,
    conversionState: ConversionUiState,
    onConvertImages: (List<Uri>, ImageOutputFormat, Int, Int) -> Unit,
    onResetState: () -> Unit,
    onOpenPro: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var selectedImages by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var targetFormat by remember { mutableStateOf(ImageOutputFormat.JPG) }
    var quality by remember { mutableFloatStateOf(defaultQuality.toFloat()) }
    var scalePercent by remember { mutableFloatStateOf(100f) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(25)
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedImages = uris
            onResetState()
        }
    }

    ToolScreenScaffold(
        title = "تبدیل فرمت عکس",
        subtitle = "تبدیل گروهی بین JPG، PNG، WebP و BMP + تغییر اندازه",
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
                Text("۱. انتخاب تصاویر", style = MaterialTheme.typography.titleMedium)
                FilledTonalButton(
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth().testTag("pick_images_convert_button"),
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (selectedImages.isEmpty()) "انتخاب عکس‌ها"
                        else "${PersianUtils.toPersianDigits(selectedImages.size)} عکس انتخاب شد (تغییر)"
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
                Text("۲. فرمت و اندازه خروجی", style = MaterialTheme.typography.titleMedium)

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ImageOutputFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = targetFormat == fmt,
                            onClick = { targetFormat = fmt },
                            label = { Text(fmt.labelFa) },
                        )
                    }
                }

                if (targetFormat == ImageOutputFormat.JPG || targetFormat == ImageOutputFormat.WEBP) {
                    Text(
                        "کیفیت فشرده‌سازی: ${PersianUtils.toPersianDigits(quality.toInt())}٪",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Slider(value = quality, onValueChange = { quality = it }, valueRange = 25f..100f)
                }

                Text(
                    "مقیاس ابعاد تصویر: ${PersianUtils.toPersianDigits(scalePercent.toInt())}٪",
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(value = scalePercent, onValueChange = { scalePercent = it }, valueRange = 25f..100f, steps = 2)
            }
        }

        Button(
            onClick = {
                onConvertImages(selectedImages, targetFormat, quality.toInt(), scalePercent.toInt())
            },
            enabled = selectedImages.isNotEmpty() && conversionState !is ConversionUiState.Converting,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("start_image_convert_button"),
            shape = MaterialTheme.shapes.medium,
        ) {
            Text("تبدیل به ${targetFormat.labelFa}")
        }

        ConversionStatusSection(
            state = conversionState,
            onDismiss = onResetState,
            onOpenPro = onOpenPro,
        )
    }
}

@Composable
fun TextToPdfScreen(
    conversionState: ConversionUiState,
    onCreateTextPdf: (String, String, Float, String) -> Unit,
    onResetState: () -> Unit,
    onOpenPro: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var bodyText by remember { mutableStateOf("") }
    var fontSize by remember { mutableFloatStateOf(14f) }
    var fileName by remember { mutableStateOf("") }

    val txtPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            val content = runCatching {
                context.contentResolver.openInputStream(it)?.bufferedReader()?.use { r -> r.readText() }
            }.getOrNull().orEmpty()
            if (content.isNotBlank()) {
                bodyText = content
                if (title.isBlank()) {
                    title = FileSaveHelper.stripExtension(FileSaveHelper.getFileDisplayName(context, it))
                }
            }
        }
    }

    ToolScreenScaffold(
        title = "متن فارسی به PDF",
        subtitle = "تولید سند PDF راست‌به‌چپ استاندارد با فونت وزیرمتن",
        onBack = onBack,
    ) {
        OutlinedButton(
            onClick = { txtPicker.launch(arrayOf("text/plain", "text/*")) },
            modifier = Modifier.fillMaxWidth().testTag("import_txt_button"),
        ) {
            Icon(Icons.Rounded.FolderOpen, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("بارگذاری متن از فایل TXT")
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("عنوان سند (اختیاری)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = bodyText,
            onValueChange = { bodyText = it },
            label = { Text("متن فارسی خود را بنویسید یا بچسبانید") },
            minLines = 7,
            maxLines = 14,
            modifier = Modifier.fillMaxWidth().testTag("text_to_pdf_body_input"),
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "اندازه فونت وزیرمتن: ${PersianUtils.toPersianDigits(fontSize.toInt())}",
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(value = fontSize, onValueChange = { fontSize = it }, valueRange = 10f..22f)
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    label = { Text("نام فایل PDF خروجی (اختیاری)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Button(
            onClick = {
                onCreateTextPdf(title.trim(), bodyText, fontSize, fileName.trim())
            },
            enabled = bodyText.isNotBlank() && conversionState !is ConversionUiState.Converting,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("start_text_to_pdf_button"),
            shape = MaterialTheme.shapes.medium,
        ) {
            Icon(Icons.Rounded.Description, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("ساخت فایل PDF فارسی")
        }

        ConversionStatusSection(
            state = conversionState,
            onDismiss = onResetState,
            onOpenPro = onOpenPro,
        )
    }
}

@Composable
fun ZipToolsScreen(
    conversionState: ConversionUiState,
    onCreateZip: (List<Uri>, String) -> Unit,
    onExtractZip: (Uri) -> Unit,
    onResetState: () -> Unit,
    onOpenPro: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var filesToZip by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var archiveName by remember { mutableStateOf("") }
    var zipToExtract by remember { mutableStateOf<Uri?>(null) }

    val multiFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            filesToZip = uris
            onResetState()
        }
    }

    val zipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            zipToExtract = it
            onResetState()
        }
    }

    ToolScreenScaffold(
        title = "فشرده‌سازی و استخراج ZIP",
        subtitle = "ساخت آرشیو زیپ و استخراج سریع فایل‌ها بدون اینترنت",
        onBack = onBack,
    ) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0; onResetState() },
                text = { Text("ساخت فایل ZIP") },
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1; onResetState() },
                text = { Text("استخراج فایل ZIP") },
            )
        }

        if (selectedTab == 0) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FilledTonalButton(
                        onClick = { multiFilePicker.launch(arrayOf("*/*")) },
                        modifier = Modifier.fillMaxWidth().testTag("pick_files_to_zip_button"),
                    ) {
                        Icon(Icons.Rounded.Archive, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (filesToZip.isEmpty()) "انتخاب فایل‌ها برای فشرده‌سازی"
                            else "${PersianUtils.toPersianDigits(filesToZip.size)} فایل انتخاب شده"
                        )
                    }

                    OutlinedTextField(
                        value = archiveName,
                        onValueChange = { archiveName = it },
                        label = { Text("نام فایل ZIP (اختیاری)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Button(
                onClick = { onCreateZip(filesToZip, archiveName.trim()) },
                enabled = filesToZip.isNotEmpty() && conversionState !is ConversionUiState.Converting,
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("create_zip_button"),
                shape = MaterialTheme.shapes.medium,
            ) {
                Icon(Icons.Rounded.FolderZip, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("ساخت فایل ZIP")
            }
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FilledTonalButton(
                        onClick = { zipPicker.launch(arrayOf("application/zip", "application/x-zip-compressed")) },
                        modifier = Modifier.fillMaxWidth().testTag("pick_zip_to_extract_button"),
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("انتخاب فایل ZIP")
                    }

                    zipToExtract?.let { uri ->
                        Text(
                            text = FileSaveHelper.getFileDisplayName(context, uri),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            Button(
                onClick = { zipToExtract?.let(onExtractZip) },
                enabled = zipToExtract != null && conversionState !is ConversionUiState.Converting,
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("extract_zip_button"),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text("استخراج محتویات ZIP")
            }
        }

        ConversionStatusSection(
            state = conversionState,
            onDismiss = onResetState,
            onOpenPro = onOpenPro,
        )
    }
}
