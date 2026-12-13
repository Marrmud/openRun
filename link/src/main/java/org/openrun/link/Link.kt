package org.openrun.link

import org.json.JSONArray
import org.json.JSONObject
import org.openrun.core.AppSettings
import org.openrun.core.LiveCommand
import org.openrun.core.LiveSession

/**
 * The Data Layer addresses and capabilities. The watch app and the phone app have the same application id and the
 * same signature: that is what lets them see each other.
 */
object LinkPaths {
    /** Phone → watch: settings to inherit (D52) and where the programs stand. One item, replaced at each change. */
    const val STATE = "/state"
    /** Watch → phone: one item per session, "/run/<start in ms>"; the phone deletes it once kept, as "received". */
    const val RUN_PREFIX = "/run/"
    const val RUN_TRACK_ASSET = "track"
    /** Declared in each app's res/values/wear.xml. */
    const val CAP_WATCH = "openrun_watch"
    const val CAP_PHONE = "openrun_phone"
    /** Phone → watch: open a session on the watch (D53), through RemoteActivityHelper. */
    const val START_SCHEME = "openrun"
    const val START_HOST = "start"
    /** Watch → phone: the session running on the watch (D56). One item, replaced at each event and every 30 s. */
    const val LIVE = "/live"
    /** Watch → phone that follows: the same, as a message, every few seconds. */
    const val MSG_LIVE = "/live/now"
    /** Phone → watch: what was touched on the phone while following (a [org.openrun.core.LiveCommand]). */
    const val MSG_COMMAND = "/live/command"
    /** Phone → watch: send again what is waiting. The watch answers on [MSG_SYNC_REPLY] with how many sessions. */
    const val MSG_SYNC = "/sync"
    const val MSG_SYNC_REPLY = "/sync/reply"

    fun runPath(startedAt: Long) = "$RUN_PREFIX$startedAt"
}

/** What the phone tells the watch. [done]: sessions done in each program. */
data class WatchState(
    val settings: AppSettings = AppSettings(),
    val done: Map<String, Set<Int>> = emptyMap(),
    val totalKcal: Double = 0.0,
    val updatedAt: Long = 0,
    /** The last watch sessions the phone has kept, by start, with how they felt (0: not said). */
    val received: Map<Long, Int> = emptyMap(),
    /** A session runs on the phone alone: the watch says so instead of offering another one. */
    val phoneRunning: Boolean = false,
)

/** A command of the phone, for the session that started at [startedAt] (a late one never touches the next session). */
data class CommandPayload(val command: LiveCommand, val startedAt: Long, val phase: Int = 0)

/** One phase of a session recorded by the watch. */
data class PhasePayload(val kind: String, val seconds: Int, val distanceM: Double, val avgHr: Int?)

data class PointPayload(val lat: Double, val lon: Double, val accuracyM: Float, val timeMs: Long, val altitudeM: Double?)

/** A session recorded by the watch, as it travels to the phone. */
data class RunPayload(
    val startedAt: Long,
    /** When it ended, pauses included; null from a watch that does not say it yet. */
    val endedAt: Long? = null,
    val durationSec: Int,
    val distanceM: Double,
    val kcal: Double,
    val kcalFromWatch: Boolean,
    val programId: String?,
    val sessionIndex: Int?,
    val treadmill: Boolean,
    val completesSession: Boolean,
    val feeling: Int?,
    val avgHr: Int?,
    val maxHr: Int?,
    val phases: List<PhasePayload>,
    val points: List<PointPayload>,
)

/** JSON both ways, with android's org.json: no extra library. Unknown or missing fields fall back, never crash. */
object LinkCodec {
    fun stateToJson(s: WatchState): String = JSONObject().apply {
        val a = s.settings
        put("voice", a.voice); put("voiceVolume", a.voiceVolume.toDouble()); put("countdown", a.countdown)
        put("encouragements", a.encouragements); put("timeReminder", a.timeReminder)
        put("beeps", a.beeps); put("beepVolume", a.beepVolume.toDouble()); put("startEndSignal", a.startEndSignal)
        put("vibrateWatch", a.vibrateWatch); put("vibrationIntensity", a.vibrationIntensity.name)
        put("musicMode", a.musicMode.name); put("weightKg", a.weightKg); put("age", a.age)
        put("treadmill", a.treadmill); put("autoPause", a.autoPause)
        a.activeProgramId?.let { put("activeProgramId", it) }
        put("done", JSONObject().apply { s.done.forEach { (k, v) -> put(k, JSONArray(v.sorted())) } })
        put("totalKcal", s.totalKcal)
        put("updatedAt", s.updatedAt)
        put("received", JSONObject().apply { s.received.forEach { (k, v) -> put(k.toString(), v) } })
        put("phoneRunning", s.phoneRunning)
    }.toString()

