package com.falcon.tripingly.feature.map.presentation.map.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.em
import com.falcon.tripingly.core.designsystem.component.label
import com.falcon.tripingly.core.designsystem.component.icon
import com.falcon.tripingly.core.model.place.PlaceCategory
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Luggage
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PublicOff
import androidx.compose.material3.CircularProgressIndicator
import com.falcon.tripingly.core.designsystem.component.PillChip
import com.falcon.tripingly.core.model.place.MySpot
import com.falcon.tripingly.core.model.place.OffReason
import com.falcon.tripingly.core.model.place.SpotState
import androidx.compose.material.icons.outlined.VisibilityOff
import com.falcon.tripingly.core.designsystem.component.LocalReportReasons
import com.falcon.tripingly.core.model.place.AppealStatus
import com.falcon.tripingly.feature.map.generated.resources.map_delete_spot
import com.falcon.tripingly.feature.map.generated.resources.map_spot_hidden
import com.falcon.tripingly.feature.map.generated.resources.map_spot_hidden_for
import com.falcon.tripingly.feature.map.generated.resources.map_spot_appeal
import com.falcon.tripingly.feature.map.generated.resources.map_spot_appealed
import com.falcon.tripingly.feature.map.generated.resources.map_edit_spot
import com.falcon.tripingly.feature.map.generated.resources.map_spot_off_lost_flames
import com.falcon.tripingly.feature.map.generated.resources.map_spot_off_trial_ended
import com.falcon.tripingly.feature.map.generated.resources.map_spot_retry
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.component.AvatarCircle
import com.falcon.tripingly.core.designsystem.component.AvatarSize
import com.falcon.tripingly.core.designsystem.component.CreditLine
import com.falcon.tripingly.core.designsystem.component.JoinedButtonSlot
import com.falcon.tripingly.core.designsystem.component.JoinedButtons
import com.falcon.tripingly.core.designsystem.component.SheetHeader
import com.falcon.tripingly.core.designsystem.component.bottomSystemBar
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.trip.UserSummary
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_details_comments
import com.falcon.tripingly.feature.map.generated.resources.map_place_opening_hours
import com.falcon.tripingly.feature.map.generated.resources.map_stop_report
import com.falcon.tripingly.feature.map.generated.resources.map_in_trips
import com.falcon.tripingly.feature.map.generated.resources.map_report_spot
import com.falcon.tripingly.feature.map.generated.resources.map_spot_new_line
import com.falcon.tripingly.feature.map.generated.resources.map_spot_on_map_line
import com.falcon.tripingly.core.model.place.PlaceDetails
import org.jetbrains.compose.resources.pluralStringResource
import com.falcon.tripingly.feature.map.presentation.map.AddedBy
import com.falcon.tripingly.feature.map.presentation.map.MapAction
import com.falcon.tripingly.feature.map.presentation.map.PinAdd
import com.falcon.tripingly.feature.map.presentation.map.PinRoutesState
import com.falcon.tripingly.feature.map.presentation.map.PlaceCardState
import com.falcon.tripingly.feature.map.presentation.map.StopCardState
import com.falcon.tripingly.feature.map.presentation.map.preview.previewCafe
import com.falcon.tripingly.feature.map.presentation.map.preview.previewPlaceDetails
import com.falcon.tripingly.feature.map.presentation.map.preview.previewPlaceImages
import com.falcon.tripingly.feature.map.presentation.map.preview.previewStop
import org.jetbrains.compose.resources.stringResource

/*
 * The details sheet a pin card's ⓘ opens, half high (design: the "Final" board of the pin card canvas, Shahin,
 * 2026-11-12): the name and type with Delete or + joined with ✕, the card's buttons, the first photos (one tapped opens
 * full screen, "+N" or the photos button switches the sheet to the photos), then the facts, the comments and the credit.
 */

