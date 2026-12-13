package org.openrun.wear.run

import android.content.Context
import android.os.SystemClock
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.openrun.core.LiveSession
import org.openrun.link.LinkCodec
import org.openrun.link.LinkPaths

/**
 * Tells the phone about the session running here (D56). Events go into one data item, which waits for the phone when it
 * is out of reach; while the phone follows, messages also bring it the figures every few seconds.
 */
class LivePublisher(private val context: Context, private val scope: CoroutineScope) {
    private var follower: String? = null
    private var followedAt = 0L
    private var figuresAt = 0L

    // one after the other, so an older state never lands on top of a newer one
    private val items = Channel<LiveSession>(Channel.CONFLATED)

    init {
        scope.launch {
            for (s in items) {
                val req = PutDataMapRequest.create(LinkPaths.LIVE).apply { dataMap.putString("json", LinkCodec.liveToJson(s)) }.asPutDataRequest().setUrgent()
                runCatching { Wearable.getDataClient(context).putDataItem(req).await() }
                if (s.ended) break
            }
        }
    }

    fun follow(node: String) { follower = node; followedAt = SystemClock.elapsedRealtime() }
    fun unfollow() { follower = null }

    fun event(s: LiveSession) {
        items.trySend(s)
        message(s)
    }

    /** Distance and heart rate, while the phone looks. */
    fun figures(now: Long, session: () -> LiveSession) {
        if (follower == null) return
        if (now - followedAt > LiveSession.FOLLOW_TIMEOUT_MS) { follower = null; return }
        if (now - figuresAt < LiveSession.FOLLOWED_EVERY_MS) return
        message(session())
    }

    private fun message(s: LiveSession) {
        val node = follower ?: return
        figuresAt = SystemClock.elapsedRealtime()
        scope.launch { runCatching { Wearable.getMessageClient(context).sendMessage(node, LinkPaths.MSG_LIVE, LinkCodec.liveToJson(s).toByteArray()).await() } }
    }
}