    fun stateFromJson(json: String): WatchState {
        val o = JSONObject(json)
        val d = AppSettings()
        val settings = AppSettings(
            voice = o.optBoolean("voice", d.voice), voiceVolume = o.optDouble("voiceVolume", d.voiceVolume.toDouble()).toFloat(),
            countdown = o.optBoolean("countdown", d.countdown), encouragements = o.optBoolean("encouragements", d.encouragements),
            timeReminder = o.optBoolean("timeReminder", d.timeReminder), beeps = o.optBoolean("beeps", d.beeps),
            beepVolume = o.optDouble("beepVolume", d.beepVolume.toDouble()).toFloat(), startEndSignal = o.optBoolean("startEndSignal", d.startEndSignal),
            vibrateWatch = o.optBoolean("vibrateWatch", d.vibrateWatch),
            vibrationIntensity = enumOr(o.optString("vibrationIntensity"), d.vibrationIntensity),
            musicMode = enumOr(o.optString("musicMode"), d.musicMode), weightKg = o.optDouble("weightKg", d.weightKg),
            age = o.optInt("age", d.age), treadmill = o.optBoolean("treadmill", d.treadmill), autoPause = o.optBoolean("autoPause", d.autoPause),
            activeProgramId = o.optString("activeProgramId").takeIf { it.isNotEmpty() },
            onboarded = true,
        ).sanitized()
        val done = mutableMapOf<String, Set<Int>>()
        o.optJSONObject("done")?.let { dj -> dj.keys().forEach { k -> val a = dj.getJSONArray(k); done[k] = (0 until a.length()).map { a.getInt(it) }.toSet() } }
        val received = mutableMapOf<Long, Int>()
        o.optJSONObject("received")?.let { r -> r.keys().forEach { k -> k.toLongOrNull()?.let { received[it] = r.optInt(k) } } }
        return WatchState(settings, done, o.optDouble("totalKcal", 0.0), o.optLong("updatedAt", 0), received, o.optBoolean("phoneRunning"))
    }

    fun liveToJson(s: LiveSession): String = JSONObject().apply {
        put("startedAt", s.startedAt); s.programId?.let { put("programId", it) }; s.sessionIndex?.let { put("sessionIndex", it) }
        put("sw", s.skipWarmup); put("sc", s.skipCooldown); put("treadmill", s.treadmill)
        put("phase", s.phaseIndex); put("phaseMs", s.phaseElapsedMs); put("finished", s.finished)
        put("activeMs", s.activeMs); put("paused", s.paused); put("distanceM", s.distanceM); put("kcal", s.kcal)
        s.paceSecPerKm?.takeIf { it.isFinite() }?.let { put("pace", it) }; s.hr?.let { put("hr", it) }; s.idleMs?.let { put("idleMs", it) }
        put("gps", s.gpsReady); put("sentAt", s.sentAtMs); put("ended", s.ended); put("saved", s.saved)
    }.toString()

    fun liveFromJson(json: String): LiveSession {
        val o = JSONObject(json)
        return LiveSession(
            startedAt = o.getLong("startedAt"), programId = o.optString("programId").takeIf { it.isNotEmpty() },
            sessionIndex = if (o.has("sessionIndex")) o.getInt("sessionIndex") else null,
            skipWarmup = o.optBoolean("sw"), skipCooldown = o.optBoolean("sc"), treadmill = o.optBoolean("treadmill", true),
            phaseIndex = o.optInt("phase"), phaseElapsedMs = o.optLong("phaseMs"), finished = o.optBoolean("finished"),
            activeMs = o.optLong("activeMs"), paused = o.optBoolean("paused"), distanceM = o.optDouble("distanceM", 0.0),
            paceSecPerKm = if (o.has("pace")) o.getDouble("pace") else null, hr = if (o.has("hr")) o.getInt("hr") else null,
            kcal = o.optDouble("kcal", 0.0), gpsReady = o.optBoolean("gps"), idleMs = if (o.has("idleMs")) o.getLong("idleMs") else null,
            sentAtMs = o.optLong("sentAt"), ended = o.optBoolean("ended"), saved = o.optBoolean("saved"),
        )
    }

