package org.openrun.wear.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.VoiceOverOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GpsNotFixed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.Text
import kotlinx.coroutines.launch
import org.openrun.core.HeartZones
import org.openrun.core.Overrun
import org.openrun.core.PhaseKind
import org.openrun.core.Ranks
import org.openrun.wear.R
import org.openrun.wear.run.WatchControl
import org.openrun.wear.run.WatchRunState
import org.openrun.wear.run.WatchSession
import org.openrun.wear.wearApp

/** The mascot of the logo on its green round: on black, it needs its own background. */
@Composable
fun MascotBadge(size: Dp) {
    Box(Modifier.size(size).clip(CircleShape).background(Color(0xFF00695C)), contentAlignment = Alignment.Center) {
        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(size * 1.45f))
    }
}

private val tnum = TextStyle(fontFeatureSettings = "tnum")

// ---------------------------------------------------------------- the session

@Composable
fun RunRoute(ambient: Boolean, onSummary: () -> Unit, onClosed: () -> Unit) {
    val context = LocalContext.current
    val s by WatchSession.state.collectAsState()
    val finished by WatchSession.finished.collectAsState()
    var hadSession by remember { mutableStateOf(false) }
    LaunchedEffect(s != null) { if (s != null) hadSession = true }
    LaunchedEffect(s, finished) {
        if (hadSession && s == null) { if (finished != null) onSummary() else onClosed() }
    }
    // on Wear OS 6 the swipe to the right is the system's back: during a session it must not leave the run screen
    // (one swipe too many on the controls page left the app). The crown still goes to the watch face.
    androidx.activity.compose.BackHandler(enabled = true) { }
    val st = s ?: return Box(Modifier.fillMaxSize().background(W.bg))
    if (st.preparing) ReadyScreen(st, onGo = { WatchControl.go(context) }, onCancel = { WatchControl.cancel(context) })
    else Box(Modifier.fillMaxSize()) {
        // the pages stay underneath while the wrist is down: waking up finds the same page, an open dialog still open
        RunPager(st)
        if (ambient) AmbientRun(st)
    }
}

/** GPS and heart rate settle; one can go without waiting (the distance starts when the GPS is there). */
@Composable
fun ReadyScreen(s: WatchRunState, onGo: () -> Unit, onCancel: () -> Unit) {
    Box(Modifier.fillMaxSize().background(W.bg), contentAlignment = Alignment.Center) {
        val t = rememberInfiniteTransition(label = "gps")
        val sweep by t.animateFloat(0.15f, 0.85f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "sweep")
        EdgeRing(if (s.gpsReady) 1f else sweep, W.run, W.runC)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(if (!s.gpsWanted) R.string.treadmill_ready else if (s.gpsReady) R.string.gps_ready else R.string.gps_searching).uppercase(),
                fontSize = 12.sp, fontWeight = FontWeight.Bold, color = W.run, letterSpacing = 1.sp,
            )
            HeartRate(s.hr)
            RoundButton(Icons.Rounded.PlayArrow, stringResource(R.string.go_now), onGo, size = 76.dp, container = W.walk, content = W.ink)
            if (s.gpsWanted && !s.gpsReady) Small(stringResource(R.string.go_now))
            Text(stringResource(R.string.cancel), Modifier.clickable(onClick = onCancel).padding(6.dp), color = W.mint, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun HeartRate(hr: Int?, size: Int = 18, gps: Boolean? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(Icons.Rounded.Favorite, null, Modifier.size(size.dp), tint = W.hr)
        Text(hr?.toString() ?: "--", fontSize = size.sp, fontWeight = FontWeight.ExtraBold, color = W.on, style = tnum)
        // outside: the GPS sign, grey and blinking while it searches, mint once it has a fix
        if (gps != null) {
            val t = rememberInfiniteTransition(label = "gps")
            val a by t.animateFloat(1f, 0.25f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "a")
            Icon(
                if (gps) Icons.Rounded.GpsFixed else Icons.Rounded.GpsNotFixed, null,
                Modifier.padding(start = 8.dp).size((size - 2).dp).graphicsLayer { alpha = if (gps) 1f else a }, tint = if (gps) W.run else W.onV,
            )
        }
    }
}

/**
 * Three pages (D50): the session in the middle, pause and stop on the left, the overview on the right. A phase that
 * starts fills the screen for two seconds with its color.
 */
@Composable
fun RunPager(s: WatchRunState) {
    val context = LocalContext.current
    val pager = rememberPagerState(initialPage = 1) { 3 }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var finishOpen by remember { mutableStateOf(false) }
    var forgottenDismissed by remember { mutableStateOf(false) }
    // a session left open long after the runner stopped (D44, D57): finishing it asks one thing, cut it there or keep it all
    val forgotten = Overrun.forgotten(s.idleMs)
    LaunchedEffect(forgotten) { if (!forgotten) forgottenDismissed = false }
    var askCut by remember { mutableStateOf(false) }
    fun save() { if (forgotten) askCut = true else WatchControl.save(context) }
    KeepAwake(s)

    var locked by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(W.bg)) {
        HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
            when (page) {
                0 -> ControlsPage(s, onStop = { finishOpen = true }, onLock = { locked = true; scope.launch { pager.scrollToPage(1) } })
                1 -> FocusPage(s, onSave = { save() })
                else -> OverviewPage(s)
            }
        }
        // the three dots at the bottom
        Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(3) { i -> Box(Modifier.size(6.dp).clip(CircleShape).background(if (i == pager.currentPage) Color.White else Color(0xFF3B4744))) }
        }
        s.announced?.let { PhaseAnnounce(it, s) }
        if (locked) LockLayer(onUnlock = { locked = false })
        if (finishOpen) FinishDialog(
            s, onSave = { finishOpen = false; save() }, onDiscard = { finishOpen = false; WatchControl.discard(context) },
            onContinue = { finishOpen = false; scope.launch { pager.animateScrollToPage(1) } },
        )
        if (forgotten && (askCut || !forgottenDismissed)) ForgottenDialog(
            s.idleMs ?: 0, onCut = { WatchControl.saveAtEnd(context) }, onKeepAll = { WatchControl.save(context) },
            onContinue = { askCut = false; forgottenDismissed = true },
        )
    }
}

