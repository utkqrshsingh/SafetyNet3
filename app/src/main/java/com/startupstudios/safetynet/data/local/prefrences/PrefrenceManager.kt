package com.startupstudios.safetynet.data.local.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PreferenceManager @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    companion object {
        // Auth Keys
        private val KEY_AUTH_TOKEN = stringPreferencesKey("auth_token")
        private val KEY_USER_ID = stringPreferencesKey("user_id")
        private val KEY_USER_NAME = stringPreferencesKey("user_name")
        private val KEY_USER_PHONE = stringPreferencesKey("user_phone")
        private val KEY_USER_EMAIL = stringPreferencesKey("user_email")
        private val KEY_PROFILE_PHOTO = stringPreferencesKey("profile_photo")
        private val KEY_IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")
        private val KEY_IS_AADHAAR_VERIFIED = booleanPreferencesKey("is_aadhaar_verified")

        // Helper Keys
        private val KEY_IS_HELPER = booleanPreferencesKey("is_helper")
        private val KEY_IS_HELPER_ACTIVE = booleanPreferencesKey("is_helper_active")
        private val KEY_HELPER_RADIUS = intPreferencesKey("helper_radius")

        // FCM
        private val KEY_FCM_TOKEN = stringPreferencesKey("fcm_token")

        // Settings
        private val KEY_NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        private val KEY_SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        private val KEY_VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")

        // Onboarding
        private val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }

    private fun <T> getPreference(key: Preferences.Key<T>, defaultValue: T): Flow<T> {
        return dataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { preferences ->
                preferences[key] ?: defaultValue
            }
    }

    // Auth
    val authToken: Flow<String?> = dataStore.data.map { it[KEY_AUTH_TOKEN] }
    val userId: Flow<String?> = dataStore.data.map { it[KEY_USER_ID] }
    val userName: Flow<String?> = dataStore.data.map { it[KEY_USER_NAME] }
    val userPhone: Flow<String?> = dataStore.data.map { it[KEY_USER_PHONE] }
    val userEmail: Flow<String?> = dataStore.data.map { it[KEY_USER_EMAIL] }
    val profilePhoto: Flow<String?> = dataStore.data.map { it[KEY_PROFILE_PHOTO] }
    val isLoggedIn: Flow<Boolean> = getPreference(KEY_IS_LOGGED_IN, false)
    val isAadhaarVerified: Flow<Boolean> = getPreference(KEY_IS_AADHAAR_VERIFIED, false)

    // Helper
    val isHelper: Flow<Boolean> = getPreference(KEY_IS_HELPER, false)
    val isHelperActive: Flow<Boolean> = getPreference(KEY_IS_HELPER_ACTIVE, false)
    val helperRadius: Flow<Int> = getPreference(KEY_HELPER_RADIUS, 10)

    // FCM
    val fcmToken: Flow<String?> = dataStore.data.map { it[KEY_FCM_TOKEN] }

    // Settings
    val notificationsEnabled: Flow<Boolean> = getPreference(KEY_NOTIFICATIONS_ENABLED, true)
    val soundEnabled: Flow<Boolean> = getPreference(KEY_SOUND_ENABLED, true)
    val vibrationEnabled: Flow<Boolean> = getPreference(KEY_VIBRATION_ENABLED, true)

    // Onboarding
    val onboardingCompleted: Flow<Boolean> = getPreference(KEY_ONBOARDING_COMPLETED, false)

    // Save Functions
    suspend fun saveAuthData(
        token: String,
        userId: String,
        name: String,
        phone: String,
        email: String? = null,
        profilePhoto: String? = null
    ) {
        dataStore.edit { prefs ->
            prefs[KEY_AUTH_TOKEN] = token
            prefs[KEY_USER_ID] = userId
            prefs[KEY_USER_NAME] = name
            prefs[KEY_USER_PHONE] = phone
            email?.let { prefs[KEY_USER_EMAIL] = it }
            profilePhoto?.let { prefs[KEY_PROFILE_PHOTO] = it }
            prefs[KEY_IS_LOGGED_IN] = true
        }
    }

    suspend fun updateUserName(name: String) {
        dataStore.edit { it[KEY_USER_NAME] = name }
    }

    suspend fun updateUserEmail(email: String) {
        dataStore.edit { it[KEY_USER_EMAIL] = email }
    }

    suspend fun updateProfilePhoto(url: String) {
        dataStore.edit { it[KEY_PROFILE_PHOTO] = url }
    }

    suspend fun setAadhaarVerified(verified: Boolean) {
        dataStore.edit { it[KEY_IS_AADHAAR_VERIFIED] = verified }
    }

    suspend fun setHelperStatus(isHelper: Boolean) {
        dataStore.edit { it[KEY_IS_HELPER] = isHelper }
    }

    suspend fun setHelperActive(active: Boolean) {
        dataStore.edit { it[KEY_IS_HELPER_ACTIVE] = active }
    }

    suspend fun setHelperRadius(radiusKm: Int) {
        dataStore.edit { it[KEY_HELPER_RADIUS] = radiusKm }
    }

    suspend fun saveFcmToken(token: String) {
        dataStore.edit { it[KEY_FCM_TOKEN] = token }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_SOUND_ENABLED] = enabled }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_VIBRATION_ENABLED] = enabled }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[KEY_ONBOARDING_COMPLETED] = completed }
    }

    suspend fun clearAll() {
        dataStore.edit { it.clear() }
    }

    suspend fun logout() {
        dataStore.edit { prefs ->
            val fcmToken = prefs[KEY_FCM_TOKEN]
            val onboardingCompleted = prefs[KEY_ONBOARDING_COMPLETED]
            prefs.clear()
            // Preserve some settings
            fcmToken?.let { prefs[KEY_FCM_TOKEN] = it }
            onboardingCompleted?.let { prefs[KEY_ONBOARDING_COMPLETED] = it }
        }
    }
}