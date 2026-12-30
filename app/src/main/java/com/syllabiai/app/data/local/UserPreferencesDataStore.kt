package com.syllabiai.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.syllabiai.app.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "syllabi_prefs")

data class UserPrefs(
    val geminiApiKey: String = BuildConfig.GEMINI_API_KEY,
    val studentName: String = "Student",
    val studentEmail: String = "",
    val isSignedIn: Boolean = false,
    val isDevGuestMode: Boolean = false
)

@Singleton
class UserPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val STUDENT_NAME = stringPreferencesKey("student_name")
        val STUDENT_EMAIL = stringPreferencesKey("student_email")
        val IS_SIGNED_IN = booleanPreferencesKey("is_signed_in")
        val IS_DEV_GUEST_MODE = booleanPreferencesKey("is_dev_guest_mode")
    }

    val prefsFlow: Flow<UserPrefs> = context.dataStore.data.map { prefs ->
        UserPrefs(
            geminiApiKey = prefs[Keys.GEMINI_API_KEY]?.takeIf { it.isNotBlank() }
                ?: BuildConfig.GEMINI_API_KEY,
            studentName = prefs[Keys.STUDENT_NAME] ?: "Student",
            studentEmail = prefs[Keys.STUDENT_EMAIL] ?: "",
            isSignedIn = prefs[Keys.IS_SIGNED_IN] ?: false,
            isDevGuestMode = prefs[Keys.IS_DEV_GUEST_MODE] ?: false
        )
    }

    suspend fun saveGeminiApiKey(apiKey: String) {
        context.dataStore.edit { it[Keys.GEMINI_API_KEY] = apiKey.trim() }
    }

    suspend fun setDevGuestSession(name: String, email: String) {
        context.dataStore.edit {
            it[Keys.STUDENT_NAME] = name
            it[Keys.STUDENT_EMAIL] = email
            it[Keys.IS_SIGNED_IN] = true
            it[Keys.IS_DEV_GUEST_MODE] = true
        }
    }

    suspend fun signOut() {
        context.dataStore.edit {
            it[Keys.IS_SIGNED_IN] = false
            it[Keys.IS_DEV_GUEST_MODE] = false
        }
    }
}
