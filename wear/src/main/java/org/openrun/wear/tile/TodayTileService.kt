package org.openrun.wear.tile

import androidx.concurrent.futures.CallbackToFutureAdapter
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.sp
import androidx.wear.protolayout.DimensionBuilders.wrap
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.ListenableFuture
import org.openrun.core.Programs
import org.openrun.wear.MainActivity
import org.openrun.wear.R
import org.openrun.wear.wearApp

/**
 * The tile "Séance du jour" (D55): the session of the day and one button. A tap opens its preview on the watch, where
 * "C'est parti" starts it.
 */
class TodayTileService : TileService() {

    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> =
        CallbackToFutureAdapter.getFuture { done ->
            val tile = TileBuilders.Tile.Builder()
                .setResourcesVersion("1")
                .setFreshnessIntervalMillis(60 * 60 * 1000L)
                .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(layout()))
                .build()
            done.set(tile)
            "today tile"
        }

    override fun onTileResourcesRequest(requestParams: RequestBuilders.ResourcesRequest): ListenableFuture<ResourceBuilders.Resources> =
        CallbackToFutureAdapter.getFuture { done ->
            done.set(ResourceBuilders.Resources.Builder().setVersion("1").build())
            "today tile resources"
        }

    private fun text(s: String, size: Float, color: Int, bold: Boolean = false) =
        LayoutElementBuilders.Text.Builder().setText(s).setMaxLines(2)
            .setFontStyle(
                LayoutElementBuilders.FontStyle.Builder().setSize(sp(size)).setColor(argb(color))
                    .setWeight(if (bold) LayoutElementBuilders.FONT_WEIGHT_BOLD else LayoutElementBuilders.FONT_WEIGHT_NORMAL).build(),
            ).build()

    private fun layout(): LayoutElementBuilders.LayoutElement {
        val store = wearApp.store
        val active = store.state.value.settings.activeProgramId
        val i = active?.let { store.progress(it).currentIndex }
        val (title, sub) = if (active != null && i != null) {
            val program = Programs.byId(active)
            val (w, d) = program.locate(i)
            getString(R.string.week_day, w, d) to getString(R.string.about_minutes, program.sessions[i].totalSeconds / 60)
        } else getString(R.string.free_run) to getString(R.string.app_name)

        val open = ModifiersBuilders.Clickable.Builder().setId("today").setOnClick(
            ActionBuilders.LaunchAction.Builder().setAndroidActivity(
                ActionBuilders.AndroidActivity.Builder().setPackageName(packageName).setClassName(MainActivity::class.java.name)
                    .addKeyToExtraMapping("tile", ActionBuilders.stringExtra("today")).build(),
            ).build(),
        ).build()

        val button = LayoutElementBuilders.Box.Builder()
            .setWidth(wrap()).setHeight(dp(48f))
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setBackground(ModifiersBuilders.Background.Builder().setColor(argb(0xFFFFC93C.toInt())).setCorner(ModifiersBuilders.Corner.Builder().setRadius(dp(24f)).build()).build())
                    .setPadding(ModifiersBuilders.Padding.Builder().setStart(dp(22f)).setEnd(dp(22f)).build())
                    .setClickable(open).build(),
            )
            .addContent(text(getString(R.string.start), 16f, 0xFF0B2A25.toInt(), bold = true))
            .build()

        return LayoutElementBuilders.Column.Builder()
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .addContent(text(getString(R.string.today).uppercase(), 12f, 0xFFB2DFD8.toInt(), bold = true))
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(dp(4f)).build())
            .addContent(text(title, 20f, 0xFFF1F5F3.toInt(), bold = true))
            .addContent(text(sub, 13f, 0xFFA3B3AE.toInt()))
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(dp(12f)).build())
            .addContent(button)
            .build()
    }
}
