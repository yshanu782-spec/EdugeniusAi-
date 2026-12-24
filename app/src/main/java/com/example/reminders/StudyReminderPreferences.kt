package com.example.reminders

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studyPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "edugenius_study_reminders"
)

data class StudyReminderConfig(
    val enabled: Boolean = false,
    val hour: Int = 19,
    val minute: Int = 0,
    val dailyGoalMinutes: Int = 45,
    val noteMessage: String = "Time for your daily EduGenius AI revision!"
)

class StudyReminderPreferences(private val context: Context) {

    private object Keys {
        val ENABLED = booleanPreferencesKey("reminders_enabled")
        val HOUR = intPreferencesKey("reminder_hour")
        val MINUTE = intPreferencesKey("reminder_minute")
        val DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")
        val NOTE_MESSAGE = stringPreferencesKey("reminder_message")
    }

    val configFlow: Flow<StudyReminderConfig> = context.applicationContext.studyPrefsDataStore.data
        .map { prefs ->
            StudyReminderConfig(
                enabled = prefs[Keys.ENABLED] ?: false,
                hour = (prefs[Keys.HOUR] ?: 19).coerceIn(0, 23),
                minute = (prefs[Keys.MINUTE] ?: 0).coerceIn(0, 59),
                dailyGoalMinutes = (prefs[Keys.DAILY_GOAL_MINUTES] ?: 45).coerceIn(10, 360),
                noteMessage = prefs[Keys.NOTE_MESSAGE]?.takeIf { it.isNotBlank() }
                    ?: "Time for your daily EduGenius AI revision!"
            )
        }

    suspend fun saveConfig(config: StudyReminderConfig) {
        context.applicationContext.studyPrefsDataStore.edit { prefs ->
            prefs[Keys.ENABLED] = config.enabled
            prefs[Keys.HOUR] = config.hour.coerceIn(0, 23)
            prefs[Keys.MINUTE] = config.minute.coerceIn(0, 59)
            prefs[Keys.DAILY_GOAL_MINUTES] = config.dailyGoalMinutes.coerceIn(10, 360)
            prefs[Keys.NOTE_MESSAGE] = config.noteMessage.trim().take(120)
                .ifBlank { "Time for your daily EduGenius AI revision!" }
        }
    }
}
