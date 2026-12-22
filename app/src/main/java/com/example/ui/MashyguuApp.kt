package com.example.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppTab
import com.example.data.LocalAppStrings
import com.example.data.LocalizedContent
import com.example.ui.components.GuideDetailSheet
import com.example.ui.components.SettingsSheet
import com.example.ui.screens.BookLibraryScreen
import com.example.ui.screens.BookReaderScreen
import com.example.ui.screens.ExercisesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PdfReaderScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.TimerScreen

@Composable
fun MashyguuApp(
    viewModel: AppViewModel,
    userEmail: String,
    userDisplayName: String,
    isGuest: Boolean = false,
    isConnectingGoogle: Boolean = false,
    connectGoogleError: String? = null,
    onConnectGoogle: () -> Unit = {},
    githubRepoUrl: String = "",
    onSaveGithubRepoUrl: (String) -> Unit = {},
    isCheckingUpdates: Boolean = false,
    updateStatusMessage: String? = null,
    updateStatusIsError: Boolean = false,
    onCheckUpdatesNow: (String) -> Unit = {},
    onSignOut: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val s = LocalAppStrings.current

    LaunchedEffect(uiState.toastMessage) {
        val msg = uiState.toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearToast()
    }

    val openChapter = remember(uiState.openReaderChapterId, uiState.chapters) {
        uiState.openReaderChapterId?.let { id -> uiState.chapters.find { it.id == id } }
    }
    val openPdf = remember(uiState.openPdfId, uiState.userPdfs) {
        uiState.openPdfId?.let { id -> uiState.userPdfs.find { it.id == id } }
    }

    val isFullScreenOverlay = openPdf != null || openChapter != null || uiState.isTimerOpen

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            openPdf != null -> {
                key(openPdf.id) {
                    PdfReaderScreen(
                        pdf = openPdf,
                        readerTheme = uiState.prefs.readerTheme,
                        renderPage = { pageIdx, widthPx -> viewModel.renderPdfPage(openPdf, pageIdx, widthPx) },
                        onPageChanged = { pageIdx -> viewModel.updatePdfPage(openPdf.id, pageIdx) },
                        onToggleBookmark = { pageIdx -> viewModel.togglePdfBookmark(openPdf, pageIdx) },
                        onBack = { viewModel.closePdfReader() }
                    )
                }
            }

            openChapter != null -> {
                key(openChapter.id) {
                    BookReaderScreen(
                        chapter = openChapter,
                        allChapters = uiState.chapters,
                        prefs = uiState.prefs,
                        isBookmarked = uiState.bookmarkedChapterIds.contains(openChapter.id),
                        initialBlockIndex = uiState.readingProgress[openChapter.id]?.lastBlockIndex ?: 0,
                        onBack = { viewModel.closeReader() },
                        onOpenChapter = { viewModel.openChapter(it) },
                        onToggleBookmark = { viewModel.toggleBookmark(openChapter.id) },
                        onSaveProgress = { lastIdx, total -> viewModel.saveReadingPosition(openChapter.id, lastIdx, total) },
                        onFontSizeChange = { viewModel.setReaderFontSize(it) },
                        onReaderThemeChange = { viewModel.setReaderTheme(it) },
                        onUseSerifChange = { viewModel.setReaderUseSerif(it) },
                        onLineSpacingChange = { viewModel.setReaderLineSpacing(it) }
                    )
                }
            }

            uiState.isTimerOpen -> {
                TimerScreen(
                    timerState = timerState,
                    language = uiState.prefs.language,
                    onSelectStep = { viewModel.selectTimerStep(it) },
                    onToggleRunning = { viewModel.toggleTimerRunning() },
                    onReset = { viewModel.resetTimer() },
                    onToggleAutoChain = { viewModel.toggleAutoChain() },
                    onLogCompleted = { viewModel.logCompletedSession() },
                    onClose = { viewModel.closeTimer() }
                )
            }

            else -> {
                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = uiState.activeTab == tab
                                val label = when (tab) {
                                    AppTab.HOME -> s.tabHome
                                    AppTab.EXERCISES -> s.tabExercises
                                    AppTab.SCHEDULE -> s.tabSchedule
                                    AppTab.BOOK -> s.tabBook
                                }
                                val icon = when (tab) {
                                    AppTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
                                    AppTab.EXERCISES -> if (selected) Icons.Filled.FitnessCenter else Icons.Outlined.FitnessCenter
                                    AppTab.SCHEDULE -> if (selected) Icons.Filled.CalendarMonth else Icons.Outlined.CalendarMonth
                                    AppTab.BOOK -> if (selected) Icons.AutoMirrored.Filled.MenuBook else Icons.AutoMirrored.Outlined.MenuBook
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = {
                                        Text(
                                            label,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                    ),
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Crossfade(
                        targetState = uiState.activeTab,
                        label = "mainTabs"
                    ) { tab ->
                        when (tab) {
                            AppTab.HOME -> HomeScreen(
                                uiState = uiState,
                                onStartFullSession = { viewModel.openTimerAtStep(0, autoChain = true) },
                                onOpenBreathing = { viewModel.openBreathingTimer() },
                                onOpenGuide = { viewModel.openGuide(it) },
                                onOpenChapter = { viewModel.openChapter(it) },
                                onOpenSchedule = { viewModel.selectTab(AppTab.SCHEDULE) },
                                onOpenSettings = { viewModel.openSettings() },
                                onDismissDisclaimer = { viewModel.acceptDisclaimer() },
                                contentPadding = innerPadding
                            )

                            AppTab.EXERCISES -> ExercisesScreen(
                                language = uiState.prefs.language,
                                onStartStepTimer = { idx -> viewModel.openTimerAtStep(idx, autoChain = false) },
                                onStartFullSession = { viewModel.openTimerAtStep(0, autoChain = true) },
                                onOpenBreathing = { viewModel.openBreathingTimer() },
                                contentPadding = innerPadding
                            )

                            AppTab.SCHEDULE -> ScheduleScreen(
                                uiState = uiState,
                                onToggleDay = { w, d -> viewModel.toggleScheduleDay(w, d) },
                                onStartFullSession = { viewModel.openTimerAtStep(0, autoChain = true) },
                                onAddMeasurement = { l, g, n -> viewModel.addMeasurement(l, g, n) },
                                onDeleteMeasurement = { id -> viewModel.deleteMeasurement(id) },
                                contentPadding = innerPadding
                            )

                            AppTab.BOOK -> BookLibraryScreen(
                                uiState = uiState,
                                isGuest = isGuest,
                                thumbFileProvider = { viewModel.getPdfThumbFile(it) },
                                onImportPdf = { viewModel.importPdf(it) },
                                onOpenPdf = { viewModel.openPdf(it) },
                                onDeletePdf = { viewModel.deletePdf(it) },
                                onAddSharedBook = { title, url, desc -> viewModel.addSharedBook(title, url, desc) },
                                onDeleteSharedBook = { bookId -> viewModel.deleteSharedBook(bookId) },
                                onSearchChange = { viewModel.updateSearchQuery(it) },
                                onFilterChange = { viewModel.toggleBookmarksFilter(it) },
                                onOpenChapter = { viewModel.openChapter(it) },
                                onToggleBookmark = { viewModel.toggleBookmark(it) },
                                contentPadding = innerPadding
                            )
                        }
                    }
                }
            }
        }

        if (isFullScreenOverlay) {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp)
            )
        }

        uiState.activeGuideModal?.let { topicId ->
            val guideItem = LocalizedContent.guideItems(uiState.prefs.language).find { it.id == topicId }
            if (guideItem != null) {
                GuideDetailSheet(
                    item = guideItem,
                    onDismiss = { viewModel.closeGuide() }
                )
            }
        }

        if (uiState.isSettingsOpen) {
            SettingsSheet(
                prefs = uiState.prefs,
                userEmail = userEmail,
                userDisplayName = userDisplayName,
                isGuest = isGuest,
                isConnectingGoogle = isConnectingGoogle,
                connectGoogleError = connectGoogleError,
                onConnectGoogle = onConnectGoogle,
                githubRepoUrl = githubRepoUrl,
                onSaveGithubRepoUrl = onSaveGithubRepoUrl,
                isCheckingUpdates = isCheckingUpdates,
                updateStatusMessage = updateStatusMessage,
                updateStatusIsError = updateStatusIsError,
                onCheckUpdatesNow = onCheckUpdatesNow,
                onLanguageChange = { viewModel.setLanguage(it) },
                onThemeChange = { viewModel.setThemeMode(it) },
                onSoundChange = { viewModel.setSoundEnabled(it) },
                onVibrationChange = { viewModel.setVibrationEnabled(it) },
                onSignOut = {
                    viewModel.closeSettings()
                    onSignOut()
                },
                onResetData = { viewModel.resetAllData() },
                onDismiss = { viewModel.closeSettings() }
            )
        }
    }
}
