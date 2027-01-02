// app/src/main/java/com/nerdants/financetracker/security/AppLockGate.kt   (NEW)
package com.nerdants.financetracker.security

import android.view.WindowManager
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nerdants.financetracker.ui.design.AppButton
import com.nerdants.financetracker.ui.design.AppLogo
import com.nerdants.financetracker.ui.design.LocalLaunchReady
import com.nerdants.financetracker.ui.design.appLights

/** The lock state must be shared by the gate (MainActivity) and the settings screen: both use the ACTIVITY as owner. */
@Composable
fun rememberAppLock(): AppLockViewModel {
    val activity = requireNotNull(LocalContext.current.findActivity()) { "No activity" }
    return viewModel(viewModelStoreOwner = activity)
}

/** Wrap the whole UI. While locked, the content is hidden from touch and from accessibility services. */
@Composable
fun AppLockGate(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val activity = ctx.findActivity() as? FragmentActivity
    val lock = rememberAppLock()
    val locked by lock.locked.collectAsStateWithLifecycle()
    val enabled by lock.enabled.collectAsStateWithLifecycle()
    val owner = LocalLifecycleOwner.current

    // Remember when the app left the screen and decide on return.
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                // A rotation stops and restarts the activity within milliseconds. That is not "leaving the app".
                Lifecycle.Event.ON_STOP -> if (activity?.isChangingConfigurations != true) lock.onBackground()
                Lifecycle.Event.ON_START -> lock.onForeground()
                else -> {}
            }
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }

    // FLAG_SECURE while the lock is on: hides the app in the recent-apps thumbnail and blocks screenshots.
    DisposableEffect(enabled, activity) {
        val w = activity?.window
        if (enabled) w?.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { if (enabled) w?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }

    var error by remember { mutableStateOf<String?>(null) }
    val available = remember(locked) { DeviceAuth.isAvailable(ctx) }

    fun ask() {
        val a = activity ?: return
        error = null
        DeviceAuth.prompt(a, "Unlock Finance Tracker", "Use your fingerprint, face or screen lock",
            onSuccess = { lock.unlock() }, onFailure = { error = it })
    }
    LaunchedEffect(locked, available) { if (locked && available) ask() }

    val launchReady = LocalLaunchReady.current
    LaunchedEffect(locked) { if (locked) launchReady() }       // nothing to wait for: the lock screen is what opens
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().then(if (locked) Modifier.clearAndSetSemantics { } else Modifier)) { content() }
        if (locked) {
            Column(
                Modifier.fillMaxSize().appLights()
                    .pointerInput(Unit) { detectTapGestures { } }          // swallow every touch
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AppLogo()
                Spacer(Modifier.height(20.dp))
                Text("Finance Tracker is locked", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                if (available) {
                    Text("Unlock with your fingerprint, face or screen lock.", textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    error?.let { Spacer(Modifier.height(8.dp)); Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center) }
                    Spacer(Modifier.height(24.dp))
                    AppButton(onClick = { ask() }) { Text("Unlock") }
                } else {
                    // The phone's screen lock was removed after app lock was switched on: do not trap the user.
                    Text("This phone no longer has a screen lock, so it can't verify you. Set one up in the phone's settings, or turn app lock off.",
                        textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(24.dp))
                    TextButton(onClick = { lock.setEnabled(false) }) { Text("Turn off app lock") }
                }
            }
        }
    }
}
