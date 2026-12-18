package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ConversionRecord
import com.example.data.TrialState
import com.example.ui.components.TrialStatusBanner
import com.example.ui.theme.LocalTabdilYarColors
import com.example.util.PersianUtils

enum class ConverterRoute(
    val routeId: String,
    val titleFa: String,
    val subtitleFa: String,
    val formatsBadge: String,
) {
    VIDEO_TO_AUDIO("video_to_audio", "ویدیو به MP3 و صدا", "استخراج و برش صدا از ویدیو", "MP3 • M4A • WAV"),
    IMAGES_TO_PDF("images_to_pdf", "عکس به PDF", "ترکیب چند عکس در یک سند", "JPG • PNG → PDF"),
    PDF_TO_IMAGES("pdf_to_images", "PDF به عکس", "خروجی باکیفیت صفحات PDF", "PDF → PNG • JPG • ZIP"),
    SPEECH_TO_TEXT("speech_to_text", "صدا به متن فارسی", "تبدیل گفتار آفلاین به نوشته", "فارسی • TXT • PDF"),
    IMAGE_CONVERTER("image_converter", "تبدیل فرمت عکس", "تغییر فرمت، حجم و اندازه", "JPG • PNG • WebP • BMP"),
    VIDEO_CONVERTER("video_converter", "تبدیل و فشرده‌سازی ویدیو", "کاهش حجم و تغییر رزولوشن", "MP4 • WebM • 720p"),
    AUDIO_CONVERTER("audio_converter", "تبدیل فرمت صدا", "تبدیل بین فرمت‌های صوتی", "MP3 • WAV • AAC • M4A"),
    TEXT_TO_PDF("text_to_pdf", "متن فارسی به PDF", "ساخت PDF با فونت وزیرمتن", "TXT → PDF فارسی"),
    ZIP_TOOLS("zip_tools", "فشرده‌سازی و استخراج ZIP", "ساخت و باز کردن فایل زیپ", "ZIP ↔ فایل‌ها"),
}

private data class ToolVisualMeta(
    val route: ConverterRoute,
    val icon: ImageVector,
    val accentColor: Color,
)

@Composable
fun HomeScreen(
    trialState: TrialState,
    recentHistory: List<ConversionRecord>,
    onOpenTool: (ConverterRoute) -> Unit,
    onOpenPro: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    val customColors = LocalTabdilYarColors.current
    val tools = listOf(
        ToolVisualMeta(ConverterRoute.VIDEO_TO_AUDIO, Icons.Rounded.MusicNote, MaterialTheme.colorScheme.primary),
        ToolVisualMeta(ConverterRoute.IMAGES_TO_PDF, Icons.Rounded.PictureAsPdf, customColors.roseAccent),
        ToolVisualMeta(ConverterRoute.PDF_TO_IMAGES, Icons.Rounded.Image, MaterialTheme.colorScheme.secondary),
        ToolVisualMeta(ConverterRoute.SPEECH_TO_TEXT, Icons.Rounded.Mic, customColors.violetAccent),
        ToolVisualMeta(ConverterRoute.IMAGE_CONVERTER, Icons.Rounded.Transform, customColors.cyanAccent),
        ToolVisualMeta(ConverterRoute.VIDEO_CONVERTER, Icons.Rounded.Videocam, MaterialTheme.colorScheme.tertiary),
        ToolVisualMeta(ConverterRoute.AUDIO_CONVERTER, Icons.Rounded.GraphicEq, customColors.success),
        ToolVisualMeta(ConverterRoute.TEXT_TO_PDF, Icons.Rounded.Description, customColors.proGoldEnd),
        ToolVisualMeta(ConverterRoute.ZIP_TOOLS, Icons.Rounded.Archive, MaterialTheme.colorScheme.primary),
    )

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 860.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Hero Editorial Banner
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_converter_1797601167721),
                            contentDescription = stringResource(R.string.cd_hero_banner),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            customColors.heroEnd.copy(alpha = 0.92f),
                                            customColors.heroStart.copy(alpha = 0.58f),
                                            Color.Transparent,
                                        )
                                    )
                                )
                                .padding(18.dp),
                        ) {
                            Column(
                                modifier = Modifier.align(Alignment.CenterStart),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Surface(
                                    color = Color.White.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = customColors.proGoldStart,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = "۱۰۰٪ آفلاین و امن روی گوشی شما",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                        )
                                    }
                                }
                                Text(
                                    text = "تبدیل‌یار جامع",
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Text(
                                    text = "تبدیل ویدیو، صدا، عکس، PDF و گفتار فارسی به متن",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.9f),
                                    maxLines = 2,
                                )
                            }
                        }
                    }
                }
            }

            // Trial / Pro Status Banner
            item {
                TrialStatusBanner(
                    trialState = trialState,
                    onUpgradeClick = onOpenPro,
                )
            }

            // Section Title
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "ابزارهای تبدیل فرمت",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(
                            text = "${PersianUtils.toPersianDigits(tools.size)} ابزار آماده",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            // Responsive Converter Cards Grid
            item {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val columns = when {
                        maxWidth >= 680.dp -> 3
                        maxWidth >= 340.dp -> 2
                        else -> 1
                    }
                    val rows = tools.chunked(columns)
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        rows.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                rowItems.forEach { tool ->
                                    ConverterToolCard(
                                        tool = tool,
                                        onClick = { onOpenTool(tool.route) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                repeat(columns - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // Recent Activity Peek
            if (recentHistory.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "تبدیل‌های اخیر",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        TextButton(onClick = onOpenHistory) {
                            Text("مشاهده همه")
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        recentHistory.take(3).forEach { record ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = MaterialTheme.shapes.medium,
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenHistory),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = when (record.outputFormat) {
                                                "MP3", "M4A", "WAV", "AAC" -> Icons.Rounded.AudioFile
                                                "MP4", "WEBM" -> Icons.Rounded.VideoFile
                                                else -> Icons.Rounded.Description
                                            },
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = record.title,
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${record.toolType} • ${PersianUtils.formatFileSize(record.fileSizeBytes)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(8.dp),
                                    ) {
                                        Text(
                                            text = record.outputFormat,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}

@Composable
private fun ConverterToolCard(
    tool: ToolVisualMeta,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .testTag("tool_card_${tool.route.routeId}")
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(tool.accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = tool.icon,
                        contentDescription = tool.route.titleFa,
                        tint = tool.accentColor,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = tool.route.titleFa,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = tool.route.subtitleFa,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    text = tool.route.formatsBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = tool.accentColor,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}
