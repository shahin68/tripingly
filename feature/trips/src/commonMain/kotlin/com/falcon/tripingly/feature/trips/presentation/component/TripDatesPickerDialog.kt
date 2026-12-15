package com.falcon.tripingly.feature.trips.presentation.component

import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DateRangePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.falcon.tripingly.core.common.util.DateUtils
import com.falcon.tripingly.core.designsystem.component.LocalTripMaxDays
import com.falcon.tripingly.core.designsystem.component.PickerDialog
import com.falcon.tripingly.core.designsystem.component.rememberHaptics
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.feature.trips.generated.resources.Res
import com.falcon.tripingly.feature.trips.generated.resources.common_ok
import com.falcon.tripingly.feature.trips.generated.resources.create_trip_picker_headline
import com.falcon.tripingly.feature.trips.generated.resources.create_trip_picker_max_days
import com.falcon.tripingly.feature.trips.generated.resources.create_trip_picker_title
import kotlinx.coroutines.flow.drop
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

/**
 * A trip's date range picker (New trip, Reschedule), from today on. Once a start is picked, the days past the longest
 * trip ([LocalTripMaxDays], `tripMaxDays` from `GET /me`, higher with Pro) grey out until the end is picked (Shahin, 2026-12-01). OK
 * hands back the picked range (the end is null when only one day was tapped); Cancel keeps the dates as they were.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TripDatesPickerDialog(
    initialStartDate: LocalDate?,
    initialEndDate: LocalDate?,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate?, LocalDate?) -> Unit,
    title: StringResource = Res.string.create_trip_picker_title,
    headline: StringResource = Res.string.create_trip_picker_headline,
) {
    val today = DateUtils.today()
    val maxDays = LocalTripMaxDays.current
    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = initialStartDate?.toEpochMillis(),
        initialSelectedEndDateMillis = initialEndDate?.toEpochMillis(),
        selectableDates = TripDays(firstDay = today, lastDay = null),
    )
    // The picker remembers each day's enabled state by its SelectableDates, so a new start gives it a new one.
    val start = state.selectedStartDateMillis?.takeIf { state.selectedEndDateMillis == null }?.toLocalDate()
    val limited = remember(state, start, maxDays) {
        LimitedRange(state, TripDays(firstDay = today, lastDay = start?.plus(maxDays - 1, DateTimeUnit.DAY)))
    }
    // A tick as each end of the range is picked.
    val haptics = rememberHaptics()
    LaunchedEffect(state) { snapshotFlow { state.selectedStartDateMillis to state.selectedEndDateMillis }.drop(1).collect { haptics.tick() } }

    PickerDialog(
        title = stringResource(title),
        confirmLabel = stringResource(Res.string.common_ok),
        onConfirm = { onConfirm(state.selectedStartDateMillis?.toLocalDate(), state.selectedEndDateMillis?.toLocalDate()) },
        onDismiss = onDismiss,
        scrolls = true,
        header = {
            Text(stringResource(headline), style = MaterialTheme.typography.bodyMedium)
            Text(
                pluralStringResource(Res.plurals.create_trip_picker_max_days, maxDays, maxDays),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    ) {
        DateRangePicker(
            state = limited,
            title = null,
            headline = null,
            showModeToggle = false,
            colors = DatePickerDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                // The band between the picked days, seen in light and dark (Material's secondary container is the
                // dialog's own colour in light mode; Shahin, 2026-12-01).
                dayInSelectionRangeContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = RangeBandAlpha),
                dayInSelectionRangeContentColor = MaterialTheme.colorScheme.onSurface,
            ),
        )
    }
}

/** Days from [firstDay], up to [lastDay] when there is one. */
@OptIn(ExperimentalMaterial3Api::class)
private class TripDays(private val firstDay: LocalDate, private val lastDay: LocalDate?) : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean =
        utcTimeMillis.toLocalDate().let { it >= firstDay && (lastDay == null || it <= lastDay) }

    override fun isSelectableYear(year: Int): Boolean = year >= firstDay.year
}

/** [state], with [selectableDates] in place of its own. */
@OptIn(ExperimentalMaterial3Api::class)
private class LimitedRange(state: DateRangePickerState, override val selectableDates: SelectableDates) : DateRangePickerState by state

private fun LocalDate.toEpochMillis(): Long = atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()

private fun Long.toLocalDate(): LocalDate = Instant.fromEpochMilliseconds(this).toLocalDateTime(TimeZone.UTC).date

private const val RangeBandAlpha = 0.16f

/** Nothing picked yet, and a long weekend from today. */
internal class TripDatesPreviewStates : PreviewParameterProvider<Pair<LocalDate?, LocalDate?>> {
    override val values = sequenceOf(null to null, DateUtils.today().let { it to it.plus(3, DateTimeUnit.DAY) })
}

@Preview
@Composable
private fun TripDatesPickerDialogPreview(@PreviewParameter(TripDatesPreviewStates::class) dates: Pair<LocalDate?, LocalDate?>) {
    TripinglyTheme {
        TripDatesPickerDialog(initialStartDate = dates.first, initialEndDate = dates.second, onDismiss = {}, onConfirm = { _, _ -> })
    }
}

@Preview
@Composable
private fun TripDatesPickerDialogDarkPreview() {
    TripinglyTheme(darkTheme = true) {
        CompositionLocalProvider(LocalTripMaxDays provides 31) {
            val today = DateUtils.today()
            TripDatesPickerDialog(initialStartDate = today, initialEndDate = today.plus(5, DateTimeUnit.DAY), onDismiss = {}, onConfirm = { _, _ -> })
        }
    }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun TripDatesPickerDialogLandscapePreview() {
    TripinglyTheme(darkTheme = true) {
        TripDatesPickerDialog(initialStartDate = null, initialEndDate = null, onDismiss = {}, onConfirm = { _, _ -> })
    }
}
