package org.openrun.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material.icons.rounded.WatchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.openrun.app.R
import org.openrun.app.watch.SyncState

/** The sync with the watch, at the top of the home screen: it unfolds, works, says the result, and folds away (D56). */
@Composable
fun SyncBar(state: SyncState) {
    // what it said last stays written while it folds
    var shown by remember { mutableStateOf<SyncState>(SyncState.Running) }
    if (state != SyncState.Idle) shown = state
    AnimatedVisibility(state != SyncState.Idle, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = RoundedCornerShape(17.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Icon(if (shown == SyncState.OutOfReach) Icons.Rounded.WatchOff else Icons.Rounded.Watch, null, Modifier.padding(horizontal = 14.dp, vertical = 7.dp).size(20.dp))
                }
                when (shown) {
                    SyncState.Running -> CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    is SyncState.Done -> Icon(Icons.Rounded.Check, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                    else -> {}
                }
                Text(
                    when (val s = shown) {
                        is SyncState.Done -> if (s.received > 0) pluralStringResource(R.plurals.sync_received, s.received, s.received) else stringResource(R.string.sync_up_to_date)
                        SyncState.OutOfReach -> stringResource(R.string.sync_away)
                        else -> stringResource(R.string.sync_running)
                    },
                    Modifier.weight(1f).animateContentSize(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (shown == SyncState.Running) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }
}
