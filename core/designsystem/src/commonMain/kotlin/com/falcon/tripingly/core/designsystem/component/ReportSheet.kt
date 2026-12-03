package com.falcon.tripingly.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.generated.resources.Res
import com.falcon.tripingly.core.designsystem.generated.resources.report_details
import com.falcon.tripingly.core.designsystem.generated.resources.report_question_comment
import com.falcon.tripingly.core.designsystem.generated.resources.report_question_marker
import com.falcon.tripingly.core.designsystem.generated.resources.report_question_photo
import com.falcon.tripingly.core.designsystem.generated.resources.report_question_place
import com.falcon.tripingly.core.designsystem.generated.resources.report_question_trip
import com.falcon.tripingly.core.designsystem.generated.resources.report_question_user
import com.falcon.tripingly.core.designsystem.generated.resources.report_send
import com.falcon.tripingly.core.designsystem.generated.resources.report_title_comment
import com.falcon.tripingly.core.designsystem.generated.resources.report_title_marker
import com.falcon.tripingly.core.designsystem.generated.resources.report_title_named
import com.falcon.tripingly.core.designsystem.generated.resources.report_title_photo
import com.falcon.tripingly.core.designsystem.generated.resources.report_title_place
import com.falcon.tripingly.core.designsystem.generated.resources.report_title_trip
import com.falcon.tripingly.core.designsystem.generated.resources.report_title_user
import com.falcon.tripingly.core.designsystem.generated.resources.text_count
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.config.ConfigItem
import com.falcon.tripingly.core.model.social.ReportTarget
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Why something can be reported: the server's list, labelled in the app's language, provided once at the app's root. */
val LocalReportReasons = staticCompositionLocalOf { emptyList<ConfigItem>() }

/** The reasons that fit [target]: a reason without targets fits every target. */
internal fun List<ConfigItem>.forTarget(target: ReportTarget) = filter { it.targets?.contains(target.key) != false }

/** The server's longest report note (`reportNoteMaxChars` from app-config), provided once at the app's root. */
val LocalReportNoteMaxChars = staticCompositionLocalOf { 1000 }

/**
 * The one report sheet for a person, trip, stop, photo, comment or spot (board 5 of the spots flow, Shahin 2026-11-29):
 * "Report [name]" (or "Report spot" without one) and what's wrong with it, the server's reasons for [target] ("Not a
 * real place" only for a spot), an optional note with its count and Send report, off until a reason is picked. It slides up while
 * [target] is set and down once it is null. The note's text ([details]) is held by the screen's view model, which reads
 * it when [onReport] sends the report and clears it when the sheet closes; while [isSending] the sheet stays.
 */
@Composable
fun ReportSheet(
    target: ReportTarget?,
    details: TextFieldState?,
    onReport: (reason: String) -> Unit,
    onDismiss: () -> Unit,
    isSending: Boolean = false,
    name: String? = null,
) {
    AppBottomSheet(value = target?.let { Report(it, details, name) }, onDismiss = onDismiss, dismissEnabled = !isSending) { report, close ->
        ReportContent(report.target, report.details ?: rememberTextFieldState(), report.name, isSending, onReport, onClose = close)
    }
}

private data class Report(val target: ReportTarget, val details: TextFieldState?, val name: String?)

