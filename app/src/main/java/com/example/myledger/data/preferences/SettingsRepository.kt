package com.example.myledger.data.preferences

import android.content.Context
import android.util.Base64
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.myledger.domain.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.DayOfWeek
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "my_ledger_settings")

data class UserPreferences(
    val defaultCurrency: String = "USD",
    val usdToBdtRate: Double = 120.0,
    val firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val biometricEnabled: Boolean = false,
    val autoLockMinutes: Int = 5,
    val ownerName: String = "",
    val ownerPhone: String = "",
    val ownerEmail: String = "",
    val ownerAddress: String = "",
    val pinSalt: String = "",
    val pinHash: String = "",
) {
    val hasPin: Boolean
        get() = pinSalt.isNotBlank() && pinHash.isNotBlank()
}

@Singleton
class SettingsRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private object Keys {
        val defaultCurrency = stringPreferencesKey("default_currency")
        val usdToBdtRate = doublePreferencesKey("usd_to_bdt_rate")
        val firstDayOfWeek = intPreferencesKey("first_day_of_week")
        val themeMode = stringPreferencesKey("theme_mode")
        val biometricEnabled = booleanPreferencesKey("biometric_enabled")
        val autoLockMinutes = intPreferencesKey("auto_lock_minutes")
        val ownerName = stringPreferencesKey("owner_name")
        val ownerPhone = stringPreferencesKey("owner_phone")
        val ownerEmail = stringPreferencesKey("owner_email")
        val ownerAddress = stringPreferencesKey("owner_address")
        val pinSalt = stringPreferencesKey("pin_salt")
        val pinHash = stringPreferencesKey("pin_hash")
    }

    val preferencesFlow: Flow<UserPreferences> = context.settingsDataStore.data.map { preferences ->
        UserPreferences(
            defaultCurrency = preferences[Keys.defaultCurrency] ?: "USD",
            usdToBdtRate = preferences[Keys.usdToBdtRate] ?: 120.0,
            firstDayOfWeek = DayOfWeek.of(preferences[Keys.firstDayOfWeek] ?: DayOfWeek.MONDAY.value),
            themeMode = runCatching {
                ThemeMode.valueOf(preferences[Keys.themeMode] ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM),
            biometricEnabled = preferences[Keys.biometricEnabled] ?: false,
            autoLockMinutes = preferences[Keys.autoLockMinutes] ?: 5,
            ownerName = preferences[Keys.ownerName] ?: "",
            ownerPhone = preferences[Keys.ownerPhone] ?: "",
            ownerEmail = preferences[Keys.ownerEmail] ?: "",
            ownerAddress = preferences[Keys.ownerAddress] ?: "",
            pinSalt = preferences[Keys.pinSalt] ?: "",
            pinHash = preferences[Keys.pinHash] ?: "",
        )
    }

    suspend fun setDefaultCurrency(currency: String) {
        context.settingsDataStore.edit { it[Keys.defaultCurrency] = currency.trim().uppercase().take(3).ifBlank { "USD" } }
    }

    suspend fun setUsdToBdtRate(rate: Double) {
        context.settingsDataStore.edit { it[Keys.usdToBdtRate] = rate.coerceAtLeast(1.0) }
    }

    suspend fun setPersonalInfo(name: String, phone: String, email: String, address: String) {
        context.settingsDataStore.edit {
            it[Keys.ownerName] = name.trim()
            it[Keys.ownerPhone] = phone.trim()
            it[Keys.ownerEmail] = email.trim()
            it[Keys.ownerAddress] = address.trim()
        }
    }

    suspend fun setFirstDayOfWeek(dayOfWeek: DayOfWeek) {
        context.settingsDataStore.edit { it[Keys.firstDayOfWeek] = dayOfWeek.value }
    }

    suspend fun setThemeMode(themeMode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.themeMode] = themeMode.name }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.biometricEnabled] = enabled }
    }

    suspend fun setAutoLockMinutes(minutes: Int) {
        context.settingsDataStore.edit { it[Keys.autoLockMinutes] = minutes.coerceIn(1, 60) }
    }

    suspend fun setPin(pin: String) {
        val cleanPin = pin.trim()
        if (cleanPin.isBlank()) return
        val salt = randomSalt()
        context.settingsDataStore.edit {
            it[Keys.pinSalt] = salt
            it[Keys.pinHash] = hashPin(salt, cleanPin)
        }
    }

    suspend fun clearPin() {
        context.settingsDataStore.edit {
            it.remove(Keys.pinSalt)
            it.remove(Keys.pinHash)
            it[Keys.biometricEnabled] = false
        }
    }

    fun verifyPin(pin: String, preferences: UserPreferences): Boolean =
        preferences.hasPin && hashPin(preferences.pinSalt, pin.trim()) == preferences.pinHash

    private fun randomSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    private fun hashPin(salt: String, pin: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest("$salt:$pin".toByteArray())
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }
}
