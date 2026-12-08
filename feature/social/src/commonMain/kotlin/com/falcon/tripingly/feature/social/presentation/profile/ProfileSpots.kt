package com.falcon.tripingly.feature.social.presentation.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.component.Bloom
import com.falcon.tripingly.core.designsystem.component.BloomState
import com.falcon.tripingly.core.designsystem.component.ButtonSize
import com.falcon.tripingly.core.designsystem.component.CountLabel
import com.falcon.tripingly.core.designsystem.component.NoteCard
import com.falcon.tripingly.core.designsystem.component.PhotoImage
import com.falcon.tripingly.core.designsystem.component.PhotoSize
import com.falcon.tripingly.core.designsystem.component.SecondaryButton
import com.falcon.tripingly.core.designsystem.component.SectionLabel
import com.falcon.tripingly.core.designsystem.component.Skeleton
import com.falcon.tripingly.core.designsystem.component.ToggleButton
import com.falcon.tripingly.core.designsystem.component.icon
import com.falcon.tripingly.core.designsystem.component.label
import com.falcon.tripingly.core.designsystem.component.skeleton
import com.falcon.tripingly.core.designsystem.component.skeletonText
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.place.AppealStatus
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.place.MySpot
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.place.ProfileSpot
import com.falcon.tripingly.core.model.place.SpotState
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.ui.timeAgo
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_retry
import com.falcon.tripingly.feature.social.generated.resources.social_spot_appeal
import com.falcon.tripingly.feature.social.generated.resources.social_spot_appealed
import com.falcon.tripingly.feature.social.generated.resources.social_spot_hidden
import com.falcon.tripingly.feature.social.generated.resources.social_spot_hot
import com.falcon.tripingly.feature.social.generated.resources.social_spot_in_trip
import com.falcon.tripingly.feature.social.generated.resources.social_spot_in_trips
import com.falcon.tripingly.feature.social.generated.resources.social_spot_made
import com.falcon.tripingly.feature.social.generated.resources.social_spot_new
import com.falcon.tripingly.feature.social.generated.resources.social_spot_promoted_days
import com.falcon.tripingly.feature.social.generated.resources.social_spot_promoted_last_day
import com.falcon.tripingly.feature.social.generated.resources.social_spot_private
import com.falcon.tripingly.feature.social.generated.resources.social_spot_public
import com.falcon.tripingly.feature.social.generated.resources.social_spot_see_why
import com.falcon.tripingly.feature.social.generated.resources.social_spots_empty
import com.falcon.tripingly.feature.social.generated.resources.social_spots_empty_mine
import com.falcon.tripingly.feature.social.generated.resources.social_spots_note
import com.falcon.tripingly.feature.social.generated.resources.social_spots_note_close
import com.falcon.tripingly.feature.social.generated.resources.social_spots_section_hidden
import com.falcon.tripingly.feature.social.generated.resources.social_spots_section_hot
import com.falcon.tripingly.feature.social.generated.resources.social_spots_section_new
import com.falcon.tripingly.feature.social.generated.resources.social_spots_section_private
import com.falcon.tripingly.feature.social.generated.resources.social_spots_section_public
import com.falcon.tripingly.feature.social.presentation.component.EmptyText
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * A profile's Spots (board 3): each spot as a card (mine all of them, private ones too; others' only those on the map), its skeleton while the first page loads, why it failed with a retry,
 * and an empty line ([isMine] says whose). A tap opens the spot's map ([onOpen]); on mine a hidden spot has Appeal
 * ([onAppeal]) or a greyed Appealed.
 * Mine start with a short note on how spots stay on the map until its ✕ ([noteBloom], [onDismissNote]; Shahin, 2026-11-30).
 */
