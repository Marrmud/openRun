package org.openrun.wear

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.openrun.core.AppSettings
import org.openrun.core.ProgramProgress
import org.openrun.core.Programs
import org.openrun.core.WatchSync
import org.openrun.link.LinkCodec
import org.openrun.link.RunPayload
import org.openrun.link.WatchState
import java.io.File

/** The few settings that belong to the watch alone (D52); everything else comes from the phone. */
data class WatchPrefs(val vibrations: Boolean = true, val voice: Boolean = true)

/**
 * What the watch keeps, in plain files: the last state sent by the phone, its own few settings, the sessions waiting
 * for the phone's "received", and a copy of the session running. Small, and readable after any crash.
 */
class WatchStore(context: Context) {
    private val dir = context.filesDir
    private val pendingDir = File(dir, "pending").apply { mkdirs() }
    private val stateFile = File(dir, "state.json")
    private val prefsFile = File(dir, "prefs.json")
    private val checkpointFile = File(dir, "checkpoint.json")

    private val _state = MutableStateFlow(readState())
    val state: StateFlow<WatchState> = _state.asStateFlow()
    private val _prefs = MutableStateFlow(readPrefs())
    val prefs: StateFlow<WatchPrefs> = _prefs.asStateFlow()
    private val _pending = MutableStateFlow(readPending())
    /** Sessions kept on the watch that the phone has not received yet, newest first. */
    val pending: StateFlow<List<RunPayload>> = _pending.asStateFlow()

    // ---------- from the phone ----------

    fun saveState(json: String) {
        runCatching { LinkCodec.stateFromJson(json) }.onSuccess { stateFile.writeText(json); _state.value = it }
    }

    private fun readState(): WatchState =
        runCatching { LinkCodec.stateFromJson(stateFile.readText()) }.getOrDefault(WatchState())

    // ---------- the watch's own settings ----------

    fun savePrefs(p: WatchPrefs) {
        prefsFile.writeText(JSONObject().put("vibrations", p.vibrations).put("voice", p.voice).toString())
        _prefs.value = p
    }

    private fun readPrefs(): WatchPrefs = runCatching {
        val o = JSONObject(prefsFile.readText())
        WatchPrefs(o.optBoolean("vibrations", true), o.optBoolean("voice", true))
    }.getOrDefault(WatchPrefs())

    /** The phone's settings, with what the watch turned off on its side. */
    fun settings(): AppSettings {
        val s = _state.value.settings
        val p = _prefs.value
        return s.copy(vibrateWatch = s.vibrateWatch && p.vibrations, voice = s.voice && p.voice)
    }

    // ---------- programs, as the watch sees them ----------

    /** Done in [programId]: what the phone sent plus what the watch completed and the phone has not received (D51). */
    fun done(programId: String): Set<Int> = WatchSync.doneOnWatch(
        _state.value.done[programId].orEmpty(),
        _pending.value.filter { it.completesSession && it.programId == programId }.mapNotNull { it.sessionIndex }.toSet(),
    )

    fun progress(programId: String): ProgramProgress = ProgramProgress(Programs.byId(programId).sessionCount, done(programId))

    /** Calories toward the rank, the sessions not yet received by the phone included. */
    fun totalKcal(): Double = _state.value.totalKcal + _pending.value.sumOf { it.kcal }

    // ---------- sessions waiting for the phone ----------

    fun addPending(run: RunPayload) {
        File(pendingDir, "${run.startedAt}.json").writeText(LinkCodec.runToJson(run))
        File(pendingDir, "${run.startedAt}.track").writeBytes(LinkCodec.pointsToBytes(run.points))
        _pending.value = readPending()
    }

    fun removePending(startedAt: Long) {
        File(pendingDir, "$startedAt.json").delete()
        File(pendingDir, "$startedAt.track").delete()
        _pending.value = readPending()
    }

    /** Lets go of the sessions the phone says it has (D51), see [WatchSync.canLetGo]. */
    fun dropReceived() {
        val received = _state.value.received
        _pending.value.filter { WatchSync.canLetGo(it.startedAt, it.feeling, received) }.forEach { removePending(it.startedAt) }
    }

    /** How it felt, chosen on the summary: the session is sent again with it (same item, so no double). */
    fun setFeeling(context: Context, run: RunPayload, feeling: Int) {
        // the phone may have received the session already: it then only takes the feeling from this second sending
        val updated = (pendingWithTrack(run.startedAt) ?: run).copy(feeling = feeling)
        addPending(updated)
        context.wearApp.scope.launch { org.openrun.wear.sync.WatchSender.send(context, updated) }
    }

    /** With its track, to send it. */
    fun pendingWithTrack(startedAt: Long): RunPayload? = runCatching {
        val track = File(pendingDir, "$startedAt.track")
        val points = if (track.exists()) LinkCodec.pointsFromBytes(track.readBytes()) else emptyList()
        LinkCodec.runFromJson(File(pendingDir, "$startedAt.json").readText(), points)
    }.getOrNull()

    private fun readPending(): List<RunPayload> =
        pendingDir.listFiles { f -> f.name.endsWith(".json") }.orEmpty()
            .mapNotNull { f -> runCatching { LinkCodec.runFromJson(f.readText()) }.getOrNull() }
            .sortedByDescending { it.startedAt }

    // ---------- the session running, copied every few seconds ----------

    fun writeCheckpoint(run: RunPayload) {
        val tmp = File(dir, "checkpoint.tmp")
        tmp.writeText(JSONObject().put("run", LinkCodec.runToJson(run)).put("track", String(LinkCodec.pointsToBytes(run.points))).toString())
        tmp.renameTo(checkpointFile)
    }

    fun clearCheckpoint() { checkpointFile.delete() }

    /** A session left by a crash is kept as it was at its last copy (a minute at least, else it is noise). */
    fun recoverCheckpoint() {
        if (!checkpointFile.exists()) return
        runCatching {
            val o = JSONObject(checkpointFile.readText())
            val run = LinkCodec.runFromJson(o.getString("run"), LinkCodec.pointsFromBytes(o.getString("track").toByteArray()))
            if (run.durationSec >= 60) addPending(run)
        }
        clearCheckpoint()
    }
}
