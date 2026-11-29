package com.example.data

import android.content.Context
import android.content.SharedPreferences
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

enum class AppLockMode(
    val labelItalian: String,
    val descriptionItalian: String
) {
    OFF(
        labelItalian = "Disattivato",
        descriptionItalian = "Accesso libero senza impronta o PIN"
    ),
    SENSITIVE_ONLY(
        labelItalian = "Solo Voti, Cartelle e Appunti",
        descriptionItalian = "Protegge medie voti, archivio materie e flashcard"
    ),
    FULL_APP(
        labelItalian = "Tutta l'app",
        descriptionItalian = "Richiede impronta o PIN all'apertura dell'app"
    );

    companion object {
        fun fromRaw(raw: String?): AppLockMode =
            entries.firstOrNull { it.name == raw } ?: OFF
    }
}

class AppLockManager(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _lockModeFlow = MutableStateFlow(
        AppLockMode.fromRaw(prefs.getString(KEY_LOCK_MODE, null))
    )
    val lockModeFlow: StateFlow<AppLockMode> = _lockModeFlow.asStateFlow()

    private val _biometricEnabledFlow = MutableStateFlow(
        prefs.getBoolean(KEY_BIOMETRIC_ENABLED, true)
    )
    val biometricEnabledFlow: StateFlow<Boolean> = _biometricEnabledFlow.asStateFlow()

    private val _hasPinFlow = MutableStateFlow(hasConfiguredPinInternal())
    val hasPinFlow: StateFlow<Boolean> = _hasPinFlow.asStateFlow()

    private fun hasConfiguredPinInternal(): Boolean =
        !prefs.getString(KEY_PIN_SALT, null).isNullOrBlank() &&
            !prefs.getString(KEY_PIN_HASH, null).isNullOrBlank()

    fun setLockMode(mode: AppLockMode) {
        prefs.edit().putString(KEY_LOCK_MODE, mode.name).apply()
        _lockModeFlow.value = mode
    }

    fun setBiometricEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIOMETRIC_ENABLED, enabled).apply()
        _biometricEnabledFlow.value = enabled
    }

    fun setPin(pin: String): Boolean {
        if (!isValidPinFormat(pin)) return false
        val salt = generateSalt()
        val hash = hashPin(pin, salt)
        prefs.edit()
            .putString(KEY_PIN_SALT, salt)
            .putString(KEY_PIN_HASH, hash)
            .apply()
        _hasPinFlow.value = true
        return true
    }

    fun clearPin() {
        prefs.edit()
            .remove(KEY_PIN_SALT)
            .remove(KEY_PIN_HASH)
            .apply()
        _hasPinFlow.value = false
    }

    fun verifyPin(pin: String): Boolean {
        if (!isValidPinFormat(pin)) return false
        val salt = prefs.getString(KEY_PIN_SALT, null) ?: return false
        val expectedHash = prefs.getString(KEY_PIN_HASH, null) ?: return false
        return verifyPinConstantTime(pin, salt, expectedHash)
    }

    companion object {
        private const val PREFS_NAME = "smartcalendar_security_prefs"
        private const val KEY_LOCK_MODE = "app_lock_mode"
        private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        private const val KEY_PIN_SALT = "pin_salt"
        private const val KEY_PIN_HASH = "pin_hash"

        private val ALLOWED_AUTHENTICATORS =
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL

        fun isValidPinFormat(pin: String): Boolean =
            pin.length == 4 && pin.all { it.isDigit() }

        fun generateSalt(): String {
            val bytes = ByteArray(16)
            SecureRandom().nextBytes(bytes)
            return Base64.getEncoder().encodeToString(bytes)
        }

        fun hashPin(pin: String, salt: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val input = "$salt:$pin:smartcalendar_lock".toByteArray(StandardCharsets.UTF_8)
            val hashBytes = digest.digest(input)
            return Base64.getEncoder().encodeToString(hashBytes)
        }

        fun verifyPinConstantTime(pin: String, salt: String, expectedHash: String): Boolean {
            if (!isValidPinFormat(pin) || salt.isBlank() || expectedHash.isBlank()) return false
            val computed = hashPin(pin, salt).toByteArray(StandardCharsets.UTF_8)
            val expected = expectedHash.toByteArray(StandardCharsets.UTF_8)
            return MessageDigest.isEqual(computed, expected)
        }

        fun canUseBiometricOrDeviceCredential(context: Context): Boolean {
            val manager = BiometricManager.from(context)
            return manager.canAuthenticate(ALLOWED_AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS
        }

        fun canUseHardwareBiometricOnly(context: Context): Boolean {
            val manager = BiometricManager.from(context)
            val strongOrWeak =
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK
            return manager.canAuthenticate(strongOrWeak) == BiometricManager.BIOMETRIC_SUCCESS
        }

        fun promptUnlock(
            activity: FragmentActivity,
            title: String,
            subtitle: String,
            hasFallbackPin: Boolean,
            onSuccess: () -> Unit,
            onErrorOrFallback: (message: String?, usePinFallback: Boolean) -> Unit
        ) {
            if (!canUseBiometricOrDeviceCredential(activity)) {
                onErrorOrFallback(
                    if (hasFallbackPin) null else "Nessuna impronta o blocco schermo configurato sul telefono.",
                    hasFallbackPin
                )
                return
            }

            val executor = ContextCompat.getMainExecutor(activity)
            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    val isNegativeOrCancel =
                        errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                            errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                            errorCode == BiometricPrompt.ERROR_CANCELED
                    onErrorOrFallback(
                        if (isNegativeOrCancel) null else errString.toString(),
                        hasFallbackPin && errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON
                    )
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    // Keep prompt open so user can retry fingerprint
                }
            }

            val prompt = BiometricPrompt(activity, executor, callback)
            val infoBuilder = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setConfirmationRequired(false)

            if (hasFallbackPin) {
                infoBuilder.setNegativeButtonText("Usa PIN app")
                infoBuilder.setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK
                )
            } else {
                infoBuilder.setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
            }

            runCatching {
                prompt.authenticate(infoBuilder.build())
            }.onFailure { err ->
                onErrorOrFallback(err.localizedMessage, hasFallbackPin)
            }
        }
    }
}
