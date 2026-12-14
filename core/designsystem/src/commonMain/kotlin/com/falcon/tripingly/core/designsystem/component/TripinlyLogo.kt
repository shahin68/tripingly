package com.falcon.tripingly.core.designsystem.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The app's logo mark in one colour, tinted by whoever draws it (sign-in, Tripinly Pro). Made by
 * docs/logo/build-logo.mjs from docs/logo/logo.svg, like every launcher and push icon: don't edit by hand.
 */
val TripinlyLogo: ImageVector by lazy {
    ImageVector.Builder(name = "TripinlyLogo", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 76f, viewportHeight = 76f)
        .addGroup(translationX = -12f, translationY = -12f)
        .addPath(addPathNodes("M15 72a9 9 0 1 0 18 0a9 9 0 1 0 -18 0z"), fill = SolidColor(Color.Black))
        .addPath(addPathNodes("M24 72C46 72 44 64 64 64"), stroke = SolidColor(Color.Black), strokeLineWidth = 8.5f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
        .addPath(addPathNodes("M68 66L82.22 44.32A17 17 0 1 0 53.78 44.32Z M68 41a6 6 0 1 0 0 -12a6 6 0 1 0 0 12z"), fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd)
        .clearGroup()
        .build()
}
