package com.skinai.app.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import com.skinai.app.util.Crypto

private val Context.dataStore by preferencesDataStore(name = "skinai_settings")

/**
 * App preferences and the small profile, stored only on this phone (excluded from backups).
 * The user's name and the optional CNIC are encrypted with a Keystore key.
 * Old plain-text fields (CNIC, date of birth) and the removed Gemini key are erased on start.
 */
class SettingsStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode") // "light" | "dark" | "system"
        val COLOR_THEME = stringPreferencesKey("color_theme") // AppPalette.key
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_AGE = intPreferencesKey("user_age")
        /** Optional, encrypted. A new key: the old plain-text "user_cnic" is still erased below. */
        val USER_CNIC = stringPreferencesKey("user_cnic_enc")
        /** "female", "male" or "other". */
        val USER_GENDER = stringPreferencesKey("user_gender")
        val ONBOARDING_COMPLETE = booleanPreferencesKey("onboarding_complete")
        /** How many times the user has finished or skipped the app guide (v2: counts only real views). */
        val GUIDE_SHOWN = intPreferencesKey("guide_seen_v2")
        /** Cosmetic label the daily skin care routine is built from; missing = no routine. */
        val ROUTINE_LABEL = stringPreferencesKey("routine_label")
        /** Routine items ticked today, stored as "yyyy-MM-dd|itemId". */
        val ROUTINE_DONE = stringSetPreferencesKey("routine_done")
        val APP_LOCK = booleanPreferencesKey("app_lock")
        val SUN_CITY = stringPreferencesKey("sun_city")
        val SUN_REMINDER = booleanPreferencesKey("sun_reminder")

        // Removed fields, erased by clearLegacyFields()
        val LEGACY_CNIC = stringPreferencesKey("user_cnic")
        val LEGACY_DOB = stringPreferencesKey("user_dob")
        val LEGACY_FORCE_OFFLINE = booleanPreferencesKey("force_offline")
        val LEGACY_GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val LEGACY_ONLINE_OPT_IN = booleanPreferencesKey("online_opt_in")
    }

    val onboardingComplete: Flow<Boolean> = context.dataStore.data.map { it[Keys.ONBOARDING_COMPLETE] ?: false }
    val themeMode: Flow<String> = context.dataStore.data.map { it[Keys.THEME_MODE] ?: "system" }
    val userName: Flow<String?> = context.dataStore.data.map { p -> p[Keys.USER_NAME]?.let { Crypto.decryptString(it) } }
    val userAge: Flow<Int?> = context.dataStore.data.map { it[Keys.USER_AGE] }
    /** 13 digits without dashes, or null. Stored encrypted. */
    val userCnic: Flow<String?> = context.dataStore.data.map { p -> p[Keys.USER_CNIC]?.let { Crypto.decryptString(it) } }
    val userGender: Flow<String?> = context.dataStore.data.map { it[Keys.USER_GENDER] }
    val appLock: Flow<Boolean> = context.dataStore.data.map { it[Keys.APP_LOCK] ?: false }
    val sunCity: Flow<String?> = context.dataStore.data.map { it[Keys.SUN_CITY] }
    val sunReminder: Flow<Boolean> = context.dataStore.data.map { it[Keys.SUN_REMINDER] ?: false }

    val routineLabel: Flow<String?> = context.dataStore.data.map { it[Keys.ROUTINE_LABEL] }
    val routineDone: Flow<Set<String>> = context.dataStore.data.map { it[Keys.ROUTINE_DONE] ?: emptySet() }
    suspend fun setRoutineLabel(label: String?) = context.dataStore.edit {
        if (label == null) it.remove(Keys.ROUTINE_LABEL) else it[Keys.ROUTINE_LABEL] = label
        it.remove(Keys.ROUTINE_DONE)
    }
    /** Ticks or unticks one item for [day]; ticks from earlier days are dropped. */
    suspend fun toggleRoutineItem(day: String, id: String) = context.dataStore.edit {
        val key = "$day|$id"
        val today = (it[Keys.ROUTINE_DONE] ?: emptySet()).filter { k -> k.startsWith("$day|") }.toMutableSet()
        if (!today.add(key)) today.remove(key)
        it[Keys.ROUTINE_DONE] = today
    }
    val guideShown: Flow<Int> = context.dataStore.data.map { it[Keys.GUIDE_SHOWN] ?: 0 }
    suspend fun setGuideShown(count: Int) = context.dataStore.edit { it[Keys.GUIDE_SHOWN] = count }
    suspend fun setOnboardingComplete() = context.dataStore.edit { it[Keys.ONBOARDING_COMPLETE] = true }
    val colorTheme: Flow<String> = context.dataStore.data.map { it[Keys.COLOR_THEME] ?: "teal" }
    suspend fun setColorTheme(key: String) = context.dataStore.edit { it[Keys.COLOR_THEME] = key }
    suspend fun setThemeMode(mode: String) = context.dataStore.edit { it[Keys.THEME_MODE] = mode }
    suspend fun setAppLock(value: Boolean) = context.dataStore.edit { it[Keys.APP_LOCK] = value }
    suspend fun setSunCity(city: String) = context.dataStore.edit { it[Keys.SUN_CITY] = city }
    suspend fun setSunReminder(value: Boolean) = context.dataStore.edit { it[Keys.SUN_REMINDER] = value }

    suspend fun setProfile(name: String, age: Int?, gender: String?, cnic: String?) = context.dataStore.edit {
        if (gender.isNullOrBlank()) it.remove(Keys.USER_GENDER) else it[Keys.USER_GENDER] = gender
        if (name.isBlank()) it.remove(Keys.USER_NAME) else it[Keys.USER_NAME] = Crypto.encryptString(name.trim())
        if (age == null) it.remove(Keys.USER_AGE) else it[Keys.USER_AGE] = age
        if (cnic.isNullOrBlank()) it.remove(Keys.USER_CNIC) else it[Keys.USER_CNIC] = Crypto.encryptString(cnic)
    }

    /** Erases fields older versions stored in plain text (old CNIC key, date of birth). */
    suspend fun clearLegacyFields() = context.dataStore.edit {
        it.remove(Keys.LEGACY_CNIC)
        it.remove(Keys.LEGACY_DOB)
        it.remove(Keys.LEGACY_FORCE_OFFLINE)
        it.remove(Keys.LEGACY_GEMINI_API_KEY)
        it.remove(Keys.LEGACY_ONLINE_OPT_IN)
    }

    /** Encrypts an API key or name that an older version saved as plain text. */
    suspend fun encryptLegacyValues() = context.dataStore.edit { prefs ->
        listOf(Keys.USER_NAME).forEach { key ->
            val value = prefs[key]
            if (value != null && !Crypto.isEncryptedString(value)) prefs[key] = Crypto.encryptString(value)
        }
    }

    /** "Delete all my data": wipes everything, including the API key. The intro shows again. */
    suspend fun clearAll() = context.dataStore.edit { it.clear() }
}
