package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.util.FileSaveHelper
import com.example.util.SavedOutputFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class PdfPageSize(val labelFa: String, val widthPt: Int, val heightPt: Int) {
    A4("A4 استاندارد", 595, 842),
    LETTER("Letter", 612, 792),
    FIT_IMAGE("هم‌اندازه تصویر", 0, 0),
}

enum class ImageOutputFormat(
    val labelFa: String,
    val extension: String,
    val mimeType: String,
) {
    JPG("JPG", "jpg", "image/jpeg"),
    PNG("PNG", "png", "image/png"),
    WEBP("WebP", "webp", "image/webp"),
    BMP("BMP", "bmp", "image/bmp"),
}

object ImagePdfEngine {

    private fun decodeBitmapSampled(context: Context, uri: Uri, maxDim: Int = 2200): Bitmap? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val longest = maxOf(w, h)
                    if (longest > maxDim && longest > 0) {
                        val scale = maxDim.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (w * scale).toInt().coerceAtLeast(1),
                            (h * scale).toInt().coerceAtLeast(1),
                        )
                    }
                }
            } else {
                val optsBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, optsBounds)
                }
                var sampleSize = 1
                val longest = maxOf(optsBounds.outWidth, optsBounds.outHeight)
                while (longest / sampleSize > maxDim) {
                    sampleSize *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            }
        }.getOrNull()
    }

    suspend fun imagesToPdf(
        context: Context,
        imageUris: List<Uri>,
        pageSize: PdfPageSize,
        marginPx: Int,
        quality: Int,
        outputBaseName: String,
        onProgress: (Float) -> Unit,
    ): Result<SavedOutputFile> = withContext(Dispatchers.IO) {
        runCatching {
            require(imageUris.isNotEmpty()) { "لطفاً حداقل یک تصویر انتخاب کنید." }
            val pdfDoc = PdfDocument()
            try {
                imageUris.forEachIndexed { index, uri ->
                    val decoded = decodeBitmapSampled(context, uri, maxDim = 2048)
                        ?: throw IllegalStateException("خطا در خواندن تصویر شماره ${index + 1}")

                    val prepared = if (quality < 95) {
                        val baos = ByteArrayOutputStream()
                        decoded.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(30, 100), baos)
                        val bytes = baos.toByteArray()
                        decoded.recycle()
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    } else {
                        decoded
                    }

                    val pageW: Int
                    val pageH: Int
                    if (pageSize == PdfPageSize.FIT_IMAGE) {
                        pageW = prepared.width.coerceIn(200, 2400)
                        pageH = prepared.height.coerceIn(200, 3200)
                    } else {
                        pageW = pageSize.widthPt * 2
                        pageH = pageSize.heightPt * 2
                    }

                    val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, index + 1).create()
                    val page = pdfDoc.startPage(pageInfo)
                    val canvas = page.canvas
                    canvas.drawColor(Color.WHITE)

                    val availW = (pageW - marginPx * 2).coerceAtLeast(100)
                    val availH = (pageH - marginPx * 2).coerceAtLeast(100)
                    val scale = minOf(
                        availW.toFloat() / prepared.width.toFloat(),
                        availH.toFloat() / prepared.height.toFloat(),
                    )
                    val drawW = prepared.width * scale
                    val drawH = prepared.height * scale
                    val left = (pageW - drawW) / 2f
                    val top = (pageH - drawH) / 2f
                    val dest = android.graphics.RectF(left, top, left + drawW, top + drawH)
                    canvas.drawBitmap(prepared, null, dest, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))

                    pdfDoc.finishPage(page)
                    prepared.recycle()
                    onProgress((index + 1).toFloat() / imageUris.size.toFloat())
                }

                val safeName = outputBaseName.ifBlank { "images_${System.currentTimeMillis()}" }
                val outFile = File(FileSaveHelper.getConvertedDir(context, "pdf"), "$safeName.pdf")
                FileOutputStream(outFile).use { fos ->
                    pdfDoc.writeTo(fos)
                }
                FileSaveHelper.saveToPublicCollection(context, outFile, "application/pdf", isImage = false)
            } finally {
                pdfDoc.close()
            }
        }
    }

    suspend fun pdfToImages(
        context: Context,
        pdfUri: Uri,
        format: ImageOutputFormat,
        dpiScale: Float,
        quality: Int,
        bundleAsZip: Boolean,
        onProgress: (Float) -> Unit,
    ): Result<List<SavedOutputFile>> = withContext(Dispatchers.IO) {
        runCatching {
            val baseName = FileSaveHelper.stripExtension(FileSaveHelper.getFileDisplayName(context, pdfUri))
            val tempPdf = File(context.cacheDir, "temp_render_${System.currentTimeMillis()}.pdf")
            context.contentResolver.openInputStream(pdfUri)?.use { input ->
                FileOutputStream(tempPdf).use { output -> input.copyTo(output) }
            } ?: throw IllegalStateException("امکان خواندن فایل PDF وجود ندارد.")

            val outputs = mutableListOf<SavedOutputFile>()
            val rawFiles = mutableListOf<File>()
            try {
                val pfd = ParcelFileDescriptor.open(tempPdf, ParcelFileDescriptor.MODE_READ_ONLY)
                pfd.use { fd ->
                    val renderer = PdfRenderer(fd)
                    renderer.use { pdf ->
                        val count = pdf.pageCount
                        require(count > 0) { "فایل PDF هیچ صفحه‌ای ندارد." }
                        val outDir = FileSaveHelper.getConvertedDir(context, "pdf_images/$baseName")

                        for (i in 0 until count) {
                            pdf.openPage(i).use { page ->
                                val w = (page.width * dpiScale).toInt().coerceIn(300, 3600)
                                val h = (page.height * dpiScale).toInt().coerceIn(300, 4800)
                                val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                val canvas = Canvas(bitmap)
                                canvas.drawColor(Color.WHITE)
                                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                                val pageFile = File(outDir, "${baseName}_page_${i + 1}.${format.extension}")
                                writeBitmapToFile(bitmap, pageFile, format, quality)
                                bitmap.recycle()
                                rawFiles.add(pageFile)
                                if (!bundleAsZip) {
                                    outputs.add(
                                        FileSaveHelper.saveToPublicCollection(
                                            context = context,
                                            internalFile = pageFile,
                                            mimeType = format.mimeType,
                                            isImage = true,
                                            subFolder = "TabdilYar/$baseName",
                                        )
                                    )
                                }
                            }
                            onProgress((i + 1).toFloat() / count.toFloat())
                        }
                    }
                }

                if (bundleAsZip && rawFiles.isNotEmpty()) {
                    val zipFile = File(FileSaveHelper.getConvertedDir(context, "archives"), "${baseName}_pages.zip")
                    ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                        rawFiles.forEach { file ->
                            zos.putNextEntry(ZipEntry(file.name))
                            file.inputStream().use { it.copyTo(zos) }
                            zos.closeEntry()
                        }
                    }
                    outputs.add(
                        FileSaveHelper.saveToPublicCollection(
                            context = context,
                            internalFile = zipFile,
                            mimeType = "application/zip",
                            isImage = false,
                        )
                    )
                }
            } finally {
                tempPdf.delete()
            }
            outputs
        }
    }

    suspend fun convertImages(
        context: Context,
        imageUris: List<Uri>,
        targetFormat: ImageOutputFormat,
        quality: Int,
        scalePercent: Int,
        onProgress: (Float) -> Unit,
    ): Result<List<SavedOutputFile>> = withContext(Dispatchers.IO) {
        runCatching {
            require(imageUris.isNotEmpty()) { "لطفاً حداقل یک تصویر انتخاب کنید." }
            val results = mutableListOf<SavedOutputFile>()
            val outDir = FileSaveHelper.getConvertedDir(context, "images")

            imageUris.forEachIndexed { idx, uri ->
                val origName = FileSaveHelper.stripExtension(FileSaveHelper.getFileDisplayName(context, uri))
                val bitmap = decodeBitmapSampled(context, uri, maxDim = 4096)
                    ?: throw IllegalStateException("خطا در پردازش تصویر ${idx + 1}")

                val scaled = if (scalePercent in 10..99) {
                    val w = (bitmap.width * (scalePercent / 100f)).toInt().coerceAtLeast(16)
                    val h = (bitmap.height * (scalePercent / 100f)).toInt().coerceAtLeast(16)
                    val res = Bitmap.createScaledBitmap(bitmap, w, h, true)
                    if (res != bitmap) bitmap.recycle()
                    res
                } else {
                    bitmap
                }

                val outFile = File(outDir, "${origName}_${System.currentTimeMillis() % 10000}.${targetFormat.extension}")
                writeBitmapToFile(scaled, outFile, targetFormat, quality)
                scaled.recycle()

                results.add(
                    FileSaveHelper.saveToPublicCollection(
                        context = context,
                        internalFile = outFile,
                        mimeType = targetFormat.mimeType,
                        isImage = true,
                    )
                )
                onProgress((idx + 1).toFloat() / imageUris.size.toFloat())
            }
            results
        }
    }

    suspend fun persianTextToPdf(
        context: Context,
        title: String,
        bodyText: String,
        fontSizePt: Float,
        outputBaseName: String,
    ): Result<SavedOutputFile> = withContext(Dispatchers.IO) {
        runCatching {
            require(bodyText.isNotBlank()) { "متن ورودی نمی‌تواند خالی باشد." }
            val typeface = ResourcesCompat.getFont(context, R.font.vazirmatn)
            val pageW = 1190
            val pageH = 1684
            val margin = 96

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F766E")
                textSize = (fontSizePt + 8f) * 2f
                this.typeface = typeface
                isFakeBoldText = true
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = fontSizePt * 2f
                this.typeface = typeface
            }

            val contentWidth = pageW - margin * 2
            val layout = StaticLayout.Builder.obtain(bodyText, 0, bodyText.length, bodyPaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .setLineSpacing(12f, 1.25f)
                .build()

            val pdfDoc = PdfDocument()
            try {
                var currentLine = 0
                var pageIndex = 1
                while (currentLine < layout.lineCount || pageIndex == 1) {
                    val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageIndex).create()
                    val page = pdfDoc.startPage(pageInfo)
                    val canvas = page.canvas
                    canvas.drawColor(Color.WHITE)

                    var yOffset = margin.toFloat()
                    if (pageIndex == 1 && title.isNotBlank()) {
                        val titleLayout = StaticLayout.Builder.obtain(title, 0, title.length, titlePaint, contentWidth)
                            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                            .setTextDirection(TextDirectionHeuristics.RTL)
                            .build()
                        canvas.save()
                        canvas.translate(margin.toFloat(), yOffset)
                        titleLayout.draw(canvas)
                        canvas.restore()
                        yOffset += titleLayout.height + 28f
                        val dividerPaint = Paint().apply {
                            color = Color.parseColor("#CBD5E1")
                            strokeWidth = 2f
                        }
                        canvas.drawLine(margin.toFloat(), yOffset, (pageW - margin).toFloat(), yOffset, dividerPaint)
                        yOffset += 28f
                    }

                    val maxBottom = (pageH - margin).toFloat()
                    val startTopOfChunk = if (currentLine < layout.lineCount) layout.getLineTop(currentLine) else 0
                    var endLine = currentLine
                    while (endLine < layout.lineCount) {
                        val lineBottom = layout.getLineBottom(endLine) - startTopOfChunk
                        if (yOffset + lineBottom > maxBottom && endLine > currentLine) break
                        endLine++
                    }

                    canvas.save()
                    canvas.clipRect(margin.toFloat(), yOffset, (pageW - margin).toFloat(), maxBottom)
                    canvas.translate(margin.toFloat(), yOffset - startTopOfChunk.toFloat())
                    layout.draw(canvas)
                    canvas.restore()

                    pdfDoc.finishPage(page)
                    if (endLine >= layout.lineCount) break
                    currentLine = endLine
                    pageIndex++
                }

                val safeName = outputBaseName.ifBlank { "text_${System.currentTimeMillis()}" }
                val outFile = File(FileSaveHelper.getConvertedDir(context, "pdf"), "$safeName.pdf")
                FileOutputStream(outFile).use { fos -> pdfDoc.writeTo(fos) }
                FileSaveHelper.saveToPublicCollection(context, outFile, "application/pdf", isImage = false)
            } finally {
                pdfDoc.close()
            }
        }
    }

    private fun writeBitmapToFile(
        bitmap: Bitmap,
        file: File,
        format: ImageOutputFormat,
        quality: Int,
    ) {
        val q = quality.coerceIn(20, 100)
        when (format) {
            ImageOutputFormat.JPG -> {
                val rgbBitmap = flattenTransparentToWhite(bitmap)
                FileOutputStream(file).use { out ->
                    rgbBitmap.compress(Bitmap.CompressFormat.JPEG, q, out)
                }
                if (rgbBitmap !== bitmap) rgbBitmap.recycle()
            }
            ImageOutputFormat.PNG -> {
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
            }
            ImageOutputFormat.WEBP -> {
                val compressFormat = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    if (q == 100) Bitmap.CompressFormat.WEBP_LOSSLESS else Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
                FileOutputStream(file).use { out ->
                    bitmap.compress(compressFormat, q, out)
                }
            }
            ImageOutputFormat.BMP -> {
                val rgbBitmap = flattenTransparentToWhite(bitmap)
                writeBmp24(rgbBitmap, file)
                if (rgbBitmap !== bitmap) rgbBitmap.recycle()
            }
        }
    }

    private fun flattenTransparentToWhite(source: Bitmap): Bitmap {
        if (!source.hasAlpha()) return source
        val copy = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(copy)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(source, 0f, 0f, null)
        return copy
    }

    private fun writeBmp24(bitmap: Bitmap, file: File) {
        val w = bitmap.width
        val h = bitmap.height
        val rowBytes = w * 3
        val padding = (4 - (rowBytes % 4)) % 4
        val stride = rowBytes + padding
        val imageSize = stride * h
        val fileSize = 54 + imageSize

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val header = ByteBuffer.allocate(54).order(ByteOrder.LITTLE_ENDIAN).apply {
            put('B'.code.toByte())
            put('M'.code.toByte())
            putInt(fileSize)
            putShort(0)
            putShort(0)
            putInt(54)
            putInt(40)
            putInt(w)
            putInt(h)
            putShort(1)
            putShort(24)
            putInt(0)
            putInt(imageSize)
            putInt(2835)
            putInt(2835)
            putInt(0)
            putInt(0)
        }.array()

        FileOutputStream(file).use { fos ->
            fos.write(header)
            val rowBuf = ByteArray(stride)
            for (y in h - 1 downTo 0) {
                var pos = 0
                val rowOffset = y * w
                for (x in 0 until w) {
                    val p = pixels[rowOffset + x]
                    rowBuf[pos++] = (p and 0xFF).toByte() // B
                    rowBuf[pos++] = ((p shr 8) and 0xFF).toByte() // G
                    rowBuf[pos++] = ((p shr 16) and 0xFF).toByte() // R
                }
                for (p in 0 until padding) {
                    rowBuf[pos++] = 0
                }
                fos.write(rowBuf)
            }
        }
    }
}
