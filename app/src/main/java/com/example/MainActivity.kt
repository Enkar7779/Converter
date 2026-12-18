package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.ThemeMode
import com.example.ui.MainViewModel
import com.example.ui.screens.ConverterRoute
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ImageConverterScreen
import com.example.ui.screens.ImagesToPdfScreen
import com.example.ui.screens.PdfToImagesScreen
import com.example.ui.screens.ProScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SpeechToTextScreen
import com.example.ui.screens.TextToPdfScreen
import com.example.ui.screens.VideoConverterScreen
import com.example.ui.screens.VideoToAudioScreen
import com.example.ui.screens.ZipToolsScreen
import com.example.ui.theme.TabdilYarTheme

private enum class TopTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME("tab_home", R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home),
    HISTORY("tab_history", R.string.nav_history, Icons.Rounded.History, Icons.Outlined.History),
    PRO("tab_pro", R.string.nav_pro, Icons.Rounded.WorkspacePremium, Icons.Outlined.WorkspacePremium),
    SETTINGS("tab_settings", R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MainViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            TabdilYarTheme(
                darkTheme = darkTheme,
                dynamicColor = settings.dynamicColor,
            ) {
                TabdilYarApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun TabdilYarApp(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val trialState by viewModel.trialState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val historyRecords by viewModel.historyRecords.collectAsStateWithLifecycle()
    val conversionState by viewModel.conversionState.collectAsStateWithLifecycle()
    val speechState by viewModel.speechState.collectAsStateWithLifecycle()

    val isTopLevel = TopTab.entries.any { it.route == currentRoute }

    val navigateToTab: (TopTab) -> Unit = { tab ->
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openTool: (ConverterRoute) -> Unit = { tool ->
        viewModel.resetConversionState()
        navController.navigate(tool.routeId)
    }

    val openProTab: () -> Unit = {
        navController.navigate(TopTab.PRO.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (isTopLevel && !useRail) {
                    NavigationBar {
                        TopTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val label = stringResource(tab.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("nav_${tab.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (isTopLevel && useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        TopTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val label = stringResource(tab.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("rail_${tab.route}"),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = TopTab.HOME.route,
                    ) {
                        composable(TopTab.HOME.route) {
                            HomeScreen(
                                trialState = trialState,
                                recentHistory = historyRecords,
                                onOpenTool = openTool,
                                onOpenPro = openProTab,
                                onOpenHistory = { navigateToTab(TopTab.HISTORY) },
                            )
                        }

                        composable(TopTab.HISTORY.route) {
                            HistoryScreen(
                                records = historyRecords,
                                onDeleteRecord = viewModel::deleteHistoryItem,
                                onClearAll = viewModel::clearAllHistory,
                            )
                        }

                        composable(TopTab.PRO.route) {
                            ProScreen(
                                trialState = trialState,
                                onActivateCode = viewModel::activateProWithCode,
                            )
                        }

                        composable(TopTab.SETTINGS.route) {
                            SettingsScreen(
                                settings = settings,
                                trialState = trialState,
                                onSetThemeMode = viewModel::setThemeMode,
                                onSetDynamicColor = viewModel::setDynamicColor,
                                onSetAudioBitrate = viewModel::setAudioBitrate,
                                onSetImageQuality = viewModel::setImageQuality,
                                onSetAutoSave = viewModel::setAutoSaveToGallery,
                                onSetOfflineSpeech = viewModel::setPreferOfflineSpeech,
                            )
                        }

                        composable(ConverterRoute.VIDEO_TO_AUDIO.routeId) {
                            VideoToAudioScreen(
                                isAudioOnlyMode = false,
                                defaultBitrateKbps = settings.defaultAudioBitrateKbps,
                                conversionState = conversionState,
                                onConvert = viewModel::convertVideoOrAudioToAudio,
                                onResetState = viewModel::resetConversionState,
                                onOpenPro = openProTab,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(ConverterRoute.AUDIO_CONVERTER.routeId) {
                            VideoToAudioScreen(
                                isAudioOnlyMode = true,
                                defaultBitrateKbps = settings.defaultAudioBitrateKbps,
                                conversionState = conversionState,
                                onConvert = viewModel::convertVideoOrAudioToAudio,
                                onResetState = viewModel::resetConversionState,
                                onOpenPro = openProTab,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(ConverterRoute.VIDEO_CONVERTER.routeId) {
                            VideoConverterScreen(
                                conversionState = conversionState,
                                onConvertVideo = viewModel::convertVideo,
                                onResetState = viewModel::resetConversionState,
                                onOpenPro = openProTab,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(ConverterRoute.IMAGES_TO_PDF.routeId) {
                            ImagesToPdfScreen(
                                defaultQuality = settings.defaultImageQuality,
                                conversionState = conversionState,
                                onCreatePdf = viewModel::convertImagesToPdf,
                                onResetState = viewModel::resetConversionState,
                                onOpenPro = openProTab,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(ConverterRoute.PDF_TO_IMAGES.routeId) {
                            PdfToImagesScreen(
                                defaultQuality = settings.defaultImageQuality,
                                conversionState = conversionState,
                                onConvertPdf = viewModel::convertPdfToImages,
                                onResetState = viewModel::resetConversionState,
                                onOpenPro = openProTab,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(ConverterRoute.IMAGE_CONVERTER.routeId) {
                            ImageConverterScreen(
                                defaultQuality = settings.defaultImageQuality,
                                conversionState = conversionState,
                                onConvertImages = viewModel::convertImages,
                                onResetState = viewModel::resetConversionState,
                                onOpenPro = openProTab,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(ConverterRoute.SPEECH_TO_TEXT.routeId) {
                            SpeechToTextScreen(
                                speechState = speechState,
                                conversionState = conversionState,
                                onToggleListen = viewModel::toggleSpeechListening,
                                onTranscribeFile = viewModel::transcribeAudioFileToPersianText,
                                onTextChanged = viewModel::updateSpeechText,
                                onClearText = viewModel::clearSpeechText,
                                onExportTxt = viewModel::exportSpeechAsTxt,
                                onExportPdf = viewModel::exportSpeechAsPdf,
                                onResetConversionState = viewModel::resetConversionState,
                                onOpenPro = openProTab,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(ConverterRoute.TEXT_TO_PDF.routeId) {
                            TextToPdfScreen(
                                conversionState = conversionState,
                                onCreateTextPdf = viewModel::convertPersianTextToPdf,
                                onResetState = viewModel::resetConversionState,
                                onOpenPro = openProTab,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(ConverterRoute.ZIP_TOOLS.routeId) {
                            ZipToolsScreen(
                                conversionState = conversionState,
                                onCreateZip = viewModel::createZip,
                                onExtractZip = viewModel::extractZip,
                                onResetState = viewModel::resetConversionState,
                                onOpenPro = openProTab,
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }
                }
            }
        }
    }
}
