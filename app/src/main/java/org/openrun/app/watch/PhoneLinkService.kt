package org.openrun.app.watch

import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.openrun.app.data.PhaseResultEntity
import org.openrun.app.data.RunEntity
import org.openrun.app.data.TrackPointEntity
import org.openrun.app.OpenRunApp
import org.openrun.link.LinkCodec
import org.openrun.link.LinkPaths
import org.openrun.link.RunPayload

/**
 * Sessions coming from the watch (D51). Each one is kept once (same start = same session), then its data item is
 * deleted: that deletion is the "received" the watch waits for before letting it go.
 */
class PhoneLinkService : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        val items = events.filter { it.type == DataEvent.TYPE_CHANGED && it.dataItem.uri.path?.startsWith(LinkPaths.RUN_PREFIX) == true }
            .map { it.dataItem.freeze() }
        if (items.isEmpty()) return
        val app = application as OpenRunApp
        app.appScope.launch {
            for (item in items) {
                runCatching {
                    val map = DataMapItem.fromDataItem(item).dataMap
                    val json = map.getString("json") ?: return@runCatching
                    val points = map.getAsset(LinkPaths.RUN_TRACK_ASSET)?.let { asset ->
                        Wearable.getDataClient(this@PhoneLinkService).getFdForAsset(asset).await().inputStream.use { LinkCodec.pointsFromBytes(it.readBytes()) }
                    }.orEmpty()
                    keep(LinkCodec.runFromJson(json, points))
                    // "received": the watch can let it go
                    Wearable.getDataClient(this@PhoneLinkService).deleteDataItems(item.uri).await()
                }
            }
            if (app.settings.settings.first().healthConnect) app.health.syncPending()
        }
    }

    private suspend fun keep(r: RunPayload) {
        val app = application as OpenRunApp
        val dao = app.database.runs()
        val existing = dao.watchRunBetween(r.startedAt - 999, r.startedAt + 999)
        if (existing != null) {
            // sent again with how it felt, chosen on the watch after the first sending
            if (r.feeling != null && existing.feeling == null) app.runs.setFeeling(existing.id, r.feeling)
            return
        }
        val run = RunEntity(
            startedAt = r.startedAt, durationSec = r.durationSec, distanceM = r.distanceM, kcal = r.kcal, kcalFromWatch = r.kcalFromWatch,
            programId = r.programId, sessionIndex = r.sessionIndex, treadmill = r.treadmill, feeling = r.feeling,
            avgHr = r.avgHr, maxHr = r.maxHr, source = "watch",
        )
        val points = r.points.mapIndexed { i, p -> TrackPointEntity(0, i, p.lat, p.lon, p.accuracyM, p.timeMs, p.altitudeM) }
        val phases = r.phases.mapIndexed { i, p -> PhaseResultEntity(0, i, p.kind, p.seconds, p.distanceM, p.avgHr) }
        app.runs.saveRun(run, points, phases, completesSession = r.completesSession)
    }
}
