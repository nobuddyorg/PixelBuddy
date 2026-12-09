package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/**
 * Returns a function that calls [onGranted] once the calendar permission is there, asking for it first if needed
 * (#27); [onDenied] if the user says no. Only asked when the user turns the next event on.
 */
@Composable
internal fun rememberCalendarAccess(
    onGranted: () -> Unit,
    onDenied: () -> Unit,
): () -> Unit = rememberPermissionAccess(Manifest.permission.READ_CALENDAR, onGranted, onDenied)

/**
 * Returns a function that calls [onGranted] once [permission] is granted, asking for it first if needed; [onDenied]
 * if the user says no.
 */
@Composable
internal fun rememberPermissionAccess(
    permission: String,
    onGranted: () -> Unit,
    onDenied: () -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val granted by rememberUpdatedState(onGranted)
    val denied by rememberUpdatedState(onDenied)
    val request =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
            if (ok) granted() else denied()
        }
    return {
        val has = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        if (has) granted() else request.launch(permission)
    }
}

/** Whether the search may read the contacts (#235); asked again whenever the settings show. */
internal fun Context.hasContactsAccess() =
    ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
