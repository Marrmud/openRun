package org.openrun.app.watch

import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.wear.remote.interactions.RemoteActivityHelper
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.CapabilityInfo
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.Node
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeoutOrNull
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
import org.openrun.app.run.RunSession
import org.openrun.core.LiveCommand
import org.openrun.core.LiveSession
import org.openrun.link.CommandPayload
import org.openrun.link.LinkCodec
import org.openrun.link.LinkPaths
import org.openrun.link.WatchState

/** Where a sync with the watch stands, for the bar of the home screen. */
sealed interface SyncState {
    data object Idle : SyncState
    data object Running : SyncState
    /** [received]: sessions the phone did not have. */
    data class Done(val received: Int) : SyncState
    data object OutOfReach : SyncState
}

/** How many of the last watch sessions the phone lists as kept, for a watch that missed a "received". */
private const val RECEIVED_TOLD = 40

/**
 * The phone's side of the watch (D51 to D53): it sends what the watch inherits (settings, where the programs stand,
 * the calories of the rank), knows whether a watch with openRun is in reach, and opens a session on it.
 */
class WatchLink(private val app: OpenRunApp) {
    private val _watch = MutableStateFlow<Node?>(null)
    /** The nearest watch where openRun is installed and in reach, or null. */
    val watch: StateFlow<Node?> = _watch.asStateFlow()

    private val _known = MutableStateFlow(false)
    /** openRun is on a watch of this phone, in reach or not: without one, nothing about syncing is ever shown. */
    val known: StateFlow<Boolean> = _known.asStateFlow()

    private val _live = MutableStateFlow<LiveSession?>(null)
    /** The last news of the session running on the watch (D56), null when there is none: see [LiveSession.at] and [LiveSession.fresh]. */
    val live: StateFlow<LiveSession?> = _live.asStateFlow()
    private val _ended = MutableStateFlow<LiveSession?>(null)
    /** The last session the watch ended, so a phone that follows knows whether a summary is coming. */
    val ended: StateFlow<LiveSession?> = _ended.asStateFlow()
    /** When the last news arrived, on the clock that never jumps. */
    @Volatile var heardAt = 0L
        private set
    @Volatile private var liveNode: String? = null

    private val _sync = MutableStateFlow<SyncState>(SyncState.Idle)
    val sync: StateFlow<SyncState> = _sync.asStateFlow()
    private val syncing = Mutex()
    private val replies = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    @Volatile private var lastState: WatchState? = null

    private val capabilities = Wearable.getCapabilityClient(app)
    private val data = Wearable.getDataClient(app)
    private val messages = Wearable.getMessageClient(app)
    private val dataListener = DataClient.OnDataChangedListener { events ->
        events.forEach { e ->
            if (e.dataItem.uri.path != LinkPaths.LIVE) return@forEach
            if (e.type == DataEvent.TYPE_DELETED) _live.value = null
            else DataMapItem.fromDataItem(e.dataItem).dataMap.getString("json")?.let { hear(it, e.dataItem.uri.host) }
        }
    }
    private val messageListener = MessageClient.OnMessageReceivedListener { m ->
        when (m.path) {
            LinkPaths.MSG_LIVE -> hear(String(m.data), m.sourceNodeId)
            LinkPaths.MSG_SYNC_REPLY -> replies.tryEmit(String(m.data).toIntOrNull() ?: 0)
        }
    }

    /** News from the watch. Messages and data items take two roads: an older one never replaces a newer one. */
    @Synchronized
    private fun hear(json: String, node: String?) {
        val s = runCatching { LinkCodec.liveFromJson(json) }.getOrNull() ?: return
        val last = listOfNotNull(_live.value, _ended.value).maxByOrNull { it.startedAt }
        if (last != null && (s.startedAt < last.startedAt || (s.startedAt == last.startedAt && (last.ended || s.sentAtMs < last.sentAtMs)))) return
        node?.let { liveNode = it }
        heardAt = SystemClock.elapsedRealtime()
        if (s.ended) { _ended.value = s; _live.value = null } else _live.value = s
    }

    /** Something touched on the phone, for the session of the watch. False when the watch is out of reach. */
    suspend fun command(command: LiveCommand, startedAt: Long, phase: Int = 0): Boolean {
        val node = liveNode ?: _watch.value?.id ?: return false
        val bytes = LinkCodec.commandToBytes(CommandPayload(command, startedAt, phase))
        return runCatching { messages.sendMessage(node, LinkPaths.MSG_COMMAND, bytes).await(); true }.getOrDefault(false)
    }

    private val listener = CapabilityClient.OnCapabilityChangedListener { info -> pick(info) }

