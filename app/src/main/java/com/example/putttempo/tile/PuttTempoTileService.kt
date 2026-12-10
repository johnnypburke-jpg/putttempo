package com.example.putttempo.tile

import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.material.ChipColors
import androidx.wear.protolayout.material.CompactChip
import androidx.wear.protolayout.material.Text
import androidx.wear.protolayout.material.Typography
import androidx.wear.protolayout.material.layouts.PrimaryLayout
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.example.putttempo.MainActivity
import com.example.putttempo.TempoPreferences
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

private const val RESOURCES_VERSION = "1"

class PuttTempoTileService : TileService() {

    override fun onTileRequest(
        requestParams: RequestBuilders.TileRequest
    ): ListenableFuture<TileBuilders.Tile> {
        val settings = TempoPreferences(this).load()
        val deviceParams = requestParams.deviceConfiguration

        val startAction = ActionBuilders.LaunchAction.Builder()
            .setAndroidActivity(
                ActionBuilders.AndroidActivity.Builder()
                    .setPackageName(packageName)
                    .setClassName(MainActivity::class.java.name)
                    .addKeyToExtraMapping(
                        MainActivity.EXTRA_AUTO_START,
                        ActionBuilders.AndroidBooleanExtra.Builder()
                            .setValue(true)
                            .build()
                    )
                    .build()
            )
            .build()

        val startClickable = ModifiersBuilders.Clickable.Builder()
            .setId("start_putt_tempo")
            .setOnClick(startAction)
            .build()

        val primaryLabel = Text.Builder(this, "PUTTTEMPO")
            .setTypography(Typography.TYPOGRAPHY_CAPTION1)
            .setColor(argb(0xFF38BDF8.toInt()))
            .build()

        val mainBpmText = Text.Builder(this, "${settings.bpm} BPM")
            .setTypography(Typography.TYPOGRAPHY_DISPLAY2)
            .setColor(argb(0xFFFFFFFF.toInt()))
            .build()

        val secondaryLabel = Text.Builder(this, "${settings.ratio}:1  •  ${settings.mode.name}")
            .setTypography(Typography.TYPOGRAPHY_CAPTION1)
            .setColor(argb(0xFF9CA3AF.toInt()))
            .build()

        val startChip = CompactChip.Builder(this, "START", startClickable, deviceParams)
            .setChipColors(
                ChipColors(
                    argb(0xFF16A34A.toInt()),
                    argb(0xFFFFFFFF.toInt())
                )
            )
            .build()

        val rootLayout = PrimaryLayout.Builder(deviceParams)
            .setResponsiveContentInsetEnabled(true)
            .setPrimaryLabelTextContent(primaryLabel)
            .setContent(mainBpmText)
            .setSecondaryLabelTextContent(secondaryLabel)
            .setPrimaryChipContent(startChip)
            .build()

        val tile = TileBuilders.Tile.Builder()
            .setResourcesVersion(RESOURCES_VERSION)
            .setTileTimeline(
                TimelineBuilders.Timeline.Builder()
                    .addTimelineEntry(
                        TimelineBuilders.TimelineEntry.Builder()
                            .setLayout(
                                LayoutElementBuilders.Layout.Builder()
                                    .setRoot(rootLayout)
                                    .build()
                            )
                            .build()
                    )
                    .build()
            )
            .build()

        return Futures.immediateFuture(tile)
    }

    override fun onTileResourcesRequest(
        requestParams: RequestBuilders.ResourcesRequest
    ): ListenableFuture<ResourceBuilders.Resources> {
        return Futures.immediateFuture(
            ResourceBuilders.Resources.Builder()
                .setVersion(RESOURCES_VERSION)
                .build()
        )
    }
}
