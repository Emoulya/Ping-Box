package com.pingbox.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.unit.dp

/**
 * Skala spasi berbasis kelipatan 4dp dan perhitungan radius bersarang.
 */
object PingBoxSpacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val xxl = 32.dp
    val xxxl = 48.dp

    val ScreenEdge = 16.dp
    val CardPadding = 16.dp
    val CompactCardPadding = 12.dp
    val GroupGap = 20.dp
    val RowGap = 8.dp

    val CardRadius = 16.dp
    val ControlRadius = 10.dp
    val ChipRadius = 8.dp
    val TagRadius = 6.dp
    val IconBoxRadius = 8.dp
}

object PingBoxMotion {
    val StandardEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    const val ShortDurationMs = 150
    const val MediumDurationMs = 240
}
