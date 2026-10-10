package com.rynance.app.ui.security

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.rynance.app.BuildConfig
import com.rynance.app.ui.LocalSnackbarHostState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

sealed interface GateOutcome {
    /** [bypassed] is true only in debug builds on devices with no screen lock (e.g. a fresh emulator). */
    data class Granted(val bypassed: Boolean = false) : GateOutcome
    data class Denied(val message: String) : GateOutcome
}

/**
 * BiometricPrompt gate (BIOMETRIC_STRONG or device credential). Used before vault unlock
 * create/release and before saving settings — a speed bump against impulse decisions.
 */
object BiometricGate {

    /**
     * STRONG | DEVICE_CREDENTIAL is unsupported on API < 30, so older devices fall back to
     * WEAK | DEVICE_CREDENTIAL (still a deliberate unlock step).
     */
    fun authenticators(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BIOMETRIC_STRONG or DEVICE_CREDENTIAL
        } else {
            BIOMETRIC_WEAK or DEVICE_CREDENTIAL
        }

    fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onResult: (GateOutcome) -> Unit,
    ) {
        val status = BiometricManager.from(activity).canAuthenticate(authenticators())
        if (status != BiometricManager.BIOMETRIC_SUCCESS) {
            if (BuildConfig.DEBUG) {
                onResult(GateOutcome.Granted(bypassed = true))
            } else {
                onResult(
                    GateOutcome.Denied(
                        "Protected action: set up a screen lock or fingerprint in system settings first.",
                    ),
                )
            }
            return
        }

        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onResult(GateOutcome.Granted())
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                val message = when (errorCode) {
                    BiometricPrompt.ERROR_USER_CANCELED,
                    BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                    BiometricPrompt.ERROR_CANCELED,
                    -> "Authentication cancelled. Nothing was changed."
                    BiometricPrompt.ERROR_LOCKOUT,
                    BiometricPrompt.ERROR_LOCKOUT_PERMANENT,
                    -> "Too many attempts. Try again later."
                    else -> errString.toString()
                }
                onResult(GateOutcome.Denied(message))
            }
            // onAuthenticationFailed = one bad attempt; the system prompt stays open, so ignore.
        }

        val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), callback)
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(authenticators())
            .setConfirmationRequired(true)
            .build()
        prompt.authenticate(info)
    }
}

tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}

/** Compose-friendly launcher: `gate.guard("Release funds", "…") { vm.release(id) }`. */
class BiometricGateLauncher internal constructor(
    private val activity: FragmentActivity?,
    private val scope: CoroutineScope,
    private val notify: suspend (String) -> Unit,
) {
    fun guard(title: String, subtitle: String, action: () -> Unit) {
        val host = activity
        if (host == null) {
            scope.launch { notify("Secure prompt unavailable on this screen.") }
            return
        }
        BiometricGate.authenticate(host, title, subtitle) { outcome ->
            when (outcome) {
                is GateOutcome.Granted -> {
                    if (outcome.bypassed) {
                        scope.launch { notify("Debug build: no screen lock on this device, gate skipped.") }
                    }
                    action()
                }
                is GateOutcome.Denied -> scope.launch { notify(outcome.message) }
            }
        }
    }
}

@Composable
fun rememberBiometricGate(): BiometricGateLauncher {
    val context = LocalContext.current
    val snackbar = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    return remember(context, snackbar, scope) {
        BiometricGateLauncher(
            activity = context.findFragmentActivity(),
            scope = scope,
            notify = { message -> snackbar.showSnackbar(message) },
        )
    }
}
