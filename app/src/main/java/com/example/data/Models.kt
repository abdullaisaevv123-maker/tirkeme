package com.example.data

import com.example.ui.theme.ThemeMode

enum class AppLanguage(val code: String, val nativeLabel: String) {
    KY("KY", "Кыргызча"),
    RU("RU", "Русский"),
    UZ("UZ", "O'zbekcha")
}

enum class AppTab(val label: String) {
    HOME("Башкы"),
    BOOK("Китеп"),
    TRAININGS("Тренингдер"),
    SCHEDULE("График"),
    PROFILE("Профиль")
}

enum class GuideTopicId {
    IDEA, LEVEL, SAFETY
}

enum class ExerciseId(val stepIndex: Int) {
    WARMUP(0),
    STRETCH(1),
    JELQ(2),
    KEGEL(3)
}

enum class ReaderThemeMode(val label: String) {
    LIGHT("Жарык"),
    SEPIA("Сепия"),
    DARK("Түнкү")
}

enum class ReaderLineSpacing(val label: String, val multiplier: Float) {
    COMPACT("Тыгыз", 1.45f),
    COMFORT("Ыңгайлуу", 1.68f),
    WIDE("Кенен", 1.92f)
}

data class MeasurementItem(
    val id: String,
    val recordedAtMillis: Long,
    val lengthCm: Float,
    val girthCm: Float,
    val note: String = ""
)

data class ReadingProgressItem(
    val chapterId: String,
    val lastBlockIndex: Int,
    val totalBlocks: Int
)

data class ExerciseInfo(
    val id: ExerciseId,
    val title: String,
    val shortTitle: String,
    val durationMinutes: Int,
    val levelRange: String,
    val summary: String,
    val steps: List<String>,
    val tip: String,
    val isOptional: Boolean = false
)

data class GuideItem(
    val id: GuideTopicId,
    val title: String,
    val subtitle: String,
    val badge: String,
    val bullets: List<String>,
    val warningText: String? = null
)

data class WeekSchedule(
    val weekNumber: Int,
    val title: String,
    val jelqRange: String,
    val guidance: String,
    val workoutDayIndices: Set<Int> = setOf(0, 2, 4) // Mon, Wed, Fri
)

sealed class BookBlock {
    data class Heading(val text: String) : BookBlock()
    data class Page(val label: String) : BookBlock()
    data class Paragraph(val text: String) : BookBlock()
}

data class BookChapter(
    val id: String,
    val order: Int,
    val title: String,
    val subtitle: String,
    val pageRange: String,
    val readMinutes: Int,
    val blocks: List<BookBlock>
)

data class ChapterSearchResult(
    val chapter: BookChapter,
    val matchCount: Int,
    val snippet: String
)

data class UserPrefs(
    val language: AppLanguage = AppLanguage.KY,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val readerFontSizeSp: Float = 16f,
    val readerTheme: ReaderThemeMode = ReaderThemeMode.LIGHT,
    val readerUseSerif: Boolean = true,
    val readerLineSpacing: ReaderLineSpacing = ReaderLineSpacing.COMFORT,
    val lastReadChapterId: String = "intro",
    val disclaimerAccepted: Boolean = false
)

data class TimerState(
    val activeStepIndex: Int = 0,
    val secondsLeft: Int = 10 * 60,
    val totalSeconds: Int = 10 * 60,
    val isRunning: Boolean = false,
    val autoChain: Boolean = true,
    val sessionCompleted: Boolean = false,
    val isBreathingMode: Boolean = false,
    val breathingPhase: BreathingPhase = BreathingPhase.INHALE,
    val breathingSecondsLeft: Int = 4,
    val breathingCycleCount: Int = 0
)

enum class BreathingPhase(val label: String, val hint: String, val durationSec: Int) {
    INHALE("Дем алыңыз", "Мурдуңуз менен жай", 4),
    HOLD("Кармап туруңуз", "Тынч бошоңдоп", 7),
    EXHALE("Чыгарыңыз", "Оозуңуз менен акырын", 8)
}
