package org.nextgen.launcher.features.privacy

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Gates hidden apps behind the device's biometrics or screen lock.
 */
class PrivacyManager(private val context: Context) {

    /** True when a fingerprint, face or screen lock is set up and can be asked for. */
    fun canAuthenticate(): Boolean =
        BiometricManager.from(context).canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS

    /** Shows the system prompt. Exactly one of the callbacks runs; anything but success is a refusal. */
    fun authenticate(
        activity: FragmentActivity,
        subtitle: String,
        onError: (String) -> Unit,
        onSuccess: () -> Unit
    ) {
        if (!canAuthenticate()) {
            onError("Set up a screen lock on this device first")
            return
        }
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(context),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()

                // A single failed attempt is not final: the prompt stays open and shows its own message.
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = onError(errString.toString())
            }
        )
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock hidden apps")
                .setSubtitle(subtitle)
                .setAllowedAuthenticators(AUTHENTICATORS)
                .build()
        )
    }

    private companion object {
        // BIOMETRIC_STRONG combined with DEVICE_CREDENTIAL is not supported on Android 9 and 10.
        const val AUTHENTICATORS =
            BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
    }
}
