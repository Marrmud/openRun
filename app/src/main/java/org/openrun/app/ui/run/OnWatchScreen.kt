package org.openrun.app.ui.run

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.openrun.app.R
import org.openrun.app.run.StartChoice
import org.openrun.app.ui.components.BrandTitle
import org.openrun.app.ui.components.GoButton
import org.openrun.app.ui.openRun

/**
 * "C'est parti" with a watch in reach (D53): the session opens on the watch, which records it; the phone only waits.
 * If the watch does not answer, or the runner prefers, the phone runs it instead.
 */
@Composable
fun OnWatchScreen(programId: String?, index: Int, choice: StartChoice, onPhone: () -> Unit, onHome: () -> Unit) {
    val app = LocalContext.current.openRun
    var answered by rememberSaveable { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(Unit) {
        if (answered == null) answered = app.watch.startOnWatch(programId, index, choice.skipWarmup, choice.skipCooldown, choice.treadmill ?: true)
    }
    Column(
        Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
    ) {
        Icon(Icons.Rounded.Watch, null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
        BrandTitle(stringResource(R.string.on_watch_title))
        Text(
            stringResource(if (answered == false) R.string.on_watch_failed else R.string.on_watch_body),
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
        GoButton(stringResource(R.string.on_watch_phone), onClick = onPhone, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        TextButton(onClick = onHome) { Text(stringResource(R.string.back_home), fontWeight = FontWeight.Bold) }
    }
}
