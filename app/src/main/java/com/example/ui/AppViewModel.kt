package com.example.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.AppLanguage
import com.example.data.AppTab
import com.example.data.BookChapter
import com.example.data.BookRepository
import com.example.data.BreathingPhase
import com.example.data.ChapterSearchResult
import com.example.data.CloudSyncRepository
import com.example.data.FsSharedBook
import com.example.data.FsTraining
import com.example.data.FsTrainingContent
import com.example.data.FsTrainingOrder
import com.example.data.GuideTopicId
import com.example.data.LocalizedContent
import com.example.data.MeasurementItem
import com.example.data.PdfLibraryRepository
import com.example.data.PreferencesRepository
import com.example.data.ProgramContent
import com.example.data.ReaderLineSpacing
import com.example.data.ReaderThemeMode
import com.example.data.ReadingProgressItem
import com.example.data.TimerState
import com.example.data.TrainingCloudRepository
import com.example.data.UserPdfEntity
import com.example.data.UserPrefs
import com.example.data.stringsFor
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.example.data.WellnessRepository
import java.io.File

data class MainUiState(
    val userId: String = "",
    val activeTab: AppTab = AppTab.HOME,
    val prefs: UserPrefs = UserPrefs(),
    val completedDayKeys: Set<String> = emptySet(),
    val measurements: List<MeasurementItem> = emptyList(),
    val bookmarkedChapterIds: Set<String> = emptySet(),
    val readingProgress: Map<String, ReadingProgressItem> = emptyMap(),
    val userPdfs: List<UserPdfEntity> = emptyList(),
    val sharedBooks: List<FsSharedBook> = emptyList(),
    val trainings: List<FsTraining> = emptyList(),
    val enrolledTrainingIds: Set<String> = emptySet(),
    val userTrainingOrders: List<FsTrainingOrder> = emptyList(),
    val adminTrainingOrders: List<FsTrainingOrder> = emptyList(),
    val isAdmin: Boolean = false,
    val isImportingPdf: Boolean = false,
    val openPdfId: String? = null,
    val chapters: List<BookChapter> = emptyList(),
    val isLoadingBook: Boolean = true,
    val searchQuery: String = "",
    val searchResults: List<ChapterSearchResult> = emptyList(),
    val showBookmarksOnly: Boolean = false,
    val openReaderChapterId: String? = null,
    val isTimerOpen: Boolean = false,
    val activeGuideModal: GuideTopicId? = null,
    val isSettingsOpen: Boolean = false,
    val toastMessage: String? = null
)