    fun commandToBytes(c: CommandPayload): ByteArray =
        JSONObject().put("command", c.command.name).put("startedAt", c.startedAt).put("phase", c.phase).toString().toByteArray()

    /** Null for a command of a newer version. */
    fun commandFromBytes(bytes: ByteArray): CommandPayload? = runCatching {
        val o = JSONObject(String(bytes))
        val command = LiveCommand.entries.firstOrNull { it.name == o.optString("command") } ?: return null
        CommandPayload(command, o.optLong("startedAt"), o.optInt("phase"))
    }.getOrNull()

    /** The session without its track (the track goes in an asset: a long run is too big for a data item). */
    fun runToJson(r: RunPayload): String = JSONObject().apply {
        put("startedAt", r.startedAt); put("durationSec", r.durationSec); put("distanceM", r.distanceM)
        put("kcal", r.kcal); put("kcalFromWatch", r.kcalFromWatch)
        r.programId?.let { put("programId", it) }; r.sessionIndex?.let { put("sessionIndex", it) }
        put("treadmill", r.treadmill); put("completesSession", r.completesSession)
        r.endedAt?.let { put("endedAt", it) }
        r.feeling?.let { put("feeling", it) }; r.avgHr?.let { put("avgHr", it) }; r.maxHr?.let { put("maxHr", it) }
        put("phases", JSONArray().apply {
            r.phases.forEach { p -> put(JSONObject().apply { put("kind", p.kind); put("seconds", p.seconds); put("distanceM", p.distanceM); p.avgHr?.let { put("avgHr", it) } }) }
        })
    }.toString()

    fun runFromJson(json: String, points: List<PointPayload> = emptyList()): RunPayload {
        val o = JSONObject(json)
        val ph = o.optJSONArray("phases") ?: JSONArray()
        return RunPayload(
            startedAt = o.getLong("startedAt"), endedAt = if (o.has("endedAt")) o.getLong("endedAt") else null, durationSec = o.optInt("durationSec"), distanceM = o.optDouble("distanceM", 0.0),
            kcal = o.optDouble("kcal", 0.0), kcalFromWatch = o.optBoolean("kcalFromWatch"),
            programId = o.optString("programId").takeIf { it.isNotEmpty() },
            sessionIndex = if (o.has("sessionIndex")) o.getInt("sessionIndex") else null,
            treadmill = o.optBoolean("treadmill"), completesSession = o.optBoolean("completesSession"),
            feeling = if (o.has("feeling")) o.getInt("feeling") else null,
            avgHr = if (o.has("avgHr")) o.getInt("avgHr") else null, maxHr = if (o.has("maxHr")) o.getInt("maxHr") else null,
            phases = (0 until ph.length()).map { i ->
                val p = ph.getJSONObject(i)
                PhasePayload(p.getString("kind"), p.optInt("seconds"), p.optDouble("distanceM", 0.0), if (p.has("avgHr")) p.getInt("avgHr") else null)
            },
            points = points,
        )
    }

    /** The track, compact: one array per point. */
    fun pointsToBytes(points: List<PointPayload>): ByteArray = JSONArray().apply {
        points.forEach { p -> put(JSONArray().apply { put(p.lat); put(p.lon); put(p.accuracyM.toDouble()); put(p.timeMs); put(p.altitudeM ?: JSONObject.NULL) }) }
    }.toString().toByteArray()

    fun pointsFromBytes(bytes: ByteArray): List<PointPayload> {
        val a = JSONArray(String(bytes))
        return (0 until a.length()).map { i ->
            val p = a.getJSONArray(i)
            PointPayload(p.getDouble(0), p.getDouble(1), p.getDouble(2).toFloat(), p.getLong(3), if (p.isNull(4)) null else p.getDouble(4))
        }
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: default
}
