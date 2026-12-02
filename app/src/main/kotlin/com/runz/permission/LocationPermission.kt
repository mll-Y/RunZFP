package com.runz.permission

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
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
import androidx.core.location.LocationManagerCompat
import com.runz.R

private const val FINE = Manifest.permission.ACCESS_FINE_LOCATION
private const val COARSE = Manifest.permission.ACCESS_COARSE_LOCATION

/** Which dialog shows. */
private enum class LocationDialog { Why, ApproximateOnly, Refused, LocationSwitchOff }

/**
 * The location check before a run (FR-19). Returns what the Start button calls:
 * - precise location is already allowed: [onStart] straight away;
 * - otherwise it first says why RunZ needs it, then asks Android for fine and coarse location in one request;
 * - if the runner allows only approximate location, or none, it says the chase can't work and offers Settings;
 * - with precise location allowed but the phone's own location switched off, it asks to turn it on, because
 *   the GPS would give no position and the run would only wait for a signal.
 * Which of these happens is decided by [startStep] and [stepAfterAnswer] (LocationAccessTest).
 *
 * The dialogs are placeholders in plain Material, and the texts are in res/values/strings.xml.
 * TODO(Berk, Ellia): Berk's design for these dialogs, and the wording checked by Ellia.
 */
@Composable
fun rememberStartWithLocation(onStart: () -> Unit): () -> Unit {
    val context = LocalContext.current
    var dialog by remember { mutableStateOf<LocationDialog?>(null) }
    fun go(step: StartStep) {
        when (step) {
            StartStep.Start -> onStart()
            StartStep.ExplainAndAsk -> dialog = LocationDialog.Why
            StartStep.PreciseInSettings -> dialog = LocationDialog.ApproximateOnly
            StartStep.AllowInSettings -> dialog = LocationDialog.Refused
            StartStep.TurnOnLocation -> dialog = LocationDialog.LocationSwitchOff
        }
    }
    val askAndroid = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { answer ->
        val access = locationAccess(fine = answer[FINE] == true, coarse = answer[COARSE] == true)
        go(stepAfterAnswer(access, locationOn(context)))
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
        LocationDialog.LocationSwitchOff -> PlaceholderDialog(
            title = R.string.location_switch_off_title,
            text = R.string.location_switch_off_text,
            confirm = R.string.location_turn_on,
            onConfirm = {
                dialog = null
                openLocationSettings(context)
            },
            onDismiss = { dialog = null },
        )
        null -> Unit
    }

    return { go(startStep(currentAccess(context), locationOn(context))) }
}

private fun currentAccess(context: Context): LocationAccess = locationAccess(
    fine = ContextCompat.checkSelfPermission(context, FINE) == PackageManager.PERMISSION_GRANTED,
    coarse = ContextCompat.checkSelfPermission(context, COARSE) == PackageManager.PERMISSION_GRANTED,
)

/** The phone's own location switch (quick settings or Settings, Location). Off, the GPS gives no position. */
private fun locationOn(context: Context): Boolean =
    context.getSystemService(LocationManager::class.java)?.let { LocationManagerCompat.isLocationEnabled(it) } == true

/** The phone's Location settings, where the runner can switch location on. */
private fun openLocationSettings(context: Context) {
    context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
}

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
