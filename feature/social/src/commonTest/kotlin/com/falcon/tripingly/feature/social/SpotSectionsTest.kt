package com.falcon.tripingly.feature.social

import com.falcon.tripingly.core.model.place.ProfileSpot
import com.falcon.tripingly.core.model.place.SpotState
import com.falcon.tripingly.feature.social.presentation.profile.ProfileSpotsViewModel
import com.falcon.tripingly.feature.social.presentation.profile.SpotListRow
import com.falcon.tripingly.feature.social.presentation.profile.SpotSection
import com.falcon.tripingly.feature.social.presentation.profile.previewSpots
import com.falcon.tripingly.feature.social.presentation.profile.section
import com.falcon.tripingly.feature.social.presentation.profile.sectionTitles
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.collections.immutable.persistentListOf

class SpotSectionsTest {

    private val hot = previewSpots.first { it.mySpot?.state == SpotState.HOT }
    private val new = previewSpots.first { it.mySpot?.state == SpotState.NEW }
    private val publicSpot = previewSpots.first { it.mySpot?.state == SpotState.PUBLIC }
    private val hidden = previewSpots.first { it.mySpot?.state == SpotState.HIDDEN }
    private val priv = previewSpots.first { it.mySpot?.state == SpotState.PRIVATE }

    private fun titles(spots: List<ProfileSpot>) = sectionTitles(spots)

    @Test
    fun aTitleOnlyWhereTheStateChanges() {
        assertEquals(
            listOf(SpotSection.HOT, null, SpotSection.NEW, SpotSection.PUBLIC, SpotSection.HIDDEN, SpotSection.PRIVATE, null),
            titles(listOf(hot, hot, new, publicSpot, hidden, priv, priv)),
        )
    }

    @Test
    fun aNextPageOfTheSameStateGetsNoSecondTitle() {
        // Page 1 all hot, page 2 starts with more hot spots: the list just grows, the title stays where it was.
        val page1 = List(20) { hot }
        val page2 = List(4) { hot } + new + priv
        val all = titles(page1 + page2)
        assertEquals(SpotSection.HOT, all[0])
        assertEquals(List(23) { null }, all.subList(1, 24))
        assertEquals(listOf(SpotSection.NEW, SpotSection.PRIVATE), all.subList(24, 26))
    }

    @Test
    fun newSpotsInTheirLastDaysJoinTheirSection() {
        val noticed = new.copy(mySpot = new.mySpot?.copy(state = SpotState.NOTICED))
        val almost = new.copy(mySpot = new.mySpot?.copy(state = SpotState.ALMOST))
        assertEquals(listOf(SpotSection.NEW, null, null), titles(listOf(new, noticed, almost)))
        // Hidden spots have their own title, never "Public" (the server sorts them between public and private).
        assertEquals(listOf(SpotSection.PUBLIC, SpotSection.HIDDEN, null), titles(listOf(publicSpot, hidden, hidden)))
    }

    @Test
    fun aSpotChangedInPlaceNeverGivesASectionASecondTitle() {
        // Flames make a public spot hot where it is, until the list loads again.
        val gotHot = publicSpot.copy(mySpot = publicSpot.mySpot?.copy(state = SpotState.HOT))
        assertEquals(listOf(SpotSection.HOT, SpotSection.NEW, SpotSection.PUBLIC, null, null), titles(listOf(hot, new, publicSpot, gotHot, publicSpot)))
    }

    @Test
    fun someoneElsesSpotHasNoSection() {
        assertNull(hot.copy(mySpot = null).section())
        assertEquals(listOf(null, null), titles(listOf(hot.copy(mySpot = null), new.copy(mySpot = null))))
    }

    @Test
    fun theStateGivesEachSpotTheTitleItStarts() {
        // One list row per spot, title and spot together, so they move as one.
        val state = ProfileSpotsViewModel.State(spots = persistentListOf(hot, hot, new))
        assertEquals(listOf(SpotListRow(hot, SpotSection.HOT), SpotListRow(hot, null), SpotListRow(new, SpotSection.NEW)), state.rows)
    }
}
