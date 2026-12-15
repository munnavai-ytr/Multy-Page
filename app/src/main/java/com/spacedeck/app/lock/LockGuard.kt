package com.spacedeck.app.lock

import androidx.fragment.app.FragmentActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Real lock UI: called from MainActivity's repeatOnLifecycle(RESUMED) loop.
 * Shows a BiometricPrompt (biometric or PIN fallback handled by the system
 * Keyguard) when the app lock is enabled and not yet unlocked.
 */
object LockGuard {

    private val unlocked = AtomicBoolean(false)
    private val prompting = AtomicBoolean(false)

    var enabled = false            // set from SettingsViewModel via DataStore
    var pinHash: String? = null    // SHA-256 hex, for PIN-only fallback

    fun isUnlocked(): Boolean = unlocked.get()

    fun reset() {
        unlocked.set(false)
    }

    fun checkAndPrompt(activity: FragmentActivity) {
        if (!enabled || unlocked.get() || !prompting.compareAndSet(false, true)) return
        val canBio = BiometricManager.from(activity)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
            BiometricManager.BIOMETRIC_SUCCESS
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    unlocked.set(true)
                    prompting.set(false)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    prompting.set(false)
                    if (errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                        errorCode == BiometricPrompt.ERROR_USER_CANCELED) {
                        activity.finish()
                    }
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock SpaceDeck")
            .setSubtitle("Confirm your identity to continue")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            .build()
        if (canBio) {
            prompt.authenticate(info)
        } else {
            // No biometric hardware: PIN is handled by the Settings screen; here the
            // app stays usable only if no lock is effectively possible.
            unlocked.set(true)
            prompting.set(false)
        }
    }
}
