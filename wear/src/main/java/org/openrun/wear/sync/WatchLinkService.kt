package org.openrun.wear.sync

import androidx.wear.tiles.TileService
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.WearableListenerService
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
        // the tile shows the session of the day: it follows
        TileService.getUpdater(this).requestUpdate(TodayTileService::class.java)
    }
}