    private fun pick(info: CapabilityInfo) {
        if (info.nodes.isNotEmpty()) _known.value = true
        _watch.value = info.nodes.firstOrNull { it.isNearby } ?: info.nodes.firstOrNull()
    }

    @OptIn(FlowPreview::class)
    fun start(scope: CoroutineScope) {
        scope.launch {
            runCatching {
                data.addListener(dataListener).await()
                messages.addListener(messageListener).await()
                // a session may have been running on the watch for a while when the phone opens
                val uri = Uri.Builder().scheme("wear").authority("*").path(LinkPaths.LIVE).build()
                val items = data.getDataItems(uri).await()
                try { items.forEach { i -> DataMapItem.fromDataItem(i).dataMap.getString("json")?.let { hear(it, i.uri.host) } } } finally { items.release() }
            }
        }
        scope.launch {
            runCatching {
                if (capabilities.getCapability(LinkPaths.CAP_WATCH, CapabilityClient.FILTER_ALL).await().nodes.isNotEmpty()) _known.value = true
                capabilities.addListener(listener, LinkPaths.CAP_WATCH)
                pick(capabilities.getCapability(LinkPaths.CAP_WATCH, CapabilityClient.FILTER_REACHABLE).await())
            }
        }
        // whatever changes, the watch gets the new state a moment later (one item, replaced each time)
        scope.launch {
            val alone = RunSession.state.map { it != null && !it.onWatch }.distinctUntilChanged()
            combine(app.settings.settings, app.database.done().observeAll(), app.runs.history(), alone) { s, done, runs, phoneRunning ->
                WatchState(
                    // the rank last celebrated is the phone's business: it does not wake the watch
                    s.copy(rankSeen = -1), done.groupBy({ it.programId }, { it.sessionIndex }).mapValues { it.value.toSet() }, runs.sumOf { it.kcal },
                    received = runs.filter { it.source == "watch" }.take(RECEIVED_TOLD).associate { it.startedAt to (it.feeling ?: 0) },
                    phoneRunning = phoneRunning,
                )
            }.distinctUntilChanged().debounce(800).collect { lastState = it; push(it) }
        }
    }

    private val first = java.util.concurrent.atomic.AtomicBoolean(true)
    /** True once per launch of the app: the sync that is shown without being asked for. */
    fun firstSync(): Boolean = first.getAndSet(false)

    @Volatile private var quietAt = 0L
    /** Back on screen: the same, unseen, at most once a minute. The very first one is the visible one. */
    suspend fun syncQuietly() {
        val now = SystemClock.elapsedRealtime()
        if (first.get() || !_known.value || now - quietAt < 60_000) return
        quietAt = now
        sync(visible = false)
    }

    /**
     * Brings both sides up to date: takes what is waiting here, sends the state again, and asks the watch for what it
     * still holds. [visible] shows it on the home screen. Without a watch in reach nothing is shown, unless the runner
     * [asked] for it by pulling the screen down.
     */
    suspend fun sync(visible: Boolean, asked: Boolean = false) {
        // pulled down while a quiet one is under way: it takes its turn, so the pull is always answered
        if (!syncing.tryLock()) { if (asked && _sync.value == SyncState.Idle) syncing.lock() else return }
        try {
            val began = SystemClock.elapsedRealtime()
            val before = app.runs.history().first().size
            runCatching { app.inbox.takeWaiting() }
            runCatching { pick(capabilities.getCapability(LinkPaths.CAP_WATCH, CapabilityClient.FILTER_REACHABLE).await()) }
            val node = _watch.value
            if (node == null) {
                if (asked) { _sync.value = SyncState.OutOfReach; delay(2_500) }
                return
            }
            if (visible) _sync.value = SyncState.Running
            lastState?.let { push(it) }
            val taken = app.inbox.taken.value
            val waiting = coroutineScope {
                // listening before asking: the answer can be very quick
                val reply = async(start = CoroutineStart.UNDISPATCHED) { withTimeoutOrNull(6_000) { replies.first() } }
                runCatching { messages.sendMessage(node.id, LinkPaths.MSG_SYNC, ByteArray(0)).await() }
                reply.await()
            }
            if (waiting != null && waiting > 0) withTimeoutOrNull(20_000) { app.inbox.taken.first { it - taken >= waiting } }
            if (!visible) return
            // long enough to be read
            delay((1_200 - (SystemClock.elapsedRealtime() - began)).coerceAtLeast(0))
            val new = (app.runs.history().first().size - before).coerceAtLeast(0)
            _sync.value = if (waiting == null) SyncState.OutOfReach else SyncState.Done(new)
            delay(2_000)
        } finally {
            _sync.value = SyncState.Idle
            syncing.unlock()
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
