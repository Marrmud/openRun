package org.openrun.wear.run

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.health.services.client.ExerciseUpdateCallback
import androidx.health.services.client.HealthServices
import androidx.health.services.client.data.Availability
import androidx.health.services.client.data.DataType
import androidx.health.services.client.data.ExerciseConfig
import androidx.health.services.client.data.ExerciseLapSummary
import androidx.health.services.client.data.ExerciseType
import androidx.health.services.client.data.ExerciseUpdate
import androidx.health.services.client.data.LocationAvailability
import androidx.health.services.client.data.WarmUpConfig
import androidx.wear.ongoing.OngoingActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.openrun.core.AppSettings
import org.openrun.core.Calories
import org.openrun.core.Cues
import org.openrun.core.HeartZones
import org.openrun.core.Overrun
import org.openrun.core.PhaseKind
import org.openrun.core.Programs
import org.openrun.core.RunState
import org.openrun.core.Step
import org.openrun.core.Track
import org.openrun.core.TrackAccumulator
import org.openrun.core.TrackPoint
import org.openrun.core.Workout
import org.openrun.core.WorkoutRunner
import org.openrun.link.PhasePayload
import org.openrun.link.PointPayload
import org.openrun.link.RunPayload
import org.openrun.wear.MainActivity
import org.openrun.wear.R
import org.openrun.wear.sync.WatchSender
import org.openrun.wear.wearApp
import java.time.Instant
import kotlin.math.roundToInt

/**
 * The session on the watch (D51). Health Services records (GPS, heart rate, distance, calories); the clock of the
 * intervals is ours, the same rules as on the phone (core). It lives in a foreground service with an ongoing activity,
 * so it goes on when the app is left, and the mascot waits in the bubble of the watch face (D55).
 */
class WatchRunService : Service() {

