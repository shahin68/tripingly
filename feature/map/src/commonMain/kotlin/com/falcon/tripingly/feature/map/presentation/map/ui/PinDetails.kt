package com.falcon.tripingly.feature.map.presentation.map.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.em
import com.falcon.tripingly.core.designsystem.component.label
import com.falcon.tripingly.core.designsystem.component.icon
import com.falcon.tripingly.core.model.place.isOnMap
import com.falcon.tripingly.core.model.place.PlaceCategory
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Luggage
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.PublicOff
import com.falcon.tripingly.core.model.place.MySpot
import com.falcon.tripingly.core.model.place.OffReason
import com.falcon.tripingly.core.model.place.SpotState
import com.falcon.tripingly.core.model.place.canPutBack
import com.falcon.tripingly.core.designsystem.component.LocalReportReasons
import com.falcon.tripingly.core.model.place.AppealStatus
import com.falcon.tripingly.feature.map.generated.resources.map_take_off_map
import com.falcon.tripingly.feature.map.generated.resources.map_put_back_map
import com.falcon.tripingly.feature.map.generated.resources.map_spot_deleted_line
import com.falcon.tripingly.feature.map.generated.resources.map_spot_hidden
import com.falcon.tripingly.feature.map.generated.resources.map_spot_hidden_for
import com.falcon.tripingly.feature.map.generated.resources.map_spot_appeal
import com.falcon.tripingly.feature.map.generated.resources.map_spot_appealed
import com.falcon.tripingly.feature.map.generated.resources.map_edit_spot
import com.falcon.tripingly.feature.map.generated.resources.map_spot_off_lost_flames
import com.falcon.tripingly.feature.map.generated.resources.map_spot_off_trial_ended
import com.falcon.tripingly.feature.map.generated.resources.map_spot_retry
import androidx.compose.material3.CircularProgressIndicator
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
import com.falcon.tripingly.core.designsystem.component.HotJoinedButton
import com.falcon.tripingly.core.designsystem.component.JoinedButtonSlot
import com.falcon.tripingly.core.designsystem.component.JoinedButtons
import com.falcon.tripingly.core.designsystem.component.SheetHeader
import com.falcon.tripingly.core.designsystem.component.ToggleButton
import com.falcon.tripingly.core.designsystem.component.bottomSystemBar
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.trip.UserSummary
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_place_opening_hours
import com.falcon.tripingly.feature.map.generated.resources.map_stop_report
import com.falcon.tripingly.feature.map.generated.resources.map_report_spot
import com.falcon.tripingly.core.model.place.PlaceDetails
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
 * 2026-11-12; for custom spots board 4 F and G of the custom spots canvas, 2026-11-29): the name and type with Delete or
 * + joined with ✕, a custom spot's state line right under them, the card's buttons, the first photos (one tapped opens
 * full screen, "+N" or the photos button switches the sheet to the photos), the spot's description in full, then the
 * facts (Added by, Spot by, In N trips, Report, Edit and Delete spot) and the credit. No comments row: the comments
 * button opens them (Shahin, 2026-11-29). Landscape shows the same sheet.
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
        stateLine = { SpotStateLine(card.place, isOnMap = stop.spotOnMap, isRetrying = card.isRetryingSpot, onAction = onAction) },
        description = card.place?.description,
        photoStrip = photoStrip,
    ) {
        val openProfile = { username: String -> onAction(MapAction.Sheet.OpenProfile(username)) }
        Gliding(card.addedBy) { AddedByFact(it, it.text(), openProfile) }
        Gliding(card.spotBy) { AddedByFact(it, it.spotText(), openProfile) }
        PlaceFacts(addedBy = null, card.place?.openingHours, card.place?.website, openProfile)
        SpotTripsFact(card.place, onAction)
        // One report row (board 4 F): at someone else's custom spot it reports the spot, else a viewer reports the stop.
        val reportsSpot = card.place.isOthersSpot()
        GlidingIf(card.canReport && !reportsSpot) {
            Fact(icon = Icons.Outlined.Flag, text = stringResource(Res.string.map_stop_report), onClick = { onAction(MapAction.StopCard.Report) }, color = MaterialTheme.colorScheme.error)
        }
        ReportSpotFact(card.place, onAction)
        EditSpotFact(card.place?.mySpot) { card.place?.let { onAction(MapAction.Spot.Edit(it.id)) } }
        PublicMapFact(
            card.place?.mySpot,
            isSending = card.isSendingPublicMap,
            onTakeOff = { card.place?.let { onAction(MapAction.Spot.TakeOff(it.id, it.name)) } },
            onPutBack = { card.place?.let { onAction(MapAction.Spot.PutBack(it.id)) } },
        )
        StopCredit(card, photoBy = card.images.firstOrNull()?.uploader, modifier = Modifier.padding(top = MaterialTheme.spacing.medium))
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
            // Its flame first, as on a stop: greyed on my own spot, none where nobody can flame (Shahin, 2026-11-30).
            val flamed = card.details?.takeIf { it.showsHot && card.address == null }
            val flame: JoinedButtonSlot = { shape ->
                flamed?.let { HotJoinedButton(hot = it.hotByMe, count = it.hotCount, shape = shape, onToggle = { onAction(MapAction.PlaceCard.ToggleHot) }, enabled = it.canMarkHot) }
            }
            JoinedButtons(
                listOfNotNull(flame.takeIf { flamed != null }) + placeButtons(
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
        stateLine = { SpotStateLine(card.details, isOnMap = card.details?.mySpot?.isOnMap == true, isRetrying = card.isRetryingSpot, onAction = onAction) },
        description = card.details?.description,
        photoStrip = photoStrip,
    ) {
        PlaceFacts(card.addedBy, card.details?.openingHours, card.details?.website) { onAction(MapAction.Sheet.OpenProfile(it)) }
        SpotTripsFact(card.details, onAction)
        ReportSpotFact(card.details, onAction)
        EditSpotFact(card.details?.mySpot) { card.details?.let { onAction(MapAction.Spot.Edit(it.id)) } }
        PublicMapFact(
            card.details?.mySpot,
            isSending = card.isSendingPublicMap,
            onTakeOff = { card.details?.let { onAction(MapAction.Spot.TakeOff(it.id, it.name)) } },
            onPutBack = { card.details?.let { onAction(MapAction.Spot.PutBack(it.id)) } },
        )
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
    stateLine: @Composable () -> Unit,
    description: String?,
    photoStrip: @Composable () -> Unit,
    facts: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.bottomSystemBar)) {
        SheetHeader(title = title, subtitle = subtitle, onClose = onClose, subtitleInlineContent = categoryIconContent(category), joinedActions = listOfNotNull(action))
        Column(Modifier.padding(horizontal = MaterialTheme.spacing.large).padding(bottom = MaterialTheme.spacing.large)) {
            // Lines that come and go glide, their gap with them (Shahin, 2026-11-30).
            stateLine()
            Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
                buttons()
                photoStrip()
                Column {
                    // In full, plain, under the photos (Shahin, 2026-11-29).
                    Gliding(description) { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = MaterialTheme.spacing.medium)) }
                    facts()
                }
            }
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
    Gliding(addedBy) { AddedByFact(it, it.spotText(), onOpenProfile) }
    Gliding(openingHours) { Fact(Icons.Outlined.Schedule, "${stringResource(Res.string.map_place_opening_hours)}: $it") }
    Gliding(website) { site ->
        Fact(Icons.Outlined.Language, site, onClick = {
            val url = if ("://" in site) site else "https://$site"
            // OpenStreetMap's value may not be a link a browser takes.
            runCatching { uriHandler.openUri(url) }
        })
    }
}

