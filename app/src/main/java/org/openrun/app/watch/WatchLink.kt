package org.openrun.app.watch

import android.content.Intent
import android.net.Uri
import androidx.wear.remote.interactions.RemoteActivityHelper
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.CapabilityInfo
import com.google.android.gms.wearable.Node
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.openrun.app.OpenRunApp
import org.openrun.link.LinkCodec
import org.openrun.link.LinkPaths
import org.openrun.link.WatchState

/**
 * The phone's side of the watch (D51 to D53): it sends what the watch inherits (settings, where the programs stand,
 * the calories of the rank), knows whether a watch with openRun is in reach, and opens a session on it.
 */
class WatchLink(private val app: OpenRunApp) {
    private val _watch = MutableStateFlow<Node?>(null)
    /** The nearest watch where openRun is installed and in reach, or null. */
    val watch: StateFlow<Node?> = _watch.asStateFlow()

    private val capabilities = Wearable.getCapabilityClient(app)
    private val listener = CapabilityClient.OnCapabilityChangedListener { info -> pick(info) }

    private fun pick(info: CapabilityInfo) {
        _watch.value = info.nodes.firstOrNull { it.isNearby } ?: info.nodes.firstOrNull()
    }

    @OptIn(FlowPreview::class)
    fun start(scope: CoroutineScope) {
        scope.launch {
            runCatching {
                capabilities.addListener(listener, LinkPaths.CAP_WATCH)
                pick(capabilities.getCapability(LinkPaths.CAP_WATCH, CapabilityClient.FILTER_REACHABLE).await())
            }
        }
        // whatever changes, the watch gets the new state a moment later (one item, replaced each time)
        scope.launch {
            combine(app.settings.settings, app.database.done().observeAll(), app.runs.totalKcal()) { s, done, kcal ->
                WatchState(s, done.groupBy({ it.programId }, { it.sessionIndex }).mapValues { it.value.toSet() }, kcal)
            }.distinctUntilChanged().debounce(800).collect { push(it) }
        }
    }

    private suspend fun push(state: WatchState) {
        val req = PutDataMapRequest.create(LinkPaths.STATE).apply {
            dataMap.putString("json", LinkCodec.stateToJson(state.copy(updatedAt = System.currentTimeMillis())))
        }.asPutDataRequest().setUrgent()
        runCatching { Wearable.getDataClient(app).putDataItem(req).await() }
    }

    /** "C'est parti" on the phone, with "Ouvrir sur la montre" on (D53): the session opens on the watch. */
    suspend fun startOnWatch(programId: String?, index: Int, skipWarmup: Boolean, skipCooldown: Boolean, treadmill: Boolean): Boolean {
        val node = _watch.value ?: return false
        val uri = Uri.Builder().scheme(LinkPaths.START_SCHEME).authority(LinkPaths.START_HOST)
            .appendQueryParameter("program", programId ?: "")
            .appendQueryParameter("index", index.toString())
            .appendQueryParameter("sw", if (skipWarmup) "1" else "0")
            .appendQueryParameter("sc", if (skipCooldown) "1" else "0")
            .appendQueryParameter("treadmill", if (treadmill) "1" else "0")
            .build()
        val intent = Intent(Intent.ACTION_VIEW).addCategory(Intent.CATEGORY_BROWSABLE).setData(uri)
        return runCatching { RemoteActivityHelper(app).startRemoteActivity(intent, node.id).await(); true }.getOrDefault(false)
    }
}