/** A stop's details. [photoStrip]: its first photos. */
@Composable
internal fun StopDetailsContent(card: StopCardState, onAction: (MapAction) -> Unit, onClose: () -> Unit, photoStrip: @Composable () -> Unit) {
    val stop = card.stop
    val showPhotos = { onAction(MapAction.StopCard.OpenPhotos) }
    PinDetails(
        title = stop.title.asString(),
        subtitle = stopSubtitle(card, MaterialTheme.colorScheme.onSurface, withIcon = true),
        category = card.category,
        action = pinAction(
            onDelete = { onAction(MapAction.Plan.RemoveStop(stop.id)) }.takeIf { stop.canDelete },
            onAdd = { onAction(MapAction.StopCard.Add) }.takeIf { card.add != null },
            addLabel = card.add?.label().orEmpty(),
        ),
        onClose = onClose,
        buttons = {
            // A visitor's map has no routes or Around from a stop (Shahin, 2026-11-22); when a join is accepted they
            // fade in and the row glides to fit.
            AnimatedContent(targetState = card.canRoute, transitionSpec = { fadeIn() togetherWith fadeOut() using SizeTransform() }, label = "stop details route buttons") { canRoute ->
                val group = stopButtons(
                    stop,
                    card.news,
                    { onAction(MapAction.StopCard.ToggleHot(stop.id)) },
                    { onAction(MapAction.StopCard.HotSeen(stop.id)) },
                    { onAction(MapAction.StopCard.OpenComments) },
                    showPhotos,
                ) +
                    if (canRoute) routeButtons(card.routes, { onAction(MapAction.PinRoute.GoHere) }, { onAction(MapAction.PinRoute.Route) }, { onAction(MapAction.Around.Open) }) else emptyList()
                JoinedButtons(group, Modifier.horizontalScroll(rememberScrollState()))
            }
        },
        photoStrip = photoStrip,
    ) {
        val openProfile = { username: String -> onAction(MapAction.Sheet.OpenProfile(username)) }
        SpotIntro(card.place)
        card.place?.let { place -> OffTheMapFact(place.mySpot, card.isRetryingSpot) { onAction(MapAction.Spot.Retry(place.id)) } }
        card.place?.let { place -> HiddenSpotFact(place.mySpot) { onAction(MapAction.Spot.Appeal(place.id, place.name, place.mySpot?.hiddenReason)) } }
        // A new spot already says so in its own line.
        if (stop.spotOnMap && card.place?.pin?.isNew != true) Fact(Icons.Outlined.Public, stringResource(Res.string.map_spot_on_map_line))
        card.addedBy?.let { AddedByFact(it, it.text(), openProfile) }
        PlaceFacts(addedBy = null, card.place?.openingHours, card.place?.website, openProfile)
        card.spotBy?.let { AddedByFact(it, it.spotText(), openProfile) }
        SpotTripsFact(card.place, onAction)
        Fact(
            icon = Icons.AutoMirrored.Outlined.Comment,
            text = stringResource(Res.string.map_details_comments, stop.commentCount),
            onClick = { onAction(MapAction.StopCard.OpenComments) },
        )
        if (card.canReport) {
            Fact(icon = Icons.Outlined.Flag, text = stringResource(Res.string.map_stop_report), onClick = { onAction(MapAction.StopCard.Report) }, color = MaterialTheme.colorScheme.error)
        }
        ReportSpotFact(card.place, onAction)
        card.place?.let { place -> EditSpotFact(place.mySpot) { onAction(MapAction.Spot.Edit(place.id)) } }
        card.place?.let { place -> DeleteSpotFact(place.mySpot) { onAction(MapAction.Spot.Delete(place.id, place.name)) } }
        StopCredit(card, photoBy = card.images.firstOrNull()?.uploader?.username, modifier = Modifier.padding(top = MaterialTheme.spacing.medium))
    }
}

