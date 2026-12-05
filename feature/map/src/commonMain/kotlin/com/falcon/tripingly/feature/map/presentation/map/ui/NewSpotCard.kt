package com.falcon.tripingly.feature.map.presentation.map.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import com.falcon.tripingly.feature.map.generated.resources.map_new_spot_description
import com.falcon.tripingly.feature.map.generated.resources.map_new_spot_public_line
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.falcon.tripingly.core.designsystem.component.AppTextField
import com.falcon.tripingly.core.designsystem.component.NoteCard
import com.falcon.tripingly.core.designsystem.component.PreviewPlaceKinds
import com.falcon.tripingly.core.designsystem.component.TextCount
import com.falcon.tripingly.core.designsystem.component.rememberHaptics
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.location.model.Coordinates
import com.falcon.tripingly.core.model.photo.PickedImage
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.ui.photos.rememberPhotoPicker
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_new_spot_add_photo
import com.falcon.tripingly.feature.map.generated.resources.map_new_spot_create
import com.falcon.tripingly.feature.map.generated.resources.map_new_spot_name
import com.falcon.tripingly.feature.map.generated.resources.map_new_spot_remove_photo
import com.falcon.tripingly.feature.map.presentation.component.SelectedPinSize
import com.falcon.tripingly.feature.map.presentation.map.NewSpotCardState
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * The card over a long-pressed point (Shahin, 2026-11-23, layout D): the photo, the spot's name and a round Create in
 * one row, then an optional description, one sideways row of every kind of place (Spot first, picked until another
 * is), a divider and the Public switch (2026-11-29: off by default; greyed with its note in the week after my first spot).
 * Create first checks for spots nearby (a small spinner meanwhile), then makes the place and adds it as a stop on the
 * open day; it stays dimmed until the spot has a name. People can't tie a spot to a brand: brand stores come only from
 * OpenStreetMap. Rows are counted from the pin for [PinCardScope.bloomRow]: Public is nearest.
 */
@Composable
internal fun PinCardScope.NewSpotCard(
    card: NewSpotCardState,
    onPickCategory: (PlaceCategory) -> Unit,
    onPhoto: (PickedImage?) -> Unit,
    onPublic: (Boolean) -> Unit,
    onCreate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    // The long press that dropped the pin is felt as its card opens.
    LaunchedEffect(card.location) { haptics.longPress() }
    val pickPhoto = rememberPhotoPicker(single = true) { images -> images.firstOrNull()?.let(onPhoto) }
    val canCreate = card.name.text.isNotBlank() && !card.isChecking
    val create = {
        if (canCreate) {
            haptics.success()
            onCreate()
        }
    }
    Column(
        modifier.widthIn(max = MapCardMaxWidth).padding(top = MaterialTheme.spacing.small),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    ) {
        Row(
            Modifier.padding(horizontal = MaterialTheme.spacing.small).bloomRow(fromPin = 3),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SpotPhotoButton(card.photo, onAdd = pickPhoto, onRemove = { onPhoto(null) })
            AppTextField(
                state = card.name,
                placeholder = stringResource(Res.string.map_new_spot_name),
                modifier = Modifier.weight(1f),
                onImeAction = create,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                inputTransformation = InputTransformation.maxLength(MAX_SPOT_NAME_LENGTH),
            )
            FilledIconButton(
                onClick = create,
                enabled = canCreate,
                shape = CircleShape,
                modifier = Modifier.size(RoundButtonSize),
            ) {
                if (card.isChecking) {
                    CircularProgressIndicator(Modifier.size(ChipIconSize), strokeWidth = 2.dp, color = LocalContentColor.current)
                } else {
                    Icon(Icons.Default.Check, contentDescription = stringResource(Res.string.map_new_spot_create))
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.spacing.small).bloomRow(fromPin = 2)) {
            AppTextField(
                state = card.description,
                placeholder = stringResource(Res.string.map_new_spot_description),
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 3),
                inputTransformation = InputTransformation.maxLength(card.descriptionMaxChars),
            )
            TextCount(card.description.text.length, card.descriptionMaxChars, Modifier.align(Alignment.End))
        }
        CategoryRow(
            categories = card.categories,
            selected = card.category,
            onPick = { category ->
                haptics.tick()
                onPickCategory(category)
            },
            modifier = Modifier.bloomRow(fromPin = 1),
        )
        val shareWaitNote = card.shareWaitNote?.asString()
        // The divider and Public as one block: the row's ripple runs up to the divider (Shahin, 2026-11-30).
        Column(Modifier.bloomRow(fromPin = 0)) {
            HorizontalDivider(Modifier.padding(horizontal = MaterialTheme.spacing.small), color = MaterialTheme.colorScheme.outlineVariant)
            PublicRow(
                isPublic = card.isPublic,
                line = stringResource(Res.string.map_new_spot_public_line),
                enabled = shareWaitNote == null,
                onPublic = { on ->
                    haptics.toggle(on)
                    onPublic(on)
                },
                // The gap under the divider is inside the row; as the card's last row it runs to the bottom edge, so
                // its ripple fills the card's bottom corners.
                contentPadding = PaddingValues(
                    start = MaterialTheme.spacing.medium,
                    end = MaterialTheme.spacing.medium,
                    top = MaterialTheme.spacing.small + MaterialTheme.spacing.extraSmall,
                    bottom = MaterialTheme.spacing.extraSmall + if (shareWaitNote == null) MaterialTheme.spacing.small else 0.dp,
                ),
            )
        }
        if (shareWaitNote != null) {
            NoteCard(
                icon = Icons.Outlined.HourglassEmpty,
                text = shareWaitNote,
                modifier = Modifier
                    .padding(start = MaterialTheme.spacing.small, end = MaterialTheme.spacing.small, bottom = MaterialTheme.spacing.small)
                    .bloomRow(fromPin = 0),
            )
        }
    }
}

