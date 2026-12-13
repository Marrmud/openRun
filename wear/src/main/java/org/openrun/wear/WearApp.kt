package org.openrun.wear

import android.app.Application
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.openrun.wear.run.WatchSession
import org.openrun.wear.sync.WatchSender

class WearApp : Application() {
    lateinit var store: WatchStore
        private set
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        store = WatchStore(this)
        val openedAt = System.currentTimeMillis()
        scope.launch {
            // a session cut by a crash or a reboot is kept, never lost (like D30 on the phone)
            if (WatchSession.state.value == null) store.recoverCheckpoint()
            // the last state the phone sent is still in the Data Layer: read it, so a fresh install (or a phone that
            // has not changed anything since) still shows the program right away
            WatchSender.readState(this@WearApp)
            store.dropReceived()
            WatchSender.clearStaleLive(this@WearApp, startedBefore = openedAt)
            // anything the phone has not said "received" for goes again (sending twice never makes two, D51)
            WatchSender.sendAll(this@WearApp)
        }
    }
}

val Context.wearApp: WearApp get() = applicationContext as WearApp