/**
 * A custom spot's state line under the sheet's subtitle (board 4 F, board 8 H): only its maker sees it hidden after
 * reports (red, with Appeal or a greyed Appealed) or off the map (with Retry while it has one); anyone sees "New spot.
 * Flames keep it on the map." while it is new, and the trip's people "On the map for everyone" on a stop of its maker's
 * trip ([isOnMap]). Retry and Appeal are [ToggleButton]s: Retry shrinks into a spinner while the server answers.
 */
@Composable
private fun SpotStateLine(place: PlaceDetails?, isOnMap: Boolean, isRetrying: Boolean, onAction: (MapAction) -> Unit) {
    val mySpot = place?.mySpot
    val error = MaterialTheme.colorScheme.error
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val line: (@Composable () -> Unit)? = when {
        place == null -> null
        // Its maker deleted it: my stop keeps a copy nobody can edit or share, gone once I remove the stop (Shahin, 2026-11-30).
        place.spotDeleted -> {
            { IconLine(Icons.Outlined.DeleteOutline, stringResource(Res.string.map_spot_deleted_line), quiet) }
        }
        mySpot != null && mySpot.state == SpotState.HIDDEN -> {
            {
                val reason = LocalReportReasons.current.firstOrNull { it.key == mySpot.hiddenReason }?.label
                StateLine(
                    icon = Icons.Outlined.Block,
                    text = reason?.let { stringResource(Res.string.map_spot_hidden_for, it) } ?: stringResource(Res.string.map_spot_hidden),
                    color = error,
                ) {
                    when (mySpot.appeal) {
                        null -> ToggleButton(stringResource(Res.string.map_spot_appeal), checked = false, onClick = { onAction(MapAction.Spot.Appeal(place.id, place.name, mySpot.hiddenReason)) }, quietWhenChecked = true)
                        AppealStatus.OPEN -> ToggleButton(stringResource(Res.string.map_spot_appealed), checked = true, onClick = {}, quietWhenChecked = true)
                        else -> Unit
                    }
                }
            }
        }
        mySpot != null && mySpot.state == SpotState.OFF -> {
            {
                val line = if (mySpot.offReason == OffReason.LOST_FLAMES) Res.string.map_spot_off_lost_flames else Res.string.map_spot_off_trial_ended
                StateLine(Icons.Outlined.LocalFireDepartment, stringResource(line), quiet) {
                    if (mySpot.canRetry || isRetrying) {
                        ToggleButton(stringResource(Res.string.map_spot_retry), checked = false, onClick = { onAction(MapAction.Spot.Retry(place.id)) }, isLoading = isRetrying, quietWhenChecked = true)
                    }
                }
            }
        }
        place.pin?.isNew == true -> {
            { SpotLineText(SpotLine.New) }
        }
        isOnMap -> {
            { SpotLineText(SpotLine.OnTheMap) }
        }
        else -> null
    }
    // It comes and goes with its gap to the buttons (Shahin, 2026-11-30).
    Gliding(line) { Box(Modifier.padding(bottom = MaterialTheme.spacing.medium)) { it() } }
}


