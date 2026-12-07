package com.falcon.tripingly.core.designsystem.component

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable

// Where the bars are, shown or not: the photo viewer hides them, and nothing behind it moves (Shahin, 2026-12-07).

@OptIn(ExperimentalLayoutApi::class)
actual val WindowInsets.Companion.bottomSystemBar: WindowInsets
    @Composable get() = navigationBarsIgnoringVisibility.only(WindowInsetsSides.Bottom)

@OptIn(ExperimentalLayoutApi::class)
actual val WindowInsets.Companion.safeSides: WindowInsets
    @Composable get() = systemBarsIgnoringVisibility.union(displayCutout).only(WindowInsetsSides.Horizontal)

@OptIn(ExperimentalLayoutApi::class)
actual val WindowInsets.Companion.topSystemBar: WindowInsets
    @Composable get() = statusBarsIgnoringVisibility.only(WindowInsetsSides.Top)
