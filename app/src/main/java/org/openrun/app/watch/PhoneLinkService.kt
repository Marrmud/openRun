package org.openrun.app.watch

import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.openrun.app.OpenRunApp
import org.openrun.link.LinkPaths

/**
 * Android wakes the app here when a session arrives from the watch. Everything is done before returning (this runs on
 * a background thread): once the service has returned Android may freeze the app, and a session left half way would
 * only be finished the next time openRun is opened, the watch showing it as waiting until then.
 */
class PhoneLinkService : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        val items = events.filter { it.type == DataEvent.TYPE_CHANGED && it.dataItem.uri.path?.startsWith(LinkPaths.RUN_PREFIX) == true }
            .map { it.dataItem.freeze() }
        if (items.isEmpty()) return
        val app = application as OpenRunApp
        runBlocking {
            withTimeoutOrNull(60_000) {
                items.forEach { item -> runCatching { app.inbox.take(item) }.onFailure { android.util.Log.w("openrun-watch", "session not taken", it) } }
            }
            withTimeoutOrNull(20_000) { runCatching { if (app.settings.settings.first().healthConnect) app.health.syncPending() } }
        }
    }
}
