package org.openrun.app.ui.program

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.openrun.app.R
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.rounded.Repeat
import org.openrun.app.ui.components.BrandTitle
import org.openrun.app.ui.components.GoButton
import org.openrun.app.ui.components.PillTabs
import org.openrun.app.ui.openRun
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.background
import org.openrun.app.ui.components.LineColor
import org.openrun.app.ui.components.PhaseBadge
import org.openrun.app.ui.components.TipBubble
import org.openrun.app.ui.components.WorkoutBar
import org.openrun.app.ui.theme.RunTheme
import org.openrun.app.ui.tipText
import org.openrun.core.PhaseKind
import org.openrun.core.Program

/**
 * The session in detail, with the choice to skip the warm-up or the cool-down and, for this session only, to run
 * outside with the GPS or on a treadmill (D48). The detail scrolls; where and "C'est parti" stay in sight at the
 * bottom, with a soft fade above them while there is more to see.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionSheet(program: Program, index: Int, onDismiss: () -> Unit, onStart: (org.openrun.app.run.StartChoice) -> Unit) {
    val full = program.sessions[index]
    val (week, day) = program.locate(index)
    var skipWarmup by remember { mutableStateOf(false) }
    var skipCooldown by remember { mutableStateOf(false) }
    // starts from the default of the settings; changing it here is for this session only, the settings stay as they are
    val app = androidx.compose.ui.platform.LocalContext.current.openRun
    val settings by app.settings.settings.collectAsState(initial = null)
    var treadmill by remember { mutableStateOf<Boolean?>(null) }
    val onTreadmill = treadmill ?: settings?.treadmill ?: true
    val shown = full.let { if (skipWarmup) it.withoutWarmup() else it }.let { if (skipCooldown) it.withoutCooldown() else it }
    val scroll = rememberScrollState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // the sheet's window stays over the screen until its way out is over, eating the next tap on another day:
    // once it is going away and nearly out of sight, let it go at once
    val screenHeight = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.height
    var gone by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(sheetState) {
        // it starts hidden and slides up: only a sheet that was open can be on its way out
        var opened = false
        androidx.compose.runtime.snapshotFlow {
            if (sheetState.currentValue == androidx.compose.material3.SheetValue.Expanded) opened = true
            opened && sheetState.targetValue == androidx.compose.material3.SheetValue.Hidden &&
                (runCatching { sheetState.requireOffset() }.getOrNull() ?: 0f) > screenHeight * 0.8f
        }.collect { if (it && !gone) { gone = true; onDismiss() } }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!gone) { gone = true; onDismiss() } }, sheetState = sheetState, containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = { sheetInsets }, modifier = Modifier.padding(top = sheetTopGap()),
    ) {
        Column {
            Box(Modifier.weight(1f, fill = false)) {
                Column(
                    Modifier.verticalScroll(scroll).padding(horizontal = 20.dp).padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    BrandTitle(stringResource(R.string.week_day, week, day))
                    Text(stringResource(R.string.session_minutes, shown.totalSeconds / 60), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    val tip = tipText(program.weeks[week - 1].tipKey)
                    if (tip.isNotEmpty()) TipBubble(tip, mascotSize = 34.dp, mint = true)

                    WorkoutBar(shown)

                    PhaseSummary(shown)

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.skip_warmup), style = MaterialTheme.typography.bodyLarge)
                            Text(stringResource(R.string.skip_warmup_sub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = skipWarmup, onCheckedChange = { skipWarmup = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.skip_cooldown), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Switch(checked = skipCooldown, onCheckedChange = { skipCooldown = it })
                    }
                }
                // more below: the list fades out under the footer, so it reads as something to scroll
                if (scroll.canScrollForward) Box(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(36.dp).background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(listOf(MaterialTheme.colorScheme.surface.copy(alpha = 0f), MaterialTheme.colorScheme.surface)),
                    ),
                )
            }
            StartFooter(onTreadmill, onTreadmillChange = { treadmill = it }) {
                onStart(org.openrun.app.run.StartChoice(skipWarmup, skipCooldown, treadmill = onTreadmill))
            }
        }
    }
}

/**
 * A sheet almost as tall as the screen reached under the status bar: it then made room for it at its top, so it grew,
 * so it climbed, so it made more room... by itself for five seconds, fighting the finger that pulled it down (a session
 * of week 3 is just that tall). So it stays below the status bar, and only makes room for the bar at the bottom.
 */
