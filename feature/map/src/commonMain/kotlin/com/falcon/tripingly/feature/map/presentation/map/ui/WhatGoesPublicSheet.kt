package com.falcon.tripingly.feature.map.presentation.map.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.component.MessageBannerHost
import com.falcon.tripingly.core.designsystem.component.PrimaryButton
import com.falcon.tripingly.core.designsystem.component.SecondaryButton
import com.falcon.tripingly.core.designsystem.component.SheetHeader
import com.falcon.tripingly.core.designsystem.component.icon
import com.falcon.tripingly.core.designsystem.component.label
import com.falcon.tripingly.core.designsystem.component.rememberHaptics
import com.falcon.tripingly.core.designsystem.component.verticalFadingEdge
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_public_description
import com.falcon.tripingly.feature.map.generated.resources.map_public_description_none
import com.falcon.tripingly.feature.map.generated.resources.map_public_line
import com.falcon.tripingly.feature.map.generated.resources.map_public_not_now
import com.falcon.tripingly.feature.map.generated.resources.map_public_photos
import com.falcon.tripingly.feature.map.generated.resources.map_public_photos_none
import com.falcon.tripingly.feature.map.generated.resources.map_public_photos_some
import com.falcon.tripingly.feature.map.generated.resources.map_public_photos_these
import com.falcon.tripingly.feature.map.generated.resources.map_public_place
import com.falcon.tripingly.feature.map.generated.resources.map_public_put_on_map
import com.falcon.tripingly.feature.map.generated.resources.map_public_title
import com.falcon.tripingly.feature.map.generated.resources.map_public_trip_private
import com.falcon.tripingly.feature.map.generated.resources.map_public_your_name
import com.falcon.tripingly.feature.map.generated.resources.map_spot_by
import com.falcon.tripingly.feature.map.presentation.map.MapAction
import com.falcon.tripingly.feature.map.presentation.map.MapSheet
import org.jetbrains.compose.resources.stringResource

/**
 * A new spot going on the map from a private trip: everything about the spot goes public (its name, place and kind,
 * photos now and later, description and my name), only the trip stays private. Not now keeps the spot private; Put on
 * the map makes it public. From Edit spot (its Public switched on), Not now goes back to it with Public off.
 */
@Composable
internal fun WhatGoesPublicSheet(sheet: MapSheet.WhatGoesPublic, onAction: (MapAction) -> Unit, onClose: () -> Unit) {
    val haptics = rememberHaptics()
    Box {
        Column(Modifier.padding(bottom = MaterialTheme.spacing.large)) {
            SheetHeader(title = stringResource(Res.string.map_public_title), subtitle = stringResource(Res.string.map_public_line), onClose = onClose)
            val scroll = rememberScrollState()
            Column(
                Modifier.weight(1f, fill = false).verticalFadingEdge(scroll).verticalScroll(scroll).padding(horizontal = MaterialTheme.spacing.large),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
            ) {
                PublicFact(sheet.category.icon(), stringResource(Res.string.map_public_place), "${sheet.name} · ${sheet.category.label()}")
                PublicFact(
                    Icons.Outlined.PhotoLibrary,
                    stringResource(Res.string.map_public_photos),
                    stringResource(
                        when {
                            !sheet.hasPhotos -> Res.string.map_public_photos_none
                            sheet.isEdit -> Res.string.map_public_photos_these
                            else -> Res.string.map_public_photos_some
                        },
                    ),
                )
                PublicFact(Icons.AutoMirrored.Outlined.Notes, stringResource(Res.string.map_public_description), sheet.description ?: stringResource(Res.string.map_public_description_none))
                sheet.username?.let { PublicFact(Icons.Outlined.AlternateEmail, stringResource(Res.string.map_public_your_name), stringResource(Res.string.map_spot_by, it)) }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
                    Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(FactIconSize))
                    Text(stringResource(Res.string.map_public_trip_private), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.spacing.large).padding(top = MaterialTheme.spacing.large),
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
            ) {
                SecondaryButton(stringResource(Res.string.map_public_not_now), onClick = { onAction(sheet.answer(putOnMap = false)) }, modifier = Modifier.weight(1f))
                PrimaryButton(
                    stringResource(Res.string.map_public_put_on_map),
                    onClick = {
                        haptics.success()
                        onAction(sheet.answer(putOnMap = true))
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        MessageBannerHost(Modifier.align(Alignment.TopCenter))
    }
}

/** One thing that goes public: its icon, what it is and what of it shows. */
@Composable
private fun PublicFact(icon: ImageVector, title: String, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp).size(FactIconSize))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private val FactIconSize = 20.dp

private val previewSheet = MapSheet.WhatGoesPublic(
    name = "Sunset bench",
    category = PlaceCategory("viewpoint"),
    hasPhotos = false,
    description = "The bench above the vineyards, best an hour before sunset.",
    username = "shahin",
)

@Composable
private fun WhatGoesPublicSheetPreviewContent(sheet: MapSheet.WhatGoesPublic = previewSheet) {
    Column(Modifier.background(MaterialTheme.colorScheme.surface)) { WhatGoesPublicSheet(sheet, onAction = {}, onClose = {}) }
}

@Preview
@Composable
private fun WhatGoesPublicSheetPreview() {
    TripinglyTheme { WhatGoesPublicSheetPreviewContent() }
}

@Preview
@Composable
private fun WhatGoesPublicSheetDarkPreview() {
    TripinglyTheme(darkTheme = true) { WhatGoesPublicSheetPreviewContent(previewSheet.copy(description = null)) }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun WhatGoesPublicSheetLandscapePreview() {
    TripinglyTheme { WhatGoesPublicSheetPreviewContent() }
}

/** Put on the map or Not now, for a new spot or from Edit spot. */
private fun MapSheet.WhatGoesPublic.answer(putOnMap: Boolean): MapAction =
    if (isEdit) MapAction.Spot.AnswerWhatGoesPublic(putOnMap) else MapAction.NewSpot.AnswerWhatGoesPublic(putOnMap)
