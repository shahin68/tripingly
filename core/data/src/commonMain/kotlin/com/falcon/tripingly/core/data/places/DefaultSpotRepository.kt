package com.falcon.tripingly.core.data.places

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.common.result.map
import com.falcon.tripingly.core.data.social.toPublicTrip
import com.falcon.tripingly.core.data.trips.hasCode
import com.falcon.tripingly.core.data.trips.toDto
import com.falcon.tripingly.core.data.trips.toUser
import com.falcon.tripingly.core.model.Page
import com.falcon.tripingly.core.model.place.AppealTarget
import com.falcon.tripingly.core.model.place.GeoBounds
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.place.NewSpot
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.place.PlaceDetails
import com.falcon.tripingly.core.model.place.ProfileSpot
import com.falcon.tripingly.core.model.place.SimilarSpot
import com.falcon.tripingly.core.model.place.SpotEdit
import com.falcon.tripingly.core.model.social.PublicTrip
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.network.ApiConfig
import com.falcon.tripingly.core.network.model.AppealTokenDto
import com.falcon.tripingly.core.network.model.CreateAppealDto
import com.falcon.tripingly.core.network.model.CreateSpotDto
import com.falcon.tripingly.core.network.model.ProfileSpotPageDto
import com.falcon.tripingly.core.network.model.PublishSpotDto
import com.falcon.tripingly.core.network.model.SimilarSpotsBodyDto
import com.falcon.tripingly.core.network.model.StopSpotDto
import com.falcon.tripingly.core.network.model.SuspensionAppealDto
import com.falcon.tripingly.core.network.model.UpdateSpotDto
import com.falcon.tripingly.core.network.model.VoteSpotDto
import com.falcon.tripingly.core.network.realtime.RealtimeClient
import com.falcon.tripingly.core.network.realtime.RealtimeEvent
import com.falcon.tripingly.core.network.spots.SpotsApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class DefaultSpotRepository(
    private val api: SpotsApi,
    private val apiConfig: ApiConfig,
    realtime: RealtimeClient,
    /** Keeps the cache in step with spot changes for as long as the app runs. */
    scope: CoroutineScope,
) : SpotRepository {

    /**
     * My appeals and deletes sent from this device: the server sends no event for an appeal, and its spot then shows
     * Appealed; a delete's event may come after the lists that show it ask again.
     */
    private val sentHere = MutableSharedFlow<String>(extraBufferCapacity = 8)

    override val changes: Flow<String> = merge(realtime.events.filterIsInstance<RealtimeEvent.SpotChanged>().map { it.placeId }, sentHere)

    private val appealedHere = MutableSharedFlow<AppealTarget>(extraBufferCapacity = 8)
    override val appealed: Flow<AppealTarget> = appealedHere

    /** My spots the server sent this session, by id, for [cachedMyPinsIn]. */
    private val myPins = MutableStateFlow<Map<String, MapPlace>>(emptyMap())

    init {
        // A spot that changed (renamed, moved, deleted) isn't shown from the cache: the next answer brings it as it is now.
        scope.launch { changes.collect { placeId -> myPins.update { it - placeId } } }
    }

    override suspend fun similar(name: String, at: GeoPoint, excludePlaceId: String?): AppResult<List<SimilarSpot>, DataError.Network> =
        api.similar(SimilarSpotsBodyDto(name = name.trim(), location = at.toDto(), excludePlaceId = excludePlaceId)).map { response ->
            response.matches.map { match ->
                SimilarSpot(
                    place = MapPlace(
                        id = match.id,
                        name = match.name,
                        category = PlaceCategory(match.category),
                        location = GeoPoint(match.location.lat, match.location.lng),
                        isTripinly = match.isTripinly,
                        hotCount = match.hotCount.toInt(),
                        prominence = match.prominence.toInt(),
                        coverImageId = match.coverImageId,
                        coverThumbUrl = match.coverThumbUrl,
                        brand = match.brand?.toBrand(apiConfig),
                        isNew = match.isNew == true,
                        isMine = match.isMine == true,
                    ),
                    description = match.description,
                    photoThumbUrls = match.photoThumbUrls,
                    tripCount = match.tripCount.toInt(),
                    isMine = match.isMine == true,
                    isSpot = match.isSpot != false,
                    addedBy = match.addedBy?.toUser(),
                )
            }
        }

    override suspend fun create(spot: NewSpot, confirmed: Boolean): AppResult<PlaceDetails, DataError.Network> =
        api.create(
            CreateSpotDto(
                name = spot.name.trim(),
                category = spot.category.key,
                location = spot.location.toDto(),
                description = spot.description?.trim()?.ifEmpty { null },
                confirmed = confirmed.takeIf { it },
            ),
        ).map { it.toPlaceDetails(apiConfig) }

    override suspend fun fromStop(markerId: String, spot: NewSpot, confirmed: Boolean): AppResult<PlaceDetails, DataError.Network> =
        api.fromStop(
            markerId,
            StopSpotDto(
                name = spot.name.trim(),
                category = spot.category.key,
                description = spot.description?.trim()?.ifEmpty { null },
                confirmed = confirmed.takeIf { it },
            ),
        ).map { it.toPlaceDetails(apiConfig) }

    override suspend fun publish(placeId: String, confirmed: Boolean): AppResult<PlaceDetails, DataError.Network> =
        api.publish(placeId, PublishSpotDto(confirmed = confirmed)).map { it.toPlaceDetails(apiConfig) }

    override suspend fun vote(placeId: String, real: Boolean): AppResult<PlaceDetails, DataError.Network> =
        api.vote(placeId, VoteSpotDto(real = real)).map { it.toPlaceDetails(apiConfig) }

    /** Others keep the spot: lists and open details reload, as after a delete. */
    override suspend fun leave(placeId: String): AppResult<Unit, DataError.Network> =
        api.leave(placeId).also { if (it is AppResult.Success) sentHere.tryEmit(placeId) }

    override suspend fun edit(placeId: String, edit: SpotEdit): AppResult<PlaceDetails, DataError.Network> =
        api.update(
            placeId,
            UpdateSpotDto(
                name = edit.name?.trim(),
                category = edit.category?.key,
                description = edit.description?.trim(),
                confirmed = edit.confirmed.takeIf { it },
            ),
        ).map { it.toPlaceDetails(apiConfig) }

    override suspend fun delete(placeId: String): AppResult<Unit, DataError.Network> =
        api.delete(placeId).also { if (it is AppResult.Success) sentHere.tryEmit(placeId) }

    override suspend fun trips(placeId: String, cursor: String?, tripId: String?): AppResult<Page<PublicTrip>, DataError.Network> =
        api.trips(placeId, cursor, PAGE_SIZE, tripId).map { page -> Page(page.items.map { it.toPublicTrip() }, page.nextCursor) }

    override suspend fun mySpots(cursor: String?): AppResult<Page<ProfileSpot>, DataError.Network> =
        api.mySpots(cursor, PAGE_SIZE).map { it.toSpots() }

    override suspend fun myPinsIn(bounds: GeoBounds): AppResult<List<MapPlace>, DataError.Network> =
        api.mySpotsInView(bounds.run { "$west,$south,$east,$north" })
            .map { response -> response.places.map { it.toMapPlace(apiConfig) } }
            .also { result ->
                // The answer replaces what was kept in these bounds: a spot no longer there (deleted, moved away) goes.
                if (result is AppResult.Success) myPins.update { kept -> kept.filterValues { it.location !in bounds } + result.data.associateBy { it.id } }
            }

    override fun cachedMyPinsIn(bounds: GeoBounds): List<MapPlace> = myPins.value.values.filter { it.location in bounds }

    override fun forgetMyPins() {
        myPins.value = emptyMap()
    }

    override suspend fun spotsOf(username: String, cursor: String?): AppResult<Page<ProfileSpot>, DataError.Network> =
        api.spotsOf(username, cursor, PAGE_SIZE).map { it.toSpots() }

    override suspend fun appeal(target: AppealTarget, message: String?): AppResult<Unit, DataError.Network> =
        api.appeal(
            CreateAppealDto(
                targetType = when (target) {
                    is AppealTarget.Spot -> CreateAppealDto.TargetType.PLACE
                    is AppealTarget.Photo -> CreateAppealDto.TargetType.PHOTO
                    is AppealTarget.Trip -> CreateAppealDto.TargetType.TRIP
                    is AppealTarget.Stop -> CreateAppealDto.TargetType.MARKER
                    is AppealTarget.Comment -> CreateAppealDto.TargetType.COMMENT
                },
                targetId = target.id,
                message = message?.trim()?.ifEmpty { null },
            ),
        ).map { }.also {
            // Sent now, or earlier on another device: the server sends no event for an appeal, so what shows it reloads from here.
            val sent = it is AppResult.Success || (it is AppResult.Error && it.error.hasCode(SpotErrorCodes.ALREADY_APPEALED))
            if (sent) {
                appealedHere.tryEmit(target)
                if (target is AppealTarget.Spot) sentHere.tryEmit(target.id)
            }
        }

    override suspend fun appealSuspension(appealToken: String, message: String?): AppResult<Unit, DataError.Network> =
        api.appealSuspension(SuspensionAppealDto(appealToken = appealToken, message = message?.trim()?.ifEmpty { null })).map { }

    override suspend fun deleteSuspendedAccount(appealToken: String): AppResult<Unit, DataError.Network> =
        api.deleteSuspended(AppealTokenDto(appealToken = appealToken)).map { }

    private fun ProfileSpotPageDto.toSpots() = Page(
        items = items.map { spot ->
            ProfileSpot(
                place = MapPlace(
                    id = spot.id,
                    name = spot.name,
                    category = PlaceCategory(spot.category),
                    location = GeoPoint(spot.location.lat, spot.location.lng),
                    isTripinly = spot.isTripinly,
                    hotCount = spot.hotCount.toInt(),
                    prominence = spot.prominence.toInt(),
                    coverImageId = spot.coverImageId,
                    coverThumbUrl = spot.coverThumbUrl,
                    brand = spot.brand?.toBrand(apiConfig),
                    isNew = spot.isNew,
                    isMine = spot.isMine == true,
                ),
                mySpot = spot.mySpot?.toMySpot(),
                madeAt = spot.madeAt,
                tripTitle = spot.tripTitle,
                moreTrips = spot.moreTrips == true,
                isHot = spot.isHot,
            )
        },
        nextCursor = nextCursor,
    )

    private companion object {
        const val PAGE_SIZE = 20
    }
}
