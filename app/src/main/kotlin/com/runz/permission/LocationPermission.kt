package com.runz.permission

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.runz.R

private const val FINE = Manifest.permission.ACCESS_FINE_LOCATION
private const val COARSE = Manifest.permission.ACCESS_COARSE_LOCATION

/** Which dialog shows. */
private enum class LocationDialog { Why, ApproximateOnly, Refused }

/**
 * The location check before a run (FR-19). Returns what the Start button calls:
 * - precise location is already allowed: [onStart] straight away;
 * - otherwise it first says why RunZ needs it, then asks Android for fine and coarse location in one request;
 * - if the runner allows only approximate location, or none, it says the chase can't work and offers Settings.
 *
 * The dialogs are placeholders in plain Material, and the texts are in res/values/strings.xml.
 * TODO(Berk, Ellia): Berk's design for these dialogs, and the wording checked by Ellia.
 */
@Composable
fun rememberStartWithLocation(onStart: () -> Unit): () -> Unit {
    val context = LocalContext.current
    var dialog by remember { mutableStateOf<LocationDialog?>(null) }
    val askAndroid = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { answer ->
        when (locationAccess(fine = answer[FINE] == true, coarse = answer[COARSE] == true)) {
            LocationAccess.Precise -> onStart()
            LocationAccess.ApproximateOnly -> dialog = LocationDialog.ApproximateOnly
            LocationAccess.None -> dialog = LocationDialog.Refused
        }
    }

    when (dialog) {
        LocationDialog.Why -> PlaceholderDialog(
            title = R.string.location_why_title,
            text = R.string.location_why_text,
            confirm = R.string.location_continue,
            onConfirm = {
                dialog = null
                // Both at once: Android then lets the runner choose precise or approximate.
                askAndroid.launch(arrayOf(FINE, COARSE))
            },
            onDismiss = { dialog = null },
        )
        LocationDialog.ApproximateOnly -> PlaceholderDialog(
            title = R.string.location_approximate_title,
            text = R.string.location_approximate_text,
            confirm = R.string.location_open_settings,
            onConfirm = {
                dialog = null
                openAppSettings(context)
            },
            onDismiss = { dialog = null },
        )
        LocationDialog.Refused -> PlaceholderDialog(
            title = R.string.location_refused_title,
            text = R.string.location_refused_text,
            confirm = R.string.location_open_settings,
            onConfirm = {
                dialog = null
                openAppSettings(context)
            },
            onDismiss = { dialog = null },
        )
        null -> Unit
    }

    return { if (hasPreciseLocation(context)) onStart() else dialog = LocationDialog.Why }
}

private fun hasPreciseLocation(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, FINE) == PackageManager.PERMISSION_GRANTED

/** The app's page in the phone's Settings, where the runner can turn on precise location. */
private fun openAppSettings(context: Context) {
    context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
    )
}

@Composable
private fun PlaceholderDialog(
    @StringRes title: Int,
    @StringRes text: Int,
    @StringRes confirm: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = { Text(stringResource(text)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.location_not_now)) } },
    )
}