/**
 * The photo before the name, as high as the field: the photos sheet's add-photo icon to pick one (only picking, no
 * camera), or the picked photo, which a tap takes off again. One glides into the other.
 */
@Composable
private fun SpotPhotoButton(photo: PickedImage?, onAdd: () -> Unit, onRemove: () -> Unit) {
    AnimatedContent(
        targetState = photo,
        transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.8f)) togetherWith (fadeOut() + scaleOut(targetScale = 0.8f)) },
        contentAlignment = Alignment.Center,
    ) { shown ->
        if (shown == null) {
            Surface(onClick = onAdd, shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.size(RoundButtonSize)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = stringResource(Res.string.map_new_spot_add_photo))
                }
            }
        } else {
            // Read once from the phone; Coil scales it down to the button.
            val bytes by produceState<ByteArray?>(null, shown) { value = shown.bytes() }
            Box(
                Modifier
                    .size(RoundButtonSize)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(model = bytes, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                Box(Modifier.size(RemoveBadgeSize).clip(CircleShape).background(PhotoScrim), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(Res.string.map_new_spot_remove_photo),
                        tint = Color.White,
                        modifier = Modifier.size(ChipIconSize),
                    )
                }
            }
        }
    }
}

/** The server's limit for a stop's name. */
private const val MAX_SPOT_NAME_LENGTH = 120
/** The photo and Create buttons, as high as the name field. */
private val RoundButtonSize = 56.dp
private val RemoveBadgeSize = 28.dp
private val ChipIconSize = 18.dp
private val PhotoScrim = Color.Black.copy(alpha = 0.45f)

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun NewSpotCardPreview() {
    TripinglyTheme { NewSpotCardPreviewContent() }
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun NewSpotCardDarkPreview() {
    TripinglyTheme(darkTheme = true) { NewSpotCardPreviewContent() }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun NewSpotCardLandscapePreview() {
    TripinglyTheme(darkTheme = true) { NewSpotCardPreviewContent() }
}

@Composable
private fun NewSpotCardPreviewContent() {
    val card = NewSpotCardState(
        Coordinates(48.1915, 16.3809),
        rememberTextFieldState("KFC"),
        PreviewPlaceKinds.forSpots.map { it.category }.toImmutableList(),
        PlaceCategory("fast_food"),
        photo = null,
        description = rememberTextFieldState("Best fries near the station"),
        isPublic = true,
    )
    PinCard(card = card, key = { it.location }, pinClearance = SelectedPinSize / 2) { shown ->
        NewSpotCard(shown, onPickCategory = {}, onPhoto = {}, onPublic = {}, onCreate = {})
    }
}
