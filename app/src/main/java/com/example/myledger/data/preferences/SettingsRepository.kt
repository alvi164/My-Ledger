package com.example.myledger.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.myledger.core.security.PinHasher
import com.example.myledger.core.security.PinLockoutPolicy
import com.example.myledger.core.util.CurrencyConverter
import com.example.myledger.domain.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.DayOfWeek
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.settingsDataStore by preferencesDataStore(name = "my_ledger_settings")

data class UserPreferences(
    val defaultCurrency: String = "USD",
    val usdToBdtRate: Double = 120.0,
    val currencyRates: Map<String, Double> = CurrencyConverter.defaultUsdRates,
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
    val pinFailedAttempts: Int = 0,
    val pinLockedUntilEpochMillis: Long = 0L,
) {
    val hasPin: Boolean
        get() = pinHash.isNotBlank() &&
            (PinHasher.isCurrentFormat(pinHash) || pinSalt.isNotBlank())
}

/** Outcome of one PIN unlock attempt; see [SettingsRepository.attemptPinUnlock]. */
sealed interface PinUnlockResult {
    /** PIN accepted. [migrated] is true when a legacy/low-cost hash was re-hashed. */
    data class Success(val migrated: Boolean) : PinUnlockResult

    /** PIN rejected. [lockedUntilEpochMillis] is 0 while attempts are still free. */
    data class Incorrect(
        val failedAttempts: Int,
        val lockedUntilEpochMillis: Long,
    ) : PinUnlockResult

    /** PIN entry is locked out; the PIN was not checked. */
    data class Locked(val lockedUntilEpochMillis: Long, val remainingMillis: Long) : PinUnlockResult

    data object NoPin : PinUnlockResult
}