class AppViewModel(
    private val app: Application,
    private val currentUserId: String,
    private val isAdminUser: Boolean,
    private val prefsRepo: PreferencesRepository,
    private val bookRepo: BookRepository,
    private val wellnessRepo: WellnessRepository,
    private val cloudRepo: CloudSyncRepository?,
    private val trainingRepo: TrainingCloudRepository?,
    private val pdfRepo: PdfLibraryRepository
) : ViewModel() {

    val isGuestMode: Boolean = cloudRepo == null || currentUserId == GUEST_USER_ID

    private val _chapters = MutableStateFlow<List<BookChapter>>(emptyList())
    private val _isLoadingBook = MutableStateFlow(true)
    private val _activeTab = MutableStateFlow(AppTab.HOME)
    private val _searchQuery = MutableStateFlow("")
    private val _showBookmarksOnly = MutableStateFlow(false)
    private val _openReaderChapterId = MutableStateFlow<String?>(null)
    private val _openPdfId = MutableStateFlow<String?>(null)
    private val _isImportingPdf = MutableStateFlow(false)
    private val _isTimerOpen = MutableStateFlow(false)
    private val _activeGuideModal = MutableStateFlow<GuideTopicId?>(null)
    private val _isSettingsOpen = MutableStateFlow(false)
    private val _toastMessage = MutableStateFlow<String?>(null)

    private val _timerState = MutableStateFlow(TimerState())
    val timerState: StateFlow<TimerState> = _timerState.asStateFlow()

    private val _openTrainingContent = MutableStateFlow<FsTrainingContent?>(null)
    val openTrainingContent: StateFlow<FsTrainingContent?> = _openTrainingContent.asStateFlow()

    private val _isLoadingTrainingContent = MutableStateFlow(false)
    val isLoadingTrainingContent: StateFlow<Boolean> = _isLoadingTrainingContent.asStateFlow()

    private var timerJob: Job? = null
    private var lastSavedProgress: Pair<String, Int>? = null

    private fun isPureCancellation(error: Throwable): Boolean {
        return error is CancellationException &&
            generateSequence<Throwable>(error) { it.cause }
                .none { it is com.google.firebase.firestore.FirebaseFirestoreException }
    }

    private val safeCloudPrefs = cloudRepo?.observePrefs(currentUserId)
        ?.catch { e ->
            if (isPureCancellation(e)) throw e
            emit(null)
        } ?: flowOf(null)

    private val safeCompletedDays = if (cloudRepo != null) {
        cloudRepo.observeCompletedDays(currentUserId)
            .map { list -> list.map { it.id }.toSet() }
            .catch { e ->
                if (isPureCancellation(e)) throw e
                emit(emptySet())
            }
    } else {
        wellnessRepo.completedDaysFlow.map { list -> list.map { it.dayKey }.toSet() }
    }

    private val safeMeasurements = if (cloudRepo != null) {
        cloudRepo.observeMeasurements(currentUserId)
            .map { list ->
                list.map { dto ->
                    MeasurementItem(
                        id = dto.id,
                        recordedAtMillis = dto.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                        lengthCm = dto.lengthCm.toFloat(),
                        girthCm = dto.girthCm.toFloat(),
                        note = dto.note
                    )
                }
            }
            .catch { e ->
                if (isPureCancellation(e)) throw e
                emit(emptyList())
            }
    } else {
        wellnessRepo.measurementsFlow.map { list ->
            list.map { entity ->
                MeasurementItem(
                    id = entity.id.toString(),
                    recordedAtMillis = entity.recordedAtMillis,
                    lengthCm = entity.lengthCm,
                    girthCm = entity.girthCm,
                    note = entity.note
                )
            }
        }
    }

    private val safeBookmarks = if (cloudRepo != null) {
        cloudRepo.observeBookmarks(currentUserId)
            .map { list -> list.map { it.id }.toSet() }
            .catch { e ->
                if (isPureCancellation(e)) throw e
                emit(emptySet())
            }
    } else {
        wellnessRepo.bookmarksFlow.map { list -> list.map { it.chapterId }.toSet() }
    }

    private val safeProgress = if (cloudRepo != null) {
        cloudRepo.observeReadingProgress(currentUserId)
            .map { list ->
                list.associate { dto ->
                    dto.id to ReadingProgressItem(
                        chapterId = dto.id,
                        lastBlockIndex = dto.lastBlockIndex.toInt(),
                        totalBlocks = dto.totalBlocks.toInt().coerceAtLeast(1)
                    )
                }
            }
            .catch { e ->
                if (isPureCancellation(e)) throw e
                emit(emptyMap())
            }
    } else {
        wellnessRepo.readingProgressFlow.map { list ->
            list.associate { entity ->
                entity.chapterId to ReadingProgressItem(
                    chapterId = entity.chapterId,
                    lastBlockIndex = entity.lastBlockIndex,
                    totalBlocks = entity.totalBlocks.coerceAtLeast(1)
                )
            }
        }
    }

    private val safeSharedBooks = cloudRepo?.observeSharedBooks(currentUserId)
        ?.catch { e ->
            if (isPureCancellation(e)) throw e
            emit(emptyList())
        } ?: flowOf(emptyList())

    private val safeTrainings = trainingRepo?.observePublishedTrainings(currentUserId)
        ?.catch { e ->
            if (isPureCancellation(e)) throw e
            emit(emptyList())
        } ?: flowOf(emptyList())

    private val safeEnrollments = trainingRepo?.observeUserEnrollments(currentUserId)
        ?.catch { e ->
            if (isPureCancellation(e)) throw e
            emit(emptySet())
        } ?: flowOf(emptySet())

    private val safeUserOrders = trainingRepo?.observeUserOrders(currentUserId)
        ?.catch { e ->
            if (isPureCancellation(e)) throw e
            emit(emptyList())
        } ?: flowOf(emptyList())

    private val safeAdminOrders = if (trainingRepo != null && isAdminUser) {
        trainingRepo.observeAllOrdersForAdmin(currentUserId)
            .catch { e ->
                if (isPureCancellation(e)) throw e
                emit(emptyList())
            }
    } else {
        flowOf(emptyList())
    }

    private val trainingBundleFlow = combine(
        safeTrainings,
        safeEnrollments,
        safeUserOrders,
        safeAdminOrders
    ) { trainings, enrollments, userOrders, adminOrders ->
        TrainingBundle(trainings, enrollments, userOrders, adminOrders)
    }

    private val mergedPrefsFlow = combine(
        prefsRepo.prefsFlow,
        safeCloudPrefs
    ) { local, cloud ->
        cloud ?: local
    }

    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    private val searchResultsFlow: StateFlow<List<ChapterSearchResult>> = combine(
        _chapters,
        _searchQuery
    ) { chapters, query -> chapters to query }
        .debounce { (_, query) -> if (query.isBlank()) 0L else 180L }
        .mapLatest { (chapters, query) ->
            if (query.isBlank() || chapters.isEmpty()) emptyList()
            else bookRepo.searchChapters(chapters, query)
        }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val uiState: StateFlow<MainUiState> = combine(
        combine(
            mergedPrefsFlow,
            safeCompletedDays,
            safeMeasurements,
            safeBookmarks,
            safeProgress
        ) { prefs, days, measurements, bookmarks, progress ->
            CloudBundle(prefs, days, measurements, bookmarks, progress)
        },
        combine(
            _activeTab,
            _chapters,
            _isLoadingBook,
            _searchQuery,
            _showBookmarksOnly,
            searchResultsFlow
        ) { values ->
            @Suppress("UNCHECKED_CAST")
            BookUiBundle(
                tab = values[0] as AppTab,
                chapters = values[1] as List<BookChapter>,
                loading = values[2] as Boolean,
                query = values[3] as String,
                bookmarksOnly = values[4] as Boolean,
                results = values[5] as List<ChapterSearchResult>
            )
        },
        combine(
            _openReaderChapterId,
            _openPdfId,
            _isImportingPdf,
            pdfRepo.pdfsFlow,
            safeSharedBooks
        ) { readerId, pdfId, importing, pdfs, sharedBooks ->
            PdfBundle(readerId, pdfId, importing, pdfs, sharedBooks)
        },
        combine(
            _isTimerOpen,
            _activeGuideModal,
            _isSettingsOpen,
            _toastMessage
        ) { timerOpen, guideId, settingsOpen, toast ->
            OverlayBundle(timerOpen, guideId, settingsOpen, toast)
        },
        trainingBundleFlow
    ) { cloud, bookUi, pdfs, overlay, trainingBundle ->
        MainUiState(
            userId = currentUserId,
            activeTab = bookUi.tab,
            prefs = cloud.prefs,
            completedDayKeys = cloud.dayKeys,
            measurements = cloud.measurements,
            bookmarkedChapterIds = cloud.bookmarkIds,
            readingProgress = cloud.progressMap,
            userPdfs = pdfs.pdfs,
            sharedBooks = pdfs.sharedBooks,
            trainings = trainingBundle.trainings,
            enrolledTrainingIds = trainingBundle.enrolledIds,
            userTrainingOrders = trainingBundle.userOrders,
            adminTrainingOrders = trainingBundle.adminOrders,
            isAdmin = isAdminUser,
            isImportingPdf = pdfs.importing,
            openPdfId = pdfs.openPdfId,
            chapters = bookUi.chapters,
            isLoadingBook = bookUi.loading,
            searchQuery = bookUi.query,
            searchResults = if (bookUi.query.isBlank()) emptyList() else bookUi.results,
            showBookmarksOnly = bookUi.bookmarksOnly,
            openReaderChapterId = pdfs.openChapterId,
            isTimerOpen = overlay.timerOpen,
            activeGuideModal = overlay.guideId,
            isSettingsOpen = overlay.settingsOpen,
            toastMessage = overlay.toast
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState(userId = currentUserId, isAdmin = isAdminUser)
    )

    init {
        viewModelScope.launch {
            val loaded = bookRepo.loadChapters()
            _chapters.value = loaded
            _isLoadingBook.value = false
        }
        if (cloudRepo != null) {
            viewModelScope.launch {
                val localPrefs = prefsRepo.prefsFlow.first()
                // Ensure cloud settings doc exists on first login
                cloudRepo.saveFullPrefsIfMissing(localPrefs)
                migrateLocalGuestDataIfNeeded(cloudRepo)
            }
        }
    }

    private suspend fun migrateLocalGuestDataIfNeeded(remote: CloudSyncRepository) {
        val localDays = wellnessRepo.completedDaysFlow.first()
        val localMeasurements = wellnessRepo.measurementsFlow.first()
        val localBookmarks = wellnessRepo.bookmarksFlow.first()
        val localProgress = wellnessRepo.readingProgressFlow.first()

        if (localDays.isEmpty() && localMeasurements.isEmpty() &&
            localBookmarks.isEmpty() && localProgress.isEmpty()
        ) return

        var allOk = true
        for (day in localDays) {
            val res = remote.setCompletedDay(day.dayKey, day.weekNumber, day.dayIndex, true)
            if (res.isFailure) allOk = false
        }
        for (m in localMeasurements) {
            val res = remote.addMeasurement(m.lengthCm, m.girthCm, m.note)
            if (res.isFailure) allOk = false
        }
        for (b in localBookmarks) {
            val res = remote.setBookmark(b.chapterId, true)
            if (res.isFailure) allOk = false
        }
        for (p in localProgress) {
            val res = remote.saveReadingProgress(p.chapterId, p.lastBlockIndex, p.totalBlocks)
            if (res.isFailure) allOk = false
        }
        if (allOk) {
            wellnessRepo.clearAllLocalData()
            _toastMessage.value = currentStrings().guestLinkedToast
        }
    }

    private fun currentStrings() = stringsFor(uiState.value.prefs.language)

    fun selectTab(tab: AppTab) {
        _activeTab.value = tab
    }

    fun openGuide(topicId: GuideTopicId) {
        _activeGuideModal.value = topicId
    }

    fun closeGuide() {
        _activeGuideModal.value = null
    }

    fun openSettings() {
        _isSettingsOpen.value = true
    }

    fun closeSettings() {
        _isSettingsOpen.value = false
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun acceptDisclaimer() {
        viewModelScope.launch {
            prefsRepo.setDisclaimerAccepted(true)
            cloudRepo?.updatePrefsField(mapOf("disclaimerAccepted" to true), uiState.value.prefs.copy(disclaimerAccepted = true))
        }
    }

    // PDF Library (private on-device storage)
    fun getPdfThumbFile(thumbFileName: String): File? = pdfRepo.getThumbFile(thumbFileName)

    fun importPdf(uri: Uri) {
        if (_isImportingPdf.value) return
        viewModelScope.launch {
            _isImportingPdf.value = true
            val result = pdfRepo.importPdf(uri)
            _isImportingPdf.value = false
            result.onSuccess { pdf ->
                _toastMessage.value = currentStrings().pdfImportSuccess(pdf.title)
                _openPdfId.value = pdf.id
            }.onFailure {
                _toastMessage.value = currentStrings().pdfImportError
            }
        }
    }

    fun openPdf(pdfId: String) {
        _openReaderChapterId.value = null
        _openPdfId.value = pdfId
    }

    fun closePdfReader() {
        _openPdfId.value = null
    }

    suspend fun renderPdfPage(pdf: UserPdfEntity, pageIndex: Int, targetWidthPx: Int): Bitmap? =
        pdfRepo.renderPage(pdf, pageIndex, targetWidthPx)

    fun updatePdfPage(pdfId: String, pageIndex: Int) {
        viewModelScope.launch {
            pdfRepo.updateCurrentPage(pdfId, pageIndex)
        }
    }

    fun togglePdfBookmark(pdf: UserPdfEntity, pageIndex: Int) {
        viewModelScope.launch {
            val before = pdf.bookmarkedPages.contains(pageIndex)
            pdfRepo.toggleBookmarkPage(pdf, pageIndex)
            _toastMessage.value = if (before) currentStrings().bookmarkRemovedToast else currentStrings().bookmarkAddedToast
        }
    }

    fun deletePdf(pdf: UserPdfEntity) {
        if (!isAdminUser) return
        viewModelScope.launch {
            if (_openPdfId.value == pdf.id) _openPdfId.value = null
            pdfRepo.deletePdf(pdf)
            _toastMessage.value = currentStrings().pdfDeletedToast
        }
    }

    fun addSharedBook(title: String, pdfUrl: String, description: String) {
        val remote = cloudRepo ?: return
        if (!isAdminUser) return
        viewModelScope.launch {
            val res = remote.addSharedBook(title, pdfUrl, description)
            if (res.isSuccess) {
                _toastMessage.value = currentStrings().sharedBookSavedToast
            } else {
                _toastMessage.value = res.exceptionOrNull()?.localizedMessage ?: currentStrings().sharedBookUrlError
            }
        }
    }

    fun deleteSharedBook(bookId: String) {
        val remote = cloudRepo ?: return
        if (!isAdminUser) return
        viewModelScope.launch {
            val res = remote.deleteSharedBook(bookId)
            if (res.isSuccess) {
                _toastMessage.value = currentStrings().sharedBookDeletedToast
            }
        }
    }

    // Paid Trainings
    fun createTraining(
        title: String,
        subtitle: String,
        description: String,
        priceSom: Double,
        lessonCount: Int,
        durationText: String,
        paymentInfo: String,
        lessonText: String,
        contentUrl: String
    ) {
        val repo = trainingRepo ?: return
        if (!isAdminUser) return
        viewModelScope.launch {
            val res = repo.createTraining(
                title = title,
                subtitle = subtitle,
                description = description,
                priceSom = priceSom,
                lessonCount = lessonCount,
                durationText = durationText,
                paymentInfo = paymentInfo,
                lessonText = lessonText,
                contentUrl = contentUrl
            )
            if (res.isSuccess) {
                _toastMessage.value = currentStrings().trainingSavedToast
            } else {
                _toastMessage.value = res.exceptionOrNull()?.localizedMessage ?: currentStrings().invalidNumberError
            }
        }
    }

    fun deleteTraining(trainingId: String) {
        val repo = trainingRepo ?: return
        if (!isAdminUser) return
        viewModelScope.launch {
            val res = repo.deleteTraining(trainingId)
            if (res.isSuccess) {
                _toastMessage.value = currentStrings().trainingDeletedToast
            }
        }
    }

    fun submitTrainingOrder(training: FsTraining, userEmail: String, userName: String, paymentNote: String) {
        val repo = trainingRepo ?: return
        viewModelScope.launch {
            val res = repo.submitTrainingOrder(training, userEmail, userName, paymentNote)
            if (res.isSuccess) {
                _toastMessage.value = currentStrings().trainingRequestSentToast
            }
        }
    }

    fun loadTrainingContent(trainingId: String) {
        val repo = trainingRepo ?: return
        viewModelScope.launch {
            _isLoadingTrainingContent.value = true
            _openTrainingContent.value = null
            val res = repo.getTrainingContent(trainingId)
            _openTrainingContent.value = res.getOrNull()
            _isLoadingTrainingContent.value = false
        }
    }

    fun clearTrainingContent() {
        _openTrainingContent.value = null
        _isLoadingTrainingContent.value = false
    }

    fun approveTrainingOrder(order: FsTrainingOrder) {
        val repo = trainingRepo ?: return
        if (!isAdminUser) return
        viewModelScope.launch {
            val res = repo.approveTrainingOrder(order)
            if (res.isSuccess) {
                _toastMessage.value = currentStrings().trainingApprovedToast
            }
        }
    }

    fun rejectTrainingOrder(order: FsTrainingOrder) {
        val repo = trainingRepo ?: return
        if (!isAdminUser) return
        viewModelScope.launch {
            val res = repo.rejectTrainingOrder(order)
            if (res.isSuccess) {
                _toastMessage.value = currentStrings().trainingRejectedToast
            }
        }
    }

    // Built-in Book & Reader
    fun updateSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun toggleBookmarksFilter(onlyBookmarks: Boolean) {
        _showBookmarksOnly.value = onlyBookmarks
    }

    fun openChapter(chapterId: String) {
        _openPdfId.value = null
        _openReaderChapterId.value = chapterId
        viewModelScope.launch {
            prefsRepo.setLastChapterId(chapterId)
            cloudRepo?.updatePrefsField(
                mapOf("lastReadChapterId" to chapterId.take(64)),
                uiState.value.prefs.copy(lastReadChapterId = chapterId)
            )
        }
    }

    fun closeReader() {
        _openReaderChapterId.value = null
    }

    fun toggleBookmark(chapterId: String) {
        val current = uiState.value.bookmarkedChapterIds.contains(chapterId)
        viewModelScope.launch {
            if (cloudRepo != null) {
                val res = cloudRepo.setBookmark(chapterId, !current)
                if (res.isSuccess) {
                    _toastMessage.value = if (current) currentStrings().bookmarkRemovedToast else currentStrings().bookmarkAddedToast
                }
            } else {
                wellnessRepo.toggleBookmark(chapterId, current)
                _toastMessage.value = if (current) currentStrings().bookmarkRemovedToast else currentStrings().bookmarkAddedToast
            }
        }
    }

    fun saveReadingPosition(chapterId: String, lastBlockIndex: Int, totalBlocks: Int) {
        val currentStored = uiState.value.readingProgress[chapterId]?.lastBlockIndex
        if (currentStored == lastBlockIndex) return
        val nextPair = chapterId to lastBlockIndex
        if (lastSavedProgress == nextPair) return
        lastSavedProgress = nextPair
        viewModelScope.launch {
            if (cloudRepo != null) {
                cloudRepo.saveReadingProgress(chapterId, lastBlockIndex, totalBlocks)
            } else {
                wellnessRepo.saveReadingProgress(chapterId, lastBlockIndex, totalBlocks)
            }
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            prefsRepo.setLanguage(language)
            cloudRepo?.updatePrefsField(
                mapOf("language" to language.name),
                uiState.value.prefs.copy(language = language)
            )
        }
    }

    fun setReaderFontSize(sizeSp: Float) {
        val safe = sizeSp.coerceIn(13f, 24f)
        viewModelScope.launch {
            prefsRepo.setReaderFontSize(safe)
            cloudRepo?.updatePrefsField(
                mapOf("readerFontSizeSp" to safe.toDouble()),
                uiState.value.prefs.copy(readerFontSizeSp = safe)
            )
        }
    }

    fun setReaderTheme(theme: ReaderThemeMode) {
        viewModelScope.launch {
            prefsRepo.setReaderTheme(theme)
            cloudRepo?.updatePrefsField(
                mapOf("readerTheme" to theme.name),
                uiState.value.prefs.copy(readerTheme = theme)
            )
        }
    }

    fun setReaderUseSerif(useSerif: Boolean) {
        viewModelScope.launch {
            prefsRepo.setReaderUseSerif(useSerif)
            cloudRepo?.updatePrefsField(
                mapOf("readerUseSerif" to useSerif),
                uiState.value.prefs.copy(readerUseSerif = useSerif)
            )
        }
    }

    fun setReaderLineSpacing(spacing: ReaderLineSpacing) {
        viewModelScope.launch {
            prefsRepo.setReaderLineSpacing(spacing)
            cloudRepo?.updatePrefsField(
                mapOf("readerLineSpacing" to spacing.name),
                uiState.value.prefs.copy(readerLineSpacing = spacing)
            )
        }
    }

    // Schedule & Journal
    fun toggleScheduleDay(weekNumber: Int, dayIndex: Int) {
        val key = "w${weekNumber}_d${dayIndex}"
        val done = uiState.value.completedDayKeys.contains(key)
        viewModelScope.launch {
            if (cloudRepo != null) {
                cloudRepo.setCompletedDay(key, weekNumber, dayIndex, !done)
            } else {
                wellnessRepo.toggleCompletedDay(weekNumber, dayIndex, done)
            }
        }
    }

    fun addMeasurement(lengthCm: Float, girthCm: Float, note: String) {
        viewModelScope.launch {
            if (cloudRepo != null) {
                val res = cloudRepo.addMeasurement(lengthCm, girthCm, note)
                if (res.isSuccess) {
                    _toastMessage.value = currentStrings().measurementSavedToast
                }
            } else {
                wellnessRepo.addMeasurement(lengthCm, girthCm, note)
                _toastMessage.value = currentStrings().measurementSavedToast
            }
        }
    }

    fun deleteMeasurement(id: String) {
        viewModelScope.launch {
            if (cloudRepo != null) {
                val res = cloudRepo.deleteMeasurement(id)
                if (res.isSuccess) {
                    _toastMessage.value = currentStrings().measurementDeletedToast
                }
            } else {
                id.toLongOrNull()?.let { localId ->
                    wellnessRepo.deleteMeasurement(localId)
                    _toastMessage.value = currentStrings().measurementDeletedToast
                }
            }
        }
    }

    // Theme & Settings
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            prefsRepo.setThemeMode(mode)
            cloudRepo?.updatePrefsField(
                mapOf("themeMode" to mode.name),
                uiState.value.prefs.copy(themeMode = mode)
            )
        }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setSoundEnabled(enabled)
            cloudRepo?.updatePrefsField(
                mapOf("soundEnabled" to enabled),
                uiState.value.prefs.copy(soundEnabled = enabled)
            )
        }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setVibrationEnabled(enabled)
            cloudRepo?.updatePrefsField(
                mapOf("vibrationEnabled" to enabled),
                uiState.value.prefs.copy(vibrationEnabled = enabled)
            )
        }
    }

    fun resetAllData() {
        lastSavedProgress = null
        viewModelScope.launch {
            if (cloudRepo != null) {
                val res = cloudRepo.clearAllUserData()
                if (res.isSuccess) {
                    _toastMessage.value = currentStrings().dataClearedToast
                }
            } else {
                wellnessRepo.clearAllLocalData()
                _toastMessage.value = currentStrings().dataClearedToast
            }
        }
    }

    // Timer controls
    fun openTimerAtStep(stepIndex: Int, autoChain: Boolean = false) {
        stopTimerJob()
        val safeIdx = stepIndex.coerceIn(0, ProgramContent.EXERCISES.lastIndex)
        val total = ProgramContent.EXERCISES[safeIdx].durationMinutes * 60
        _timerState.value = TimerState(
            activeStepIndex = safeIdx,
            secondsLeft = total,
            totalSeconds = total,
            isRunning = false,
            autoChain = autoChain,
            sessionCompleted = false,
            isBreathingMode = false
        )
        _isTimerOpen.value = true
    }

    fun openBreathingTimer() {
        stopTimerJob()
        _timerState.value = TimerState(
            isBreathingMode = true,
            breathingPhase = BreathingPhase.INHALE,
            breathingSecondsLeft = BreathingPhase.INHALE.durationSec,
            breathingCycleCount = 0,
            isRunning = false
        )
        _isTimerOpen.value = true
    }

    fun closeTimer() {
        stopTimerJob()
        _timerState.update { it.copy(isRunning = false) }
        _isTimerOpen.value = false
    }

    fun selectTimerStep(stepIndex: Int) {
        stopTimerJob()
        val safeIdx = stepIndex.coerceIn(0, ProgramContent.EXERCISES.lastIndex)
        val total = ProgramContent.EXERCISES[safeIdx].durationMinutes * 60
        _timerState.update {
            it.copy(
                activeStepIndex = safeIdx,
                secondsLeft = total,
                totalSeconds = total,
                isRunning = false,
                sessionCompleted = false,
                isBreathingMode = false
            )
        }
    }

    fun toggleAutoChain() {
        _timerState.update { it.copy(autoChain = !it.autoChain) }
    }

    fun toggleTimerRunning() {
        val current = _timerState.value
        if (current.isRunning) {
            stopTimerJob()
            _timerState.update { it.copy(isRunning = false) }
        } else {
            if (current.isBreathingMode) {
                startBreathingJob()
            } else {
                if (current.secondsLeft <= 0) resetTimer()
                startWorkoutTimerJob()
            }
        }
    }

    fun resetTimer() {
        stopTimerJob()
        val current = _timerState.value
        if (current.isBreathingMode) {
            _timerState.value = current.copy(
                isRunning = false,
                breathingPhase = BreathingPhase.INHALE,
                breathingSecondsLeft = BreathingPhase.INHALE.durationSec,
                breathingCycleCount = 0
            )
        } else {
            val total = ProgramContent.EXERCISES[current.activeStepIndex].durationMinutes * 60
            _timerState.value = current.copy(
                secondsLeft = total,
                totalSeconds = total,
                isRunning = false,
                sessionCompleted = false
            )
        }
    }

    fun logCompletedSession() {
        viewModelScope.launch {
            val existing = uiState.value.completedDayKeys
            val lang = uiState.value.prefs.language
            val s = stringsFor(lang)
            var marked: Pair<Int, Int>? = null
            outer@ for (week in ProgramContent.WEEKS) {
                for (day in week.workoutDayIndices.sorted()) {
                    val key = "w${week.weekNumber}_d$day"
                    if (key !in existing) {
                        if (cloudRepo != null) {
                            cloudRepo.setCompletedDay(key, week.weekNumber, day, true)
                        } else {
                            wellnessRepo.toggleCompletedDay(week.weekNumber, day, false)
                        }
                        marked = week.weekNumber to day
                        break@outer
                    }
                }
            }
            _toastMessage.value = if (marked != null) {
                s.timerLoggedToast(marked.first, LocalizedContent.dayShortNames(lang)[marked.second])
            } else {
                s.timerAllDoneToast
            }
            closeTimer()
        }
    }

    private fun startWorkoutTimerJob() {
        stopTimerJob()
        _timerState.update { it.copy(isRunning = true, sessionCompleted = false) }
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val st = _timerState.value
                if (!st.isRunning || st.isBreathingMode) break
                val next = st.secondsLeft - 1
                if (next > 0) {
                    _timerState.update { it.copy(secondsLeft = next) }
                } else {
                    if (st.autoChain && st.activeStepIndex < ProgramContent.EXERCISES.lastIndex) {
                        playCue(isFinal = false)
                        val nextIdx = st.activeStepIndex + 1
                        val nextTotal = ProgramContent.EXERCISES[nextIdx].durationMinutes * 60
                        _timerState.update {
                            it.copy(
                                activeStepIndex = nextIdx,
                                secondsLeft = nextTotal,
                                totalSeconds = nextTotal,
                                isRunning = true
                            )
                        }
                    } else {
                        playCue(isFinal = true)
                        _timerState.update {
                            it.copy(secondsLeft = 0, isRunning = false, sessionCompleted = true)
                        }
                        break
                    }
                }
            }
        }
    }

    private fun startBreathingJob() {
        stopTimerJob()
        _timerState.update { it.copy(isRunning = true) }
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val st = _timerState.value
                if (!st.isRunning || !st.isBreathingMode) break
                val next = st.breathingSecondsLeft - 1
                if (next > 0) {
                    _timerState.update { it.copy(breathingSecondsLeft = next) }
                } else {
                    val nextPhase = when (st.breathingPhase) {
                        BreathingPhase.INHALE -> BreathingPhase.HOLD
                        BreathingPhase.HOLD -> BreathingPhase.EXHALE
                        BreathingPhase.EXHALE -> BreathingPhase.INHALE
                    }
                    val nextCycles = if (st.breathingPhase == BreathingPhase.EXHALE) {
                        st.breathingCycleCount + 1
                    } else {
                        st.breathingCycleCount
                    }
                    playCue(isFinal = false)
                    _timerState.update {
                        it.copy(
                            breathingPhase = nextPhase,
                            breathingSecondsLeft = nextPhase.durationSec,
                            breathingCycleCount = nextCycles
                        )
                    }
                }
            }
        }
    }

    private fun stopTimerJob() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun playCue(isFinal: Boolean) {
        val prefs = uiState.value.prefs
        val sound = prefs.soundEnabled
        val vibrate = prefs.vibrationEnabled
        if (!sound && !vibrate) return

        viewModelScope.launch(Dispatchers.Default) {
            if (sound) {
                runCatching {
                    val tone = if (isFinal) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_BEEP
                    val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75)
                    tg.startTone(tone, if (isFinal) 420 else 200)
                    delay(600)
                    runCatching { tg.release() }
                }
            }
            if (vibrate) {
                runCatching {
                    val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val vm = app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                        vm.defaultVibrator
                    } else {
                        @Suppress("DEPRECATION")
                        app.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                    }
                    val duration = if (isFinal) 350L else 130L
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        vibrator.vibrate(VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE))
                    } else {
                        @Suppress("DEPRECATION")
                        vibrator.vibrate(duration)
                    }
                }
            }
        }
    }

    override fun onCleared() {
        stopTimerJob()
        super.onCleared()
    }

    private data class CloudBundle(
        val prefs: UserPrefs,
        val dayKeys: Set<String>,
        val measurements: List<MeasurementItem>,
        val bookmarkIds: Set<String>,
        val progressMap: Map<String, ReadingProgressItem>
    )

    private data class BookUiBundle(
        val tab: AppTab,
        val chapters: List<BookChapter>,
        val loading: Boolean,
        val query: String,
        val bookmarksOnly: Boolean,
        val results: List<ChapterSearchResult>
    )

    private data class PdfBundle(
        val openChapterId: String?,
        val openPdfId: String?,
        val importing: Boolean,
        val pdfs: List<UserPdfEntity>,
        val sharedBooks: List<FsSharedBook>
    )

    private data class OverlayBundle(
        val timerOpen: Boolean,
        val guideId: GuideTopicId?,
        val settingsOpen: Boolean,
        val toast: String?
    )

    private data class TrainingBundle(
        val trainings: List<FsTraining>,
        val enrolledIds: Set<String>,
        val userOrders: List<FsTrainingOrder>,
        val adminOrders: List<FsTrainingOrder>
    )

    class Factory(
        private val application: Application,
        private val userId: String,
        private val isAdmin: Boolean = false
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val db = AppDatabase.getInstance(application)
            val prefsRepo = PreferencesRepository(application)
            val bookRepo = BookRepository(application)
            val isGuest = userId == GUEST_USER_ID
            return AppViewModel(
                app = application,
                currentUserId = userId,
                isAdminUser = !isGuest && isAdmin,
                prefsRepo = prefsRepo,
                bookRepo = bookRepo,
                wellnessRepo = WellnessRepository(db.wellnessDao(), prefsRepo, bookRepo),
                cloudRepo = if (isGuest) null else CloudSyncRepository(application),
                trainingRepo = if (isGuest) null else TrainingCloudRepository(application),
                pdfRepo = PdfLibraryRepository(application, db.wellnessDao())
            ) as T
        }
    }

    companion object {
        const val GUEST_USER_ID = "guest_local"
    }
}
