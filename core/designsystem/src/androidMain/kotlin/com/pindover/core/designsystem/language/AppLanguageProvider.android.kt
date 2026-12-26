package com.pindover.core.designsystem.language

import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

/** Compose's texts read `LocalConfiguration`, Android's own resources `LocalContext`: both get the picked language. */
@Composable
actual fun AppLanguageProvider(tag: String?, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val localizedConfiguration = remember(configuration, tag) {
        Configuration(configuration).apply { tag?.let { setLocale(Locale.forLanguageTag(it)) } }
    }
    val localizedContext = remember(context, localizedConfiguration) {
        object : ContextWrapper(context) {
            private val localizedResources = context.createConfigurationContext(localizedConfiguration).resources

            override fun getResources(): Resources = localizedResources
        }
    }
    CompositionLocalProvider(
        LocalConfiguration provides localizedConfiguration,
        LocalContext provides localizedContext,
        content = content,
    )
}
