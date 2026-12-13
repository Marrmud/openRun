package org.openrun.app.ui.settings

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import org.openrun.app.ui.components.BrandTitle
import org.openrun.app.ui.components.LineColor
import org.openrun.app.ui.components.PillTabs
import org.openrun.app.R
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.launch
import org.openrun.app.ui.SettingsViewModel
import org.openrun.app.ui.openRun
import org.openrun.core.AppSettings
import org.openrun.core.MusicMode
import org.openrun.core.ScreenStyle
import org.openrun.core.VibrationIntensity

@Composable
fun SettingsScreen(vm: SettingsViewModel, onBack: () -> Unit) {
    val s by vm.settings.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    // what a session reads once at its start (GPS or not, the audio focus) waits for the session to end
    val running = org.openrun.app.run.RunSession.state.collectAsState().value != null
    val gps = org.openrun.app.ui.components.rememberGpsSwitch()
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(start = 6.dp, end = 18.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
            BrandTitle(stringResource(R.string.settings), size = 24)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 24.dp)) {
            // ---- voice and sounds ----
            Section(Icons.AutoMirrored.Filled.VolumeUp, R.string.section_voice)
            SetGroup {
            SwitchRow(R.string.voice, R.string.voice_sub, s.voice) { v -> vm.update { it.copy(voice = v) } }
            AnimatedVisibility(s.voice) {
                Column(Modifier.padding(start = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.voice_volume), modifier = Modifier.padding(end = 12.dp))
                        Slider(value = s.voiceVolume, onValueChange = { v -> vm.update { it.copy(voiceVolume = v) } }, modifier = Modifier.weight(1f))
                    }
                    SwitchRow(R.string.countdown, R.string.countdown_sub, s.countdown) { v -> vm.update { it.copy(countdown = v) } }
                    SwitchRow(R.string.encouragements, null, s.encouragements) { v -> vm.update { it.copy(encouragements = v) } }
                    SwitchRow(R.string.time_reminder, R.string.time_reminder_sub, s.timeReminder) { v -> vm.update { it.copy(timeReminder = v) } }
                }
            }
            SwitchRow(R.string.beeps, R.string.beeps_sub, s.beeps) { v -> vm.update { it.copy(beeps = v) } }
            AnimatedVisibility(s.beeps) {
                Column(Modifier.padding(start = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.beep_volume), modifier = Modifier.padding(end = 12.dp))
                        Slider(value = s.beepVolume, onValueChange = { v -> vm.update { it.copy(beepVolume = v) } }, modifier = Modifier.weight(1f))
                    }
                    SwitchRow(R.string.start_end_signal, R.string.start_end_signal_sub, s.startEndSignal) { v -> vm.update { it.copy(startEndSignal = v) } }
                }
            }
            }
            AnimatedVisibility(s.playsSound) { MusicBlock(s, enabled = !running) { m -> vm.update { it.copy(musicMode = m) } } }

            // ---- vibrations ----
            Section(Icons.Filled.Vibration, R.string.section_vibrations)
            SetGroup {
            SwitchRow(R.string.vibrate_phone, null, s.vibratePhone) { v -> vm.update { it.copy(vibratePhone = v) } }
            AnimatedVisibility(s.vibratePhone) {
                Segmented(
                    options = VibrationIntensity.entries.toList(),
                    selected = s.vibrationIntensity,
                    label = { stringResource(when (it) { VibrationIntensity.LOW -> R.string.intensity_low; VibrationIntensity.MEDIUM -> R.string.intensity_medium; VibrationIntensity.HIGH -> R.string.intensity_high }) },
                    onSelect = { i -> vm.update { it.copy(vibrationIntensity = i) }; org.openrun.app.run.previewVibration(context, i) },
                    modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
                )
            }
            SwitchRow(R.string.vibrate_watch, null, s.vibrateWatch) { v -> vm.update { it.copy(vibrateWatch = v) } }
            }

            // ---- session ----
            Section(Icons.Filled.DirectionsRun, R.string.section_session)
            SetGroup {
            SwitchRow(R.string.keep_screen_on, R.string.keep_screen_on_sub, s.keepScreenOn) { v -> vm.update { it.copy(keepScreenOn = v) } }
            SwitchRow(R.string.lock_at_start, R.string.lock_at_start_sub, s.lockAtStart) { v -> vm.update { it.copy(lockAtStart = v) } }
            // GPS on by default, shown the way round people think of it; turning it on asks for the position (D32)
            SwitchRow(R.string.gps_default, if (running) R.string.after_run else R.string.gps_default_sub, !s.treadmill, enabled = !running) { on ->
                if (on) gps.turnOn { vm.update { it.copy(treadmill = false) } } else vm.update { it.copy(treadmill = true) }
            }
            if (s.treadmill && gps.refused) org.openrun.app.ui.components.GpsRefusedNote()
            SwitchRow(R.string.auto_pause, R.string.auto_pause_sub, s.autoPause) { v -> vm.update { it.copy(autoPause = v) } }
            StyleRow(s.defaultStyle) { st -> vm.update { it.copy(defaultStyle = st) } }
            StepperRow(R.string.weekly_goal, stringResource(R.string.goal_value, s.weeklyGoal), { vm.update { it.copy(weeklyGoal = it.weeklyGoal - 1) } }, { vm.update { it.copy(weeklyGoal = it.weeklyGoal + 1) } })
            }

            // ---- health ----
            Section(Icons.Filled.Favorite, R.string.section_health)
            SetGroup {
            StepperRow(R.string.my_weight, "${s.weightKg.toInt()} kg", { vm.update { it.copy(weightKg = it.weightKg - 1) } }, { vm.update { it.copy(weightKg = it.weightKg + 1) } }, subtitle = R.string.my_weight_sub)
            // for the heart rate zones of the watch (D54)
            StepperRow(R.string.my_age, stringResource(R.string.age_value, s.age), { vm.update { it.copy(age = it.age - 1) } }, { vm.update { it.copy(age = it.age + 1) } }, subtitle = R.string.my_age_sub)
            HealthConnectRow(enabled = s.healthConnect) { on -> vm.update { it.copy(healthConnect = on) } }
            }

            // ---- watch (D51 to D53) ----
            Section(Icons.Filled.Watch, R.string.section_watch)
            SetGroup {
            val node by context.openRun.watch.watch.collectAsState()
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(node?.displayName ?: stringResource(R.string.watch_none), style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(if (node != null) R.string.watch_ready else R.string.watch_none_sub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (node != null) Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
            }
            SwitchRow(R.string.open_on_watch, R.string.open_on_watch_sub, s.openOnWatch) { v -> vm.update { it.copy(openOnWatch = v) } }
            }

            // ---- about ----
            Section(Icons.Filled.Info, R.string.section_about)
            val version = androidx.compose.ui.platform.LocalContext.current.let { c ->
                runCatching { c.packageManager.getPackageInfo(c.packageName, 0).versionName }.getOrNull().orEmpty()
            }
            SetGroup {
            Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.about_version, version), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(R.string.about_license), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.about_privacy), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            }
        }
    }
}

