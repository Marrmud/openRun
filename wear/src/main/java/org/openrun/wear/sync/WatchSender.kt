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
            // an item put again unchanged wakes nobody: this makes every sending a new one
            dataMap.putLong("sentAt", System.currentTimeMillis())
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

    /** A session that a killed app left as running: the phone must not believe it goes on. */
    suspend fun clearStaleLive(context: Context, startedBefore: Long) {
        runCatching {
            val client = Wearable.getDataClient(context)
            val uri = android.net.Uri.Builder().scheme("wear").authority("*").path(LinkPaths.LIVE).build()
            val items = client.getDataItems(uri).await()
            val stale = try {
                items.any { i -> com.google.android.gms.wearable.DataMapItem.fromDataItem(i).dataMap.getString("json")?.let { LinkCodec.liveFromJson(it) }?.let { !it.ended && it.startedAt < startedBefore } == true }
            } finally { items.release() }
            if (stale) client.deleteDataItems(uri).await()
        }
    }

    /** The phone asked for what is waiting: how many it should expect, then each of them. */
    suspend fun answerSync(context: Context, node: String) {
        val waiting = context.wearApp.store.pending.value.size
        runCatching { Wearable.getMessageClient(context).sendMessage(node, LinkPaths.MSG_SYNC_REPLY, waiting.toString().toByteArray()).await() }
        sendAll(context)
    }

    suspend fun sendAll(context: Context) {
        val store = context.wearApp.store
        store.pending.value.forEach { r -> store.pendingWithTrack(r.startedAt)?.let { send(context, it) } }
    }
}
