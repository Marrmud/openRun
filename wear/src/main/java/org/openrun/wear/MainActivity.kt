package org.openrun.wear

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.wear.ambient.AmbientLifecycleObserver
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.TimeText
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.currentBackStackEntryAsState
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import kotlinx.coroutines.flow.MutableStateFlow
import org.openrun.link.LinkPaths
import org.openrun.wear.run.WatchControl
import org.openrun.wear.run.WatchSession
import org.openrun.wear.ui.HomeScreen
import org.openrun.wear.ui.PickScreen
import org.openrun.wear.ui.PreviewScreen
import org.openrun.wear.ui.RunRoute
import org.openrun.wear.ui.SettingsScreen
import org.openrun.wear.ui.StartChoice
import org.openrun.wear.ui.SummaryScreen

class MainActivity : ComponentActivity() {

    /** Wrist down: the run screen turns to its always-on look and the app stays (no return to the watch face). */
    private val ambient = mutableStateOf(false)
    private val ambientCallback = object : AmbientLifecycleObserver.AmbientLifecycleCallback {
        override fun onEnterAmbient(ambientDetails: AmbientLifecycleObserver.AmbientDetails) { ambient.value = true }
        override fun onExitAmbient() { ambient.value = false; lastTouch.value++ }
        override fun onUpdateAmbient() {}
    }

    /** A session asked for by the phone (D53) or the tile, waiting to be shown. */
    private val incoming = MutableStateFlow<Incoming?>(null)
    private data class Incoming(val programId: String?, val index: Int, val choice: StartChoice, val direct: Boolean)

    private var waiting: Pair<Incoming, () -> Unit>? = null
    private val askPermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { waiting?.second?.invoke(); waiting = null }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycle.addObserver(AmbientLifecycleObserver(this, ambientCallback))
        read(intent)
        setContent {
            MaterialTheme {
                val nav = rememberSwipeDismissableNavController()
                val route = nav.currentBackStackEntryAsState().value?.destination?.route
                val pending by incoming.collectAsState()
                // a session already running: straight to it
                LaunchedEffect(Unit) { if (WatchSession.state.value != null) nav.navigate("run") }
                LaunchedEffect(pending) {
                    val p = pending ?: return@LaunchedEffect
                    incoming.value = null
                    if (WatchSession.state.value != null) { nav.navigate("run"); return@LaunchedEffect }
                    if (p.direct && hasAll(p.choice)) { begin(p.programId, p.index, p.choice); nav.navigate("run") }
                    else nav.navigate(if (p.programId != null) "preview/${p.programId}/${p.index}" else "free")
                }
                AppScaffold(timeText = { if (!ambient.value) TimeText() }) {
                    // swiping right leaves a screen, but never the session itself
                    SwipeDismissableNavHost(nav, startDestination = "home", userSwipeEnabled = route != "run") {
                        composable("home") {
                            HomeScreen(
                                onPreview = { p, i -> nav.navigate("preview/$p/$i") }, onPick = { nav.navigate("pick/$it") },
                                onFree = { nav.navigate("free") }, onSettings = { nav.navigate("settings") },
                            )
                        }
                        composable("pick/{program}") { e -> PickScreen(e.arguments?.getString("program") ?: "") { p, i -> nav.navigate("preview/$p/$i") } }
                        composable("preview/{program}/{index}") { e ->
                            val p = e.arguments?.getString("program")
                            val i = e.arguments?.getString("index")?.toIntOrNull() ?: 0
                            PreviewScreen(p, i) { c -> start(p, i, c) { nav.navigate("run") { popUpTo("home") } } }
                        }
                        composable("free") { PreviewScreen(null, 0) { c -> start(null, 0, c) { nav.navigate("run") { popUpTo("home") } } } }
                        composable("settings") { SettingsScreen() }
                        composable("run") {
                            RunRoute(
                                ambient = ambient.value,
                                onSummary = { nav.navigate("summary") { popUpTo("home") } },
                                onClosed = { nav.popBackStack("home", inclusive = false) },
                            )
                        }
                        composable("summary") { SummaryScreen { nav.popBackStack("home", inclusive = false) } }
                    }
                }
            }
        }
    }

    /** Any touch or turn of the crown keeps the run screen lit a little longer. */
    override fun onUserInteraction() {
        super.onUserInteraction()
        lastTouch.value++
    }

    companion object {
        val lastTouch = MutableStateFlow(0)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        read(intent)
    }

    /** openrun://start?program=c25k&index=12&sw=0&sc=0&treadmill=0 from the phone, or the tile. */
    private fun read(intent: Intent?) {
        val data = intent?.data
        if (data != null && data.scheme == LinkPaths.START_SCHEME && data.host == LinkPaths.START_HOST) {
            incoming.value = Incoming(
                programId = data.getQueryParameter("program")?.takeIf { it.isNotEmpty() },
                index = data.getQueryParameter("index")?.toIntOrNull() ?: 0,
                choice = StartChoice(data.getQueryParameter("sw") == "1", data.getQueryParameter("sc") == "1", data.getQueryParameter("treadmill") != "0"),
                direct = true,
            )
        } else if (intent?.getStringExtra("tile") == "today") {
            val store = wearApp.store
            val p = store.state.value.settings.activeProgramId
            val i = p?.let { store.progress(it).currentIndex }
            if (p != null && i != null) incoming.value = Incoming(p, i, StartChoice(treadmill = store.settings().treadmill), direct = false)
        }
    }

    private fun needed(choice: StartChoice): List<String> = buildList {
        add(if (Build.VERSION.SDK_INT >= 36) "android.permission.health.READ_HEART_RATE" else Manifest.permission.BODY_SENSORS)
        add(Manifest.permission.ACTIVITY_RECOGNITION)
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        if (!choice.treadmill) add(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    private fun hasAll(choice: StartChoice) = needed(choice).all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    /** Asks once for what the session needs (heart rate, activity, the position when outside), then starts whatever the answer. */
    private fun start(programId: String?, index: Int, choice: StartChoice, then: () -> Unit) {
        val go = { begin(programId, index, choice); then() }
        val missing = needed(choice).filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) go() else {
            waiting = Incoming(programId, index, choice, false) to go
            askPermissions.launch(missing.toTypedArray())
        }
    }

    private fun begin(programId: String?, index: Int, choice: StartChoice) {
        // without the position, the session runs by the clock
        val treadmill = choice.treadmill || checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
        WatchControl.prepare(this, programId, index, choice.skipWarmup, choice.skipCooldown, treadmill)
    }
}