/** A state line with a button at its end. */
@Composable
private fun StateLine(icon: ImageVector, text: String, color: Color, button: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small), verticalAlignment = Alignment.CenterVertically) {
        IconLine(icon, text, color, Modifier.weight(1f))
        button()
    }
}

/** "In N trips" with the covers of the first three: a place's public trips, in a sheet of their own (none: no line). */
@Composable
private fun SpotTripsFact(place: PlaceDetails?, onAction: (MapAction) -> Unit) {
    place ?: return
    SpotTripsFact(place.tripCount, place.tripCovers, place.inMyTrips) { onAction(MapAction.PlaceCard.OpenTrips(place.id, place.tripCount, place.inMyTrips)) }
}

/** "In N trips" (or "In N other trips", [inMyTrips]) with the covers of the first three trips; [ring] is the surface they sit on. */
@Composable
internal fun SpotTripsFact(count: Int, covers: List<String>, inMyTrips: Boolean, ring: Color = MaterialTheme.colorScheme.surfaceContainerLow, onOpen: () -> Unit) {
    Gliding((count to covers).takeIf { count > 0 }) { (shown, shownCovers) ->
        Fact(Icons.Outlined.Luggage, inTripsText(shown, inMyTrips), onClick = onOpen, end = { TripCovers(shownCovers, ring = ring) }) { modifier ->
            InTripsText(shown, inMyTrips, MaterialTheme.typography.bodyMedium, modifier)
        }
    }
}

/** A custom spot's description as a fact row with the notes icon, where there is no room under photos (the spot map's bar). */
@Composable
internal fun DescriptionFact(description: String) = Fact(Icons.AutoMirrored.Outlined.Notes, description)

/** Someone else's custom spot: not an OpenStreetMap place, not mine. */
private fun PlaceDetails?.isOthersSpot(): Boolean = this != null && !isFromOsm && mySpot == null && !spotDeleted

/** "Report spot": someone else's custom spot. */
@Composable
private fun ReportSpotFact(place: PlaceDetails?, onAction: (MapAction) -> Unit) {
    Gliding(place?.takeIf { it.isOthersSpot() }) { shown -> ReportSpotFact { onAction(MapAction.PlaceCard.Report(shown.id)) } }
}

/** "Report spot", in the error colour. */
@Composable
internal fun ReportSpotFact(onReport: () -> Unit) {
    Fact(Icons.Outlined.Flag, stringResource(Res.string.map_report_spot), onClick = onReport, color = MaterialTheme.colorScheme.error)
}

/**
 * My spot off the map (only I see it), on the spot map's bar: why ("It didn't get enough flames", "It no longer has
 * enough flames"), with Retry while it has one, shrinking into a spinner while the server answers.
 */
@Composable
internal fun OffTheMapFact(mySpot: MySpot?, isRetrying: Boolean, onRetry: () -> Unit) {
    Gliding(mySpot?.takeIf { it.state == SpotState.OFF }) { off ->
        val line = if (off.offReason == OffReason.LOST_FLAMES) Res.string.map_spot_off_lost_flames else Res.string.map_spot_off_trial_ended
        Fact(
            icon = Icons.Outlined.PublicOff,
            text = stringResource(line),
            end = if (off.canRetry || isRetrying) {
                { ToggleButton(stringResource(Res.string.map_spot_retry), checked = false, onClick = onRetry, isLoading = isRetrying, quietWhenChecked = true) }
            } else {
                null
            },
        )
    }
}

