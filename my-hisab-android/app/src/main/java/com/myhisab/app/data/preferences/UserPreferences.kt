package com.myhisab.app.data.preferences

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.myhisab.app.data.ai.GroqAiClient
import com.myhisab.app.domain.model.AppLanguage
import com.myhisab.app.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.security.MessageDigest

private val Context.dataStore by preferencesDataStore(
    name = "my_hisab_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

data class UserPrefsState(
    val language: AppLanguage = AppLanguage.EN,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val onboardingCompleted: Boolean = false,
    val pinHash: String = "",
    val biometricEnabled: Boolean = false,
    val actualCashInHandPoisha: Long? = null,
    val noteCountsSerialized: String = "",
    val lastCountedDate: String = "",
    val aiServerUrl: String = GroqAiClient.DEFAULT_SERVER_URL,
    val groqApiKey: String = "",
    val groqModel: String = GroqAiClient.DEFAULT_MODEL,
    val cycleStartDay: Int = 1
)

class UserPreferences(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val ACTUAL_CASH_IN_HAND_POISHA = longPreferencesKey("actual_cash_in_hand_poisha")
        val NOTE_COUNTS = stringPreferencesKey("note_counts_serialized")
        val LAST_COUNTED_DATE = stringPreferencesKey("last_counted_date")
        val AI_SERVER_URL = stringPreferencesKey("ai_server_url")
        val GROQ_API_KEY = stringPreferencesKey("groq_api_key")
        val GROQ_MODEL = stringPreferencesKey("groq_model")
        val CYCLE_START_DAY = intPreferencesKey("cycle_start_day")
    }

    val stateFlow: Flow<UserPrefsState> = context.dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs ->
            val rawCash = prefs[Keys.ACTUAL_CASH_IN_HAND_POISHA]
            UserPrefsState(
                language = prefs[Keys.LANGUAGE]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() } ?: AppLanguage.EN,
                themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.LIGHT,
                onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
                pinHash = prefs[Keys.PIN_HASH] ?: "",
                biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
                actualCashInHandPoisha = if (rawCash == null || rawCash < 0L) null else rawCash,
                noteCountsSerialized = prefs[Keys.NOTE_COUNTS] ?: "",
                lastCountedDate = prefs[Keys.LAST_COUNTED_DATE] ?: "",
                aiServerUrl = prefs[Keys.AI_SERVER_URL] ?: GroqAiClient.DEFAULT_SERVER_URL,
                groqApiKey = prefs[Keys.GROQ_API_KEY] ?: "",
                groqModel = prefs[Keys.GROQ_MODEL]?.takeIf {
                    it.isNotBlank() && it != "llama-3.3-70b-versatile" && it != "llama-3.1-8b-instant"
                } ?: GroqAiClient.DEFAULT_MODEL,
                cycleStartDay = (prefs[Keys.CYCLE_START_DAY] ?: 1).coerceIn(1, 31)
            )
        }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setThemeMode(themeMode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = themeMode.name }
    }

    suspend fun setOnboardingCompleted(done: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_DONE] = done }
    }

    suspend fun setPin(pin: String) {
        context.dataStore.edit {
            it[Keys.PIN_HASH] = if (pin.isBlank()) "" else hashPin(pin)
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setActualCashInHand(poisha: Long, noteCountsSerialized: String, countedDate: String) {
        context.dataStore.edit {
            it[Keys.ACTUAL_CASH_IN_HAND_POISHA] = poisha.coerceAtLeast(0L)
            it[Keys.NOTE_COUNTS] = noteCountsSerialized
            it[Keys.LAST_COUNTED_DATE] = countedDate
        }
    }

    suspend fun clearActualCashInHand() {
        context.dataStore.edit {
            it.remove(Keys.ACTUAL_CASH_IN_HAND_POISHA)
            it.remove(Keys.NOTE_COUNTS)
            it.remove(Keys.LAST_COUNTED_DATE)
        }
    }

    suspend fun setAiServerUrl(url: String) {
        context.dataStore.edit { it[Keys.AI_SERVER_URL] = url.trim().trimEnd('/') }
    }

    suspend fun setGroqApiKey(apiKey: String) {
        context.dataStore.edit { it[Keys.GROQ_API_KEY] = apiKey.trim() }
    }

    suspend fun setGroqModel(model: String) {
        context.dataStore.edit { it[Keys.GROQ_MODEL] = model.trim().ifEmpty { GroqAiClient.DEFAULT_MODEL } }
    }

    suspend fun setCycleStartDay(day: Int) {
        context.dataStore.edit { it[Keys.CYCLE_START_DAY] = day.coerceIn(1, 31) }
    }

    fun verifyPin(pin: String, savedHash: String): Boolean =
        savedHash.isNotEmpty() && hashPin(pin) == savedHash

    companion object {
        val BDT_DENOMINATIONS = listOf(1000, 500, 200, 100, 50, 20, 10, 5, 2, 1)

        fun encodeNoteCounts(counts: Map<Int, Int>): String =
            BDT_DENOMINATIONS.mapNotNull { d ->
                val c = counts[d] ?: 0
                if (c > 0) "$d:$c" else null
            }.joinToString(",")

        fun decodeNoteCounts(serialized: String): Map<Int, Int> {
            if (serialized.isBlank()) return emptyMap()
            val out = mutableMapOf<Int, Int>()
            serialized.split(",").forEach { part ->
                val kv = part.split(":")
                if (kv.size == 2) {
                    val denom = kv[0].toIntOrNull()
                    val count = kv[1].toIntOrNull()
                    if (denom != null && count != null && count > 0) {
                        out[denom] = count
                    }
                }
            }
            return out
        }

        fun hashPin(pin: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest("MyHisab:$pin".toByteArray())
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
