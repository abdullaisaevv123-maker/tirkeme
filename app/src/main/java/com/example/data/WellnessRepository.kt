package com.example.data

import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow

class WellnessRepository(
    private val dao: WellnessDao,
    private val prefsRepo: PreferencesRepository,
    private val bookRepo: BookRepository
) {
    val prefsFlow: Flow<UserPrefs> = prefsRepo.prefsFlow
    val completedDaysFlow: Flow<List<CompletedDayEntity>> = dao.observeCompletedDays()
    val measurementsFlow: Flow<List<MeasurementEntity>> = dao.observeMeasurements()
    val bookmarksFlow: Flow<List<BookmarkEntity>> = dao.observeBookmarks()
    val readingProgressFlow: Flow<List<ReadingProgressEntity>> = dao.observeReadingProgress()

    suspend fun loadChapters(): List<BookChapter> = bookRepo.loadChapters()
    fun searchChapters(chapters: List<BookChapter>, query: String): List<ChapterSearchResult> =
        bookRepo.searchChapters(chapters, query)

    suspend fun toggleCompletedDay(weekNumber: Int, dayIndex: Int, currentlyCompleted: Boolean) {
        val key = "w${weekNumber}_d${dayIndex}"
        if (currentlyCompleted) {
            dao.removeDayCompleted(key)
        } else {
            dao.markDayCompleted(CompletedDayEntity(dayKey = key, weekNumber = weekNumber, dayIndex = dayIndex))
        }
    }

    suspend fun markNextIncompleteDay(existingKeys: Set<String>): Pair<Int, Int>? {
        for (week in ProgramContent.WEEKS) {
            for (day in week.workoutDayIndices.sorted()) {
                val key = "w${week.weekNumber}_d${day}"
                if (key !in existingKeys) {
                    dao.markDayCompleted(CompletedDayEntity(key, week.weekNumber, day))
                    return week.weekNumber to day
                }
            }
        }
        return null
    }

    suspend fun addMeasurement(lengthCm: Float, girthCm: Float, note: String) {
        dao.insertMeasurement(MeasurementEntity(lengthCm = lengthCm, girthCm = girthCm, note = note.trim()))
    }

    suspend fun deleteMeasurement(id: Long) = dao.deleteMeasurement(id)

    suspend fun toggleBookmark(chapterId: String, isBookmarked: Boolean) {
        if (isBookmarked) dao.removeBookmark(chapterId)
        else dao.addBookmark(BookmarkEntity(chapterId = chapterId))
    }

    suspend fun saveReadingProgress(chapterId: String, lastBlockIndex: Int, totalBlocks: Int) {
        dao.saveReadingProgress(
            ReadingProgressEntity(
                chapterId = chapterId,
                lastBlockIndex = lastBlockIndex,
                totalBlocks = totalBlocks
            )
        )
        prefsRepo.setLastChapterId(chapterId)
    }

    suspend fun setThemeMode(mode: ThemeMode) = prefsRepo.setThemeMode(mode)
    suspend fun setSoundEnabled(enabled: Boolean) = prefsRepo.setSoundEnabled(enabled)
    suspend fun setVibrationEnabled(enabled: Boolean) = prefsRepo.setVibrationEnabled(enabled)
    suspend fun setReaderFontSize(sizeSp: Float) = prefsRepo.setReaderFontSize(sizeSp)
    suspend fun setReaderTheme(theme: ReaderThemeMode) = prefsRepo.setReaderTheme(theme)
    suspend fun setReaderUseSerif(useSerif: Boolean) = prefsRepo.setReaderUseSerif(useSerif)
    suspend fun setReaderLineSpacing(spacing: ReaderLineSpacing) = prefsRepo.setReaderLineSpacing(spacing)
    suspend fun setLastChapterId(id: String) = prefsRepo.setLastChapterId(id)
    suspend fun setDisclaimerAccepted(accepted: Boolean) = prefsRepo.setDisclaimerAccepted(accepted)

    suspend fun clearAllLocalData() {
        dao.clearCompletedDays()
        dao.clearMeasurements()
        dao.clearBookmarks()
        dao.clearReadingProgress()
    }
}
