package org.openrun.app.watch

import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataItem
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import org.openrun.app.OpenRunApp
import org.openrun.app.data.PhaseResultEntity
import org.openrun.app.data.RunEntity
import org.openrun.app.data.TrackPointEntity
import org.openrun.app.run.RunSession
import org.openrun.link.LinkCodec
import org.openrun.link.LinkPaths
import org.openrun.link.RunPayload

/**
 * Sessions coming from the watch (D51), whether Android wakes the app for them or the app finds them waiting when it
 * opens. Each one is kept once (same start = same session), then its data item is deleted: that is the "received" the
 * watch waits for before letting it go. One at a time, as both ways in can meet on the same session.
 */
class WatchInbox(private val app: OpenRunApp) {
    private val one = Mutex()
    private val data = Wearable.getDataClient(app)

    /** Sessions taken in since the app started, the ones already known included, so a sync knows when it has them all. */
    val taken = MutableStateFlow(0)

    /** True when [item] brought a session the phone did not have. */
    suspend fun take(item: DataItem): Boolean = one.withLock {
        val map = DataMapItem.fromDataItem(item).dataMap
        val json = map.getString("json") ?: return false
        val points = map.getAsset(LinkPaths.RUN_TRACK_ASSET)?.let { asset ->
            data.getFdForAsset(asset).await().inputStream.use { LinkCodec.pointsFromBytes(it.readBytes()) }
        }.orEmpty()
        val new = keep(LinkCodec.runFromJson(json, points))
        // sent again meanwhile (the feeling was just chosen on the watch): that one is on its way here, leave it
        if (sentAt(item) == map.getLong("sentAt", 0L)) data.deleteDataItems(item.uri).await()
        taken.value++
        new
    }

    /** What is waiting in the Data Layer: a session whose arrival Android did not let the app finish. */
    suspend fun takeWaiting(): Int {
        val uri = android.net.Uri.Builder().scheme("wear").authority("*").path(LinkPaths.RUN_PREFIX).build()
        val buffer = data.getDataItems(uri, DataClient.FILTER_PREFIX).await()
        val items = try { buffer.map { it.freeze() } } finally { buffer.release() }
        return items.count { item ->
            runCatching { take(item) }.onFailure { android.util.Log.w("openrun-watch", "session not taken", it) }.getOrDefault(false)
        }
    }

    private suspend fun sentAt(item: DataItem): Long? = runCatching {
        data.getDataItem(item.uri).await()?.let { DataMapItem.fromDataItem(it).dataMap.getLong("sentAt", 0L) }
    }.getOrNull()

    private suspend fun keep(r: RunPayload): Boolean {
        val existing = app.database.runs().watchRunBetween(r.startedAt - 999, r.startedAt + 999)
        if (existing != null) {
            // sent again with how it felt, chosen on the watch after the first sending
            if (r.feeling != null && existing.feeling == null) app.runs.setFeeling(existing.id, r.feeling)
            return false
        }
        val run = RunEntity(
            startedAt = r.startedAt, endedAt = r.endedAt, durationSec = r.durationSec, distanceM = r.distanceM, kcal = r.kcal, kcalFromWatch = r.kcalFromWatch,
            programId = r.programId, sessionIndex = r.sessionIndex, treadmill = r.treadmill, feeling = r.feeling,
            avgHr = r.avgHr, maxHr = r.maxHr, source = "watch",
        )
        val points = r.points.mapIndexed { i, p -> TrackPointEntity(0, i, p.lat, p.lon, p.accuracyM, p.timeMs, p.altitudeM) }
        val phases = r.phases.mapIndexed { i, p -> PhaseResultEntity(0, i, p.kind, p.seconds, p.distanceM, p.avgHr) }
        val id = app.runs.saveRun(run, points, phases, completesSession = r.completesSession)
        // followed on this phone: its summary opens here too (D56)
        if (RunSession.followedStart == r.startedAt) { RunSession.savedRunId.value = id; RunSession.followedStart = null }
        return true
    }
}
