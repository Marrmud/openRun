package org.openrun.wear.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SendToMobile
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.focus.FocusRequester
import androidx.wear.compose.foundation.rotary.RotaryScrollableDefaults
import androidx.wear.compose.foundation.rotary.rotaryScrollable
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.Text
import org.openrun.core.PhaseKind
import org.openrun.core.Programs
import org.openrun.core.SessionLayouts
import org.openrun.core.Workout
import org.openrun.wear.R
import org.openrun.wear.wearApp

/** What "C'est parti" carries. */
data class StartChoice(val skipWarmup: Boolean = false, val skipCooldown: Boolean = false, val treadmill: Boolean = true)

/**
 * A plain list, full width, starting right under the time: no centering of the first item (it left a screen of black
 * above and below, and drew everything shifted to the left until the first scroll). The crown scrolls it.
 */
@Composable
fun WList(initial: Int = 0, content: LazyListScope.() -> Unit) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = initial)
    val focus = remember { FocusRequester() }
    LazyColumn(
        Modifier.fillMaxSize().background(W.bg)
            .rotaryScrollable(RotaryScrollableDefaults.behavior(state), focus),
        state = state,
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(top = TopGap, bottom = 28.dp, start = 18.dp, end = 18.dp),
        content = content,
    )
    // the crown talks to whatever has the focus: take it back each time this screen is shown again (coming back
    // from another screen left the focus on the one that was closed, and the crown did nothing)
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        runCatching { focus.requestFocus() }
        onPauseOrDispose { }
    }
}

/** A row to tap, like a Wear chip. */
@Composable
fun WChip(title: String, sub: String? = null, icon: ImageVector? = null, iconTint: Color = W.mint, container: Color = W.surf, outline: Color? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(26.dp)).background(container)
            .let { if (outline != null) it.border(2.dp, outline, RoundedCornerShape(26.dp)) else it }
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(22.dp), tint = iconTint)
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = W.on, maxLines = 2, lineHeight = 16.sp)
            if (sub != null) Text(sub, fontSize = 12.sp, color = W.onV, maxLines = 1)
        }
    }
}