/** A place's details. [photoStrip]: its first photos (an address from search has none). [canRoute]: Route from shows. */
@Composable
internal fun PlaceDetailsContent(card: PlaceCardState, onAction: (MapAction) -> Unit, onClose: () -> Unit, canRoute: Boolean = true, photoStrip: @Composable () -> Unit) {
    PinDetails(
        title = card.place.name,
        subtitle = card.address?.let(::AnnotatedString) ?: buildAnnotatedString {
            appendCategoryIcon()
            append(card.place.category.label())
        },
        category = card.place.category.takeIf { card.address == null },
        action = pinAction(
            onDelete = null,
            onAdd = { onAction(MapAction.PlaceCard.Add) }.takeIf { card.add != null },
            addLabel = card.add?.label().orEmpty(),
        ),
        onClose = onClose,
        buttons = {
            JoinedButtons(
                placeButtons(
                    hasPhotos = card.address == null,
                    onOpenPhotos = { onAction(MapAction.PlaceCard.OpenPhotos) },
                    routes = card.routes,
                    onGoHere = { onAction(MapAction.PinRoute.GoHere) },
                    onRoute = { onAction(MapAction.PinRoute.Route) }.takeIf { canRoute },
                    onAround = { onAction(MapAction.Around.Open) },
                ),
                Modifier.horizontalScroll(rememberScrollState()),
            )
        },
        photoStrip = photoStrip,
    ) {
        SpotIntro(card.details)
        card.details?.let { place -> OffTheMapFact(place.mySpot, card.isRetryingSpot) { onAction(MapAction.Spot.Retry(place.id)) } }
        card.details?.let { place -> HiddenSpotFact(place.mySpot) { onAction(MapAction.Spot.Appeal(place.id, place.name, place.mySpot?.hiddenReason)) } }
        PlaceFacts(card.addedBy, card.details?.openingHours, card.details?.website) { onAction(MapAction.Sheet.OpenProfile(it)) }
        SpotTripsFact(card.details, onAction)
        ReportSpotFact(card.details, onAction)
        card.details?.let { place -> EditSpotFact(place.mySpot) { onAction(MapAction.Spot.Edit(place.id)) } }
        card.details?.let { place -> DeleteSpotFact(place.mySpot) { onAction(MapAction.Spot.Delete(place.id, place.name)) } }
        CreditLine(
            osm = card.address != null || card.details?.isFromOsm == true,
            credit = null,
            cropped = false,
            modifier = Modifier.padding(top = MaterialTheme.spacing.medium),
        )
    }
}

@Composable
private fun PinDetails(
    title: String,
    subtitle: AnnotatedString,
    category: PlaceCategory?,
    action: JoinedButtonSlot?,
    onClose: () -> Unit,
    buttons: @Composable () -> Unit,
    photoStrip: @Composable () -> Unit,
    facts: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.bottomSystemBar)) {
        SheetHeader(title = title, subtitle = subtitle, onClose = onClose, subtitleInlineContent = categoryIconContent(category), joinedActions = listOfNotNull(action))
        Column(
            modifier = Modifier.padding(horizontal = MaterialTheme.spacing.large).padding(bottom = MaterialTheme.spacing.large),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
        ) {
            buttons()
            photoStrip()
            Column { facts() }
        }
    }
}

/**
 * What a place's details say: who made the spot (in the same words as on a stop at it; [onOpenProfile] opens theirs),
 * its opening hours and its website (opens it). Also under the spot map's buttons, which has no details sheet.
 */
@Composable
internal fun PlaceFacts(addedBy: AddedBy?, openingHours: String?, website: String?, onOpenProfile: (username: String) -> Unit) {
    val uriHandler = LocalUriHandler.current
    addedBy?.let { AddedByFact(it, it.spotText(), onOpenProfile) }
    openingHours?.let { Fact(Icons.Outlined.Schedule, "${stringResource(Res.string.map_place_opening_hours)}: $it") }
    website?.let { site ->
        Fact(Icons.Outlined.Language, site, onClick = {
            val url = if ("://" in site) site else "https://$site"
            // OpenStreetMap's value may not be a link a browser takes.
            runCatching { uriHandler.openUri(url) }
        })
    }
}

/** A custom spot's own lines: "New spot. Flames keep it on the map." while it is new on the map, and its description. */
@Composable
private fun SpotIntro(place: PlaceDetails?) {
    if (place?.pin?.isNew == true) Fact(Icons.Outlined.LocalFireDepartment, stringResource(Res.string.map_spot_new_line))
    place?.description?.let { Fact(Icons.AutoMirrored.Outlined.Notes, it) }
}

