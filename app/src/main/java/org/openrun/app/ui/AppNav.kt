package org.openrun.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NamedNavArgument
import androidx.compose.foundation.background
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.flow.first
import androidx.lifecycle.repeatOnLifecycle
import org.openrun.app.run.toUi
import org.openrun.app.R
import org.openrun.app.ui.home.HomeScreen
import org.openrun.app.ui.program.ParcoursScreen
import org.openrun.app.ui.program.ProgramScreen
import org.openrun.app.ui.history.HistoryScreen
import org.openrun.app.ui.history.RunDetailScreen
import org.openrun.app.ui.run.RunRoute
import org.openrun.app.ui.run.SummaryScreen
import org.openrun.app.ui.settings.SettingsScreen
import org.openrun.app.ui.start.StartScreen
import org.openrun.core.Programs

private object Routes {
    const val HOME = "home"
    const val PARCOURS = "parcours"
    const val HISTORY = "history"
    const val START = "start?first={first}"
    const val PROGRAM = "program/{id}"
    const val SETTINGS = "settings"
    const val RUN = "run?programId={programId}&index={index}&skipWarmup={skipWarmup}&skipCooldown={skipCooldown}&treadmill={treadmill}"

    /** The session opened on the watch (D53): the phone waits, without recording. */
    const val ON_WATCH = "onwatch?programId={programId}&index={index}&skipWarmup={skipWarmup}&skipCooldown={skipCooldown}&treadmill={treadmill}"

    const val SUMMARY = "summary/{runId}"
    const val DETAIL = "detail/{runId}"

    fun detail(runId: Long) = "detail/$runId"
    fun summary(runId: Long) = "summary/$runId"
    fun start(first: Boolean) = "start?first=$first"
    fun program(id: String) = "program/$id"
    fun run(programId: String?, index: Int, c: org.openrun.app.run.StartChoice = org.openrun.app.run.StartChoice()) =
        "run?programId=${programId ?: ""}&index=$index&skipWarmup=${c.skipWarmup}&skipCooldown=${c.skipCooldown}&treadmill=${c.treadmill ?: ""}"
    fun onWatch(programId: String?, index: Int, c: org.openrun.app.run.StartChoice) = "onwatch" + run(programId, index, c).removePrefix("run")
}

// Going forward, the new screen slides in a little from the right while it fades in; going back (button or gesture),
// the screen slides out to the right while it fades, like the Health app. Short, and never a shrinking card.
private const val SLIDE_MS = 240
private fun <T> slideSpec() = androidx.compose.animation.core.tween<T>(SLIDE_MS, easing = androidx.compose.animation.core.FastOutSlowInEasing)
private val ScreenIn = androidx.compose.animation.slideInHorizontally(slideSpec()) { it / 5 } + androidx.compose.animation.fadeIn(slideSpec())
private val ScreenOut = androidx.compose.animation.slideOutHorizontally(slideSpec()) { -it / 12 } + androidx.compose.animation.fadeOut(slideSpec())
private val ScreenBackIn = androidx.compose.animation.slideInHorizontally(slideSpec()) { -it / 12 } + androidx.compose.animation.fadeIn(slideSpec())
private val ScreenBackOut = androidx.compose.animation.slideOutHorizontally(slideSpec()) { it / 5 } + androidx.compose.animation.fadeOut(slideSpec())

private data class Tab(val route: String, val label: Int, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, R.string.tab_home, Icons.Rounded.Home),
    Tab(Routes.PARCOURS, R.string.tab_parcours, Icons.Rounded.Route),
    Tab(Routes.HISTORY, R.string.tab_history, Icons.Rounded.Insights),
)

