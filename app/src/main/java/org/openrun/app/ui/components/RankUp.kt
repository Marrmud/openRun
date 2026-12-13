package org.openrun.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutBack
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.openrun.app.R
import org.openrun.app.run.celebrationBuzz
import org.openrun.app.ui.theme.RunTheme
import org.openrun.core.Promotion
import kotlin.math.cos
import kotlin.math.sin

private const val AWAY = 0.4f

/**
 * A new rank (D59), over the whole screen: the badge left behind shrinks away, the new one lands with a burst and a
 * buzz. It leaves by itself after a few seconds, or with a tap.
 */
@Composable
fun RankUp(p: Promotion, vibrate: Boolean, onDone: () -> Unit) {
    val context = LocalContext.current
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(700)
        if (vibrate) launch { delay(550); celebrationBuzz(context) }
        t.animateTo(1f, tween(1600, easing = LinearEasing))
        delay(2_800)
        onDone()
    }
    BackHandler(onBack = onDone)
    val leaving = (t.value / AWAY).coerceIn(0f, 1f)
    val landing = EaseOutBack.transform(((t.value - 0.35f) / 0.4f).coerceIn(0f, 1f))
    val burst = ((t.value - 0.45f) / 0.55f).coerceIn(0f, 1f)
    val sun = RunTheme.colors.walk
    Box(
        Modifier.fillMaxSize().background(Color(0xF20B2A25)).clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDone).padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.height(260.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    if (burst > 0f) repeat(16) { i ->
                        val a = Math.toRadians(i * 22.5)
                        val from = 80.dp.toPx() + 40.dp.toPx() * burst
                        val to = from + 22.dp.toPx() * (1f - burst * 0.6f)
                        fun at(r: Float) = Offset(center.x + r * cos(a).toFloat(), center.y + r * sin(a).toFloat())
                        drawLine((if (i % 2 == 0) sun else Color.White).copy(alpha = 1f - burst), at(from), at(to), 6.dp.toPx(), StrokeCap.Round)
                    }
                }
                Box(Modifier.graphicsLayer { alpha = 1f - leaving; val k = 1f - 0.5f * leaving; scaleX = k; scaleY = k }) { RankBadge(p.from.tier, 120.dp) }
                if (landing > 0f) Box(Modifier.graphicsLayer { scaleX = landing; scaleY = landing }) { RankBadge(p.to.tier, 140.dp) }
            }
            Text(stringResource(R.string.new_rank).uppercase(), color = sun, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, style = MaterialTheme.typography.labelLarge)
            BrandTitle(rankName(if (t.value < AWAY) p.from else p.to), size = 34, color = Color.White)
            Text(stringResource(R.string.rank_from, rankName(p.from)), color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodyMedium)
        }
    }
}