@Composable
private fun PhasePill(s: WatchRunState) {
    val look = phaseLook(s.phase?.kind)
    val count = when (s.phase?.kind) {
        PhaseKind.RUN -> if (s.runsTotal > 1) " · ${s.runsDone}/${s.runsTotal}" else ""
        PhaseKind.WALK -> if (s.walksTotal > 1) " · ${s.walksDone}/${s.walksTotal}" else ""
        else -> ""
    }
    val (bg, fg) = when {
        s.workoutFinished -> Color.White to W.ink
        s.paused -> W.calmC to W.calm
        s.phase?.kind == PhaseKind.RUN || s.phase?.kind == PhaseKind.WALK || s.workout == null -> look.main to look.on
        else -> look.container to look.main
    }
    val label = when {
        s.workoutFinished -> stringResource(R.string.session_done)
        s.paused -> stringResource(R.string.paused)
        else -> phaseName(s.phase?.kind) + count
    }
    Row(
        Modifier.clip(RoundedCornerShape(15.dp)).background(bg).padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(if (s.workoutFinished) Icons.Rounded.Flag else if (s.paused) Icons.Rounded.Pause else look.icon, null, Modifier.size(16.dp), tint = if (s.workoutFinished) Color(0xFFD98A00) else fg)
        Text(label.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = fg, letterSpacing = 0.6.sp, maxLines = 1)
    }
}

/**
 * The screen stays lit half a minute after a touch, a raised wrist or a new phase, instead of the few seconds of the
 * system; then it dims to its always-on look, which keeps the battery (D57).
 */