private enum class HcState { CHECKING, UNAVAILABLE, NOT_GRANTED, GRANTED }

/** Connect, then switch on or off the writing of each session to Health Connect (read by Google Health). */
@Composable
private fun HealthConnectRow(enabled: Boolean, onEnabledChange: (Boolean) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val health = context.openRun.health
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var refresh by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val state by androidx.compose.runtime.produceState(HcState.CHECKING, refresh) {
        value = when {
            !health.isAvailable() -> HcState.UNAVAILABLE
            health.hasRequiredPermissions() -> HcState.GRANTED
            else -> HcState.NOT_GRANTED
        }
    }
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.health.connect.client.PermissionController.createRequestPermissionResultContract(),
    ) { granted ->
        if (granted.containsAll(org.openrun.app.health.HealthConnectSync.REQUIRED)) {
            onEnabledChange(true)
            scope.launch { health.syncPending() }
        }
        refresh++
    }

    when (state) {
        HcState.CHECKING -> Unit
        HcState.UNAVAILABLE -> Column(Modifier.padding(vertical = 8.dp)) {
            Text(stringResource(R.string.health_connect), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(if (health.sdkStatus() == androidx.health.connect.client.HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED) R.string.hc_update else R.string.hc_unavailable),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HcState.NOT_GRANTED -> Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(stringResource(R.string.health_connect), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(R.string.hc_sub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            androidx.compose.material3.Button(onClick = { launcher.launch(org.openrun.app.health.HealthConnectSync.ALL) }) { Text(stringResource(R.string.hc_connect)) }
        }
        HcState.GRANTED -> SwitchRow(R.string.health_connect, if (enabled) R.string.hc_connected else R.string.hc_off, enabled) { on ->
            onEnabledChange(on)
            if (on) scope.launch { health.syncPending() }
        }
    }
}

@Composable
private fun Section(icon: ImageVector, @StringRes title: Int) {
    // a title, and its icon on a small mint square
    Row(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        BrandTitle(stringResource(title), size = 18)
    }
}

/** The rows of a section, on one white card. */
@Composable
private fun SetGroup(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerLowest, border = BorderStroke(1.dp, LineColor), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), content = content)
    }
}