@Composable
internal fun ReportContent(target: ReportTarget, details: TextFieldState, name: String?, isSending: Boolean, onReport: (String) -> Unit, onClose: () -> Unit) {
    var reason by rememberSaveable(target) { mutableStateOf<String?>(null) }
    val haptics = rememberHaptics()
    Box {
        Column(Modifier.fillMaxWidth().padding(bottom = MaterialTheme.spacing.large)) {
            SheetHeader(
                title = name?.let { stringResource(Res.string.report_title_named, it) } ?: stringResource(target.title),
                subtitle = stringResource(target.question),
                onClose = onClose,
                closeEnabled = !isSending,
            )
            // Its own height limit, as in every popup on iOS (07-architecture.md).
            val scroll = rememberScrollState()
            Column(
                Modifier.weight(1f, fill = false).heightIn(max = ReportListMaxHeight).verticalFadingEdge(scroll).verticalScroll(scroll).padding(horizontal = MaterialTheme.spacing.large),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
            ) {
                Column(Modifier.selectableGroup()) {
                    LocalReportReasons.current.forTarget(target).forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .selectable(selected = reason == option.key, enabled = !isSending, role = Role.RadioButton) {
                                    if (reason != option.key) haptics.tick()
                                    reason = option.key
                                }
                                .heightIn(min = ReportReasonHeight),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
                        ) {
                            RadioButton(selected = reason == option.key, onClick = null, enabled = !isSending)
                            Text(option.label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                val maxChars = LocalReportNoteMaxChars.current
                Column {
                    AppTextField(
                        state = details,
                        placeholder = stringResource(Res.string.report_details),
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isSending,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 4),
                        inputTransformation = InputTransformation.maxLength(maxChars),
                    )
                    // Its count, as under an appeal's message (board 7).
                    Text(
                        stringResource(Res.string.text_count, details.text.length, maxChars),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.End).padding(end = MaterialTheme.spacing.extraSmall),
                    )
                }
            }
            PrimaryButton(
                text = stringResource(Res.string.report_send),
                onClick = { reason?.let(onReport) },
                enabled = reason != null && !isSending,
                isLoading = isSending,
                modifier = Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.spacing.large).padding(top = MaterialTheme.spacing.medium),
            )
        }
        MessageBannerHost(Modifier.align(Alignment.TopCenter))
    }
}

private val ReportTarget.title: StringResource
    get() = when (this) {
        ReportTarget.User -> Res.string.report_title_user
        ReportTarget.Trip -> Res.string.report_title_trip
        ReportTarget.Marker -> Res.string.report_title_marker
        ReportTarget.Photo, ReportTarget.PlaceImage -> Res.string.report_title_photo
        ReportTarget.Comment -> Res.string.report_title_comment
        ReportTarget.Place -> Res.string.report_title_place
    }

private val ReportTarget.question: StringResource
    get() = when (this) {
        ReportTarget.User -> Res.string.report_question_user
        ReportTarget.Trip -> Res.string.report_question_trip
        ReportTarget.Marker -> Res.string.report_question_marker
        ReportTarget.Photo, ReportTarget.PlaceImage -> Res.string.report_question_photo
        ReportTarget.Comment -> Res.string.report_question_comment
        ReportTarget.Place -> Res.string.report_question_place
    }

@Composable
private fun ReportSheetPreview(target: ReportTarget, name: String?, darkTheme: Boolean) {
    TripinglyTheme(darkTheme = darkTheme) {
        CompositionLocalProvider(LocalReportReasons provides PreviewReportReasons) {
            Column(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)) {
                ReportContent(target, rememberTextFieldState(), name, isSending = false, onReport = {}, onClose = {})
            }
        }
    }
}

@Preview
@Composable
private fun ReportSpotSheetPreview() = ReportSheetPreview(ReportTarget.Place, "Benchie", darkTheme = false)

@Preview
@Composable
private fun ReportTripSheetDarkPreview() = ReportSheetPreview(ReportTarget.Trip, null, darkTheme = true)

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun ReportSheetLandscapePreview() = ReportSheetPreview(ReportTarget.Comment, null, darkTheme = false)

private val ReportListMaxHeight = 480.dp

/** A reason row's height, its whole touch area: 4dp more than its text and radio with the old 4dp padding (Shahin, 2026-12-01), so the list barely grows. */
private val ReportReasonHeight = 36.dp

private val PreviewReportReasons = listOf(
    ConfigItem("spam", "Spam or advertising"),
    ConfigItem("not_a_place", "Fake or wrong place", targets = setOf("place")),
    ConfigItem("harassment", "Harassment or hate"),
    ConfigItem("other", "Something else"),
)