@Composable
private fun KeepAwake(s: WatchRunState) {
    val activity = androidx.activity.compose.LocalActivity.current ?: return
    val touched by org.openrun.wear.MainActivity.lastTouch.collectAsState()
    LaunchedEffect(touched, s.phaseIndex, s.workoutFinished, s.paused) {
        activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        kotlinx.coroutines.delay(30_000)
        activity.window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { activity.window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
}

/**
 * The plan is over (D57). The session goes on by itself as extra time, so there is nothing to decide while running:
 * the extra time counts up, and a bar to slide ends it. Sliding, not tapping: a sleeve or a drop never ends a session.
 */
@Composable
private fun DonePage(s: WatchRunState, onSave: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(Icons.Rounded.Flag, null, Modifier.size(16.dp), tint = W.walk)
            Text(stringResource(R.string.session_done).uppercase(), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = W.walk, letterSpacing = 0.6.sp, maxLines = 1)
        }
        Text("+" + clock(s.sinceEndMs ?: 0), fontSize = 44.sp, fontWeight = FontWeight.Black, color = W.on, style = tnum, maxLines = 1, softWrap = false)
        Small(stringResource(if (s.idleMs == 0L) R.string.extra_running else R.string.extra_still))
        Row(Modifier.padding(top = 2.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HeartRate(s.hr, size = 14)
            if (s.distanceM > 0) Text("${km(s.distanceM)} km", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = W.on, style = tnum)
        }
        SlideToFinish(onSave)
    }
}

/**
 * The bar to slide: the yellow round with the flag, chevrons that run ahead of it to show the way, and the bar that
 * fills up behind. Let go before the end and it springs back; at the end it buzzes and the summary opens.
 */
@Composable
fun SlideToFinish(onDone: () -> Unit, modifier: Modifier = Modifier) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    var x by remember { mutableStateOf(0f) }
    var done by remember { mutableStateOf(false) }
    val finish by androidx.compose.runtime.rememberUpdatedState(onDone)
    val label = stringResource(R.string.slide_to_finish)
    androidx.compose.foundation.layout.BoxWithConstraints(
        // the swipe of the system (back) starts at the edge too: here the finger belongs to the bar
        modifier.systemGestureExclusion().fillMaxWidth().height(52.dp).clip(RoundedCornerShape(26.dp)).background(W.walkC)
            // a screen reader cannot slide: it gets a plain action
            .semantics { contentDescription = label; onClick(label) { finish(); true } },
    ) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val thumb = 46.dp
        val max = with(density) { (maxWidth - thumb - 6.dp).toPx() }.coerceAtLeast(1f)
        val gone = (x / max).coerceIn(0f, 1f)
        Box(Modifier.width(with(density) { x.toDp() } + thumb + 6.dp).height(52.dp).clip(RoundedCornerShape(26.dp)).background(W.walk.copy(alpha = 0.25f + 0.55f * gone)))
        Row(Modifier.align(Alignment.Center).padding(start = 40.dp).graphicsLayer { alpha = 1f - gone * 1.6f }, verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.finish), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = W.walk, maxLines = 1)
            val t = rememberInfiniteTransition(label = "way")
            val wave by t.animateFloat(0f, 3f, infiniteRepeatable(tween(1200, easing = androidx.compose.animation.core.LinearEasing)), label = "wave")
            repeat(3) { i ->
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight, null,
                    Modifier.size(16.dp).graphicsLayer { alpha = (1f - kotlin.math.abs(wave - i - 0.5f)).coerceIn(0.2f, 1f) }, tint = W.walk,
                )
            }
        }
        Box(
            Modifier.align(Alignment.CenterStart).padding(3.dp).graphicsLayer { translationX = x }.size(thumb).clip(CircleShape).background(W.walk)
                .pointerInput(max) {
                    fun release() { if (!done) scope.launch { androidx.compose.animation.core.animate(x, 0f, animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.6f)) { v, _ -> x = v } } }
                    detectHorizontalDragGestures(onDragEnd = { release() }, onDragCancel = { release() }) { change, delta ->
                        change.consume()
                        if (done) return@detectHorizontalDragGestures
                        x = (x + delta).coerceIn(0f, max)
                        if (x >= max * 0.94f) {
                            done = true; x = max
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                            finish()
                            // forgotten: the question may be dismissed, and the bar must work again
                            scope.launch { kotlinx.coroutines.delay(600); done = false; release() }
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) { Icon(if (done) Icons.Rounded.Check else Icons.Rounded.Flag, null, Modifier.size(22.dp), tint = W.ink) }
    }
}