/** "In N trips": a place's public trips, in a sheet of their own (none: no line). */
@Composable
private fun SpotTripsFact(place: PlaceDetails?, onAction: (MapAction) -> Unit) {
    val count = place?.tripCount?.takeIf { it > 0 } ?: return
    Fact(Icons.Outlined.Luggage, pluralStringResource(Res.plurals.map_in_trips, count, count), onClick = { onAction(MapAction.PlaceCard.OpenTrips(place.id, count)) })
}

/** "Report spot": someone else's custom spot (not an OpenStreetMap place, not mine). */
@Composable
private fun ReportSpotFact(place: PlaceDetails?, onAction: (MapAction) -> Unit) {
    if (place == null || place.isFromOsm || place.mySpot != null) return
    ReportSpotFact { onAction(MapAction.PlaceCard.Report(place.id)) }
}

/** "Report spot", in the error colour. */
@Composable
internal fun ReportSpotFact(onReport: () -> Unit) {
    Fact(Icons.Outlined.Flag, stringResource(Res.string.map_report_spot), onClick = onReport, color = MaterialTheme.colorScheme.error)
}

/**
 * My spot off the map (only I see it): why ("It didn't get enough flames", "It no longer has enough flames"), with Retry
 * while it has one; a spinner takes its place while the server answers.
 */
@Composable
internal fun OffTheMapFact(mySpot: MySpot?, isRetrying: Boolean, onRetry: () -> Unit) {
    val off = mySpot?.takeIf { it.state == SpotState.OFF } ?: return
    val line = if (off.offReason == OffReason.LOST_FLAMES) Res.string.map_spot_off_lost_flames else Res.string.map_spot_off_trial_ended
    Fact(
        icon = Icons.Outlined.PublicOff,
        text = stringResource(line),
        end = if (off.canRetry) {
            {
                PillChip(
                    label = stringResource(Res.string.map_spot_retry),
                    onClick = { onRetry() },
                    enabled = !isRetrying,
                    leading = if (isRetrying) {
                        { CircularProgressIndicator(Modifier.padding(start = MaterialTheme.spacing.small).size(16.dp), strokeWidth = 2.dp) }
                    } else {
                        null
                    },
                )
            }
        } else {
            null
        },
    )
}

/**
 * My spot hidden after reports (only I see it): why ("Hidden after reports for “Offensive name or photo”."), with Appeal
 * while it has none, a greyed Appealed once sent (from any device); none after the answer kept it hidden.
 */
@Composable
internal fun HiddenSpotFact(mySpot: MySpot?, onAppeal: () -> Unit) {
    val hidden = mySpot?.takeIf { it.state == SpotState.HIDDEN } ?: return
    val reason = LocalReportReasons.current.firstOrNull { it.key == hidden.hiddenReason }?.label
    Fact(
        icon = Icons.Outlined.VisibilityOff,
        text = reason?.let { stringResource(Res.string.map_spot_hidden_for, it) } ?: stringResource(Res.string.map_spot_hidden),
        end = when (hidden.appeal) {
            null -> {
                {
                    PillChip(
                        label = stringResource(Res.string.map_spot_appeal),
                        onClick = { onAppeal() },
                    )
                }
            }
            AppealStatus.OPEN -> {
                { PillChip(label = stringResource(Res.string.map_spot_appealed), onClick = {}, enabled = false) }
            }
            else -> null
        },
    )
}

/** "Edit spot": my own custom spot ([mySpot] only for its maker), where others see Report spot; none while it is hidden. */
@Composable
internal fun EditSpotFact(mySpot: MySpot?, onEdit: () -> Unit) {
    if (mySpot == null || mySpot.state == SpotState.HIDDEN) return
    Fact(Icons.Outlined.Edit, stringResource(Res.string.map_edit_spot), onClick = onEdit)
}

