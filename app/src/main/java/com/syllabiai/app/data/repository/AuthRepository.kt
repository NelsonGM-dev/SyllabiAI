package com.syllabiai.app.data.repository

import com.syllabiai.app.data.local.UserPreferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

data class StudentSession(
    val isSignedIn: Boolean = false,
    val displayName: String = "Student",
    val email: String = "",
    val isAuth0Configured: Boolean = false,
    val isDevGuestMode: Boolean = false
)

/**
 * Auth abstraction ready for Auth0 Android SDK (`WebAuthProvider` + `SecureCredentialsManager`).
 * Currently exposes local dev sign-in while waiting for Auth0 tenant credentials in `strings.xml`.
 */
@Singleton
class AuthRepository @Inject constructor(
    private val prefsDataStore: UserPreferencesDataStore
) {
    val sessionFlow: Flow<StudentSession> = prefsDataStore.prefsFlow.map { prefs ->
        StudentSession(
            isSignedIn = prefs.isSignedIn,
            displayName = prefs.studentName,
            email = prefs.studentEmail,
            isAuth0Configured = false,
            isDevGuestMode = prefs.isDevGuestMode
        )
    }

    suspend fun signInDevMode(name: String, email: String) {
        prefsDataStore.setDevGuestSession(
            name = name.ifBlank { "Alex Student" },
            email = email.ifBlank { "student@syllabiai.local" }
        )
    }

    suspend fun signOut() {
        prefsDataStore.signOut()
    }
}
