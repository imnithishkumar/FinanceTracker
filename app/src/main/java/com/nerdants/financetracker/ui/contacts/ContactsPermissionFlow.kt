// app/src/main/java/com/nerdants/financetracker/ui/contacts/ContactsPermissionFlow.kt   (NEW)
package com.nerdants.financetracker.ui.contacts

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.nerdants.financetracker.ui.design.AppAlertDialog

private enum class Step { IDLE, EXPLAIN, DENIED_ONCE, DENIED_FOREVER }

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Runs the READ_CONTACTS flow when [active] becomes true and reports the outcome through [onFinished]
 * (true = granted). Contacts are sensitive, so it always explains first. Every dialog offers
 * "Enter manually", so a denial never blocks the user: the caller falls back to the manual form.
 *
 *   explain -> system prompt -> granted: done
 *                            -> denied once: explain again or enter manually
 *                            -> denied for good ("Don't ask again"): open Settings or enter manually
 */
@Composable
fun ContactsPermissionFlow(active: Boolean, onFinished: (granted: Boolean) -> Unit) {
    val context = LocalContext.current
    var step by remember { mutableStateOf(Step.IDLE) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            step = Step.IDLE
            onFinished(true)
        } else {
            val activity = context.findActivity()
            val canAskAgain = activity != null &&
                ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.READ_CONTACTS)
            step = if (canAskAgain) Step.DENIED_ONCE else Step.DENIED_FOREVER
        }
    }

    LaunchedEffect(active) {
        if (active && step == Step.IDLE) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
            if (granted) onFinished(true) else step = Step.EXPLAIN
        }
    }

    fun manual() { step = Step.IDLE; onFinished(false) }

    when (step) {
        Step.IDLE -> Unit
        Step.EXPLAIN -> AppAlertDialog(
            onDismissRequest = { manual() },
            title = { Text("Allow access to your contacts?") },
            text = {
                Text(
                    "Finance Tracker reads your contacts only so you can pick a person instead of typing their details. " +
                        "Only the people you choose are saved, to your own account, so you still have them on a new phone. The rest of your contacts stay on this phone. " +
                        "You can always type the details yourself."
                )
            },
            confirmButton = { TextButton(onClick = { launcher.launch(Manifest.permission.READ_CONTACTS) }) { Text("Continue") } },
            dismissButton = { TextButton(onClick = { manual() }) { Text("Enter manually") } }
        )
        Step.DENIED_ONCE -> AppAlertDialog(
            onDismissRequest = { manual() },
            title = { Text("Contacts access was not allowed") },
            text = { Text("You can try again, or type the person's details instead.") },
            confirmButton = { TextButton(onClick = { step = Step.EXPLAIN }) { Text("Try again") } },
            dismissButton = { TextButton(onClick = { manual() }) { Text("Enter manually") } }
        )
        Step.DENIED_FOREVER -> AppAlertDialog(
            onDismissRequest = { manual() },
            title = { Text("Contacts access is turned off") },
            text = { Text("To import from your phone, allow Contacts for this app in Settings. Or type the details yourself.") },
            confirmButton = {
                TextButton(onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                    manual()
                }) { Text("Open settings") }
            },
            dismissButton = { TextButton(onClick = { manual() }) { Text("Enter manually") } }
        )
    }
}