/** The page in the middle: the phase, the clock of the interval, huge, the heart rate (D50). */
@Composable
fun FocusPage(s: WatchRunState, onSave: () -> Unit) {
    val free = s.workout == null
    if (s.workoutFinished) { DonePage(s, onSave); return }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        // centred, kept inside the round: nothing reaches the ring or the time
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 34.dp)) {
            PhasePill(s)
            val shown = clock(if (free) s.elapsedMs else s.leftMs)
            Text(
                shown, fontSize = if (shown.length > 5) 44.sp else 60.sp, fontWeight = FontWeight.Black,
                color = if (s.paused) Color(0xFFC9D4D1) else W.on, style = tnum, maxLines = 1, softWrap = false,
            )
            HeartRate(s.hr, gps = if (s.gpsWanted) s.gpsReady else null)
            if (free) Small("${km(s.distanceM)} km")
        }
    }
}

/** How far the ring goes: the interval, or each minute for a free run, full once the plan is over. */
private fun ringProgress(s: WatchRunState): Float = when {
    s.workoutFinished -> 1f
    s.workout == null -> (s.elapsedMs % 60_000) / 60_000f
    s.phaseMs > 0 -> 1f - s.leftMs.toFloat() / s.phaseMs
    else -> 0f
}

/**
 * The screen locked against rain and sleeves (the padlock, like on the phone): touches do nothing, a long swipe up
 * opens it again. The sign shows a moment when touched, with an arrow that moves up, then the run screen shows through.
 */
@Composable
fun LockLayer(onUnlock: () -> Unit) {
    var shown by remember { mutableStateOf(true) }
    var pokes by remember { mutableStateOf(0) }
    LaunchedEffect(pokes) { shown = true; kotlinx.coroutines.delay(1800); shown = false }
    Box(
        Modifier.fillMaxSize()
            .pointerInput(Unit) {
                // a third of the screen, mostly upwards: a brush of a sleeve or a drop of rain never opens it
                var up = 0f
                var side = 0f
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent()
                        e.changes.forEach { c ->
                            if (c.pressed && !c.previousPressed) { pokes++; up = 0f; side = 0f }
                            if (c.pressed) { up += c.previousPosition.y - c.position.y; side += kotlin.math.abs(c.position.x - c.previousPosition.x) }
                            if (!c.pressed && c.previousPressed && up > size.height / 3f && up > side * 2) onUnlock()
                            c.consume()
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (shown) Column(
            Modifier.fillMaxSize().background(Color(0xE6000000)),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Rounded.Lock, null, Modifier.size(34.dp), tint = W.mint)
            Text(stringResource(R.string.unlock_hint), fontSize = 13.sp, color = W.on, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 40.dp, vertical = 6.dp))
            val t = rememberInfiniteTransition(label = "unlock")
            val dy by t.animateFloat(6f, -10f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "dy")
            Icon(Icons.Rounded.KeyboardArrowUp, null, Modifier.size(30.dp).graphicsLayer { translationY = dy * density }, tint = W.mint)
        }
    }
}

/**
 * On the left (mockup, screen 12): previous, pause in yellow, next; then the lock, the voice and stop. Everything in
 * the middle of the round.
 */
@Composable
fun ControlsPage(s: WatchRunState, onStop: () -> Unit, onLock: () -> Unit) {
    val context = LocalContext.current
    val store = context.wearApp.store
    val prefs by store.prefs.collectAsState()
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
                RoundButton(Icons.Rounded.SkipPrevious, stringResource(R.string.previous), { WatchControl.previous(context) }, 50.dp)
                RoundButton(
                    if (s.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, stringResource(if (s.paused) R.string.resume else R.string.pause),
                    { if (s.paused) WatchControl.resume(context) else WatchControl.pause(context) }, 72.dp, W.walk, W.ink,
                )
                RoundButton(Icons.Rounded.SkipNext, stringResource(R.string.next), { WatchControl.next(context) }, 50.dp)
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
                RoundButton(Icons.Rounded.Lock, stringResource(R.string.lock), onLock, 44.dp)
                RoundButton(
                    if (prefs.voice) Icons.Rounded.RecordVoiceOver else Icons.Rounded.VoiceOverOff, stringResource(R.string.voice_headphones),
                    { store.savePrefs(prefs.copy(voice = !prefs.voice)) }, 44.dp,
                    if (prefs.voice) W.runC else W.surf2, if (prefs.voice) W.run else W.onV,
                )
                RoundButton(Icons.Rounded.Stop, stringResource(R.string.finish), onStop, 44.dp, W.errC, W.err)
            }
        }
    }
}