@Singleton
class SettingsRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private object Keys {
        val defaultCurrency = stringPreferencesKey("default_currency")
        val usdToBdtRate = doublePreferencesKey("usd_to_bdt_rate")
        val currencyRates = stringPreferencesKey("currency_rates")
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
        val pinFailedAttempts = intPreferencesKey("pin_failed_attempts")
        val pinLockedUntil = longPreferencesKey("pin_locked_until_epoch_millis")
    }

    val preferencesFlow: Flow<UserPreferences> = context.settingsDataStore.data.map { preferences ->
        val legacyBdtRate = preferences[Keys.usdToBdtRate]
        val savedRates = decodeRates(preferences[Keys.currencyRates].orEmpty())
        val currencyRates = CurrencyConverter.defaultUsdRates +
            legacyBdtRate?.let { mapOf(CurrencyConverter.BDT to it) }.orEmpty() +
            savedRates
        UserPreferences(
            defaultCurrency = preferences[Keys.defaultCurrency] ?: "USD",
            usdToBdtRate = currencyRates[CurrencyConverter.BDT] ?: 120.0,
            currencyRates = currencyRates,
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
            pinFailedAttempts = preferences[Keys.pinFailedAttempts] ?: 0,
            pinLockedUntilEpochMillis = preferences[Keys.pinLockedUntil] ?: 0L,
        )
    }

    suspend fun setDefaultCurrency(currency: String) {
        context.settingsDataStore.edit { it[Keys.defaultCurrency] = CurrencyConverter.normalize(currency) }
    }

    suspend fun setUsdToBdtRate(rate: Double) {
        setCurrencyUsdRate(CurrencyConverter.BDT, rate)
    }

    suspend fun setCurrencyUsdRate(currency: String, rate: Double) {
        val code = CurrencyConverter.normalize(currency)
        val cleanRate = rate.takeIf { it > 0.0 } ?: return
        context.settingsDataStore.edit {
            val current = decodeRates(it[Keys.currencyRates].orEmpty()).toMutableMap()
            current[CurrencyConverter.USD] = 1.0
            current[code] = cleanRate
            it[Keys.currencyRates] = encodeRates(current)
            if (code == CurrencyConverter.BDT) {
                it[Keys.usdToBdtRate] = cleanRate
            }
        }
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
        // PBKDF2 at the default cost is deliberately slow; keep it off Main.
        val hashed = withContext(Dispatchers.Default) { PinHasher.hash(cleanPin) }
        context.settingsDataStore.edit {
            it[Keys.pinSalt] = hashed.saltBase64
            it[Keys.pinHash] = hashed.encoded
            it.remove(Keys.pinFailedAttempts)
            it.remove(Keys.pinLockedUntil)
        }
    }

    suspend fun clearPin() {
        context.settingsDataStore.edit {
            it.remove(Keys.pinSalt)
            it.remove(Keys.pinHash)
            it.remove(Keys.pinFailedAttempts)
            it.remove(Keys.pinLockedUntil)
            it[Keys.biometricEnabled] = false
        }
    }

    /**
     * Checks [pin] against the stored hash, enforcing the persisted lockout.
     *
     * On success the failure counters are reset and, if the stored hash used
     * the legacy salted-SHA-256 format (or a lower PBKDF2 cost), it is
     * transparently re-hashed with PBKDF2 before returning. On failure the
     * counter is incremented and, past the free attempts, a doubling lockout
     * deadline is persisted (see [PinLockoutPolicy]). While locked out the
     * PIN is not checked at all, so guesses cannot be tested during the wait.
     */
    suspend fun attemptPinUnlock(
        pin: String,
        nowEpochMillis: Long = System.currentTimeMillis(),
    ): PinUnlockResult {
        val current = preferencesFlow.first()
        if (!current.hasPin) return PinUnlockResult.NoPin
        if (PinLockoutPolicy.isLocked(current.pinLockedUntilEpochMillis, nowEpochMillis)) {
            return PinUnlockResult.Locked(
                lockedUntilEpochMillis = current.pinLockedUntilEpochMillis,
                remainingMillis = PinLockoutPolicy.remainingMillis(
                    current.pinLockedUntilEpochMillis,
                    nowEpochMillis,
                ),
            )
        }
        val cleanPin = pin.trim()
        val verification = withContext(Dispatchers.Default) {
            PinHasher.verify(cleanPin, current.pinHash, current.pinSalt)
        }
        if (!verification.matches) {
            var failedAttempts = 0
            var lockedUntil = 0L
            context.settingsDataStore.edit {
                // Increment from the stored value, not the snapshot, so
                // concurrent attempts cannot lose a failure.
                failedAttempts = (it[Keys.pinFailedAttempts] ?: 0) + 1
                lockedUntil = PinLockoutPolicy.lockedUntil(failedAttempts, nowEpochMillis)
                it[Keys.pinFailedAttempts] = failedAttempts
                if (lockedUntil > 0L) {
                    it[Keys.pinLockedUntil] = lockedUntil
                } else {
                    it.remove(Keys.pinLockedUntil)
                }
            }
            return PinUnlockResult.Incorrect(failedAttempts, lockedUntil)
        }
        val upgraded = if (verification.needsUpgrade) {
            withContext(Dispatchers.Default) { PinHasher.hash(cleanPin) }
        } else {
            null
        }
        context.settingsDataStore.edit {
            if (upgraded != null) {
                it[Keys.pinSalt] = upgraded.saltBase64
                it[Keys.pinHash] = upgraded.encoded
            }
            it.remove(Keys.pinFailedAttempts)
            it.remove(Keys.pinLockedUntil)
        }
        return PinUnlockResult.Success(migrated = upgraded != null)
    }

    /** Resets the PIN failure counters, e.g. after a successful biometric unlock. */
    suspend fun resetPinLockout() {
        context.settingsDataStore.edit {
            it.remove(Keys.pinFailedAttempts)
            it.remove(Keys.pinLockedUntil)
        }
    }

    private fun decodeRates(value: String): Map<String, Double> =
        value.lineSequence()
            .mapNotNull { line ->
                val parts = line.split("=", limit = 2)
                val code = parts.getOrNull(0)?.let(CurrencyConverter::normalize).orEmpty()
                val rate = parts.getOrNull(1)?.toDoubleOrNull()
                if (code.isBlank() || rate == null || rate <= 0.0) null else code to rate
            }
            .toMap()

    private fun encodeRates(value: Map<String, Double>): String =
        value
            .mapKeys { CurrencyConverter.normalize(it.key) }
            .filterValues { it > 0.0 }
            .toSortedMap()
            .entries
            .joinToString("\n") { "${it.key}=${it.value}" }
}