/** "Delete spot", in red under Edit spot: my own spot in any state, hidden too; it asks first (Shahin, 2026-11-30). */
@Composable
internal fun DeleteSpotFact(mySpot: MySpot?, onDelete: () -> Unit) {
    if (mySpot == null) return
    Fact(Icons.Outlined.Delete, stringResource(Res.string.map_delete_spot), onClick = onDelete, color = MaterialTheme.colorScheme.error)
}

/** Who added a stop or made a spot (Shahin's D1, 2026-11-13): their face first; a tap opens their profile, not for me. */
@Composable
private fun AddedByFact(addedBy: AddedBy, text: String, onOpenProfile: (username: String) -> Unit) {
    val user = addedBy.user
    Fact(Icons.Outlined.Person, text, avatar = user, onClick = user?.takeUnless { addedBy.isMe }?.let { { onOpenProfile(it.username) } })
}

/**
 * One line of the details with a line above it, led by [icon] or a person's face ([avatar]); a tappable one ends with ›,
 * another may end with a button of its own ([end]).
 */
@Composable
private fun Fact(
    icon: ImageVector,
    text: String,
    onClick: (() -> Unit)? = null,
    color: Color = MaterialTheme.colorScheme.onSurface,
    avatar: UserSummary? = null,
    end: (@Composable () -> Unit)? = null,
) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = FactHeight)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = MaterialTheme.spacing.small),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (avatar != null) {
            AvatarCircle(avatar, size = AvatarSize.Small)
        } else {
            Icon(icon, contentDescription = null, tint = if (color == MaterialTheme.colorScheme.onSurface) MaterialTheme.colorScheme.onSurfaceVariant else color, modifier = Modifier.size(20.dp))
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, color = color, modifier = Modifier.weight(1f))
        if (onClick != null) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        end?.invoke()
    }
}

private val FactHeight = 48.dp

@Composable
private fun PinDetailsPreviewContent() {
    Column(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)) {
        StopDetailsContent(
            card = StopCardState(previewStop.copy(canDelete = false), images = previewPlaceImages, place = previewPlaceDetails, canEdit = false, canReport = true, add = PinAdd.ToMyTrip, addedBy = AddedBy(UserSummary("u-2", "anna", "Anna"), isMe = false)),
            onAction = {},
            onClose = {},
            photoStrip = { Text("Photos") },
        )
        PlaceDetailsContent(
            card = PlaceCardState(previewCafe, previewPlaceDetails.copy(isFromOsm = true), address = null, add = PinAdd.ToDay(2), routes = PinRoutesState(isRouteOn = true), addedBy = AddedBy(null, isMe = true)),
            onAction = {},
            onClose = {},
            photoStrip = {},
        )
    }
}

@Preview(heightDp = 1000)
@Composable
private fun PinDetailsPreview() {
    TripinglyTheme { PinDetailsPreviewContent() }
}

@Preview(heightDp = 1000)
@Composable
private fun PinDetailsDarkPreview() {
    TripinglyTheme(darkTheme = true) { PinDetailsPreviewContent() }
}

private const val CATEGORY_ICON = "categoryIcon"

/**
 * The place type's small icon before its name in a subtitle; [categoryIconContent] draws it. The placeholder keeps
 * Compose's default alternate text: an empty one throws when the text is built (the details-sheet crash, 2026-11-18).
 */
internal fun AnnotatedString.Builder.appendCategoryIcon() {
    appendInlineContent(CATEGORY_ICON)
    append("\u2009")
}

/** Draws [appendCategoryIcon]'s icon: [category]'s, in the default on-surface colour (light and dark). */
@Composable
private fun categoryIconContent(category: PlaceCategory?): Map<String, InlineTextContent> {
    category ?: return emptyMap()
    val tint = MaterialTheme.colorScheme.onSurface
    return mapOf(
        CATEGORY_ICON to InlineTextContent(Placeholder(1.2.em, 1.2.em, PlaceholderVerticalAlign.TextCenter)) {
            Icon(category.icon(), contentDescription = null, tint = tint, modifier = Modifier.fillMaxSize())
        },
    )
}
