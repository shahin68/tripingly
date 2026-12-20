package com.falcon.tripingly.core.designsystem.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The app's logo (the two pins, the front one with its eyes) in one colour, tinted by whoever draws it (sign-in,
 * Tripinly Pro). Made by docs/logo/build-logo.mjs from docs/logo/logo.svg, like every launcher and push icon: don't
 * edit by hand.
 */
val TripinlyLogo: ImageVector by lazy {
    ImageVector.Builder(name = "TripinlyLogo", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 50.251f, viewportHeight = 50.251f)
        .addGroup(translationX = -22.942f, translationY = -25.067f)
        .addPath(addPathNodes("M48.08,73.49c-0.33,0.57 -0.72,0.61 -1.17,0.12c-4.54,-9.08 -17.25,-16.76 -18.35,-27.38c-0.73,-6.97 3.1,-13.34 9.1,-16.15c-3.2,3.12 -5.22,7.46 -5.32,12.3c-0.23,11.21 11.44,20.95 15.78,30.97c-0.01,0.05 -0.02,0.09 -0.04,0.14z"), fill = SolidColor(Color.Black), fillAlpha = 0.44f)
        .addPath(addPathNodes("M50.35 25.07C40.58 24.88 32.53 32.61 32.34 42.38C32.1 54.15 44.98 64.3 48.71 74.86Q49.34 75.76 50 74.89C54.16 64.49 67.42 54.86 67.66 43.09C67.86 33.31 60.13 25.27 50.35 25.07ZM49.27 42.95C49.05 45.49 47.74 47.45 46.36 47.33C44.97 47.21 44.03 45.05 44.25 42.51C44.48 39.97 45.78 38.01 47.16 38.13C48.55 38.26 49.49 40.41 49.27 42.95ZM58.95 42.49C59.2 45.3 58.16 47.68 56.63 47.81C55.1 47.95 53.66 45.78 53.41 42.97C53.17 40.17 54.21 37.78 55.74 37.65C57.27 37.52 58.71 39.68 58.95 42.49Z"), fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd)
        .clearGroup()
        .build()
}

/**
 * The same two pins without the eye holes, in the logo's whole 100 box, for [LivingLogo], which draws the eyes itself.
 */
val TripinlyLogoPins: ImageVector by lazy {
    ImageVector.Builder(name = "TripinlyLogoPins", defaultWidth = 100.dp, defaultHeight = 100.dp, viewportWidth = 100f, viewportHeight = 100f)
        .addPath(addPathNodes("M48.08,73.49c-0.33,0.57 -0.72,0.61 -1.17,0.12c-4.54,-9.08 -17.25,-16.76 -18.35,-27.38c-0.73,-6.97 3.1,-13.34 9.1,-16.15c-3.2,3.12 -5.22,7.46 -5.32,12.3c-0.23,11.21 11.44,20.95 15.78,30.97c-0.01,0.05 -0.02,0.09 -0.04,0.14z"), fill = SolidColor(Color.Black), fillAlpha = 0.44f)
        .addPath(addPathNodes("M50.35 25.07C40.58 24.88 32.53 32.61 32.34 42.38C32.1 54.15 44.98 64.3 48.71 74.86Q49.34 75.76 50 74.89C54.16 64.49 67.42 54.86 67.66 43.09C67.86 33.31 60.13 25.27 50.35 25.07Z"), fill = SolidColor(Color.Black))
        .build()
}
