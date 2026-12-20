package com.falcon.tripingly.core.designsystem.component

import androidx.compose.runtime.Composable
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.Platform

@OptIn(ExperimentalNativeApi::class)
@Composable
internal actual fun isDebugBuild(): Boolean = Platform.isDebugBinary
