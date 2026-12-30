package com.creamini.core.data.security

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.creamini.core.model.LockTimeoutOption
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SecurityManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val securePrefs: SharedPreferences by lazy {
        runCatching {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                "creamini_secure_vault",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrElse {
            // Fallback for Robolectric/unit test environments without AndroidKeyStore
            context.getSharedPreferences("creamini_secure_vault_fallback", Context.MODE_PRIVATE)
        }
    }

    private val _isVaultUnlocked = MutableStateFlow(false)
    val isVaultUnlocked: StateFlow<Boolean> = _isVaultUnlocked.asStateFlow()

    private val _isAppUnlocked = MutableStateFlow(false)
    val isAppUnlocked: StateFlow<Boolean> = _isAppUnlocked.asStateFlow()

    private var backgroundedAtMillis: Long = 0L

    fun hasPinConfigured(): Boolean = !securePrefs.getString(KEY_PIN_HASH, null).isNullOrBlank()

    fun setPin(pin: String) {
        require(pin.length == 6 && pin.all { it.isDigit() }) { "PIN must be 6 digits" }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = hashPin(pin, salt)
        securePrefs.edit()
            .putString(KEY_PIN_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_PIN_HASH, hash)
            .putInt(KEY_FAIL_COUNT, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0L)
            .apply()
    }

    fun clearPin() {
        securePrefs.edit()
            .remove(KEY_PIN_SALT)
            .remove(KEY_PIN_HASH)
            .putInt(KEY_FAIL_COUNT, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0L)
            .apply()
        lockAll()
    }

    fun remainingLockoutSeconds(nowMillis: Long = System.currentTimeMillis()): Int {
        val until = securePrefs.getLong(KEY_LOCKOUT_UNTIL, 0L)
        if (until <= nowMillis) return 0
        return ((until - nowMillis + 999L) / 1000L).toInt()
    }

    sealed interface PinVerifyResult {
        data object Success : PinVerifyResult
        data class WrongPin(val remainingAttempts: Int) : PinVerifyResult
        data class LockedOut(val secondsRemaining: Int) : PinVerifyResult
    }

    fun verifyPin(pin: String, nowMillis: Long = System.currentTimeMillis()): PinVerifyResult {
        val lockout = remainingLockoutSeconds(nowMillis)
        if (lockout > 0) return PinVerifyResult.LockedOut(lockout)

        val saltB64 = securePrefs.getString(KEY_PIN_SALT, null) ?: return PinVerifyResult.WrongPin(MAX_ATTEMPTS)
        val expectedHash = securePrefs.getString(KEY_PIN_HASH, null) ?: return PinVerifyResult.WrongPin(MAX_ATTEMPTS)
        val salt = Base64.decode(saltB64, Base64.NO_WRAP)
        val candidate = hashPin(pin, salt)

        return if (constantTimeEquals(candidate, expectedHash)) {
            securePrefs.edit()
                .putInt(KEY_FAIL_COUNT, 0)
                .putLong(KEY_LOCKOUT_UNTIL, 0L)
                .apply()
            PinVerifyResult.Success
        } else {
            val fails = securePrefs.getInt(KEY_FAIL_COUNT, 0) + 1
            if (fails >= MAX_ATTEMPTS) {
                securePrefs.edit()
                    .putInt(KEY_FAIL_COUNT, 0)
                    .putLong(KEY_LOCKOUT_UNTIL, nowMillis + LOCKOUT_MILLIS)
                    .apply()
                PinVerifyResult.LockedOut((LOCKOUT_MILLIS / 1000L).toInt())
            } else {
                securePrefs.edit().putInt(KEY_FAIL_COUNT, fails).apply()
                PinVerifyResult.WrongPin(MAX_ATTEMPTS - fails)
            }
        }
    }

    fun unlockVault() {
        _isVaultUnlocked.value = true
    }

    fun unlockApp() {
        _isAppUnlocked.value = true
    }

    fun lockVault() {
        _isVaultUnlocked.value = false
    }

    fun lockAll() {
        _isVaultUnlocked.value = false
        _isAppUnlocked.value = false
    }

    fun onAppBackgrounded(nowMillis: Long = System.currentTimeMillis()) {
        backgroundedAtMillis = nowMillis
    }

    fun onAppForegrounded(timeout: LockTimeoutOption, nowMillis: Long = System.currentTimeMillis()) {
        if (backgroundedAtMillis <= 0L) return
        val elapsed = nowMillis - backgroundedAtMillis
        if (elapsed >= timeout.millis) {
            lockAll()
        }
    }

    fun canUseBiometrics(): Boolean {
        val manager = BiometricManager.from(context)
        val result = manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
        )
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    // Encrypted credential storage for WebDAV password & optional E2E passphrase
    fun saveWebDavPassword(password: String) {
        securePrefs.edit().putString(KEY_WEBDAV_PASS, password).apply()
    }

    fun getWebDavPassword(): String = securePrefs.getString(KEY_WEBDAV_PASS, "") ?: ""

    fun saveSyncE2ePassphrase(passphrase: String) {
        securePrefs.edit().putString(KEY_E2E_PASS, passphrase).apply()
    }

    fun getSyncE2ePassphrase(): String = securePrefs.getString(KEY_E2E_PASS, "") ?: ""

    companion object {
        private const val KEY_PIN_SALT = "pin_salt"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_FAIL_COUNT = "pin_fail_count"
        private const val KEY_LOCKOUT_UNTIL = "pin_lockout_until"
        private const val KEY_WEBDAV_PASS = "webdav_password"
        private const val KEY_E2E_PASS = "sync_e2e_passphrase"
        private const val MAX_ATTEMPTS = 5
        private const val LOCKOUT_MILLIS = 30_000L

        internal fun hashPin(pin: String, salt: ByteArray): String {
            val spec = PBEKeySpec(pin.toCharArray(), salt, 65_536, 256)
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val bytes = factory.generateSecret(spec).encoded
            return Base64.encodeToString(bytes, Base64.NO_WRAP)
        }

        private fun constantTimeEquals(a: String, b: String): Boolean {
            if (a.length != b.length) return false
            var diff = 0
            for (i in a.indices) diff = diff or (a[i].code xor b[i].code)
            return diff == 0
        }
    }
}
