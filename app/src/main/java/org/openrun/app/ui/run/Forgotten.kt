package org.openrun.app.ui.run

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.openrun.app.R

/** 14 min, or 2 h 14. */
@Composable
fun sinceText(ms: Long): String {
    val m = ms / 60_000
    return if (m >= 60) stringResource(R.string.duration_hm, (m / 60).toInt(), (m % 60).toInt()) else stringResource(R.string.duration_m, m.toInt())
}

/**
 * The plan ended long ago and the session is still running (D44): cut it at the end of the plan, keep it all, or
 * throw it away. The buttons are stacked full width so their words never get squeezed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForgottenDialog(sinceEndMs: Long, onCut: () -> Unit, onKeepAll: () -> Unit, onDiscard: () -> Unit, onContinue: () -> Unit) {
    BasicAlertDialog(onDismissRequest = onContinue) {
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.forgotten_title, sinceText(sinceEndMs)), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.forgotten_body), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
                Button(onClick = onCut, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.forgotten_cut), textAlign = TextAlign.Center) }
                OutlinedButton(onClick = onKeepAll, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.forgotten_keep_all), textAlign = TextAlign.Center) }
                Button(
                    onClick = onDiscard, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer),
                ) { Text(stringResource(R.string.discard), textAlign = TextAlign.Center) }
                TextButton(onClick = onContinue, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.forgotten_continue), textAlign = TextAlign.Center) }
            }
        }
    }
}
