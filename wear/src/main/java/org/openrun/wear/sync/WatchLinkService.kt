package org.openrun.wear.sync

import androidx.wear.tiles.TileService
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.openrun.link.LinkPaths
import org.openrun.wear.tile.TodayTileService
import org.openrun.wear.wearApp

/** What comes from the phone: its state (settings, programs), and the deletion of a session item, meaning "received". */
class WatchLinkService : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        val store = wearApp.store
        events.forEach { e ->
            val path = e.dataItem.uri.path ?: return@forEach
            when {
                path == LinkPaths.STATE && e.type == DataEvent.TYPE_CHANGED ->
                    DataMapItem.fromDataItem(e.dataItem).dataMap.getString("json")?.let { store.saveState(it) }
                path.startsWith(LinkPaths.RUN_PREFIX) && e.type == DataEvent.TYPE_DELETED ->
                    path.removePrefix(LinkPaths.RUN_PREFIX).toLongOrNull()?.let { store.removePending(it) }
            }
        }
        // what the phone says it has kept leaves the watch, even if the "received" of that session was lost on the way
        store.dropReceived()
        // the tile shows the session of the day: it follows
        TileService.getUpdater(this).requestUpdate(TodayTileService::class.java)
    }

    /** The phone is open and wants to be up to date. The work is done before returning: after that Android may freeze the app. */
    override fun onMessageReceived(event: MessageEvent) {
        if (event.path != LinkPaths.MSG_SYNC) return
        runBlocking { withTimeoutOrNull(20_000) { WatchSender.answerSync(this@WatchLinkService, event.sourceNodeId) } }
    }
}
