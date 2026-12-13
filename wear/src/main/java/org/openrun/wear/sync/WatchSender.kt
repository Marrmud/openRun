package org.openrun.wear.sync

import android.content.Context
import com.google.android.gms.wearable.Asset
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.tasks.await
import org.openrun.link.LinkCodec
import org.openrun.link.LinkPaths
import org.openrun.link.RunPayload
import org.openrun.wear.wearApp

/**
 * Hands sessions to the phone. A data item waits in the Data Layer until the phone is in reach, Bluetooth or Wi-Fi;
 * the phone deletes it once kept, which is the "received" the watch waits for (D51).
 */
object WatchSender {
    suspend fun send(context: Context, run: RunPayload) {
        val req = PutDataMapRequest.create(LinkPaths.runPath(run.startedAt)).apply {
            dataMap.putString("json", LinkCodec.runToJson(run))
            dataMap.putAsset(LinkPaths.RUN_TRACK_ASSET, Asset.createFromBytes(LinkCodec.pointsToBytes(run.points)))
        }.asPutDataRequest().setUrgent()
        runCatching { Wearable.getDataClient(context).putDataItem(req).await() }
    }

    /** The phone's state item, as it is now in the Data Layer (wear://<any node>/state). */
    suspend fun readState(context: Context) {
        runCatching {
            val uri = android.net.Uri.Builder().scheme("wear").authority("*").path(LinkPaths.STATE).build()
            val items = Wearable.getDataClient(context).getDataItems(uri).await()
            try {
                items.forEach { item -> com.google.android.gms.wearable.DataMapItem.fromDataItem(item).dataMap.getString("json")?.let { context.wearApp.store.saveState(it) } }
            } finally { items.release() }
        }
    }

    suspend fun sendAll(context: Context) {
        val store = context.wearApp.store
        store.pending.value.forEach { r -> store.pendingWithTrack(r.startedAt)?.let { send(context, it) } }
    }
}
