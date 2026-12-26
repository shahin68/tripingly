package com.pindover.feature.settings.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.pindover.core.designsystem.component.PindoverIcons
import com.pindover.core.designsystem.component.SheetHeader
import com.pindover.core.designsystem.component.verticalFadingEdge
import com.pindover.core.designsystem.theme.PindoverTheme
import com.pindover.core.designsystem.theme.spacing
import com.pindover.feature.settings.generated.resources.Res
import com.pindover.feature.settings.generated.resources.settings_language
import com.pindover.feature.settings.generated.resources.settings_language_system
import org.jetbrains.compose.resources.stringResource

/** The app's language: the phone's first, then the 24 official EU languages; a tap applies it at once. */
@Composable
internal fun LanguageSheet(chosen: String?, onChoose: (String?) -> Unit, onClose: () -> Unit) {
    val listState = rememberLazyListState()
    Column(Modifier.fillMaxWidth()) {
        SheetHeader(title = stringResource(Res.string.settings_language), onClose = onClose)
        LazyColumn(
            state = listState,
            modifier = Modifier.verticalFadingEdge(listState),
            contentPadding = PaddingValues(start = MaterialTheme.spacing.large, end = MaterialTheme.spacing.large, bottom = MaterialTheme.spacing.large),
        ) {
            item(key = "languages") {
                SettingsCard {
                    LanguageRow(stringResource(Res.string.settings_language_system), selected = chosen == null, onClick = { onChoose(null) })
                    AppLanguages.forEach { (tag, name) -> LanguageRow(name, selected = chosen == tag, onClick = { onChoose(tag) }) }
                }
            }
        }
    }
}

@Composable
private fun LanguageRow(name: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RowHeight)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.small),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (selected) Icon(PindoverIcons.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
    }
}

/** The name of [tag] in its own language, as the picker shows it; the phone's language without one. */
@Composable
internal fun languageName(tag: String?): String =
    AppLanguages.firstOrNull { it.first == tag }?.second ?: stringResource(Res.string.settings_language_system)

/**
 * The 24 official EU languages (Shahin, 2026-12-26), each named in its own language and listed in the EU's own
 * order (by that name, as on europa.eu). The same names in every language, so they're not string resources.
 */
private val AppLanguages = listOf(
    "bg" to "Български",
    "es" to "Español",
    "cs" to "Čeština",
    "da" to "Dansk",
    "de" to "Deutsch",
    "et" to "Eesti",
    "el" to "Ελληνικά",
    "en" to "English",
    "fr" to "Français",
    "ga" to "Gaeilge",
    "hr" to "Hrvatski",
    "it" to "Italiano",
    "lv" to "Latviešu",
    "lt" to "Lietuvių",
    "hu" to "Magyar",
    "mt" to "Malti",
    "nl" to "Nederlands",
    "pl" to "Polski",
    "pt" to "Português",
    "ro" to "Română",
    "sk" to "Slovenčina",
    "sl" to "Slovenščina",
    "fi" to "Suomi",
    "sv" to "Svenska",
)

private val RowHeight = 56.dp

@Preview
@Composable
private fun LanguageSheetPreview() {
    PindoverTheme { Column(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)) { LanguageSheet(chosen = "de", onChoose = {}, onClose = {}) } }
}

@Preview
@Composable
private fun LanguageSheetDarkPreview() {
    PindoverTheme(darkTheme = true) { Column(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)) { LanguageSheet(chosen = null, onChoose = {}, onClose = {}) } }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun LanguageSheetLandscapePreview() {
    PindoverTheme(darkTheme = true) { Column(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)) { LanguageSheet(chosen = "hu", onChoose = {}, onClose = {}) } }
}