@Composable
fun AppNav() {
    val app = LocalContext.current.openRun
    // The first screen depends on whether the question "where are you?" was answered; wait to know.
    val onboarded by produceState<Boolean?>(null) { value = app.settings.settings.first().onboarded }
    val ready = onboarded ?: return Box(Modifier.fillMaxSize())

    val nav = rememberNavController()
    // highlights asked per tab: one for the first visit of the launch, one more each time the open tab is tapped again
    val asked = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateMapOf(Routes.HOME to 1, Routes.PARCOURS to 1) }
    val played = androidx.compose.runtime.remember { mutableMapOf<String, Int>() }
    fun highlight(route: String) = org.openrun.app.ui.components.Highlight(asked[route] ?: 0) { id ->
        if ((played[route] ?: 0) < id) { played[route] = id; true } else false
    }
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    // Accueil, Parcours and Historique are pages of one screen: swipe between them; a tap on a tab fades to it
    val tabsPager = rememberPagerState { tabs.size }
    val tabsFade = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    // the run screen takes the color of the phase edge to edge, under the status and navigation bars too
    val live by org.openrun.app.run.RunSession.state.collectAsState()
    val onRun = route?.startsWith("run") == true

    // one session at a time: starting another while one runs asks to go back to it instead
    var busy by remember { androidx.compose.runtime.mutableStateOf(false) }
    // the session of the watch (D56), even when this phone does not follow it yet
    val news by app.watch.live.collectAsState()
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val onWatch by produceState<org.openrun.app.run.RunUiState?>(null, news) {
        val n = news
        if (n == null) { value = null; return@produceState }
        lifecycle.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while (true) {
                val now = System.currentTimeMillis()
                value = if (n.fresh(now)) n.toUi(now) else null
                kotlinx.coroutines.delay(500)
            }
        }
    }
    fun resumeRun() {
        if (org.openrun.app.run.RunSession.isActive || org.openrun.app.run.FollowService.follow(app)) {
            org.openrun.app.run.RunSession.state.value?.let { nav.navigate(Routes.run(it.programId, it.sessionIndex ?: 0)) { launchSingleTop = true } }
        }
    }
    // the watch asked for the settings (openrun://settings)
    val openSettings by org.openrun.app.MainActivity.openSettings.collectAsState()
    androidx.compose.runtime.LaunchedEffect(openSettings) {
        if (openSettings) { org.openrun.app.MainActivity.openSettings.value = false; nav.navigate(Routes.SETTINGS) }
    }
    val appSettings by app.settings.settings.collectAsState(initial = null)
    val watchNode by app.watch.watch.collectAsState()
    fun startRun(programId: String?, index: Int, choice: org.openrun.app.run.StartChoice) {
        when {
            org.openrun.app.run.RunSession.isActive || onWatch != null -> busy = true
            // a watch with openRun in reach, and "Ouvrir sur la montre" on: the watch records (D53)
            appSettings?.openOnWatch == true && watchNode != null ->
                nav.navigate(Routes.onWatch(programId, index, choice.copy(treadmill = choice.treadmill ?: appSettings?.treadmill)))
            else -> nav.navigate(Routes.run(programId, index, choice))
        }
    }
    if (busy) androidx.compose.material3.AlertDialog(
        onDismissRequest = { busy = false },
        title = { Text(stringResource(R.string.busy_title)) },
        text = { Text(stringResource(R.string.busy_body)) },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { busy = false; resumeRun() }) { Text(stringResource(R.string.busy_resume)) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { busy = false }) { Text(stringResource(R.string.cancel)) } },
    )
    // a session left running long after its plan (D44): saving it first asks whether to cut it at the end of the plan;
    // the question also comes by itself when the app is opened, or when the grace runs out while it is on screen
    var forgottenOpen by remember { androidx.compose.runtime.mutableStateOf(false) }
    val forgotten = org.openrun.core.Overrun.forgotten(live?.idleMs)
    androidx.lifecycle.compose.LifecycleStartEffect(Unit) {
        if (org.openrun.core.Overrun.forgotten(org.openrun.app.run.RunSession.state.value?.idleMs)) forgottenOpen = true
        onStopOrDispose { }
    }
    androidx.compose.runtime.LaunchedEffect(forgotten) { if (forgotten) forgottenOpen = true }
    fun requestSave() {
        // a session of the watch not followed here is joined first: its end and its summary then come here too
        if (!org.openrun.app.run.RunSession.isActive && !org.openrun.app.run.FollowService.follow(app)) return
        val forgotten = org.openrun.core.Overrun.forgotten(org.openrun.app.run.RunSession.state.value?.idleMs)
        if (forgotten) forgottenOpen = true else org.openrun.app.run.RunControl.save(app)
    }
    val since = live?.idleMs
    if (forgottenOpen && forgotten && since != null) org.openrun.app.ui.run.ForgottenDialog(
        since,
        onCut = { forgottenOpen = false; org.openrun.app.run.RunControl.saveAtEnd(app) },
        onKeepAll = { forgottenOpen = false; org.openrun.app.run.RunControl.save(app) },
        onContinue = { forgottenOpen = false },
    )
    // a session saved away from the run screen (from the card of the home screen) still opens its summary
    val savedAway by org.openrun.app.run.RunSession.savedRunId.collectAsState()
    androidx.compose.runtime.LaunchedEffect(savedAway, onRun) {
        val id = savedAway
        if (id != null && !onRun) { org.openrun.app.run.RunSession.savedRunId.value = null; nav.navigate(Routes.summary(id)) }
    }
    // the watch: once when the app opens, shown; then quietly each time it comes back (D56)
    val sync by app.watch.sync.collectAsState()
    val watchKnown by app.watch.known.collectAsState()
    androidx.compose.runtime.LaunchedEffect(watchNode != null) { if (watchNode != null && app.watch.firstSync()) app.appScope.launch { app.watch.sync(visible = true) } }
    androidx.lifecycle.compose.LifecycleStartEffect(Unit) {
        app.appScope.launch { app.watch.syncQuietly() }
        onStopOrDispose { }
    }
    // a rank reached, here or on the watch while the app was closed, is celebrated once (D59)
    val total by produceState<Double?>(null) { app.runs.totalKcal().collect { value = it } }
    val promotion = appSettings?.let { s -> total?.let { t -> org.openrun.core.Ranks.promotionSince(s.rankSeen, t) } }
    androidx.compose.runtime.LaunchedEffect(appSettings?.rankSeen, total) {
        val seen = appSettings?.rankSeen ?: return@LaunchedEffect
        val now = org.openrun.core.Ranks.forTotal(total ?: return@LaunchedEffect).step
        // the first launch, or a session deleted: nothing to celebrate
        if (seen < 0 || now < seen) app.settings.update { it.copy(rankSeen = now) }
    }
    val behind by androidx.compose.animation.animateColorAsState(
        if (onRun) org.openrun.app.ui.run.runScreenColor(live) else androidx.compose.material3.MaterialTheme.colorScheme.background,
        androidx.compose.animation.core.tween(400), label = "behind",
    )
    Box(Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = behind,
        bottomBar = {
            if (route == Routes.HOME) {
                // white bar with a hairline on top, mint pill under the selected tab (mockup v2)
                androidx.compose.foundation.layout.Column {
                androidx.compose.material3.HorizontalDivider(color = org.openrun.app.ui.components.LineColor)
                NavigationBar(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerLowest) {
                    tabs.forEachIndexed { i, tab ->
                        val selected = tabsPager.currentPage == i
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                // tapping the open tab again does not reload it: it shows the thing to do there
                                if (selected) asked[tab.route] = (asked[tab.route] ?: 0) + 1
                                else scope.launch {
                                    tabsFade.snapTo(0f)
                                    tabsPager.scrollToPage(i)
                                    tabsFade.animateTo(1f, androidx.compose.animation.core.tween(220, easing = androidx.compose.animation.core.LinearOutSlowInEasing))
                                }
                            },
                            icon = { Icon(tab.icon, null) },
                            label = { Text(stringResource(tab.label), fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.Bold else null) },
                            colors = androidx.compose.material3.NavigationBarItemDefaults.colors(
                                indicatorColor = androidx.compose.material3.MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = androidx.compose.material3.MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        )
                    }
                }
                }
            }
        },
    ) { padding ->
        // a short, quick cross-fade between screens (the default one is slow)
        NavHost(
            nav, startDestination = if (ready) Routes.HOME else Routes.START, modifier = Modifier.padding(padding),
            enterTransition = { ScreenIn }, exitTransition = { ScreenOut }, popEnterTransition = { ScreenBackIn }, popExitTransition = { ScreenBackOut },
            predictivePopEnterTransition = { ScreenBackIn }, predictivePopExitTransition = { ScreenBackOut },
        ) {
            screen(Routes.HOME) {
                HorizontalPager(tabsPager, Modifier.fillMaxSize().graphicsLayer { alpha = tabsFade.value }, verticalAlignment = Alignment.Top) { page ->
                    when (tabs[page].route) {
                        Routes.HOME -> {
                            val vm: HomeViewModel = viewModel(factory = factory(app) { HomeViewModel(it) })
                            val state by vm.state.collectAsStateWithLifecycle()
                            val active by org.openrun.app.run.RunSession.state.collectAsStateWithLifecycle()
                            val interrupted by vm.interrupted.collectAsStateWithLifecycle()
                            HomeScreen(
                                active = active ?: onWatch,
                                sync = sync,
                                onSync = if (watchKnown) ({ app.appScope.launch { app.watch.sync(visible = true, asked = true) } }) else null,
                                onResume = ::resumeRun,
                                onSaveActive = ::requestSave,
                                onDiscardActive = { if (org.openrun.app.run.RunSession.isActive || org.openrun.app.run.FollowService.follow(app)) org.openrun.app.run.RunControl.discard(app) },
                                interrupted = interrupted,
                                onSaveInterrupted = { vm.saveInterrupted { id -> nav.navigate(Routes.summary(id)) } },
                                onDiscardInterrupted = vm::discardInterrupted,
                                state = state,
                                onStart = ::startRun,
                                onOtherSession = { nav.navigate(Routes.program(it)) },
                                onChooseStart = { nav.navigate(Routes.start(false)) },
                                onFreeRun = { c -> startRun(null, 0, c) },
                                onSettings = { nav.navigate(Routes.SETTINGS) },
                                highlight = highlight(Routes.HOME),
                            )
                        }
                        Routes.PARCOURS -> {
                            val vm: ParcoursViewModel = viewModel(factory = factory(app) { ParcoursViewModel(it) })
                            val progress by vm.state.collectAsStateWithLifecycle()
                            val active by vm.activeProgramId.collectAsStateWithLifecycle()
                            ParcoursScreen(progress, active, onProgram = { nav.navigate(Routes.program(it)) }, onWhereAreYou = { nav.navigate(Routes.start(false)) }, highlight = highlight(Routes.PARCOURS))
                        }
                        else -> {
                            val vm: HistoryViewModel = viewModel(factory = factory(app) { HistoryViewModel(it) })
                            val items by vm.items.collectAsStateWithLifecycle()
                            HistoryScreen(items, onOpen = { nav.navigate(Routes.detail(it)) })
                        }
                    }
                }
            }
            screen(Routes.DETAIL, arguments = listOf(navArgument("runId") { type = NavType.LongType })) { entry ->
                RunDetailScreen(entry.arguments?.getLong("runId") ?: 0L, onBack = { nav.popBackStack() })
            }
            screen(
                Routes.START,
                // Opened with no argument on a first launch; every other way in passes first=false.
                arguments = listOf(navArgument("first") { type = NavType.BoolType; defaultValue = true }),
            ) { entry ->
                val first = entry.arguments?.getBoolean("first") ?: true
                val vm: StartViewModel = viewModel(factory = factory(app) { StartViewModel(it) })
                val current by vm.current.collectAsStateWithLifecycle()
                StartScreen(
                    currentProgramId = current.activeProgramId, onboarded = current.onboarded,
                    showBack = !first, onBack = { nav.popBackStack() },
                    onChoose = { id ->
                        vm.choose(id) {
                            if (first) nav.navigate(Routes.HOME) { popUpTo(0) } else nav.popBackStack(Routes.HOME, inclusive = false)
                        }
                    },
                )
            }
            screen(Routes.PROGRAM, arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
                val id = entry.arguments?.getString("id") ?: Programs.C25K
                val vm: ProgramViewModel = viewModel(key = id, factory = factory(app) { ProgramViewModel(it, id) })
                ProgramScreen(vm, onBack = { nav.popBackStack() }, onStart = ::startRun)
            }
            screen(Routes.SETTINGS) {
                val vm: SettingsViewModel = viewModel(factory = factory(app) { SettingsViewModel(it) })
                SettingsScreen(vm, onBack = { nav.popBackStack() })
            }
            screen(
                Routes.RUN,
                arguments = listOf(
                    navArgument("programId") { type = NavType.StringType; defaultValue = "" },
                    navArgument("index") { type = NavType.IntType; defaultValue = 0 },
                    navArgument("skipWarmup") { type = NavType.BoolType; defaultValue = false },
                    navArgument("skipCooldown") { type = NavType.BoolType; defaultValue = false },
                    navArgument("treadmill") { type = NavType.StringType; defaultValue = "" },
                ),
            ) { entry ->
                val a = entry.arguments
                RunRoute(
                    onSaveRequest = ::requestSave,
                    programId = a?.getString("programId")?.takeIf { it.isNotEmpty() },
                    index = a?.getInt("index") ?: 0,
                    choice = org.openrun.app.run.StartChoice(
                        skipWarmup = a?.getBoolean("skipWarmup") ?: false,
                        skipCooldown = a?.getBoolean("skipCooldown") ?: false,
                        treadmill = a?.getString("treadmill")?.toBooleanStrictOrNull(),
                    ),
                    onSaved = { id -> nav.navigate(Routes.summary(id)) { popUpTo(Routes.HOME) } },
                    onClose = { nav.popBackStack(Routes.HOME, inclusive = false) },
                )
            }
            screen(
                Routes.ON_WATCH,
                arguments = listOf(
                    navArgument("programId") { type = NavType.StringType; defaultValue = "" },
                    navArgument("index") { type = NavType.IntType; defaultValue = 0 },
                    navArgument("skipWarmup") { type = NavType.BoolType; defaultValue = false },
                    navArgument("skipCooldown") { type = NavType.BoolType; defaultValue = false },
                    navArgument("treadmill") { type = NavType.StringType; defaultValue = "" },
                ),
            ) { entry ->
                val a = entry.arguments
                val programId = a?.getString("programId")?.takeIf { it.isNotEmpty() }
                val index = a?.getInt("index") ?: 0
                val choice = org.openrun.app.run.StartChoice(
                    a?.getBoolean("skipWarmup") ?: false, a?.getBoolean("skipCooldown") ?: false, a?.getString("treadmill")?.toBooleanStrictOrNull(),
                )
                org.openrun.app.ui.run.OnWatchScreen(
                    programId, index, choice,
                    onFollow = { nav.navigate(Routes.run(programId, index, choice)) { popUpTo(Routes.HOME) } },
                    onPhone = { nav.navigate(Routes.run(programId, index, choice)) { popUpTo(Routes.HOME) } },
                    onHome = { nav.popBackStack(Routes.HOME, inclusive = false) },
                )
            }
            screen(Routes.SUMMARY, arguments = listOf(navArgument("runId") { type = NavType.LongType })) { entry ->
                SummaryScreen(entry.arguments?.getLong("runId") ?: 0L, onDone = { nav.popBackStack(Routes.HOME, inclusive = false) })
            }
        }
    }
    val p = promotion
    if (p != null && live == null && (route == Routes.HOME || route == Routes.SUMMARY)) {
        androidx.compose.runtime.key(p.to.step) {
            org.openrun.app.ui.components.RankUp(p, vibrate = appSettings?.vibratePhone == true) {
                app.appScope.launch { app.settings.update { it.copy(rankSeen = p.to.step) } }
            }
        }
    }
    }
}

/**
 * A destination with a background of its own: during the slide, the screen behind must not show through
 * the gaps of this one. The run screen takes the color of its phase instead.
 */
private fun NavGraphBuilder.screen(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable (NavBackStackEntry) -> Unit,
) = composable(route, arguments) { entry ->
    val color = if (route.startsWith("run")) org.openrun.app.ui.run.runScreenColor(org.openrun.app.run.RunSession.state.collectAsState().value)
        else androidx.compose.material3.MaterialTheme.colorScheme.background
    Box(Modifier.fillMaxSize().background(color)) { content(entry) }
}
