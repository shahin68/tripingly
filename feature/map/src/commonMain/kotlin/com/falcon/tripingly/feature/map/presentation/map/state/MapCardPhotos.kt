package com.falcon.tripingly.feature.map.presentation.map.state

import com.falcon.tripingly.core.common.result.onError
import com.falcon.tripingly.core.data.photos.PhotoRepository
import com.falcon.tripingly.core.data.social.SocialRepository
import com.falcon.tripingly.core.model.photo.PhotoOwner
import com.falcon.tripingly.core.model.social.PlaceLiveChange
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The open card's photos, which its photo swipes through (Shahin, 2026-11-14): a stop's trip album, then its place's
 * public album and Commons images (2026-12-13), or a place's public album, ranked by the server, the same photos as its
 * Photos sheet. A place's pin cover still needs enough likes; only the card shows them all. Asked for once per stop or
 * place, the first time its card opens (an address from search has none), and a place's again when someone else changes
 * its public album while its card shows; the photos are the repository's, so uploads, deletes and likes in the sheet
 * show on the card too.
 */
internal class MapCardPhotos(
    private val context: MapContext,
    private val photoRepository: PhotoRepository,
    private val socialRepository: SocialRepository,
) {
    private val asked = mutableSetOf<PhotoOwner>()

    init {
        context.whileShown {
            context.model.map { it.selection?.photoOwner() }
                .distinctUntilChanged()
                .collectLatest { owner ->
                    if (owner == null) return@collectLatest
                    if (asked.add(owner)) context.scope.launch { photoRepository.loadPhotos(owner).onError { asked -= owner } }
                    coroutineScope {
                        // A place's public album is live while its card shows: someone's new photo comes in (Shahin, 2026-12-13).
                        if (owner is PhotoOwner.Place) launch {
                            socialRepository.placeChanges(owner.placeId)
                                .filter { it == PlaceLiveChange.Photos || it == PlaceLiveChange.All }
                                .conflate()
                                .collect { photoRepository.loadPhotos(owner) }
                        }
                        photoRepository.photos(owner).filterNotNull().collect { photos ->
                            context.update { it.copy(cardPhotos = it.cardPhotos + (owner to photos)) }
                        }
                    }
                }
        }
    }

    private fun Selection.photoOwner(): PhotoOwner? = when {
        !isCardShown -> null
        this is Selection.Stop -> PhotoOwner.Stop(markerId)
        this is Selection.Place && address == null -> PhotoOwner.Place(place.id)
        else -> null
    }
}
