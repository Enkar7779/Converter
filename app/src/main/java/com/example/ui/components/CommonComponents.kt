package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.TrialState
import com.example.ui.ConversionUiState
import com.example.ui.theme.LocalTabdilYarColors
import com.example.util.FileSaveHelper
import com.example.util.PersianUtils

@Composable
fun TrialStatusBanner(
    trialState: TrialState,
    onUpgradeClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val customColors = LocalTabdilYarColors.current
    val gradient = when {
        trialState.isPro -> Brush.horizontalGradient(listOf(customColors.proGoldStart, customColors.proGoldEnd))
        trialState.isInSevenDayTrial -> Brush.horizontalGradient(
            listOf(MaterialTheme.colorScheme.primary, customColors.heroStart)
        )
        trialState.canPerformConversion -> Brush.horizontalGradient(
            listOf(MaterialTheme.colorScheme.secondary, customColors.proGoldEnd)
        )
        else -> Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.error, customColors.roseAccent))
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("trial_status_banner")
            .clickable(onClick = onUpgradeClick),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(gradient)
                .padding(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = when {
                            trialState.isPro -> Icons.Rounded.WorkspacePremium
                            trialState.isInSevenDayTrial -> Icons.Rounded.Timer
                            else -> Icons.Rounded.Lock
                        },
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    val title = when {
                        trialState.isPro -> "نسخه پرو فعال است"
                        trialState.isInSevenDayTrial -> "هفته اول رایگان پرو فعال است"
                        trialState.clockTampered -> "تغییر ساعت دستگاه شناسایی شد"
                        trialState.postTrialConversionsRemaining > 0 -> "دوره آزمایشی ۷ روزه به پایان رسید"
                        else -> "سهمیه تبدیل رایگان تمام شد"
                    }
                    val subtitle = when {
                        trialState.isPro -> "تمام امکانات و تبدیل‌های نامحدود برای شما باز است."
                        trialState.isInSevenDayTrial ->
                            "${PersianUtils.toPersianDigits(trialState.trialRemainingDays)} روز و ${PersianUtils.toPersianDigits(trialState.trialRemainingHours)} ساعت دسترسی کامل رایگان باقی‌مانده"
                        trialState.clockTampered ->
                            "لطفاً ساعت دستگاه را به تاریخ صحیح برگردانید یا نسخه پرو را فعال کنید."
                        trialState.postTrialConversionsRemaining > 0 ->
                            "فقط ${PersianUtils.toPersianDigits(trialState.postTrialConversionsRemaining)} تبدیل فرمت رایگان از ۲ عدد باقی‌مانده است."
                        else -> "برای ادامه تبدیل نامحدود، نسخه پرو را فعال کنید."
                    }

                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.92f),
                    )
                }

                if (!trialState.isPro) {
                    Surface(
                        color = Color.White.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            text = "نسخه پرو",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolScreenScaffold(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("tool_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                content = content,
            )
        }
    }
}

@Composable
fun ConversionStatusSection(
    state: ConversionUiState,
    onDismiss: () -> Unit,
    onOpenPro: () -> Unit,
) {
    val context = LocalContext.current
    val customColors = LocalTabdilYarColors.current

    AnimatedVisibility(visible = state !is ConversionUiState.Idle) {
        when (state) {
            ConversionUiState.Idle -> Unit
            is ConversionUiState.Converting -> {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("conversion_progress_card"),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    ),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = "${PersianUtils.toPersianDigits((state.progress * 100).toInt())}٪",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { state.progress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(8.dp)),
                        )
                    }
                }
            }

            is ConversionUiState.Success -> {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("conversion_success_card"),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                    shape = MaterialTheme.shapes.medium,
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = customColors.success,
                                modifier = Modifier.size(28.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "تبدیل با موفقیت انجام شد",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = customColors.success,
                                )
                                Text(
                                    text = state.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        state.outputs.take(4).forEach { file ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                shape = MaterialTheme.shapes.small,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = file.displayName,
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = PersianUtils.formatFileSize(file.sizeBytes),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(
                                        onClick = { FileSaveHelper.openFile(context, file.internalFile, file.mimeType) },
                                        modifier = Modifier.testTag("open_output_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = stringResource(R.string.cd_open_file),
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    IconButton(
                                        onClick = { FileSaveHelper.shareFiles(context, listOf(file.internalFile), file.mimeType) },
                                        modifier = Modifier.testTag("share_output_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Share,
                                            contentDescription = stringResource(R.string.cd_share),
                                            tint = MaterialTheme.colorScheme.secondary,
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (state.outputs.size > 1) {
                                FilledTonalButton(
                                    onClick = {
                                        FileSaveHelper.shareFiles(
                                            context,
                                            state.outputs.map { it.internalFile },
                                            state.outputs.first().mimeType,
                                        )
                                    },
                                    modifier = Modifier.weight(1f).testTag("share_all_outputs_button"),
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("اشتراک همه")
                                }
                            }
                            OutlinedButton(
                                onClick = onDismiss,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("تبدیل جدید")
                            }
                        }
                    }
                }
            }

            is ConversionUiState.Error -> {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("conversion_error_card"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                            Text(
                                text = "خطا در انجام تبدیل",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        TextButton(onClick = onDismiss) {
                            Text("متوجه شدم")
                        }
                    }
                }
            }

            ConversionUiState.QuotaExceeded -> {
                ProQuotaExceededDialog(
                    onUpgrade = {
                        onDismiss()
                        onOpenPro()
                    },
                    onDismiss = onDismiss,
                )
            }
        }
    }
}

@Composable
fun ProQuotaExceededDialog(
    onUpgrade: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.WorkspacePremium,
                contentDescription = null,
                tint = LocalTabdilYarColors.current.proGoldEnd,
                modifier = Modifier.size(36.dp),
            )
        },
        title = {
            Text(
                text = "نیاز به نسخه پرو تبدیل‌یار",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Text(
                text = "دوره ۷ روزه استفاده رایگان شما به پایان رسیده و ۲ تبدیل رایگان پس از دوره نیز استفاده شده است. برای تبدیل‌های نامحدود و دسترسی همیشگی به همه فرمت‌ها، نسخه پرو را فعال کنید.",
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            Button(
                onClick = onUpgrade,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                modifier = Modifier.testTag("dialog_upgrade_pro_button"),
            ) {
                Text("ارتقا به نسخه پرو")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("بستن")
            }
        },
    )
}