    companion object {
        const val ACTION_PREPARE = "org.openrun.wear.PREPARE"
        const val ACTION_GO = "org.openrun.wear.GO"
        const val ACTION_CANCEL = "org.openrun.wear.CANCEL"
        const val ACTION_PAUSE = "org.openrun.wear.PAUSE"
        const val ACTION_RESUME = "org.openrun.wear.RESUME"
        const val ACTION_NEXT = "org.openrun.wear.NEXT"
        const val ACTION_PREVIOUS = "org.openrun.wear.PREVIOUS"
        const val ACTION_SAVE = "org.openrun.wear.SAVE"
        const val ACTION_SAVE_AT_END = "org.openrun.wear.SAVE_AT_END"
        const val ACTION_DISCARD = "org.openrun.wear.DISCARD"
        const val EXTRA_PROGRAM = "program"
        const val EXTRA_INDEX = "index"
        const val EXTRA_SKIP_WARMUP = "skipWarmup"
        const val EXTRA_SKIP_COOLDOWN = "skipCooldown"
        const val EXTRA_TREADMILL = "treadmill"
        private const val CHANNEL = "run_session"
        private const val ALERT_CHANNEL = "run_alert"
        private const val NOTIFICATION_ID = 1
        private const val ALERT_ID = 2
        private const val ANNOUNCE_MS = 2_000L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val exercise by lazy { HealthServices.getClient(this).exerciseClient }
    private var ticker: Job? = null
    private var wake: PowerManager.WakeLock? = null
    private var haptics: WatchHaptics? = null
    private var voice: WatchVoice? = null
    private var settings = AppSettings()

    // what is being run
    private var workout: Workout? = null
    private var programId: String? = null
    private var sessionIndex: Int? = null
    private var treadmill = true
    private var runState = RunState()
    private var preparing = false
    private var running = false
    private var exerciseStarted = false

    // time
    private var startedWallMs = 0L
    private var lastTickAt = 0L
    private var activeMs = 0L
    private var paused = false
    private var autoPaused = false
    private var lastCheckpointAt = 0L
    private var announced: PhaseKind? = null
    private var announcedAt = 0L

    // what Health Services measures
    private var gpsReady = false
    private var hr: Int? = null
    private var hrSum = 0L
    private var hrCount = 0
    private var hrMax = 0
    private var distanceTotal = 0.0
    private var kcalTotal: Double? = null
    private val acc = TrackAccumulator()
    private val points = ArrayList<PointPayload>()
    private var phaseSecMs = LongArray(1)
    private var phaseDistM = DoubleArray(1)
    private var phaseHrSum = LongArray(1)
    private var phaseHrCount = IntArray(1)

    // the end of the plan (D44)
    private var endedAt: Long? = null
    private var atEnd: RunPayload? = null
    private var lastSinceEnd: Long? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PREPARE -> if (!preparing && !running) prepare(intent)
            ACTION_GO -> if (preparing) go()
            ACTION_CANCEL -> if (preparing) stopAll()
            ACTION_PAUSE -> if (running && !paused) { paused = true; scope.launch { runCatching { exercise.pauseExerciseAsync().await() } }; publish() }
            ACTION_RESUME -> if (running && paused) { paused = false; lastTickAt = SystemClock.elapsedRealtime(); scope.launch { runCatching { exercise.resumeExerciseAsync().await() } }; publish() }
            ACTION_NEXT -> if (running) move { WorkoutRunner.next(it, runState) }
            ACTION_PREVIOUS -> if (running) move { WorkoutRunner.previous(it, runState) }
            ACTION_SAVE -> if (running) finish(save = true)
            ACTION_SAVE_AT_END -> if (running) finish(save = true, cutAtEnd = true)
            ACTION_DISCARD -> if (running || preparing) finish(save = false)
        }
        return START_NOT_STICKY
    }

    // ---------- lifecycle ----------

    private fun prepare(intent: Intent) {
        preparing = true
        settings = wearApp.store.settings()
        goForeground()
        programId = intent.getStringExtra(EXTRA_PROGRAM)?.takeIf { it.isNotEmpty() }
        sessionIndex = if (programId != null) intent.getIntExtra(EXTRA_INDEX, 0) else null
        val program = programId?.let { id -> Programs.all.firstOrNull { it.id == id } }
        val sw = intent.getBooleanExtra(EXTRA_SKIP_WARMUP, false)
        val sc = intent.getBooleanExtra(EXTRA_SKIP_COOLDOWN, false)
        workout = program?.sessions?.getOrNull(sessionIndex ?: 0)?.let { w ->
            w.let { if (sw) it.withoutWarmup() else it }.let { if (sc) it.withoutCooldown() else it }
        }
        if (program == null) { programId = null; sessionIndex = null }
        // one slot per phase from now on: the "Prêt" screen already shows the session (calories included), so these
        // must match the workout before it starts (with one slot, a program session crashed here)
        allocatePhases()
        treadmill = intent.getBooleanExtra(EXTRA_TREADMILL, settings.treadmill) ||
            checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
        haptics = WatchHaptics(this)
        voice = WatchVoice(this)
        exercise.setUpdateCallback(callback)
        // warm the GPS and the heart rate up while the runner gets ready (screen "Prêt")
        scope.launch {
            runCatching {
                val types = buildSet<DataType<*, *>> { add(DataType.HEART_RATE_BPM); if (!treadmill) add(DataType.LOCATION) }
                @Suppress("UNCHECKED_CAST")
                exercise.prepareExerciseAsync(WarmUpConfig(exerciseType(), types as Set<androidx.health.services.client.data.DeltaDataType<*, *>>)).await()
            }
        }
        if (treadmill) gpsReady = true
        publish()
        // a bug in one reading must never take the session down: it is logged and the clock goes on
        ticker = scope.launch {
            while (isActive && (preparing || running)) {
                runCatching { tick() }.onFailure { android.util.Log.e("openrun-watch", "tick failed", it) }
                delay(tickDelayMs())
            }
        }
        // no "Prêt" screen (retour terrain): the session starts at once, the GPS settles while it runs and shows as a
        // small sign on the run screen; the distance counts as soon as there is a fix
        go()
    }

    private fun allocatePhases() {
        val n = workout?.phases?.size?.coerceAtLeast(1) ?: 1
        phaseSecMs = LongArray(n); phaseDistM = DoubleArray(n); phaseHrSum = LongArray(n); phaseHrCount = IntArray(n)
    }

    private fun exerciseType() = if (treadmill) ExerciseType.RUNNING_TREADMILL else ExerciseType.RUNNING

    private fun go() {
        preparing = false
        running = true
        startedWallMs = System.currentTimeMillis()
        lastTickAt = SystemClock.elapsedRealtime()
        lastCheckpointAt = lastTickAt
        val w = workout
        allocatePhases()
        distanceTotal = 0.0
        wake = (getSystemService(POWER_SERVICE) as PowerManager).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "openrun:watchrun").apply { acquire(6 * 60 * 60 * 1000L) }
        scope.launch {
            runCatching {
                val caps = exercise.getCapabilitiesAsync().await().getExerciseTypeCapabilities(exerciseType())
                val wanted = buildSet<DataType<*, *>> {
                    add(DataType.HEART_RATE_BPM); add(DataType.CALORIES_TOTAL); add(DataType.DISTANCE_TOTAL)
                    if (!treadmill) add(DataType.LOCATION)
                }.filter { it in caps.supportedDataTypes }.toSet()
                val config = ExerciseConfig.builder(exerciseType())
                    .setDataTypes(wanted)
                    // auto-pause only for a free run outside: in a program the walks are part of the plan
                    .setIsAutoPauseAndResumeEnabled(w == null && !treadmill && settings.autoPause && caps.supportsAutoPauseAndResume)
                    .setIsGpsEnabled(!treadmill && DataType.LOCATION in wanted)
                    .build()
                android.util.Log.i("openrun-watch", "start ${exerciseType().name} gps=${!treadmill} types=${wanted.map { it.name }}")
                exercise.startExerciseAsync(config).await()
                exerciseStarted = true
            }.onFailure { android.util.Log.e("openrun-watch", "exercise did not start", it) }
        }
        if (w != null) announcePhase(0) else voice?.say(getString(R.string.voice_go), settings)
        publish()
    }

    private fun stopAll() {
        preparing = false
        running = false
        ticker?.cancel()
        scope.launch { runCatching { exercise.clearUpdateCallbackAsync(callback).await() } }
        if (exerciseStarted) scope.launch { runCatching { exercise.endExerciseAsync().await() } }
        exerciseStarted = false
        voice?.release(); voice = null
        wake?.let { if (it.isHeld) it.release() }; wake = null
        WatchSession.state.value = null
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).cancel(ALERT_ID)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (running || preparing) stopAll()
        scope.cancel()
        super.onDestroy()
    }

    // ---------- Health Services ----------

    private val callback = object : ExerciseUpdateCallback {
        override fun onExerciseUpdateReceived(update: ExerciseUpdate) {
            val m = update.latestMetrics
            m.getData(DataType.HEART_RATE_BPM).lastOrNull()?.value?.let { v ->
                val bpm = v.roundToInt()
                if (bpm > 0) {
                    hr = bpm
                    if (running && !paused) {
                        hrSum += bpm; hrCount++; if (bpm > hrMax) hrMax = bpm
                        val i = phaseNow(); phaseHrSum[i] += bpm.toLong(); phaseHrCount[i]++
                    }
                }
            }
            m.getData(DataType.DISTANCE_TOTAL)?.total?.let { total ->
                if (running && total > distanceTotal) { if (!paused) phaseDistM[phaseNow()] += total - distanceTotal; distanceTotal = total }
            }
            m.getData(DataType.CALORIES_TOTAL)?.total?.let { kcalTotal = it }
            val boot = Instant.ofEpochMilli(System.currentTimeMillis() - SystemClock.elapsedRealtime())
            m.getData(DataType.LOCATION).forEach { p ->
                if (!gpsReady) android.util.Log.i("openrun-watch", "first GPS point")
                gpsReady = true
                if (running && !paused) {
                    val t = p.getTimeInstant(boot).toEpochMilli()
                    val loc = p.value
                    points += PointPayload(loc.latitude, loc.longitude, 8f, t, loc.altitude.takeIf { !it.isNaN() })
                    acc.add(TrackPoint(loc.latitude, loc.longitude, 8f, t))
                }
            }
            autoPaused = update.exerciseStateInfo.state.isPaused && !paused
        }
        override fun onLapSummaryReceived(lapSummary: ExerciseLapSummary) {}
        override fun onRegistered() {}
        override fun onRegistrationFailed(throwable: Throwable) {}
        override fun onAvailabilityChanged(dataType: DataType<*, *>, availability: Availability) {
            // kept in the log to understand a GPS that never comes (adb logcat -s openrun-watch)
            android.util.Log.i("openrun-watch", "availability ${dataType.name}: $availability")
            if (availability is LocationAvailability) {
                gpsReady = availability == LocationAvailability.ACQUIRED_TETHERED || availability == LocationAvailability.ACQUIRED_UNTETHERED
            }
        }
    }

    private fun phaseNow() = if (workout == null) 0 else runState.phaseIndex.coerceIn(0, phaseSecMs.lastIndex)

    /** Distance: Health Services' own total when there is one, else what the GPS points add up to. */
    private fun distanceNow() = if (distanceTotal > 0) distanceTotal else acc.distanceM

    // ---------- the clock ----------

    private fun tick() {
        val now = SystemClock.elapsedRealtime()
        if (announced != null && now - announcedAt > ANNOUNCE_MS) announced = null
        if (running) {
            val delta = (now - lastTickAt).coerceAtLeast(0)
            lastTickAt = now
            if (!paused && !autoPaused) {
                activeMs += delta
                val w = workout
                if (w == null) phaseSecMs[0] += delta
                else if (!runState.finished) {
                    val prevLeft = WorkoutRunner.leftMs(w, runState)
                    phaseSecMs[runState.phaseIndex] += delta
                    val step = WorkoutRunner.tick(w, runState, delta)
                    runState = step.state
                    step.entered.forEach { announcePhase(it) }
                    if (runState.finished) { announceEnd(); markEnd() }
                    else if (step.entered.isEmpty() && settings.countdown && Cues.countdownCrossed(prevLeft, WorkoutRunner.leftMs(w, runState)).isNotEmpty()) haptics?.tick(settings)
                }
            }
            val sinceEnd = Overrun.sinceEnd(endedAt, now)
            if (Overrun.nudgeCrossed(lastSinceEnd, sinceEnd)) nudge(sinceEnd!!)
            lastSinceEnd = sinceEnd
            if (now - lastCheckpointAt >= 15_000) { lastCheckpointAt = now; wearApp.store.writeCheckpoint(payload()) }
        }
        publish()
    }

    private fun tickDelayMs(): Long {
        val w = workout ?: return 250
        if (!running || runState.finished || paused) return 250
        return if (WorkoutRunner.leftMs(w, runState) <= 3_600) 50 else 250
    }

    private fun phaseName(kind: PhaseKind) = getString(when (kind) {
        PhaseKind.WARMUP -> R.string.phase_warmup; PhaseKind.RUN -> R.string.phase_run
        PhaseKind.WALK -> R.string.phase_walk; PhaseKind.COOLDOWN -> R.string.phase_cooldown
    })

    private fun announcePhase(index: Int) {
        val w = workout ?: return
        val p = w.phases[index]
        announced = p.kind; announcedAt = SystemClock.elapsedRealtime()
        haptics?.phase(p.kind, settings)
        val m = p.seconds / 60; val s = p.seconds % 60
        val dur = if (s == 0) resources.getQuantityString(R.plurals.voice_minutes, m, m) else getString(R.string.voice_min_sec, m, s)
        voice?.say("${phaseName(p.kind)}, $dur", settings)
    }

    private fun announceEnd() {
        haptics?.end(settings)
        voice?.say(getString(R.string.voice_done), settings)
    }

    private fun move(change: (Workout) -> Step) {
        val w = workout ?: return
        val step = change(w)
        runState = step.state
        step.entered.forEach { announcePhase(it) }
        if (runState.finished) { if (endedAt == null) announceEnd(); markEnd() } else { endedAt = null; atEnd = null; lastSinceEnd = null }
        publish()
    }

    private fun markEnd() {
        if (endedAt != null) return
        endedAt = SystemClock.elapsedRealtime()
        atEnd = payload()
    }

    private fun nudge(sinceEndMs: Long) {
        haptics?.nudge(settings)
        val m = (sinceEndMs / 60_000).toInt()
        val n = NotificationCompat.Builder(this, ALERT_CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(getString(R.string.nudge_title))
            .setContentText(getString(R.string.nudge_text, m))
            .setAutoCancel(true).setContentIntent(openApp())
            .build()
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(ALERT_ID, n)
    }

    // ---------- what is shown ----------

    private fun publish() {
        val w = workout
        val phases = w?.phases
        val idx = runState.phaseIndex
        val distance = distanceNow()
        WatchSession.state.value = WatchRunState(
            workout = w, programId = programId, sessionIndex = sessionIndex,
            preparing = preparing, gpsWanted = !treadmill, gpsReady = gpsReady,
            phaseIndex = idx, phase = phases?.getOrNull(idx), nextPhase = phases?.getOrNull(idx + 1),
            runsDone = phases?.take(idx + 1)?.count { it.kind == PhaseKind.RUN } ?: 0, runsTotal = w?.runCount ?: 0,
            walksDone = phases?.take(idx + 1)?.count { it.kind == PhaseKind.WALK } ?: 0, walksTotal = w?.walkCount ?: 0,
            leftMs = if (w != null) WorkoutRunner.leftMs(w, runState) else 0,
            phaseMs = phases?.getOrNull(idx)?.let { it.seconds * 1000L } ?: 0,
            elapsedMs = activeMs, plannedMs = (w?.totalSeconds ?: 0) * 1000L,
            distanceM = distance,
            paceSecPerKm = if (!treadmill && distance > 50) Track.paceSecPerKm(distance, activeMs / 1000.0) else null,
            hr = hr, hrZone = HeartZones.zone(hr, HeartZones.maxHr(settings.age)),
            kcal = kcalNow(),
            paused = paused || autoPaused, workoutFinished = w != null && runState.finished,
            sinceEndMs = Overrun.sinceEnd(endedAt, SystemClock.elapsedRealtime()),
            announced = announced,
        )
    }

    private fun kcalNow(): Double = kcalTotal ?: run {
        val w = workout
        val segments = if (w == null) listOf(Calories.Segment(true, phaseSecMs[0] / 1000.0, distanceNow().takeIf { it > 0 }))
        else w.phases.indices.filter { phaseSecMs[it] > 0 }.map { Calories.Segment(w.phases[it].kind == PhaseKind.RUN, phaseSecMs[it] / 1000.0, phaseDistM[it].takeIf { d -> d > 0 }) }
        Calories.kcal(settings.weightKg, segments)
    }

    /** The session as it travels to the phone. */
    private fun payload(): RunPayload {
        val w = workout
        val planned = (w?.totalSeconds ?: 0) * 1000L
        val position = w?.let { WorkoutRunner.elapsedMs(it, runState) } ?: 0L
        return RunPayload(
            startedAt = startedWallMs, durationSec = (activeMs / 1000).toInt(), distanceM = distanceNow(),
            kcal = kcalNow(), kcalFromWatch = kcalTotal != null,
            programId = programId, sessionIndex = sessionIndex, treadmill = treadmill,
            completesSession = w != null && Cues.countsAsDone(position, planned, runState.finished),
            feeling = null,
            avgHr = if (hrCount > 0) (hrSum / hrCount).toInt() else null, maxHr = hrMax.takeIf { it > 0 },
            phases = (w?.phases?.indices ?: 0 until 0).filter { phaseSecMs[it] > 0 }.map {
                PhasePayload(w!!.phases[it].kind.name, (phaseSecMs[it] / 1000).toInt(), phaseDistM[it], if (phaseHrCount[it] > 0) (phaseHrSum[it] / phaseHrCount[it]).toInt() else null)
            },
            points = ArrayList(points),
        )
    }

    // ---------- saving ----------

    private fun finish(save: Boolean, cutAtEnd: Boolean = false) {
        val run = atEnd.takeIf { cutAtEnd } ?: payload()
        val store = wearApp.store
        if (save && running) {
            store.addPending(run)
            WatchSession.finished.value = run
            wearApp.scope.launch { WatchSender.send(this@WatchRunService, run) }
        }
        store.clearCheckpoint()
        stopAll()
    }

    // ---------- notification and ongoing activity ----------

    private fun openApp(): PendingIntent =
        PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun goForeground() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_DEFAULT).apply { setSound(null, null); enableVibration(false) })
        nm.createNotificationChannel(NotificationChannel(ALERT_CHANNEL, getString(R.string.notif_alert_channel), NotificationManager.IMPORTANCE_HIGH))
        val builder = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(getString(R.string.app_name))
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setOngoing(true).setOnlyAlertOnce(true)
            .setContentIntent(openApp())
        // the bubble of the watch face shows the mascot alone (D55)
        // the mascot fills its own icon, and no status text: the bubble is the mascot (retour terrain)
        OngoingActivity.Builder(applicationContext, NOTIFICATION_ID, builder)
            .setStaticIcon(R.drawable.ic_ongoing)
            .setAnimatedIcon(R.drawable.ic_ongoing)
            .setTouchIntent(openApp())
            .build()
            .apply(applicationContext)
        var type = 0
        if (hasAny(Manifest.permission.BODY_SENSORS, "android.permission.health.READ_HEART_RATE", Manifest.permission.ACTIVITY_RECOGNITION)) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
        if (hasAny(Manifest.permission.ACCESS_FINE_LOCATION)) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        if (type == 0) type = ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
        startForeground(NOTIFICATION_ID, builder.build(), type)
    }

    private fun hasAny(vararg perms: String) = perms.any { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
}
