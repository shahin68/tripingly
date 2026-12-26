package com.pindover.core.designsystem.language

import androidx.compose.runtime.Composable

/**
 * Shows [content] in the language picked in Settings ([tag], or null for the phone's language), switched at once
 * without a restart. JetBrains' recipe until Compose has its own API for it (CMP-4197):
 * https://kotlinlang.org/docs/multiplatform/compose-resource-environment.html#locale. The store that keeps the
 * choice applies it to the rest of the app (`Locale.setDefault` on Android, `AppleLanguages` on iOS) before this runs.
 */
@Composable
expect fun AppLanguageProvider(tag: String?, content: @Composable () -> Unit)