/** On the right: pace, distance, total time, heart rate and its zone, and where the session stands. */
@Composable
fun OverviewPage(s: WatchRunState) {
    val context = LocalContext.current
    val maxHr = HeartZones.maxHr(context.wearApp.store.settings().age)
    Column(Modifier.fillMaxSize().padding(horizontal = 30.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Row(Modifier.fillMaxWidth()) {
            Stat(pace(s.paceSecPerKm), stringResource(R.string.pace), Modifier.weight(1f))
            Stat(km(s.distanceM), stringResource(R.string.km), Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Stat(clock(s.elapsedMs), stringResource(R.string.time), Modifier.weight(1f))
            Stat(s.hr?.toString() ?: "--", s.hrZone?.let { stringResource(R.string.bpm_zone, it) } ?: stringResource(R.string.bpm), Modifier.weight(1f), W.hr)
        }
        // the five zones, the current one lit
        Row(Modifier.width(150.dp).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            (1..5).forEach { z -> Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(if (z == HeartZones.zone(s.hr, maxHr)) W.hr else Color(0xFF2C3835))) }
        }
        s.workout?.let { w ->
            Spacer(Modifier.height(8.dp))
            WorkoutBar(w, Modifier.width(150.dp))
            Small("${clock(s.elapsedMs)} / ${clock(s.plannedMs)}")
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier, color: Color = W.on) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = if (value.length > 5) 18.sp else 22.sp, fontWeight = FontWeight.ExtraBold, color = color, style = tnum, maxLines = 1, softWrap = false)
        Text(label.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = W.onV, maxLines = 1)
    }
}

/** Two seconds in the color of the phase that starts, with its own vibration (D50). */
@Composable
fun PhaseAnnounce(kind: PhaseKind, s: WatchRunState) {
    val look = phaseLook(kind)
    val strong = kind == PhaseKind.RUN || kind == PhaseKind.WALK
    val bg = if (strong) look.main else W.calmC
    val fg = if (strong) look.on else W.on
    Column(Modifier.fillMaxSize().background(bg), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(look.icon, null, Modifier.size(52.dp), tint = fg)
        Title(phaseName(kind), 30, fg)
        Text(duration((s.phaseMs / 1000).toInt()), fontSize = 34.sp, fontWeight = FontWeight.Black, color = fg, style = tnum)
        // once, with the first phase whatever it is: a loose watch reads the heart badly
        if (s.firstAnnounce) Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            val t = rememberInfiniteTransition(label = "strap")
            val k by t.animateFloat(1.18f, 0.92f, infiniteRepeatable(tween(650), RepeatMode.Reverse), label = "k")
            Icon(Icons.Rounded.Watch, null, Modifier.size(18.dp).graphicsLayer { scaleX = k }, tint = fg)
            Text(stringResource(R.string.tighten), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = fg)
        }
    }
}

/** Wrist down (always-on): no solid color, outlined figures, the session goes on (D50). */
@Composable
fun AmbientRun(s: WatchRunState) {
    Column(Modifier.fillMaxSize().background(Color.Black), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text((if (s.workoutFinished) stringResource(R.string.session_done) else phaseName(s.phase?.kind)).uppercase(), fontSize = 12.sp, color = Color(0xFF7A8A86), fontWeight = FontWeight.Bold)
        Text(
            if (s.workoutFinished) "+" + clock(s.sinceEndMs ?: 0) else clock(if (s.workout == null) s.elapsedMs else s.leftMs), fontSize = 56.sp, fontWeight = FontWeight.Black, color = Color(0xFFCFD8D5),
            style = TextStyle(fontFeatureSettings = "tnum", drawStyle = Stroke(width = 2f)),
        )
        Text("${s.hr ?: "--"} bpm · ${km(s.distanceM)} km", fontSize = 12.sp, color = Color(0xFF7A8A86))
    }
}

// ---------------------------------------------------------------- dialogs

