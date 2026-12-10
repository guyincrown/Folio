package com.folio.gallery.ui.components

import android.content.Intent
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.folio.gallery.ui.theme.LocalMessage
import com.folio.gallery.ui.vm.VaultViewModel

private const val AUTH = BIOMETRIC_WEAK or DEVICE_CREDENTIAL

/**
 * Gate for the private album: fingerprint / face where available, always falling back to the device PIN, pattern
 * or password. If the phone has no screen lock at all, the private album refuses to open.
 */
class VaultGate(
    private val activity: FragmentActivity,
    private val vm: VaultViewModel,
    private val message: (String) -> Unit,
) {
    fun isAvailable() = BiometricManager.from(activity).canAuthenticate(AUTH) == BiometricManager.BIOMETRIC_SUCCESS

    fun openSecuritySettings() {
        try { activity.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) } catch (_: Exception) {}
    }

    fun require(onUnlocked: () -> Unit) {
        if (vm.unlocked.value) { onUnlocked(); return }
        if (!isAvailable()) {
            message("Set a screen lock (PIN, pattern or password) in Android settings to use the private album")
            return
        }
        val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                vm.markUnlocked()
                onUnlocked()
            }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (errorCode != BiometricPrompt.ERROR_USER_CANCELED && errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                    errorCode != BiometricPrompt.ERROR_CANCELED) message(errString.toString())
            }
        })
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock private album")
                .setSubtitle("Use your fingerprint, face or screen lock")
                .setAllowedAuthenticators(AUTH)
                .build()
        )
    }
}

@Composable
fun rememberVaultGate(vm: VaultViewModel): VaultGate {
    val ctx = LocalContext.current
    val message = LocalMessage.current
    return remember(ctx, vm) { VaultGate(ctx.findActivity() as FragmentActivity, vm, message) }
}
