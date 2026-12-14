package com.falcon.tripingly.feature.map.presentation.map.ui

import com.falcon.tripingly.core.designsystem.component.Gliding
import com.falcon.tripingly.core.designsystem.component.GlidingIf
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
import androidx.compose.material.icons.outlined.Luggage
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.automirrored.outlined.Logout
import com.falcon.tripingly.core.model.place.MySpot
import com.falcon.tripingly.core.model.place.SpotOutReason
import com.falcon.tripingly.core.model.place.SpotState
import com.falcon.tripingly.core.model.place.canPutOnSpotlight
import com.falcon.tripingly.core.model.place.hasSpotComments
import com.falcon.tripingly.core.designsystem.component.LocalReportReasons
import com.falcon.tripingly.core.model.place.AppealItem
import com.falcon.tripingly.feature.map.presentation.component.MapMarker
import com.falcon.tripingly.core.model.place.AppealStatus
import com.falcon.tripingly.core.model.place.AppealTarget
import com.falcon.tripingly.feature.map.generated.resources.map_put_on_spotlight
import com.falcon.tripingly.feature.map.generated.resources.map_leave_spot
import com.falcon.tripingly.feature.map.generated.resources.map_stop_comment
import com.falcon.tripingly.feature.map.generated.resources.map_spot_approved_line
import com.falcon.tripingly.feature.map.generated.resources.map_spot_out_faded
import com.falcon.tripingly.feature.map.generated.resources.map_spot_out_votes
import com.falcon.tripingly.feature.map.generated.resources.map_spot_deleted_line
import com.falcon.tripingly.feature.map.generated.resources.map_spot_hidden
import com.falcon.tripingly.feature.map.generated.resources.map_spot_hidden_for
import com.falcon.tripingly.feature.map.generated.resources.map_spot_appeal
import com.falcon.tripingly.feature.map.generated.resources.map_spot_appealed
import com.falcon.tripingly.feature.map.generated.resources.map_delete_spot
import com.falcon.tripingly.feature.map.generated.resources.map_edit_spot
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.layout
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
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
import com.falcon.tripingly.core.designsystem.component.JoinedButton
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
 * facts (Added by, Spot by, "Is this spot real?" in its box, In N trips, Report, Edit and Delete spot) and the credit.
 * No comments row: the comments button opens them, on a stop and on a spot on Spotlight (Shahin, 2026-11-29 and
 * 2026-12-13). Landscape shows the same sheet.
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
            // A visitor's map has Go here but no Route or Around from a stop (Shahin, 2026-11-22; Go here back
            // 2026-12-07); when a join is accepted they fade in and the row glides to fit.
            AnimatedContent(targetState = card.canRoute, transitionSpec = { fadeIn() togetherWith fadeOut() using SizeTransform() }, label = "stop details route buttons") { canRoute ->
                val group = stopButtons(
                    stop,
                    card.news,
                    { onAction(MapAction.StopCard.ToggleHot(stop.id)) },
                    { onAction(MapAction.StopCard.HotSeen(stop.id)) },
                    { onAction(MapAction.StopCard.OpenComments) },
                    showPhotos,
                ) +
                    routeButtons(card.routes, { onAction(MapAction.PinRoute.GoHere) }, { onAction(MapAction.PinRoute.Route) }.takeIf { canRoute }, { onAction(MapAction.Around.Open) }.takeIf { canRoute })
                JoinedButtons(group, Modifier.horizontalScroll(rememberScrollState()))
            }
        },
        stateLine = { SpotStateLine(card.place, isOnMap = stop.spotOnMap, onAction = onAction, hiddenStop = stop) },
        description = card.place?.description,
        photoStrip = photoStrip,
    ) {
        val openProfile = { username: String -> onAction(MapAction.Sheet.OpenProfile(username)) }
        Gliding(card.addedBy) { AddedByFact(it, it.text(), openProfile) }
        Gliding(card.spotBy) { AddedByFact(it, it.spotText(), openProfile) }
        PlaceFacts(addedBy = null, card.place?.openingHours, card.place?.website, openProfile)
        // In its box right under "Spot by", no line between (board 4 of the two worlds canvas).
        RealQuestionFact(card.place, onAction)
        SpotTripsFact(card.place, other = true, onAction)
        // One report row (board 4 F): at someone else's custom spot it reports the spot, else a viewer reports the stop.
        val reportsSpot = card.place.isOthersSpot()
        GlidingIf(card.canReport && !reportsSpot) {
            Fact(icon = Icons.Outlined.Flag, text = stringResource(Res.string.map_stop_report), onClick = { onAction(MapAction.StopCard.Report) }, color = MaterialTheme.colorScheme.error)
        }
        ReportSpotFact(card.place, onAction)
        // My spot goes from everywhere, this stop too; the stop's own delete takes it only out of this trip (Shahin, 2026-12-06).
        MySpotFacts(card.place, onAction)
        StopCredit(card, photoBy = card.images.firstOrNull()?.uploader, modifier = Modifier.padding(horizontal = LocalFactInset.current).padding(top = MaterialTheme.spacing.medium))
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
            // A custom spot on Spotlight: its comments next, with their count even at 0 (Shahin, 2026-12-13).
            val commented = card.details?.takeIf { it.hasSpotComments }
            val commentsLabel = stringResource(Res.string.map_stop_comment)
            val comments: JoinedButtonSlot = { shape ->
                commented?.let { JoinedButton(Icons.AutoMirrored.Outlined.Comment, commentsLabel, shape, onClick = { onAction(MapAction.Spot.OpenComments(it.id, it.name)) }, count = it.commentCount) }
            }
            JoinedButtons(
                listOfNotNull(flame.takeIf { flamed != null }, comments.takeIf { commented != null }) + placeButtons(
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
        stateLine = { SpotStateLine(card.details, isOnMap = card.details?.mySpot?.isOnMap == true, onAction = onAction) },
        description = card.details?.description,
        photoStrip = photoStrip,
    ) {
        PlaceFacts(card.addedBy, card.details?.openingHours, card.details?.website) { onAction(MapAction.Sheet.OpenProfile(it)) }
        RealQuestionFact(card.details, onAction)
        SpotTripsFact(card.details, other = card.inOtherTrips, onAction)
        ReportSpotFact(card.details, onAction)
        MySpotFacts(card.details, onAction)
        CreditLine(
            osm = card.address != null || card.details?.isFromOsm == true,
            credit = null,
            cropped = false,
            modifier = Modifier.padding(horizontal = LocalFactInset.current).padding(top = MaterialTheme.spacing.medium),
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
                Column(Modifier.bleed(MaterialTheme.spacing.large)) {
                    CompositionLocalProvider(LocalFactInset provides MaterialTheme.spacing.large) {
                        Gliding(description) { DescriptionText(it) }
                        facts()
                    }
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
 * reports (red, with Appeal or a greyed Appealed) or public after its days ("Public · On the map, spots with more
 * flames show first"); anyone sees "New spot on the map." while it is new, and the trip's people "On the map for everyone" on
 * a stop of its maker's trip ([isOnMap]). Appeal is a [ToggleButton].
 */
@Composable
private fun SpotStateLine(place: PlaceDetails?, isOnMap: Boolean, onAction: (MapAction) -> Unit, hiddenStop: MapMarker? = null) {
    val mySpot = place?.mySpot
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val stopHidden = hiddenStop?.hidden
    val line: (@Composable () -> Unit)? = when {
        // My stop hidden after reports comes first: it is what others no longer see (Shahin, 2026-12-13).
        hiddenStop != null && stopHidden != null -> {
            {
                val name = hiddenStop.title.asString()
                HiddenLine(stopHidden.reason, stopHidden.appeal) {
                    onAction(MapAction.Sheet.Appeal(AppealItem(AppealTarget.Stop(hiddenStop.id), name, stopHidden.reason, hiddenStop.coverThumbUrl)))
                }
            }
        }
        place == null -> null
        // Its maker deleted it: my stop keeps a copy nobody can edit or share, gone once I remove the stop (Shahin, 2026-11-30).
        place.spotDeleted -> {
            { IconLine(Icons.Outlined.DeleteOutline, stringResource(Res.string.map_spot_deleted_line), quiet) }
        }
        mySpot != null && mySpot.state == SpotState.HIDDEN -> {
            {
                HiddenLine(mySpot.hiddenReason, mySpot.appeal) {
                    onAction(MapAction.Sheet.Appeal(AppealItem(AppealTarget.Spot(place.id), place.name, mySpot.hiddenReason)))
                }
            }
        }
        mySpot != null && mySpot.state == SpotState.APPROVED -> {
            { IconLine(Icons.Outlined.Verified, stringResource(Res.string.map_spot_approved_line), quiet) }
        }
        mySpot != null && mySpot.state == SpotState.OUT -> {
            { IconLine(Icons.Outlined.VisibilityOff, mySpot.outLine(), quiet) }
        }
        place.pin?.isNew == true -> {
            { SpotLineText(mySpot?.daysLeft?.let { SpotLine.Promoted(it) } ?: SpotLine.New) }
        }
        isOnMap -> {
            { SpotLineText(SpotLine.OnTheMap) }
        }
        else -> null
    }
    // It comes and goes with its gap to the buttons (Shahin, 2026-11-30).
    Gliding(line) { Box(Modifier.padding(bottom = MaterialTheme.spacing.medium)) { it() } }
}


/**
 * Mine hidden after reports, only I see it (a spot or a stop): red, why ([reason], a report reason key), then Appeal
 * ([onAppeal]), a greyed Appealed once sent ([appeal] open), nothing once upheld.
 */
@Composable
private fun HiddenLine(reason: String?, appeal: AppealStatus?, onAppeal: () -> Unit) {
    val label = LocalReportReasons.current.firstOrNull { it.key == reason }?.label
    StateLine(
        icon = Icons.Outlined.Block,
        text = label?.let { stringResource(Res.string.map_spot_hidden_for, it) } ?: stringResource(Res.string.map_spot_hidden),
        color = MaterialTheme.colorScheme.error,
    ) {
        when (appeal) {
            null -> ToggleButton(stringResource(Res.string.map_spot_appeal), checked = false, onClick = onAppeal, quietWhenChecked = true)
            AppealStatus.OPEN -> ToggleButton(stringResource(Res.string.map_spot_appealed), checked = true, onClick = {}, quietWhenChecked = true)
            else -> Unit
        }
    }
}

/** A state line with a button at its end. */
@Composable
private fun StateLine(icon: ImageVector, text: String, color: Color, button: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small), verticalAlignment = Alignment.CenterVertically) {
        IconLine(icon, text, color, Modifier.weight(1f))
        button()
    }
}

/** "In N trips" with the covers of the first three: a place's trips, in a sheet of their own (none: no line). */
@Composable
private fun SpotTripsFact(place: PlaceDetails?, other: Boolean, onAction: (MapAction) -> Unit) {
    place ?: return
    SpotTripsFact(place.tripCount, place.tripCovers, other) { onAction(MapAction.PlaceCard.OpenTrips(place.id, place.tripCount)) }
}

/** "In N trips" (or "In N other trips" on a trip map, [other]) with the covers of the first three trips; [ring] is the surface they sit on. */
@Composable
internal fun SpotTripsFact(count: Int, covers: List<String>, other: Boolean, ring: Color = MaterialTheme.colorScheme.surfaceContainerLow, onOpen: () -> Unit) {
    Gliding((count to covers).takeIf { count > 0 }) { (shown, shownCovers) ->
        Fact(Icons.Outlined.Luggage, inTripsText(shown, other), onClick = onOpen, end = { TripCovers(shownCovers, ring = ring) }) { modifier ->
            InTripsText(shown, other, MaterialTheme.typography.bodyMedium, modifier)
        }
    }
}

/**
 * A custom spot's description in full, plain, under the photos (Shahin, 2026-11-29), as far in as the facts' icons: in the
 * details sheet and the spot map's bar (Shahin, 2026-12-13).
 */
@Composable
internal fun DescriptionText(description: String) = Text(
    description,
    style = MaterialTheme.typography.bodyMedium,
    modifier = Modifier.padding(horizontal = LocalFactInset.current).padding(bottom = MaterialTheme.spacing.medium),
)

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

/** Why my spot is out of Spotlight: not approved in its days, or people said it isn't real. */
@Composable
private fun MySpot.outLine(): String =
    stringResource(if (outReason == SpotOutReason.VOTES) Res.string.map_spot_out_votes else Res.string.map_spot_out_faded)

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
 * My own spot's rows under its other facts (Two worlds, 2026-12-13): Edit spot, Put on Spotlight for a trip spot, then
 * Leave this spot once others added to it, else Delete spot. Each asks first.
 */
@Composable
private fun MySpotFacts(place: PlaceDetails?, onAction: (MapAction) -> Unit) {
    val mySpot = place?.mySpot
    EditSpotFact(mySpot) { place?.let { onAction(MapAction.Spot.Edit(it.id)) } }
    PutOnSpotlightFact(mySpot) { place?.let { onAction(MapAction.Spot.PutOnSpotlight(it.id, it.name)) } }
    LeaveSpotFact(mySpot) { place?.let { onAction(MapAction.Spot.Leave(it.id, it.name)) } }
    DeleteSpotFact(mySpot) { place?.let { onAction(MapAction.Spot.Delete(it.id, it.name)) } }
}

/** "Put on Spotlight": my trip spot, while the server lets it go on (it replaced Take off the public map). */
@Composable
internal fun PutOnSpotlightFact(mySpot: MySpot?, onPut: () -> Unit) {
    GlidingIf(mySpot?.canPutOnSpotlight == true) {
        Fact(Icons.Outlined.Public, stringResource(Res.string.map_put_on_spotlight), onClick = onPut)
    }
}

/** "Leave this spot" in red: my spot others added to, which stays for them without my name. */
@Composable
internal fun LeaveSpotFact(mySpot: MySpot?, onLeave: () -> Unit) {
    GlidingIf(mySpot?.canLeave == true) {
        Fact(Icons.AutoMirrored.Outlined.Logout, stringResource(Res.string.map_leave_spot), onClick = onLeave, color = MaterialTheme.colorScheme.error)
    }
}

/**
 * "Delete spot" in red, for my own spot nobody else added to: it goes from everywhere (Shahin, 2026-12-04). On the spot
 * map, and in a trip map's details (a stop's own delete takes it only out of that trip). It asks first.
 */
@Composable
internal fun DeleteSpotFact(mySpot: MySpot?, onDelete: () -> Unit) {
    GlidingIf(mySpot != null && mySpot.canDelete && !mySpot.canLeave) {
        Fact(Icons.Outlined.DeleteOutline, stringResource(Res.string.map_delete_spot), onClick = onDelete, color = MaterialTheme.colorScheme.error)
    }
}

/** "Is this spot real?" in its box for someone who may answer, with a gap under it. */
@Composable
private fun RealQuestionFact(place: PlaceDetails?, onAction: (MapAction) -> Unit) {
    Gliding(place?.realQuestion?.let { place.id to it }) { (id, question) ->
        RealQuestion(question, onVote = { onAction(MapAction.Spot.Vote(id, it)) }, modifier = Modifier.padding(horizontal = LocalFactInset.current).padding(bottom = MaterialTheme.spacing.medium))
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
    isLoading: Boolean = false,
    label: (@Composable (Modifier) -> Unit)? = null,
) {
    // The row spans the card, so its tap reaches the card's edges, and its line is a bit shorter than the content on
    // both sides (Shahin, 2026-12-13).
    val inset = LocalFactInset.current
    HorizontalDivider(Modifier.padding(horizontal = inset + MaterialTheme.spacing.medium), color = MaterialTheme.colorScheme.outlineVariant)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = FactHeight)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = inset, vertical = MaterialTheme.spacing.small),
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

/**
 * The details rows span their card, so a row's tap reaches its edges; this is how far in the card's content sits, which
 * the rows (and anything else among them) pad themselves by.
 */
internal val LocalFactInset = compositionLocalOf { 0.dp }

/** Lets the details rows reach past the sheet's side padding ([inset] on each side), to its edges. */
private fun Modifier.bleed(inset: Dp) = layout { measurable, constraints ->
    val extra = (inset * 2).roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal = extra))
    layout(placeable.width - extra, placeable.height) { placeable.place(-extra / 2, 0) }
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
    // Made once per kind and colour, so the header's subtitle doesn't compose again with every live count.
    return remember(category, tint) {
        mapOf(
            CATEGORY_ICON to InlineTextContent(Placeholder(1.2.em, 1.2.em, PlaceholderVerticalAlign.TextCenter)) {
                Icon(category.icon(), contentDescription = null, tint = tint, modifier = Modifier.fillMaxSize())
            },
        )
    }
}