@Composable
private fun SwitchRow(@StringRes title: Int, @StringRes subtitle: Int?, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(stringResource(subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
private fun StepperRow(@StringRes title: Int, value: String, onMinus: () -> Unit, onPlus: () -> Unit, @StringRes subtitle: Int? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(stringResource(subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onMinus) { Icon(Icons.Filled.Remove, null) }
        Text(value, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp))
        IconButton(onClick = onPlus) { Icon(Icons.Filled.Add, null) }
    }
}

@Composable
private fun <T> Segmented(options: List<T>, selected: T, label: @Composable (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    PillTabs(options, selected, label, onSelect, modifier)
}

/** What the voice does to the music or video playing: the setting that decides whether audio focus is asked for. */
@Composable
private fun MusicBlock(s: AppSettings, enabled: Boolean, onMode: (MusicMode) -> Unit) {
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.with_music), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!enabled) Text(stringResource(R.string.after_run), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Segmented(
            options = MusicMode.entries.toList(), selected = s.musicMode,
            label = { stringResource(when (it) { MusicMode.OVERLAY -> R.string.music_overlay; MusicMode.DUCK -> R.string.music_duck; MusicMode.PAUSE -> R.string.music_pause }) },
            onSelect = { if (enabled) onMode(it) },
            modifier = if (enabled) Modifier else Modifier.graphicsLayer { alpha = 0.38f },
        )
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Info, null, Modifier.padding(top = 2.dp), tint = MaterialTheme.colorScheme.primary)
                Text(
                    stringResource(when (s.musicMode) { MusicMode.OVERLAY -> R.string.music_overlay_note; MusicMode.DUCK -> R.string.music_duck_note; MusicMode.PAUSE -> R.string.music_pause_note }),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StyleRow(current: ScreenStyle, onSelect: (ScreenStyle) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val names = mapOf(
        ScreenStyle.FOCUS to R.string.style_focus, ScreenStyle.TIMELINE to R.string.style_timeline, ScreenStyle.FULL to R.string.style_full,
    )
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.default_style), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        TextButton(onClick = { open = true }) { Text(stringResource(names.getValue(current))) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            ScreenStyle.entries.forEach { st ->
                DropdownMenuItem(text = { Text(stringResource(names.getValue(st))) }, onClick = { open = false; onSelect(st) })
            }
        }
    }
}
