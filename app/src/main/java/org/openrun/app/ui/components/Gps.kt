package org.openrun.app.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import org.openrun.app.R

/** The GPS of a session needs the precise position. */
fun hasPreciseLocation(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

/** Turning the GPS on, wherever it is chosen (D32). [refused]: the last ask was answered no. */
class GpsSwitch {
    var refused by mutableStateOf(false)
        internal set
    internal var ask: () -> Unit = {}
    internal var pendingOn: (() -> Unit)? = null
    internal var has: () -> Boolean = { false }

    /** With the permission already there the GPS is on at once; otherwise Android asks, and it stays off on a no. */
    fun turnOn(onOn: () -> Unit) {
        if (has()) { refused = false; onOn() } else { pendingOn = onOn; ask() }
    }
}

@Composable
fun rememberGpsSwitch(): GpsSwitch {
    val context = LocalContext.current
    val switch = remember { GpsSwitch() }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val ok = result[Manifest.permission.ACCESS_FINE_LOCATION] == true
        switch.refused = !ok
        if (ok) switch.pendingOn?.invoke()
        switch.pendingOn = null
    }
    switch.ask = { launcher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) }
    switch.has = { hasPreciseLocation(context) }
    return switch
}

/** Why the GPS stayed off, and the way to Android's settings (after two refusals, Android no longer asks). */
@Composable
fun GpsRefusedNote() {
    val context = LocalContext.current
    Column {
        Text(stringResource(R.string.gps_refused), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }) { Text(stringResource(R.string.open_app_settings), fontWeight = FontWeight.Bold) }
    }
}
