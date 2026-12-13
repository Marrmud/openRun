package org.openrun.app.ui.run

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.openrun.app.R
import org.openrun.app.run.FollowService
import org.openrun.app.run.StartChoice
import org.openrun.app.ui.components.BrandTitle
import org.openrun.app.ui.components.GoButton
import org.openrun.app.ui.openRun

/**
 * "C'est parti" with a watch in reach (D53, D56): the session starts on the watch, which records it. Then the runner
 * chooses: leave the phone out of it, or follow the same session here too. If the watch does not answer, the phone
 * runs it instead.
 */
@Composable
fun OnWatchScreen(programId: String?, index: Int, choice: StartChoice, onFollow: () -> Unit, onPhone: () -> Unit, onHome: () -> Unit) {
    val app = LocalContext.current.openRun
    var answered by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var openedAt by rememberSaveable { mutableStateOf(0L) }
    /** "Suivre aussi" was touched before the watch said it had started: it happens as soon as it does. */
    var wanted by rememberSaveable { mutableStateOf(false) }
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (answered == null) {
            openedAt = System.currentTimeMillis()
            answered = app.watch.startOnWatch(programId, index, choice.skipWarmup, choice.skipCooldown, choice.treadmill ?: true)
        }
        // asking for a permission, or an old watch: the runner has to look at it
        delay(8_000)
        slow = true
    }
    val news by app.watch.live.collectAsState()
    // the clocks of the two devices are not quite the same: a little room
    val started = news?.let { it.startedAt > openedAt - 10_000 } == true
    LaunchedEffect(wanted, started) { if (wanted && started && FollowService.follow(app)) onFollow() }

    OnWatchContent(
        failed = answered == false && !started, look = slow && !started, waiting = wanted && !started,
        onBoth = { wanted = true }, onPhone = onPhone, onHome = onHome,
    )
}

@Composable
internal fun OnWatchContent(failed: Boolean, look: Boolean, waiting: Boolean, onBoth: () -> Unit, onPhone: () -> Unit, onHome: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
    ) {
        TightenWatch()
        BrandTitle(stringResource(if (failed) R.string.on_watch_failed_title else R.string.on_watch_title))
        Text(
            stringResource(when { failed -> R.string.on_watch_failed; look -> R.string.on_watch_look; else -> R.string.on_watch_tighten }),
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
        if (failed) {
            GoButton(stringResource(R.string.on_watch_phone), onClick = onPhone, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
            OutlinedButton(onClick = onHome, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text(stringResource(R.string.back_home), fontWeight = FontWeight.Bold) }
            return@Column
        }
        GoButton(
            stringResource(R.string.on_watch_both), onClick = onBoth, modifier = Modifier.fillMaxWidth().padding(top = 12.dp), icon = Icons.Rounded.Smartphone,
        )
        Text(stringResource(R.string.on_watch_both_sub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        OutlinedButton(
            onClick = onHome, modifier = Modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(30.dp),
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
        ) {
            Icon(Icons.Rounded.Watch, null, Modifier.size(20.dp))
            Text(stringResource(R.string.on_watch_only), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp))
        }
        if (waiting) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            Text(stringResource(R.string.on_watch_waiting), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** A watch whose strap closes on the wrist, then the heart that beats on it: tight, it reads the heart well. */
@Composable
private fun TightenWatch() {
    val strap = MaterialTheme.colorScheme.primary
    val skin = Color(0xFFF1C9A5)
    val ink = Color(0xFF0B2A25)
    val pink = Color(0xFFFF7A9A)
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            t.snapTo(0f); delay(500)
            t.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
            repeat(3) { t.animateTo(1.12f, tween(160)); t.animateTo(1f, tween(340)) }
            delay(900)
        }
    }
    Canvas(Modifier.size(150.dp, 130.dp)) {
        val u = size.width / 150f
        val close = t.value.coerceAtMost(1f)
        val beat = (t.value - 1f).coerceAtLeast(0f)
        // the wrist, seen in section, and the strap around it: loose, then closed
        val c = Offset(75 * u, 74 * u)
        drawOval(skin, Offset(c.x - 46 * u, c.y - 34 * u), Size(92 * u, 68 * u))
        drawOval(ink, Offset(c.x - 46 * u, c.y - 34 * u), Size(92 * u, 68 * u), style = Stroke(3 * u))
        val gap = 12 * u * (1f - close) + 5 * u
        drawOval(strap, Offset(c.x - 46 * u - gap, c.y - 34 * u - gap), Size(92 * u + gap * 2, 68 * u + gap * 2), style = Stroke(9 * u))
        // the case on top, following the strap
        val top = c.y - 34 * u - gap
        drawRoundRect(ink, Offset(c.x - 27 * u, top - 11 * u), Size(54 * u, 20 * u), CornerRadius(9 * u))
        drawRoundRect(Color(0xFF4FD1AE), Offset(c.x - 21 * u, top - 6 * u), Size(42 * u, 9 * u), CornerRadius(4 * u))
        if (close >= 1f) {
            val k = (1f + beat * 2.2f) * u
            val h = Offset(c.x, c.y + 2 * u)
            val heart = androidx.compose.ui.graphics.Path().apply {
                moveTo(h.x, h.y + 11 * k)
                cubicTo(h.x - 18 * k, h.y - 1 * k, h.x - 11 * k, h.y - 15 * k, h.x, h.y - 6 * k)
                cubicTo(h.x + 11 * k, h.y - 15 * k, h.x + 18 * k, h.y - 1 * k, h.x, h.y + 11 * k)
                close()
            }
            drawPath(heart, pink)
            drawPath(heart, ink, style = Stroke(2 * u))
        }
    }
}
