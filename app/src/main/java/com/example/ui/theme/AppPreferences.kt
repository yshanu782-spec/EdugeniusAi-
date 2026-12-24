package com.example.ui.theme

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "edugenius_app_prefs"
)

enum class ThemeMode(val code: String, val label: String) {
    SYSTEM("SYSTEM", "System"),
    DARK("DARK", "Dark"),
    LIGHT("LIGHT", "Light");

    companion object {
        fun fromCode(raw: String?): ThemeMode =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: SYSTEM
    }
}

data class StudentLocalPrefs(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val studentCategory: String = "Competitive Exam Aspirant",
    val preferredLanguage: String = "English",
    val rememberMe: Boolean = false,
    val rememberedIdentifier: String = ""
)

val STUDENT_CATEGORIES = listOf(
    "School Student",
    "College Student",
    "University Student",
    "Competitive Exam Aspirant",
    "Self-Learner"
)

class AppPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val STUDENT_CATEGORY = stringPreferencesKey("student_category")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val REMEMBER_ME = booleanPreferencesKey("remember_me")
        val REMEMBERED_IDENTIFIER = stringPreferencesKey("remembered_identifier")
    }

    val prefsFlow: Flow<StudentLocalPrefs> = context.applicationContext.appPrefsDataStore.data
        .map { prefs ->
            StudentLocalPrefs(
                themeMode = ThemeMode.fromCode(prefs[Keys.THEME_MODE]),
                studentCategory = prefs[Keys.STUDENT_CATEGORY]?.takeIf { it.isNotBlank() }
                    ?: "Competitive Exam Aspirant",
                preferredLanguage = prefs[Keys.PREFERRED_LANGUAGE]?.takeIf { it.isNotBlank() }
                    ?: "English",
                rememberMe = prefs[Keys.REMEMBER_ME] ?: false,
                rememberedIdentifier = prefs[Keys.REMEMBERED_IDENTIFIER].orEmpty()
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.applicationContext.appPrefsDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.code
        }
    }

    suspend fun saveStudentExtras(category: String, language: String) {
        context.applicationContext.appPrefsDataStore.edit { prefs ->
            prefs[Keys.STUDENT_CATEGORY] = category.trim().ifBlank { "Competitive Exam Aspirant" }
            prefs[Keys.PREFERRED_LANGUAGE] = language.trim().ifBlank { "English" }
        }
    }

    suspend fun saveRememberMe(enabled: Boolean, identifier: String) {
        context.applicationContext.appPrefsDataStore.edit { prefs ->
            prefs[Keys.REMEMBER_ME] = enabled
            prefs[Keys.REMEMBERED_IDENTIFIER] = if (enabled) identifier.trim() else ""
        }
    }
}