/** The bar of the whole session: phases side by side, height by kind (D36). */
@Composable
fun WorkoutBar(w: Workout, modifier: Modifier = Modifier) {
    Row(modifier.height(18.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
        w.phases.forEach { p ->
            val (c, h) = when (p.kind) { PhaseKind.RUN -> W.run to 18.dp; PhaseKind.WALK -> W.walk to 11.dp; else -> W.calm to 6.dp }
            Box(Modifier.weight(p.seconds.toFloat()).height(h).clip(RoundedCornerShape(3.dp)).background(c))
        }
    }
}

// ---------------------------------------------------------------- home

@Composable
fun HomeScreen(onPreview: (String, Int) -> Unit, onPick: (String) -> Unit, onFree: () -> Unit, onSettings: () -> Unit) {
    val store = LocalContext.current.wearApp.store
    val state by store.state.collectAsState()
    val pending by store.pending.collectAsState()
    val active = state.settings.activeProgramId
    val progress = active?.let { store.progress(it) }
    WList {
        item { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { MascotBadge(30.dp); Title(stringResource(R.string.app_name), 16, W.mint) } }
        // a session runs on the phone alone: another one here would be a second one
        if (state.phoneRunning) item { WChip(stringResource(R.string.on_phone), stringResource(R.string.on_phone_sub), Icons.Rounded.Smartphone, outline = W.run) {} }
        if (active != null && progress?.currentIndex != null) {
            val program = Programs.byId(active)
            val i = progress.currentIndex!!
            val (week, day) = program.locate(i)
            val w = program.sessions[i]
            item { Text(stringResource(R.string.today).uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = W.mint, letterSpacing = 1.sp) }
            item { Title(stringResource(R.string.week_day, week, day), 22) }
            item { WorkoutBar(w, Modifier.width(170.dp)) }
            item { Small(stringResource(R.string.about_minutes, w.totalSeconds / 60)) }
            item { GoPill(stringResource(R.string.start), Icons.Rounded.PlayArrow, { onPreview(active, i) }) }
            item { WChip(stringResource(R.string.other_session), stringResource(programNameRes(active)), Icons.Rounded.Event) { onPick(active) } }
        } else if (active != null) {
            item { Text(stringResource(R.string.program_done), color = W.on, textAlign = TextAlign.Center) }
        } else {
            item { Small(stringResource(R.string.choose_program)) }
            Programs.all.forEach { p -> item { WChip(stringResource(programNameRes(p.id)), null, Icons.Rounded.Event) { onPick(p.id) } } }
        }
        item { WChip(stringResource(R.string.free_run), null, Icons.Rounded.DirectionsRun) { onFree() } }
        item { WChip(stringResource(R.string.settings), null, Icons.Rounded.Settings) { onSettings() } }
        if (pending.isNotEmpty()) item { Small(stringResource(R.string.pending_sync, pending.size)) }
        if (state.updatedAt == 0L) item { Text(stringResource(R.string.no_phone_yet), fontSize = 12.sp, color = W.onV, textAlign = TextAlign.Center) }
    }
}

// ---------------------------------------------------------------- another session

@Composable
fun PickScreen(programId: String, onPreview: (String, Int) -> Unit) {
    val store = LocalContext.current.wearApp.store
    val program = Programs.byId(programId)
    val progress = store.progress(programId)
    val current = progress.currentIndex
    // start on the current week: one header and three days per week
    val currentWeek = current?.let { program.locate(it).first } ?: 1
    WList(initial = 1 + (currentWeek - 1) * 4) {
        item { Title(stringResource(programNameRes(programId)), 16, W.mint) }
        program.weeks.forEach { week ->
            item { Title(stringResource(R.string.week_n, week.number), 17) }
            week.sessions.forEachIndexed { d, w ->
                val i = program.indexOf(week.number, d + 1)
                val done = i in progress.done
                val isCurrent = i == current
                item {
                    WChip(
                        stringResource(R.string.day_n, d + 1),
                        stringResource(R.string.about_minutes, w.totalSeconds / 60) + if (done) " · " + stringResource(R.string.done_short) else "",
                        when { done -> Icons.Rounded.CheckCircle; isCurrent -> Icons.Rounded.PlayCircle; else -> Icons.Rounded.RadioButtonUnchecked },
                        iconTint = when { done -> W.run; isCurrent -> W.walk; else -> W.onV },
                        container = if (done) W.runC else W.surf,
                        outline = if (isCurrent) W.walk else null,
                    ) { onPreview(programId, i) }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- preview

/** The session as it is run, by groups, a repeated block headed by the repeat icon and "× 2" (D47). */
@Composable
fun PreviewScreen(programId: String?, index: Int, onStart: (StartChoice) -> Unit) {
    val store = LocalContext.current.wearApp.store
    val settings = store.settings()
    var treadmill by remember { mutableStateOf(settings.treadmill) }
    var skipWarmup by remember { mutableStateOf(false) }
    var skipCooldown by remember { mutableStateOf(false) }
    val program = programId?.let { Programs.byId(it) }
    val full = program?.sessions?.getOrNull(index)
    val shown = full?.let { w -> w.let { if (skipWarmup) it.withoutWarmup() else it }.let { if (skipCooldown) it.withoutCooldown() else it } }
    WList {
        if (program != null && shown != null) {
            val (week, day) = program.locate(index)
            item { Title(stringResource(R.string.week_day, week, day), 19) }
            item { Small(stringResource(R.string.about_minutes, shown.totalSeconds / 60)) }
            item { WorkoutBar(shown, Modifier.width(170.dp)) }
            val l = SessionLayouts.of(shown)
            l.warmup?.let { p -> item { PhaseLine(p.kind, p.seconds) } }
            l.groups.forEach { g ->
                if (g.repeated) item {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(W.surf).padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.Repeat, null, Modifier.size(16.dp), tint = W.onV)
                            Text(stringResource(R.string.repeat_times, g.times), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = W.onV)
                        }
                        g.phases.forEach { PhaseLine(it.kind, it.seconds) }
                    }
                } else g.phases.forEach { p -> item { PhaseLine(p.kind, p.seconds) } }
            }
            l.cooldown?.let { p -> item { PhaseLine(p.kind, p.seconds) } }
            if (full.phases.firstOrNull()?.kind == PhaseKind.WARMUP) item { Toggle(stringResource(R.string.skip_warmup), skipWarmup) { skipWarmup = it } }
            if (full.phases.lastOrNull()?.kind == PhaseKind.COOLDOWN) item { Toggle(stringResource(R.string.skip_cooldown), skipCooldown) { skipCooldown = it } }
        } else {
            item { Title(stringResource(R.string.free_run), 19) }
        }
        item { Spacer(Modifier.height(4.dp)) }
        item { Small(stringResource(R.string.where_run)) }
        item { Segmented(treadmill) { treadmill = it } }
        item { GoPill(stringResource(R.string.lets_go), Icons.Rounded.PlayArrow, { onStart(StartChoice(skipWarmup, skipCooldown, treadmill)) }) }
    }
}

@Composable
fun PhaseLine(kind: PhaseKind, seconds: Int) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp, horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PhaseDot(kind)
        Text(phaseName(kind), Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = W.on, maxLines = 2, lineHeight = 16.sp)
        Text(duration(seconds), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = W.on)
    }
}

/** Outside (GPS) or treadmill, for this session (D48). */
@Composable
fun Segmented(treadmill: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(W.surf).padding(3.dp)) {
        listOf(false to R.string.where_outside, true to R.string.where_treadmill).forEach { (t, label) ->
            val on = t == treadmill
            Box(
                Modifier.weight(1f).height(36.dp).clip(RoundedCornerShape(18.dp)).background(if (on) Color.White else Color.Transparent).clickable { onChange(t) },
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(label), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (on) W.ink else W.onV) }
        }
    }
}

