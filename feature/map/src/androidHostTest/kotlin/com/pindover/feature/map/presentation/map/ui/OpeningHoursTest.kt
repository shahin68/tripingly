package com.pindover.feature.map.presentation.map.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import com.pindover.core.designsystem.theme.PindoverTheme
import com.pindover.core.model.place.DayHours
import com.pindover.core.model.place.OpeningHours
import kotlin.test.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A place's opening hours in its details: the days with their hours, else the text, else nothing at all. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class OpeningHoursTest {

    @Test
    fun `opening hours show their days or their text, and nothing without any`() = runComposeUiTest {
        var openingHours: OpeningHours? by mutableStateOf(OpeningHours(listOf(DayHours("Mon – Fri", listOf("07:15 – 13:30", "15:30 – 20:00")), DayHours("Sat – Sun", listOf("Closed")))))
        setContent { PindoverTheme { PlaceFacts(addedBy = null, openingHours = openingHours, website = null, onOpenProfile = {}) } }

        onNodeWithText("Opening hours").assertIsDisplayed()
        // The days and their hours are read out together.
        onNode(hasText("Mon – Fri") and hasText("07:15 – 13:30\n15:30 – 20:00")).assertIsDisplayed()
        onNode(hasText("Sat – Sun") and hasText("Closed")).assertIsDisplayed()

        openingHours = OpeningHours(text = "Mon – Sun 06:30 – sunset\nPublic holidays closed")
        waitForIdle()
        onNodeWithText("Opening hours").assertIsDisplayed()
        onNodeWithText("Mon – Sun 06:30 – sunset\nPublic holidays closed").assertIsDisplayed()
        onNodeWithText("Mon – Fri").assertDoesNotExist()

        openingHours = null
        waitForIdle()
        onNodeWithText("Opening hours").assertDoesNotExist()
    }
}
