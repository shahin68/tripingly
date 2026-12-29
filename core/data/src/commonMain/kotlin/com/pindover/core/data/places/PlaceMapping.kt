package com.pindover.core.data.places

import com.pindover.core.model.place.Brand
import com.pindover.core.model.place.CategoryCount
import com.pindover.core.data.trips.toUser
import com.pindover.core.model.place.DayHours
import com.pindover.core.model.place.ImageCredit
import com.pindover.core.model.place.OpeningHours
import com.pindover.core.model.place.PlaceDetails
import com.pindover.core.model.place.PlaceImage
import com.pindover.core.model.place.PlaceImageSource
import com.pindover.core.network.model.HiddenInfoDto
import com.pindover.core.network.model.OpeningHoursDto
import com.pindover.core.network.model.PlaceDetailDto
import com.pindover.core.network.model.PlaceImageDto
import com.pindover.core.model.place.AppealStatus
import com.pindover.core.model.place.HiddenInfo
import com.pindover.core.model.place.MapPlace
import com.pindover.core.model.place.MySpot
import com.pindover.core.model.place.SpotField
import com.pindover.core.model.place.RealQuestion
import com.pindover.core.model.place.SpotOutReason
import com.pindover.core.model.place.SpotState
import com.pindover.core.model.place.PlaceCategory
import com.pindover.core.model.trip.GeoPoint
import com.pindover.core.network.ApiConfig
import com.pindover.core.network.model.CategoryCountDto
import com.pindover.core.network.model.MySpotDto
import com.pindover.core.network.model.PlaceBrandDto
import com.pindover.core.network.model.PlaceItemDto
import kotlin.math.roundToInt

internal fun PlaceItemDto.toMapPlace(api: ApiConfig) = MapPlace(
    id = id,
    name = name,
    category = PlaceCategory(category),
    location = GeoPoint(location.lat, location.lng),
    isPindover = isPindover,
    hotCount = hotCount.toInt(),
    prominence = prominence.toInt(),
    coverImageId = coverImageId,
    coverThumbUrl = coverThumbUrl,
    brand = brand?.toBrand(api),
    isNew = isNew == true,
    isMine = isMine == true,
)

internal fun MySpotDto.toMySpot() = MySpot(
    state = when (state) {
        MySpotDto.State.PRIVATE -> SpotState.PRIVATE
        MySpotDto.State.NEW -> SpotState.NEW
        MySpotDto.State.NOTICED -> SpotState.NOTICED
        MySpotDto.State.ALMOST -> SpotState.ALMOST
        MySpotDto.State.HOT -> SpotState.HOT
        MySpotDto.State.APPROVED -> SpotState.APPROVED
        MySpotDto.State.OUT -> SpotState.OUT
        MySpotDto.State.HIDDEN -> SpotState.HIDDEN
    },
    isPublic = isPublic,
    canPublish = canPublish,
    sharedBefore = sharedBefore == true,
    editable = editableFields.mapTo(mutableSetOf()) {
        when (it) {
            MySpotDto.EditableFields.NAME -> SpotField.NAME
            MySpotDto.EditableFields.CATEGORY -> SpotField.CATEGORY
            MySpotDto.EditableFields.DESCRIPTION -> SpotField.DESCRIPTION
        }
    },
    hiddenReason = hiddenReason,
    appeal = when (appealStatus) {
        MySpotDto.AppealStatus.OPEN -> AppealStatus.OPEN
        MySpotDto.AppealStatus.UPHELD -> AppealStatus.UPHELD
        MySpotDto.AppealStatus.RESTORED -> AppealStatus.RESTORED
        null -> null
    },
    daysLeft = daysLeft?.toInt(),
    madeAt = madeAt,
    tripTitle = tripTitle,
    myTripCount = myTripCount?.toInt() ?: 0,
    canDelete = canDelete != false,
    canLeave = canLeave == true,
    outReason = when (outReason) {
        MySpotDto.OutReason.FADED -> SpotOutReason.FADED
        MySpotDto.OutReason.VOTES -> SpotOutReason.VOTES
        null -> null
    },
)

/** A brand, its logo path made a full URL on the API. */
internal fun PlaceBrandDto.toBrand(api: ApiConfig) = Brand(id, name, logoUrl?.let(api::urlOf))

/** Kinds of place as a query parameter (`cafe,fast_food`); null for none, which means every kind. */
internal fun Set<PlaceCategory>.query(): String? = takeIf { it.isNotEmpty() }?.joinToString(",") { it.key }

/** A filter's counts, most first as the server sends them. */
internal fun List<CategoryCountDto>.toCategoryCounts() = map { CategoryCount(PlaceCategory(it.category), it.count.roundToInt()) }

/** Null when it holds nothing to show. */
private fun OpeningHoursDto.toOpeningHours() = OpeningHours(
    schedule = schedule?.map { DayHours(it.days, it.hours) }?.ifEmpty { null },
    text = text?.ifBlank { null },
).takeIf { it.schedule != null || it.text != null }

internal fun PlaceDetailDto.toPlaceDetails(api: ApiConfig) = PlaceDetails(
    id = id,
    name = name,
    category = PlaceCategory(category),
    hotCount = hotCount.toInt(),
    openingHours = openingHours?.toOpeningHours(),
    website = tags.website,
    images = images.map { image ->
        PlaceImage(
            id = image.id,
            source = when (image.source) {
                PlaceImageDto.Source.TRIP -> PlaceImageSource.Trip
                PlaceImageDto.Source.COMMONS -> PlaceImageSource.Commons
            },
            thumbUrl = image.thumbUrl,
            displayUrl = image.displayUrl,
            width = image.width?.toInt(),
            height = image.height?.toInt(),
            credit = image.credit?.let { ImageCredit(it.author, it.title, it.license, it.licenseUrl, it.sourceUrl) },
            uploader = image.uploader?.toUser(),
        )
    },
    addedBy = addedBy?.toUser(),
    isFromOsm = source == PlaceDetailDto.Source.OSM,
    address = address,
    tripCount = tripCount.toInt(),
    tripCovers = tripCovers.orEmpty(),
    isSpot = isSpot == true,
    spotDeleted = spotDeleted == true,
    pin = MapPlace(
        id = id,
        name = name,
        category = PlaceCategory(category),
        location = GeoPoint(location.lat, location.lng),
        isPindover = isPindover,
        hotCount = hotCount.toInt(),
        prominence = prominence.toInt(),
        coverImageId = coverImageId,
        coverThumbUrl = coverThumbUrl,
        brand = brand?.toBrand(api),
        isNew = isNew == true,
        isMine = isMine == true,
    ),
    hotByMe = hotByMe,
    showsHot = showsHot == true,
    canMarkHot = canMarkHot == true,
    description = description,
    mySpot = mySpot?.toMySpot(),
    approved = approved == true,
    hot = hot == true,
    community = community == true,
    commentCount = commentCount?.toInt() ?: 0,
    canAddPhotos = canAddPhotos != false,
    realQuestion = realQuestion?.let { RealQuestion(canVote = it.canVote, myVote = it.myVote) },
)

/** My own hidden photo, trip or stop: why and its appeal, as the server says (it sends it to me only). */
internal fun HiddenInfoDto.toHidden() = HiddenInfo(
    reason = reason,
    appeal = when (appealStatus) {
        HiddenInfoDto.AppealStatus.OPEN -> AppealStatus.OPEN
        HiddenInfoDto.AppealStatus.UPHELD -> AppealStatus.UPHELD
        HiddenInfoDto.AppealStatus.RESTORED -> AppealStatus.RESTORED
        null -> null
    },
)
