package org.openrun.wear.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.Text
import org.openrun.core.PhaseKind
import org.openrun.core.Programs
import org.openrun.wear.R
import kotlin.math.cos
import kotlin.math.sin

/** The watch's colors (D24, D36 on black): running = bright mint, walking = yellow, warm-up and cool-down = grey green. */
object W {
    val bg = Color(0xFF000000)
    val surf = Color(0xFF141C1A)
    val surf2 = Color(0xFF1F2A27)
    val on = Color(0xFFF1F5F3)
    val onV = Color(0xFFA3B3AE)
    val mint = Color(0xFFB2DFD8)
    val mintLight = Color(0xFFE6F4F0)
    val run = Color(0xFF4FD1AE)
    val runC = Color(0xFF0E3A31)
    val onRun = Color(0xFF00201B)
    val walk = Color(0xFFFFC93C)
    val walkC = Color(0xFF3A2D00)
    val onWalk = Color(0xFF3A2A00)
    val calm = Color(0xFFA9B8B4)
    val calmC = Color(0xFF2A3331)
    val hr = Color(0xFFFF7A9A)
    val err = Color(0xFFFF8A80)
    val errC = Color(0xFF4A1E1A)
    val ink = Color(0xFF0B2A25)
}

// a variable font: without its weight spelled out it is drawn at its thinnest
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
val Fredoka = FontFamily(Font(R.font.fredoka, FontWeight.SemiBold, variationSettings = androidx.compose.ui.text.font.FontVariation.Settings(androidx.compose.ui.text.font.FontVariation.weight(600))))

data class PhaseLook(val main: Color, val container: Color, val on: Color, val icon: ImageVector)

fun phaseLook(kind: PhaseKind?): PhaseLook = when (kind) {
    PhaseKind.WALK -> PhaseLook(W.walk, W.walkC, W.onWalk, Icons.Rounded.DirectionsWalk)
    PhaseKind.WARMUP -> PhaseLook(W.calm, W.calmC, W.calm, Icons.Rounded.AccessibilityNew)
    PhaseKind.COOLDOWN -> PhaseLook(W.calm, W.calmC, W.calm, Icons.Rounded.SelfImprovement)
    PhaseKind.RUN, null -> PhaseLook(W.run, W.runC, W.onRun, Icons.Rounded.DirectionsRun)
}

@Composable
fun phaseName(kind: PhaseKind?): String = stringResource(when (kind) {
    PhaseKind.WARMUP -> R.string.phase_warmup; PhaseKind.RUN -> R.string.phase_run
    PhaseKind.WALK -> R.string.phase_walk; PhaseKind.COOLDOWN -> R.string.phase_cooldown
    null -> R.string.free_run
})

fun programNameRes(id: String): Int = when (id) {
    Programs.PRE_C25K -> R.string.program_pre_c25k
    Programs.C25K -> R.string.program_c25k
    Programs.BRIDGE_10K -> R.string.program_bridge_10k
    Programs.C210K -> R.string.program_c210k
    else -> R.string.app_name
}

/** 18:42, or 1:02:05 past the hour. */
fun clock(ms: Long): String {
    val t = (ms / 1000).coerceAtLeast(0)
    val h = t / 3600; val m = (t % 3600) / 60; val s = t % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun km(m: Double) = String.format(java.util.Locale.FRANCE, "%.2f", m / 1000)

fun pace(secPerKm: Double?): String {
    if (secPerKm == null || secPerKm.isNaN() || secPerKm > 3599) return "--:--"
    val t = secPerKm.toInt(); return "%d:%02d".format(t / 60, t % 60)
}

fun duration(seconds: Int): String {
    val m = seconds / 60; val s = seconds % 60
    return if (s == 0) "$m min" else "%d:%02d".format(m, s)
}

/**
 * The ring of the interval along the edge of the screen, with the small round knob at its end like on the phone (D50).
 * It leaves a gap at the top for the time, and hugs the edge: the middle stays for the figures.
 */
@Composable
fun EdgeRing(progress: Float, color: Color, track: Color, modifier: Modifier = Modifier, width: Dp = 8.dp, knob: Color = Color.White) {
    Canvas(modifier.fillMaxSize()) {
        val w = width.toPx()
        // room for the knob (and its black ring) so the screen's edge never cuts it
        val inset = w * 1.05f + 1.dp.toPx()
        val d = size.minDimension - inset * 2
        val tl = Offset((size.width - d) / 2, (size.height - d) / 2)
        // 44° left free at the top, under the time
        val gap = 44f
        val start = -90f + gap / 2
        val sweep = 360f - gap
        drawArc(track, start, sweep, false, tl, Size(d, d), style = Stroke(w, cap = StrokeCap.Round))
        val p = progress.coerceIn(0f, 1f)
        if (p > 0f) {
            drawArc(color, start, sweep * p, false, tl, Size(d, d), style = Stroke(w, cap = StrokeCap.Round))
            val a = Math.toRadians((start + sweep * p).toDouble())
            val c = Offset(size.width / 2 + (d / 2) * cos(a).toFloat(), size.height / 2 + (d / 2) * sin(a).toFloat())
            drawCircle(Color.Black, w * 1.05f, c)
            drawCircle(knob, w * 0.72f, c)
        }
    }
}

/** The big yellow action, like "Démarrer" on the phone. */
@Composable
fun GoPill(text: String, icon: ImageVector?, onClick: () -> Unit, modifier: Modifier = Modifier, container: Color = W.walk, content: Color = W.ink) {
    Row(
        modifier.heightIn(min = 52.dp).clip(RoundedCornerShape(26.dp)).background(container).clickable(onClick = onClick).padding(horizontal = 22.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(22.dp), tint = content)
        Text(text, color = content, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, maxLines = 1)
    }
}

/** A plain round button (controls). */
@Composable
fun RoundButton(icon: ImageVector, label: String, onClick: () -> Unit, size: Dp = 56.dp, container: Color = W.surf2, content: Color = W.on) {
    Box(Modifier.size(size).clip(CircleShape).background(container).clickable(onClickLabel = label, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, Modifier.size(size * 0.48f), tint = content)
    }
}

/** A phase badge: its icon on its color. */
@Composable
fun PhaseDot(kind: PhaseKind, size: Dp = 22.dp) {
    val l = phaseLook(kind)
    val filled = kind == PhaseKind.RUN || kind == PhaseKind.WALK
    Box(Modifier.size(size).clip(CircleShape).background(if (filled) l.main else l.container), contentAlignment = Alignment.Center) {
        Icon(l.icon, null, Modifier.size(size * 0.64f), tint = if (filled) l.on else l.main)
    }
}

@Composable
fun Title(text: String, size: Int = 18, color: Color = W.on) =
    Text(text, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = size.sp, color = color, maxLines = 2)

@Composable
fun Small(text: String, color: Color = W.onV) = Text(text, fontSize = 12.sp, color = color)

/** The space reserved for the time at the top (D50). */
val TopGap = 30.dp
val Gap = Modifier.height(6.dp)