private val sheetInsets: WindowInsets @Composable get() = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)

@Composable
private fun sheetTopGap() = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 8.dp

/**
 * The bottom of a preview, always in sight: where this session is run, then "C'est parti". Choosing "Dehors" asks
 * Android for the position the first time (D32); on a no, the session stays on the treadmill and says why.
 */
@Composable
internal fun StartFooter(onTreadmill: Boolean, onTreadmillChange: (Boolean) -> Unit, onGo: () -> Unit) {
    val gps = org.openrun.app.ui.components.rememberGpsSwitch()
    Column(Modifier.padding(horizontal = 20.dp).padding(top = 6.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.where_run), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        PillTabs(
            listOf(false, true), onTreadmill,
            label = { t -> stringResource(if (t) R.string.where_treadmill else R.string.where_outside) },
            onSelect = { t -> if (t) onTreadmillChange(true) else gps.turnOn { onTreadmillChange(false) } },
        )
        if (onTreadmill && gps.refused) org.openrun.app.ui.components.GpsRefusedNote()
        GoButton(stringResource(R.string.lets_go), onClick = onGo, modifier = Modifier.padding(top = 4.dp))
    }
}

/** A free run has no plan to show: only where it is run, then "C'est parti" (D32). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FreeRunSheet(onDismiss: () -> Unit, onStart: (org.openrun.app.run.StartChoice) -> Unit) {
    val app = androidx.compose.ui.platform.LocalContext.current.openRun
    val settings by app.settings.settings.collectAsState(initial = null)
    var treadmill by remember { mutableStateOf<Boolean?>(null) }
    val onTreadmill = treadmill ?: settings?.treadmill ?: true
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = { sheetInsets }, modifier = Modifier.padding(top = sheetTopGap()),
    ) {
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            BrandTitle(stringResource(R.string.free_run))
            Text(stringResource(R.string.free_run_sub), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        StartFooter(onTreadmill, onTreadmillChange = { treadmill = it }) { onStart(org.openrun.app.run.StartChoice(treadmill = onTreadmill)) }
    }
}

/**
 * The session as it is run (D42, D47): the warm-up, then each group in its place, a block done several times in a row
 * on a soft panel headed by the repeat icon and "× 2", plain phases as plain lines, then the cool-down.
 */
@Composable
private fun PhaseSummary(workout: org.openrun.core.Workout) {
    val l = org.openrun.core.SessionLayouts.of(workout)
    Column {
        l.warmup?.let { PhaseLine(it) }
        l.groups.forEach { g ->
            if (g.repeated) {
                Surface(
                    shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Repeat, stringResource(R.string.repeat_times_desc, g.times), Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("× ${g.times}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        g.phases.forEach { PhaseLine(it) }
                    }
                }
            } else g.phases.forEach { PhaseLine(it) }
        }
        l.cooldown?.let { PhaseLine(it) }
    }
}

@Composable
private fun PhaseLine(phase: org.openrun.core.Phase) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val name = when (phase.kind) {
        PhaseKind.WARMUP -> R.string.phase_warmup; PhaseKind.RUN -> R.string.phase_run
        PhaseKind.WALK -> R.string.phase_walk; PhaseKind.COOLDOWN -> R.string.phase_cooldown
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        PhaseBadge(phase.kind)
        Text(stringResource(name), fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f).padding(start = 10.dp))
        Text(durationText(context, phase.seconds), fontWeight = FontWeight.SemiBold)
    }
}

private fun durationText(context: android.content.Context, seconds: Int): String {
    val m = seconds / 60
    val s = seconds % 60
    return when {
        m == 0 -> context.getString(R.string.duration_s, s)
        s == 0 -> context.getString(R.string.duration_m, m)
        else -> context.getString(R.string.duration_ms, m, s)
    }
}