/**
 * My spot hidden after reports (only I see it): why ("Hidden after reports for “Offensive name or photo”."), with Appeal
 * while it has none, a greyed Appealed once sent (from any device); none after the answer kept it hidden.
 */
@Composable
internal fun HiddenSpotFact(mySpot: MySpot?, onAppeal: () -> Unit) {
    Gliding(mySpot?.takeIf { it.state == SpotState.HIDDEN }) { hidden ->
        val reason = LocalReportReasons.current.firstOrNull { it.key == hidden.hiddenReason }?.label
        Fact(
            icon = Icons.Outlined.Block,
            color = MaterialTheme.colorScheme.error,
            text = reason?.let { stringResource(Res.string.map_spot_hidden_for, it) } ?: stringResource(Res.string.map_spot_hidden),
            end = when (hidden.appeal) {
                null -> {
                    { ToggleButton(stringResource(Res.string.map_spot_appeal), checked = false, onClick = onAppeal, quietWhenChecked = true) }
                }
                AppealStatus.OPEN -> {
                    { ToggleButton(stringResource(Res.string.map_spot_appealed), checked = true, onClick = {}, quietWhenChecked = true) }
                }
                else -> null
            },
        )
    }
}

/** "Edit spot": my own custom spot ([mySpot] only for its maker), where others see Report spot; none while it is hidden. */
@Composable
internal fun EditSpotFact(mySpot: MySpot?, onEdit: () -> Unit) {
    GlidingIf(mySpot != null && mySpot.state != SpotState.HIDDEN) {
        Fact(Icons.Outlined.Edit, stringResource(Res.string.map_edit_spot), onClick = onEdit)
    }
}

/**
 * "Take off the public map", under Edit spot: only while my spot is on the map; it asks first (Shahin, 2026-11-30: it
 * replaced Delete spot, so the details sheet has one delete, the stop's, at its top). Taken off, the same row turns
 * into "Put back on the public map" in place (Shahin, 2026-12-01), a plain toggle back on. [isSending]: either is on
 * its way; a spinner in the icon's place, and no taps until the server answers (Shahin, 2026-12-01).
 */
@Composable
internal fun PublicMapFact(mySpot: MySpot?, isSending: Boolean, onTakeOff: () -> Unit, onPutBack: () -> Unit) {
    val onMap = mySpot?.isPublic == true && mySpot.state != SpotState.HIDDEN
    GlidingIf(onMap || mySpot?.canPutBack == true) {
        Fact(
            icon = if (onMap) Icons.Outlined.PublicOff else Icons.Outlined.Public,
            text = stringResource(if (onMap) Res.string.map_take_off_map else Res.string.map_put_back_map),
            onClick = (if (onMap) onTakeOff else onPutBack).takeUnless { isSending },
            isLoading = isSending,
        )
    }
}

/** Who added a stop or made a spot (Shahin's D1, 2026-11-13): their face first; a tap opens their profile, not for me. */
@Composable
private fun AddedByFact(addedBy: AddedBy, text: String, onOpenProfile: (username: String) -> Unit) {
    val user = addedBy.user
    Fact(Icons.Outlined.Person, text, avatar = user, onClick = user?.takeUnless { addedBy.isMe }?.let { { onOpenProfile(it.username) } })
}

/**
 * One line of the details with a line above it, led by [icon] or a person's face ([avatar]); [end] (a button, the trip
 * covers) comes before the › a tappable one ends with.
 */
@Composable
private fun Fact(
    icon: ImageVector,
    text: String,
    onClick: (() -> Unit)? = null,
    color: Color = MaterialTheme.colorScheme.onSurface,
    avatar: UserSummary? = null,
    end: (@Composable () -> Unit)? = null,
    label: (@Composable (Modifier) -> Unit)? = null,
    isLoading: Boolean = false,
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
            val tint = if (color == MaterialTheme.colorScheme.onSurface) MaterialTheme.colorScheme.onSurfaceVariant else color
            // [isLoading]: a spinner the icon's size fades in its place while the row's action is on its way.
            Crossfade(isLoading, Modifier.size(FactIconSize)) { loading ->
                if (loading) {
                    CircularProgressIndicator(Modifier.size(FactIconSize).padding(FactSpinnerInset), color = tint, strokeWidth = FactSpinnerStroke)
                } else {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(FactIconSize))
                }
            }
        }
        label?.invoke(Modifier.weight(1f)) ?: Text(text, style = MaterialTheme.typography.bodyMedium, color = color, modifier = Modifier.weight(1f))
        end?.invoke()
        if (onClick != null) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val FactHeight = 48.dp
private val FactIconSize = 20.dp
private val FactSpinnerInset = 2.dp
private val FactSpinnerStroke = 2.dp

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
