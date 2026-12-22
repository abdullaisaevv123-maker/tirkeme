package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "mashyguu_prefs")

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("app_language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val READER_FONT_SIZE = floatPreferencesKey("reader_font_size")
        val READER_THEME = stringPreferencesKey("reader_theme")
        val READER_USE_SERIF = booleanPreferencesKey("reader_use_serif")
        val READER_LINE_SPACING = stringPreferencesKey("reader_line_spacing")
        val LAST_CHAPTER_ID = stringPreferencesKey("last_chapter_id")
        val DISCLAIMER_ACCEPTED = booleanPreferencesKey("disclaimer_accepted")
        val GUEST_MODE_ENABLED = booleanPreferencesKey("guest_mode_enabled")
        val GITHUB_REPO_URL = stringPreferencesKey("github_repo_url")
        val DISMISSED_UPDATE_KEY = stringPreferencesKey("dismissed_update_key")
    }

    val prefsFlow: Flow<UserPrefs> = context.dataStore.data.map { p ->
        UserPrefs(
            language = p[Keys.LANGUAGE]?.let { raw -> enumValues<AppLanguage>().firstOrNull { it.name == raw } } ?: AppLanguage.KY,
            themeMode = p[Keys.THEME_MODE]?.let { raw -> enumValues<ThemeMode>().firstOrNull { it.name == raw } } ?: ThemeMode.SYSTEM,
            soundEnabled = p[Keys.SOUND_ENABLED] ?: true,
            vibrationEnabled = p[Keys.VIBRATION_ENABLED] ?: true,
            readerFontSizeSp = (p[Keys.READER_FONT_SIZE] ?: 16f).coerceIn(13f, 24f),
            readerTheme = p[Keys.READER_THEME]?.let { raw -> enumValues<ReaderThemeMode>().firstOrNull { it.name == raw } } ?: ReaderThemeMode.LIGHT,
            readerUseSerif = p[Keys.READER_USE_SERIF] ?: true,
            readerLineSpacing = p[Keys.READER_LINE_SPACING]?.let { raw -> enumValues<ReaderLineSpacing>().firstOrNull { it.name == raw } } ?: ReaderLineSpacing.COMFORT,
            lastReadChapterId = p[Keys.LAST_CHAPTER_ID] ?: "intro",
            disclaimerAccepted = p[Keys.DISCLAIMER_ACCEPTED] ?: false
        )
    }

    val guestModeFlow: Flow<Boolean> = context.dataStore.data.map { p ->
        p[Keys.GUEST_MODE_ENABLED] ?: false
    }

    val githubRepoUrlFlow: Flow<String> = context.dataStore.data.map { p ->
        p[Keys.GITHUB_REPO_URL].orEmpty()
    }

    val dismissedUpdateKeyFlow: Flow<String> = context.dataStore.data.map { p ->
        p[Keys.DISMISSED_UPDATE_KEY].orEmpty()
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VIBRATION_ENABLED] = enabled }
    }

    suspend fun setReaderFontSize(sizeSp: Float) {
        context.dataStore.edit { it[Keys.READER_FONT_SIZE] = sizeSp.coerceIn(13f, 24f) }
    }

    suspend fun setReaderTheme(theme: ReaderThemeMode) {
        context.dataStore.edit { it[Keys.READER_THEME] = theme.name }
    }

    suspend fun setReaderUseSerif(useSerif: Boolean) {
        context.dataStore.edit { it[Keys.READER_USE_SERIF] = useSerif }
    }

    suspend fun setReaderLineSpacing(spacing: ReaderLineSpacing) {
        context.dataStore.edit { it[Keys.READER_LINE_SPACING] = spacing.name }
    }

    suspend fun setLastChapterId(chapterId: String) {
        context.dataStore.edit { it[Keys.LAST_CHAPTER_ID] = chapterId }
    }

    suspend fun setDisclaimerAccepted(accepted: Boolean) {
        context.dataStore.edit { it[Keys.DISCLAIMER_ACCEPTED] = accepted }
    }

    suspend fun setGuestMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.GUEST_MODE_ENABLED] = enabled }
    }

    suspend fun setGithubRepoUrl(url: String) {
        context.dataStore.edit { it[Keys.GITHUB_REPO_URL] = url.trim() }
    }

    suspend fun setDismissedUpdateKey(key: String) {
        context.dataStore.edit { it[Keys.DISMISSED_UPDATE_KEY] = key.trim() }
    }
}
