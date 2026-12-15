package com.spacedeck.app.lock

import android.app.Activity
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * App lock: PIN (stored hashed in DataStore) + biometric via LockGuard's BiometricPrompt.
 * Prompted from MainActivity.onResume; state is read by Settings/lock ViewModel.
 */
@Singleton
class LockGate @Inject constructor() {

    companion object {
        var enabled = false            // kept in sync with DataStore by the settings VM
        var pinHash: String? = null
        private val unlocked = AtomicBoolean(false)

        fun hashPin(pin: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
            return digest.digest(("spacedeck-salt:" + pin).toByteArray())
                .joinToString("") { "%02x".format(it) }
        }

        fun isUnlocked(): Boolean = unlocked.get()

        fun reset() { unlocked.set(false) }

        /** Called on Activity resume; delegates to LockGuard. */
        fun checkAndPrompt(activity: androidx.fragment.app.FragmentActivity) {
            if (enabled) {
                LockGuard.enabled = enabled
                LockGuard.pinHash = pinHash
                LockGuard.checkAndPrompt(activity)
            }
        }
    }
}
