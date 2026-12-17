package com.falcon.tripingly.core.designsystem.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The app's logo (the two pins) in one colour, tinted by whoever draws it (sign-in, Pro). Made by
 * docs/logo/build-logo.mjs from docs/logo/logo.svg, like every launcher and push icon: don't edit by hand.
 */
val TripinlyLogo: ImageVector by lazy {
    ImageVector.Builder(name = "TripinlyLogo", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 68f, viewportHeight = 68f)
        .addGroup(translationX = -15.84f, translationY = -13.25f)
        .addPath(addPathNodes("M32.19 25.65C22.59 28.32 16.99 38.21 19.65 47.81C22.86 59.37 37.77 65.33 44.69 74.43Q46 75.46 46.6 73.9C47.83 62.54 57.55 49.75 54.35 38.19C51.68 28.59 41.79 22.99 32.19 25.65Z"), fill = SolidColor(Color.Black), fillAlpha = 0.55f)
        .addPath(addPathNodes("M65.25 20.66C54.55 18.31 44.01 25.05 41.66 35.75C38.83 48.64 50.26 62.1 52.3 74.51Q53.04 76.19 54.42 74.98C61.48 64.57 77.5 57.14 80.34 44.25C82.69 33.55 75.95 23.01 65.25 20.66Z"), fill = SolidColor(Color.Black))
        .clearGroup()
        .build()
}
