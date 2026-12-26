package com.pindover.core.designsystem.language

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import platform.Foundation.NSLocale
import platform.Foundation.preferredLanguages

/**
 * Compose's texts read `NSLocale.preferredLanguages`, which already follows the pick. A new value here recomposes
 * everything under it (a static local), so every text reads it again.
 */
@Composable
actual fun AppLanguageProvider(tag: String?, content: @Composable () -> Unit) {
    val language = remember(tag) { NSLocale.preferredLanguages.firstOrNull() as? String ?: "en" }
    CompositionLocalProvider(LocalLanguage provides language, content = content)
}

private val LocalLanguage = staticCompositionLocalOf { "" }