internal fun LazyListScope.spotItems(
    state: ProfileSpotsViewModel.State?,
    isMine: Boolean,
    onOpen: (ProfileSpot) -> Unit,
    onAppeal: (ProfileSpot) -> Unit,
    onReload: () -> Unit,
    noteBloom: BloomState? = null,
    onDismissNote: () -> Unit = {},
) {
    val spots = state?.spots.orEmpty()
    // It blooms out of its top end and, dismissed, goes back into its ✕, as Explore's tip does.
    if (noteBloom?.isShown == true) {
        item(key = "spots-note") {
            Bloom(noteBloom, NoteRadius, Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)) { SpotsNoteCard((state ?: ProfileSpotsViewModel.State()).promotedDays, onDismissNote) }
        }
    }
    when {
        spots.isEmpty() && state?.loadError != null -> item(key = "spots-error") {
            Column(Modifier.fillMaxWidth().animateItem(), horizontalAlignment = Alignment.CenterHorizontally) {
                EmptyText(state.loadError.asString())
                SecondaryButton(stringResource(Res.string.social_retry), onReload, size = ButtonSize.Medium)
            }
        }
        spots.isEmpty() && state?.hasLoaded != true -> items(placeholderSpots, key = { "skeleton-${it.place.id}" }) {
            Skeleton { SpotRow(it, onClick = {}, onAppeal = {}) }
        }
        spots.isEmpty() -> item(key = "spots-empty") {
            EmptyText(stringResource(if (isMine) Res.string.social_spots_empty_mine else Res.string.social_spots_empty), Modifier.animateItem())
        }
        // One item per spot, its section's title on top on mine: title and row move together. The server sends them
        // sorted, so each title comes once, across pages.
        else -> items(state?.rows.orEmpty(), key = { it.spot.place.id }, contentType = { if (isMine && it.title != null) "titled-spot" else "spot" }) { row ->
            val spot = row.spot
            Column(Modifier.animateItem(), verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                row.title?.takeIf { isMine }?.let { section ->
                    SectionLabel(
                        stringResource(section.title),
                        // A small gap above, with the list's own gap 16 dp from the card before (Shahin, 2026-12-08).
                        Modifier.padding(start = MaterialTheme.spacing.extraSmall, top = MaterialTheme.spacing.small),
                    )
                }
                SpotRow(spot, onClick = { onOpen(spot) }, onAppeal = { onAppeal(spot) })
            }
        }
    }
}

/**
 * The plain titles on my Spots, in the order the server sends them (hot, new on the map, public, hidden, private; most
 * flames first in each), 20 a page. No counts: the app only knows the pages it has (Shahin, 2026-12-01).
 */
internal enum class SpotSection(val title: StringResource) {
    HOT(Res.string.social_spots_section_hot),
    NEW(Res.string.social_spots_section_new),
    PUBLIC(Res.string.social_spots_section_public),
    HIDDEN(Res.string.social_spots_section_hidden),
    PRIVATE(Res.string.social_spots_section_private),
}

/** A spot's section; null without [MySpot]. */
internal fun ProfileSpot.section(): SpotSection? = when (mySpot?.state) {
    SpotState.HOT -> SpotSection.HOT
    SpotState.NEW, SpotState.NOTICED, SpotState.ALMOST -> SpotSection.NEW
    SpotState.PUBLIC -> SpotSection.PUBLIC
    SpotState.HIDDEN -> SpotSection.HIDDEN
    SpotState.PRIVATE -> SpotSection.PRIVATE
    null -> null
}

/**
 * The title above each spot: its section where that section first comes, else none. A spot whose state changed in
 * place stays under the title it was under until the list loads again, and no section gets a second title.
 */
internal fun sectionTitles(spots: List<ProfileSpot>): List<SpotSection?> {
    val shown = mutableSetOf<SpotSection>()
    return spots.map { spot -> spot.section()?.takeIf { shown.add(it) } }
}

/** A spot in the list with the section [title] it starts ([sectionTitles]), if any. */
@Immutable
internal data class SpotListRow(val spot: ProfileSpot, val title: SpotSection?)

/** The [spots] as list rows, each with the title it starts. */
internal fun sectionRows(spots: List<ProfileSpot>): List<SpotListRow> = spots.zip(sectionTitles(spots), ::SpotListRow)

/**
 * One spot on a card, like a trip's (board 8 of the custom spots canvas): its photo (or its kind's icon), the name, then
 * where it stands (on mine "New on the map · 9 days left" after the new spot's flame, "Hot spot" after the globe, "Off
 * the map", "Private", "Hidden after reports · See why"; on someone else's only "Hot spot" or "New on the map"), its
 * kind and the maker's first own trip ("in Bb and more"), and when it was made. At the end Appeal at the top and its
 * flames at the bottom. A hidden spot is greyed, all but its Appeal.
 */