@Composable
private fun DialogBox(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0xF2000000)).clickable(enabled = true) {}, contentAlignment = Alignment.Center) {
        Column(Modifier.padding(horizontal = 26.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
    }
}

@Composable
private fun DialogButton(text: String, onClick: () -> Unit, container: Color = W.surf2, content: Color = W.on) {
    Box(
        Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(20.dp)).background(container).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = content, maxLines = 1) }
}

/** Finish early (D18): save, throw away, or keep running. */
@Composable
fun FinishDialog(s: WatchRunState, onSave: () -> Unit, onDiscard: () -> Unit, onContinue: () -> Unit) = DialogBox {
    Title(stringResource(R.string.finish_title), 16)
    Small("${clock(s.elapsedMs)} · ${km(s.distanceM)} km")
    DialogButton(stringResource(R.string.save), onSave, W.walk, W.ink)
    DialogButton(stringResource(R.string.discard), onDiscard, W.errC, W.err)
    DialogButton(stringResource(R.string.keep_running), onContinue, Color.Transparent, W.mint)
}

/** Still for long past the plan (D44, D57): one question, cut where the runner stopped (the likely one) or keep it all. */
@Composable
fun ForgottenDialog(idleMs: Long, onCut: () -> Unit, onKeepAll: () -> Unit, onContinue: () -> Unit) = DialogBox {
    Title(stringResource(R.string.forgotten_title), 16)
    Text(stringResource(R.string.forgotten_body, (idleMs / 60_000).toInt()), fontSize = 12.sp, color = W.onV, textAlign = TextAlign.Center)
    DialogButton(stringResource(R.string.forgotten_cut), onCut, W.walk, W.ink)
    DialogButton(stringResource(R.string.forgotten_keep_all), onKeepAll)
    DialogButton(stringResource(R.string.forgotten_continue), onContinue, Color.Transparent, W.mint)
}

// ---------------------------------------------------------------- after

/** The five feelings, the same faces as on the phone (summary screen). */
private val feelingMoods = listOf(Mood.TIRED, Mood.MEH, Mood.FRONT, Mood.HAPPY, Mood.COOL)

/** The mascot on its light round: on black its ink lines need a background (mockup). */
@Composable
fun MascotOnLight(mood: Mood, size: Dp, ring: Color? = null) {
    Box(
        Modifier.size(size).clip(CircleShape).background(W.mintLight)
            .let { if (ring != null) it.border(3.dp, ring, CircleShape) else it },
        contentAlignment = Alignment.Center,
    ) { Mascot(mood, size * 0.62f) }
}

/**
 * After the session, one screen that scrolls (mockup, screens 18 to 20): the mascot and the summary, the rank, how it
 * felt with the mascot's faces, then where the session is (on the watch, received by the phone), and "Terminé".
 */