@Composable
fun Toggle(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).background(W.surf).clickable { onChange(!on) }.padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), fontSize = 14.sp, color = W.on, fontWeight = FontWeight.SemiBold)
        Box(Modifier.size(40.dp, 24.dp).clip(RoundedCornerShape(12.dp)).background(if (on) W.run else W.surf2), contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart) {
            Box(Modifier.padding(3.dp).size(18.dp).clip(RoundedCornerShape(9.dp)).background(if (on) W.onRun else W.onV))
        }
    }
}

// ---------------------------------------------------------------- settings

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val store = context.wearApp.store
    val prefs by store.prefs.collectAsState()
    var seePhone by remember { mutableStateOf(false) }
    WList {
        item { Title(stringResource(R.string.settings), 18) }
        item { Toggle(stringResource(R.string.vibrations), prefs.vibrations) { store.savePrefs(prefs.copy(vibrations = it)) } }
        item { Toggle(stringResource(R.string.voice_headphones), prefs.voice) { store.savePrefs(prefs.copy(voice = it)) } }
        item { WChip(stringResource(R.string.rest_on_phone), null, Icons.Rounded.Smartphone) { openOnPhone(context); seePhone = true } }
    }
    if (seePhone) SeePhone { seePhone = false }
}


/** Opens openRun's settings on the phone (openrun://settings). */
fun openOnPhone(context: android.content.Context) {
    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW)
        .addCategory(android.content.Intent.CATEGORY_BROWSABLE)
        .setData(android.net.Uri.parse("openrun://settings"))
    runCatching { androidx.wear.remote.interactions.RemoteActivityHelper(context).startRemoteActivity(intent) }
}

/** "Sur ton téléphone": a phone with its arrow, two seconds, like the Pixel apps. */
@Composable
fun SeePhone(onDone: () -> Unit) {
    androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.delay(2000); onDone() }
    Column(
        Modifier.fillMaxSize().background(W.bg).clickable(onClick = onDone),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(72.dp).clip(androidx.compose.foundation.shape.CircleShape).background(W.runC), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.SendToMobile, null, Modifier.size(40.dp), tint = W.run)
        }
        Text(stringResource(R.string.see_phone), Modifier.padding(top = 10.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = W.on)
    }
}