@Composable
internal fun SpotRow(spot: ProfileSpot, onClick: () -> Unit, onAppeal: () -> Unit, modifier: Modifier = Modifier) {
    val mine = spot.mySpot
    val isHidden = mine?.state == SpotState.HIDDEN
    Surface(
        modifier = modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        // As a trip's card: the photo 8 dp from the top, bottom and start, the end column as tall as the photo.
        val inset = MaterialTheme.spacing.small
        Row(
            modifier = Modifier.padding(inset),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small + MaterialTheme.spacing.extraSmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val greyed = Modifier.alpha(if (isHidden) HiddenAlpha else 1f)
            SpotCover(spot.place, greyed)
            Column(Modifier.weight(1f).then(greyed)) {
                Text(spot.place.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.skeletonText())
                // Someone else's spot is on the map, so new or hot, as its pin shows; no days left (Shahin, 2026-12-01).
                StateLine(mine ?: spot.publicState())
                val kind = spot.place.category.label()
                DetailLine(
                    spot.tripTitle?.let {
                        stringResource(if (spot.moreTrips) Res.string.social_spot_in_trips else Res.string.social_spot_in_trip, kind, it)
                    } ?: kind,
                )
                spot.madeAt?.let { DetailLine(stringResource(Res.string.social_spot_made, timeAgo(it))) }
            }
            Column(Modifier.height(SpotCoverSize), horizontalAlignment = Alignment.End) {
                when {
                    mine?.state == SpotState.HIDDEN && mine.appeal == null ->
                        ToggleButton(stringResource(Res.string.social_spot_appeal), checked = false, onClick = onAppeal, quietWhenChecked = true)
                    mine?.state == SpotState.HIDDEN && mine.appeal == AppealStatus.OPEN ->
                        ToggleButton(stringResource(Res.string.social_spot_appealed), checked = true, onClick = {}, quietWhenChecked = true)
                }
                Spacer(Modifier.weight(1f))
                CountLabel(
                    Icons.Outlined.LocalFireDepartment,
                    spot.place.hotCount,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    countFirst = true,
                    modifier = Modifier.padding(end = MaterialTheme.spacing.small).then(greyed).skeletonText(),
                )
            }
        }
    }
}

/**
 * The note on how spots stay on the map, in a note box ([NoteCard]'s look) with ✕ at the top end: everything sits
 * [MaterialTheme.spacing.medium] in, the ✕ glyph too (its button keeps its touch area), and the text stays clear of it.
 */
@Composable
internal fun SpotsNoteCard(promotedDays: Int, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Box {
            Row(
                // Clear of the ✕: its 24 dp glyph and a gap.
                modifier = Modifier.padding(MaterialTheme.spacing.medium).padding(end = MaterialTheme.spacing.large + MaterialTheme.spacing.small),
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
            ) {
                Icon(Icons.Outlined.LocalFireDepartment, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(NoteIconSize))
                Text(stringResource(Res.string.social_spots_note, promotedDays), style = MaterialTheme.typography.bodyMedium)
            }
            IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).padding(MaterialTheme.spacing.extraSmall)) {
                Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.social_spots_note_close))
            }
        }
    }
}

/** As [NoteCard]'s icon. */
private val NoteIconSize = 20.dp

/** The note's corners, [MaterialTheme.shapes] large: the bloom keeps them while it grows. */
private val NoteRadius = 20.dp