@Composable
fun SummaryScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val store = context.wearApp.store
    val run = WatchSession.finished.collectAsState().value ?: return Box(Modifier.fillMaxSize().background(W.bg))
    var feeling by remember { mutableStateOf<Int?>(null) }
    val pending by store.pending.collectAsState()
    val received = pending.none { it.startedAt == run.startedAt }
    val tiers = androidx.compose.ui.res.stringArrayResource(R.array.rank_tiers)
    val roman = androidx.compose.ui.res.stringArrayResource(R.array.rank_divisions)
    val captions = androidx.compose.ui.res.stringArrayResource(R.array.feelings)
    // read once: while the phone takes the session in, the total goes down and up again for a moment
    val total = remember(run.startedAt) { store.totalKcal() }
    val promotion = remember(run.startedAt) {
        Ranks.promotion(total - run.kcal, total)?.let { org.openrun.core.Promotion(Ranks.forTotal(total - run.kcal), it) }
    }
    var celebrate by remember { mutableStateOf(promotion != null) }
    fun name(r: org.openrun.core.Rank) = "${tiers[r.tier.ordinal]} ${roman[r.division - 1]}"
    if (celebrate && promotion != null) {
        RankUp(promotion, ::name) { celebrate = false }
        return
    }
    WList {
        item { MascotOnLight(Mood.HAPPY, 52.dp) }
        item { Title(stringResource(R.string.well_done), 22) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                Stat(km(run.distanceM), stringResource(R.string.km), Modifier)
                Stat(clock(run.durationSec * 1000L), stringResource(R.string.duration), Modifier)
            }
        }
        item {
            val rank = Ranks.forTotal(total)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RankBadge(rank.tier, 26.dp)
                // the next one, the goal; at the very top there is none
                val next = Ranks.forTotal((rank.step + 1) * Ranks.KCAL_PER_DIVISION.toDouble())
                Small(if (next.step > rank.step) stringResource(R.string.rank_line, run.kcal.toInt(), name(next), rank.kcalToNext) else stringResource(R.string.rank_top, run.kcal.toInt(), name(rank)))
            }
        }
        item { Spacer(Modifier.height(10.dp)) }
        item { Title(stringResource(R.string.feeling_title), 16) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                feelingMoods.forEachIndexed { i, mood ->
                    Box(Modifier.clickable { feeling = i + 1; store.setFeeling(context, run, i + 1) }) {
                        MascotOnLight(mood, 32.dp, ring = if (feeling == i + 1) W.run else null)
                    }
                }
            }
        }
        item { Small(feeling?.let { captions[it - 1] } ?: " ") }
        item { Spacer(Modifier.height(8.dp)) }
        item { SyncLine(stringResource(R.string.sent_watch), true) }
        item { SyncLine(stringResource(if (received) R.string.sent_phone else R.string.sent_waiting), received) }
        item { GoPill(stringResource(R.string.ok), null, { WatchSession.finished.value = null; onDone() }, Modifier.padding(top = 6.dp)) }
    }
}

@Composable
private fun SyncLine(text: String, ok: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Schedule, null, Modifier.size(18.dp), tint = if (ok) W.run else W.walk)
        Text(text, fontSize = 13.sp, color = if (ok) W.on else W.onV, textAlign = TextAlign.Start)
    }
}

/**
 * A new rank (D59): the badge left behind shrinks away, the new one lands with a burst and a buzz. A few seconds, or a
 * tap, then the summary.
 */
@Composable
fun RankUp(p: org.openrun.core.Promotion, name: (org.openrun.core.Rank) -> String, onDone: () -> Unit) {
    val context = LocalContext.current
    val t = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(500)
        launch { kotlinx.coroutines.delay(450); org.openrun.wear.run.WatchHaptics(context).celebrate(context.wearApp.store.settings()) }
        t.animateTo(1f, tween(1400, easing = androidx.compose.animation.core.LinearEasing))
        kotlinx.coroutines.delay(2200)
        onDone()
    }
    val leaving = (t.value / 0.4f).coerceIn(0f, 1f)
    val landing = androidx.compose.animation.core.EaseOutBack.transform(((t.value - 0.35f) / 0.4f).coerceIn(0f, 1f))
    val burst = ((t.value - 0.45f) / 0.55f).coerceIn(0f, 1f)
    Box(Modifier.fillMaxSize().background(W.bg).clickable(onClick = onDone), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            if (burst > 0f) repeat(12) { i ->
                val a = Math.toRadians(i * 30.0)
                val from = size.minDimension * (0.2f + 0.16f * burst); val to = from + size.minDimension * 0.08f * (1f - burst * 0.5f)
                val c = androidx.compose.ui.geometry.Offset(center.x, center.y - 22.dp.toPx())
                fun at(r: Float) = androidx.compose.ui.geometry.Offset(c.x + r * kotlin.math.cos(a).toFloat(), c.y + r * kotlin.math.sin(a).toFloat())
                drawLine(W.walk.copy(alpha = 1f - burst), at(from), at(to), 4.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.height(84.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.graphicsLayer { alpha = 1f - leaving; val k = 1f - 0.5f * leaving; scaleX = k; scaleY = k }) { RankBadge(p.from.tier, 70.dp) }
                if (landing > 0f) Box(Modifier.graphicsLayer { scaleX = landing; scaleY = landing }) { RankBadge(p.to.tier, 78.dp) }
            }
            Text(stringResource(R.string.new_rank).uppercase(), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = W.walk, letterSpacing = 1.sp)
            Title(name(if (t.value < 0.4f) p.from else p.to), 24)
        }
    }
}
