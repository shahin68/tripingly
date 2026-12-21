package com.pindover.core.designsystem.component

import com.pindover.core.model.config.ConfigItem
import com.pindover.core.model.social.ReportTarget
import kotlin.test.Test
import kotlin.test.assertEquals

class ReportReasonsTest {

    private val reasons = listOf(
        ConfigItem("spam", "Spam"),
        ConfigItem("fake_place", "Not a real place", targets = setOf("place")),
        ConfigItem("nudity", "Nudity", targets = setOf("photo", "place_image")),
    )

    @Test
    fun aSpot_listsItsOwnReasons_andTheOnesForEveryTarget() {
        assertEquals(listOf("spam", "fake_place"), reasons.forTarget(ReportTarget.Place).map { it.key })
    }

    @Test
    fun aComment_neverSeesAnotherTargetsReasons() {
        assertEquals(listOf("spam"), reasons.forTarget(ReportTarget.Comment).map { it.key })
    }
}