/** The spot's photo, as its pin shows it, or its kind's icon without one. */
@Composable
private fun SpotCover(place: MapPlace, modifier: Modifier = Modifier) {
    val cover = modifier.size(SpotCoverSize).skeleton(MaterialTheme.shapes.medium).clip(MaterialTheme.shapes.medium)
    val coverUrl = place.coverThumbUrl
    if (coverUrl != null) {
        PhotoImage(photoId = place.coverImageId ?: "spot-${place.id}", url = coverUrl, size = PhotoSize.Thumb, contentDescription = null, modifier = cover)
    } else {
        Box(cover.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            Icon(place.category.icon(), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** One small line under the state: the kind and trip, or when I made it. */
@Composable
private fun DetailLine(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.skeletonText(),
    )
}

/**
 * Where my spot stands, in one line; a new spot's starts with a flame, a hot or public one's with the globe
 * and a private one's with the lock (Shahin 2026-12-01), and hidden carries
 * "See why", which a tap on the row opens.
 */
@Composable
private fun StateLine(mine: MySpot) {
    val text = when (mine.state) {
        SpotState.NEW, SpotState.NOTICED, SpotState.ALMOST ->
            // Promoted days left, as on its card (Shahin, 2026-12-05).
            mine.daysLeft.let { days ->
                when {
                    days == null -> stringResource(Res.string.social_spot_new)
                    days <= 1 -> stringResource(Res.string.social_spot_promoted_last_day)
                    else -> stringResource(Res.string.social_spot_promoted_days, days)
                }
            }
        SpotState.HOT -> stringResource(Res.string.social_spot_hot)
        SpotState.PUBLIC -> stringResource(Res.string.social_spot_public)
        SpotState.PRIVATE -> stringResource(Res.string.social_spot_private)
        SpotState.HIDDEN -> null
    }
    val line = text?.let { buildAnnotatedString { append(it) } } ?: buildAnnotatedString {
        append(stringResource(Res.string.social_spot_hidden))
        append(" · ")
        withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) { append(stringResource(Res.string.social_spot_see_why)) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall), verticalAlignment = Alignment.CenterVertically) {
        // Every icon in the text's colour (Shahin, 2026-12-01).
        when (mine.state) {
            SpotState.NEW, SpotState.NOTICED, SpotState.ALMOST -> Icons.Outlined.LocalFireDepartment
            SpotState.HOT, SpotState.PUBLIC -> Icons.Outlined.Public
            SpotState.PRIVATE -> Icons.Outlined.Lock
            SpotState.HIDDEN -> null
        }?.let { Icon(it, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(StateIconSize).skeleton(CircleShape)) }
        Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.skeletonText())
    }
}

/** Someone else's spot as its state line shows it: on the map, so new, hot or public. */
private fun ProfileSpot.publicState() = MySpot(
    state = when {
        place.isNew -> SpotState.NEW
        isHot -> SpotState.HOT
        else -> SpotState.PUBLIC
    },
    isPublic = true,
    canPublish = false,
    editable = emptySet(),
    hiddenReason = null,
    appeal = null,
    daysLeft = null,
    madeAt = null,
    tripTitle = null,
)

/** As tall as a trip card's cover. */
private val SpotCoverSize = 80.dp
private val StateIconSize = 14.dp
private const val HiddenAlpha = 0.45f

/** Typical spots: the rows' own skeleton while the first page loads. */
internal val placeholderSpots = listOf("Sunset bench", "Tiny café", "Graffiti wall").mapIndexed { index, name ->
    ProfileSpot(
        place = MapPlace("placeholder$index", name, PlaceCategory.Other, GeoPoint(0.0, 0.0), isTripinly = true, hotCount = 0, prominence = 0),
        mySpot = null,
    )
}

/** In the server's order, so the titles show as on a phone. */
internal val previewSpots = listOf(
    previewSpot("s2", "Tulip corner", "garden", SpotState.HOT, hot = 27, madeDaysAgo = 31),
    previewSpot("s1", "Benchie", "bench", SpotState.NEW, hot = 3, daysLeft = 9, madeDaysAgo = 5),
    previewSpot("s3", "Rooftop view", "viewpoint", SpotState.PUBLIC, hot = 2, madeDaysAgo = 21),
    previewSpot("s4", "Graffiti wall", "artwork", SpotState.HIDDEN, hot = 4, madeDaysAgo = 14),
    previewSpot("s5", "Quiet stairs", "viewpoint", SpotState.PRIVATE, hot = 12, madeDaysAgo = 40),
)

private fun previewSpot(id: String, name: String, kind: String, state: SpotState, hot: Int, madeDaysAgo: Int, daysLeft: Int? = null) = ProfileSpot(
    place = MapPlace(id, name, PlaceCategory(kind), GeoPoint(0.0, 0.0), isTripinly = true, hotCount = hot, prominence = 0),
    mySpot = MySpot(
        state = state,
        isPublic = state != SpotState.PRIVATE,
        canPublish = false,
        editable = emptySet(),
        hiddenReason = null,
        appeal = null,
        daysLeft = daysLeft,
        madeAt = null,
        tripTitle = null,
    ),
    madeAt = Clock.System.now() - madeDaysAgo.days,
    tripTitle = "Me3".takeIf { state != SpotState.PRIVATE },
    moreTrips = state == SpotState.HOT,
)

@Composable
private fun SpotRowsPreview(darkTheme: Boolean) {
    TripinglyTheme(darkTheme = darkTheme) {
        Column(Modifier.background(MaterialTheme.colorScheme.background).padding(MaterialTheme.spacing.medium), verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
            previewSpots.forEach { SpotRow(it, onClick = {}, onAppeal = {}) }
            SpotRow(previewSpots[0].copy(mySpot = null, moreTrips = false), onClick = {}, onAppeal = {})
        }
    }
}

@Preview
@Composable
private fun SpotRowPreview() = SpotRowsPreview(darkTheme = false)

@Preview
@Composable
private fun SpotRowDarkPreview() = SpotRowsPreview(darkTheme = true)
