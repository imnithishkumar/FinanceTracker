// app/src/main/java/com/nerdants/financetracker/security/AppLock.kt   (NEW)
package com.nerdants.financetracker.security

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.AndroidViewModel
import com.nerdants.financetracker.domain.security.AppLockPolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

fun Context.findActivity(): ComponentActivity? {
    var c: Context = this
    while (c is ContextWrapper) { if (c is ComponentActivity) return c; c = c.baseContext }
    return null
}

/** Fingerprint / face / device PIN, pattern or password. Nothing is stored by the app: Android does the checking. */
object DeviceAuth {
    /** Weak biometrics (fingerprint, face) or the phone's own screen lock. */
    private const val AUTHENTICATORS = BIOMETRIC_WEAK or DEVICE_CREDENTIAL

    fun isAvailable(ctx: Context): Boolean =
        BiometricManager.from(ctx).canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS

    fun prompt(activity: FragmentActivity, title: String, subtitle: String, onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        val executor = ContextCompat.getMainExecutor(activity)
        val bp = BiometricPrompt(activity, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = onFailure(errString.toString())
            // onAuthenticationFailed (a wrong finger) is not final: the system dialog keeps asking.
        })
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title).setSubtitle(subtitle)
            .setAllowedAuthenticators(AUTHENTICATORS)          // no negative button when DEVICE_CREDENTIAL is allowed
            .setConfirmationRequired(false)
            .build()
        bp.authenticate(info)
    }
}

/**
 * Activity-scoped, so the lock state survives rotation but a new process always starts locked.
 * The "enabled" flag and the grace period are plain preferences: they are not secrets.
 */
class AppLockViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("app_lock", Context.MODE_PRIVATE)

    private val _enabled = MutableStateFlow(prefs.getBoolean("enabled", false))
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _graceSeconds = MutableStateFlow(prefs.getInt("grace", 30))
    val graceSeconds: StateFlow<Int> = _graceSeconds.asStateFlow()

    private val _locked = MutableStateFlow(_enabled.value)      // cold start: locked when enabled
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    private var backgroundedAt: Long? = null                    // elapsedRealtime: immune to clock changes

    fun onBackground() { backgroundedAt = SystemClock.elapsedRealtime() }

    fun onForeground() {
        val shouldLock = AppLockPolicy.shouldLock(
            enabled = _enabled.value, coldStart = false,
            backgroundedAtMs = backgroundedAt, nowMs = SystemClock.elapsedRealtime(), graceSeconds = _graceSeconds.value
        )
        if (shouldLock) _locked.value = true
        backgroundedAt = null
    }

    fun unlock() { _locked.value = false }

    fun setEnabled(on: Boolean) {
        prefs.edit().putBoolean("enabled", on).apply()
        _enabled.value = on
        _locked.value = false           // the user just proved who they are in order to change this
    }

    fun setGrace(seconds: Int) {
        prefs.edit().putInt("grace", seconds).apply()
        _graceSeconds.value = seconds
    }
}
