package com.example.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AttachmentStorage
import com.example.data.DeviceCalendarExporter
import com.example.domain.ProfessionalToolsEngine
import com.example.domain.RecurrenceType
import com.example.domain.SmartEventParser
import com.example.model.AppDate
import com.example.model.AppTime
import com.example.model.CalendarEvent
import com.example.model.ChecklistItem
import com.example.model.EventAlertRule
import com.example.model.EventAttachment
import com.example.model.EventCategory
import com.example.model.SchoolScheduleSettings
import com.example.ui.EventShareHelper
import com.example.ui.components.GlassHairlineDivider
import com.example.ui.components.GlassPrimaryCtaPill
import com.example.ui.components.GlassWaveBarsIndicator
import com.example.ui.components.LiquidGlassOverlayBox
import com.example.ui.components.LocalLiquidGlassState
import com.example.ui.components.glassSwitchColors
import com.example.ui.components.liquidGlassSurface
import com.example.ui.components.liquidJelly
import com.example.ui.components.luminousColor
import com.example.ui.components.transparentGlassFilterChipBorder
import com.example.ui.components.transparentGlassFilterChipColors
import com.example.ui.theme.GlassError
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import java.util.UUID

private enum class AlertEditMode {
    DEFAULT,
    CUSTOM,
    DISABLED
}

private fun defaultAlertRulesFor(
    schedule: SchoolScheduleSettings,
    category: EventCategory,
    allDay: Boolean
): List<EventAlertRule> = schedule.effectiveAlertRulesFor(category, allDay)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EventEditorSheet(
    initialDate: AppDate,
    editingEvent: CalendarEvent?,
    schedule: SchoolScheduleSettings,
    knownSubjects: List<String> = emptyList(),
    existingEvents: List<CalendarEvent> = emptyList(),
    onDismiss: () -> Unit,
    onOpenNotificationSettings: () -> Unit = {},
    onSave: (
        eventId: String?,
        title: String,
        category: EventCategory,
        startDate: AppDate,
        endDate: AppDate,
        allDay: Boolean,
        startTime: AppTime?,
        endTime: AppTime?,
        notes: String?,
        completed: Boolean,
        recurrenceType: RecurrenceType,
        recurrenceCount: Int,
        recurrenceWeekdays: List<Int>,
        customAlerts: String?,
        attachments: String?,
        checklist: String?,
        subject: String?,
        grade: Double?
    ) -> Unit,
    onDelete: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val appearance = LocalAppAppearance.current
    val reduceMotion = LocalLiquidGlassState.current.reduceMotion

    val stateKey = editingEvent?.id ?: initialDate.toIsoString()
    var title by remember(stateKey) { mutableStateOf(editingEvent?.title ?: "") }
    var category by remember(stateKey) { mutableStateOf(editingEvent?.categoryEnum ?: EventCategory.GENERAL) }
    var startDate by remember(stateKey) { mutableStateOf(editingEvent?.startAppDate ?: initialDate) }
    var endDate by remember(stateKey) { mutableStateOf(editingEvent?.endAppDate ?: initialDate) }
    var allDay by remember(stateKey) { mutableStateOf(editingEvent?.allDay ?: false) }
    var startTime by remember(stateKey) { mutableStateOf(editingEvent?.startAppTime ?: AppTime(9, 0)) }
    var endTime by remember(stateKey) { mutableStateOf<AppTime?>(editingEvent?.endAppTime) }
    var notes by remember(stateKey) { mutableStateOf(editingEvent?.notes ?: "") }
    val completed = editingEvent?.completed ?: false
    var recurrenceType by remember(stateKey) { mutableStateOf(RecurrenceType.NONE) }
    var recurrenceCount by remember(stateKey) { mutableIntStateOf(3) }
    var recurrenceWeekdays by remember(stateKey) {
        mutableStateOf(setOf((editingEvent?.startAppDate ?: initialDate).dayOfWeek()))
    }
    var recurrenceWeekdaysCustomized by remember(stateKey) { mutableStateOf(false) }
    var subject by remember(stateKey) {
        mutableStateOf(editingEvent?.effectiveSubject().orEmpty())
    }
    var subjectManuallyEdited by remember(stateKey) {
        mutableStateOf(!editingEvent?.subject.isNullOrBlank())
    }
    var checklistItems by remember(stateKey) {
        mutableStateOf(editingEvent?.parsedChecklist() ?: emptyList())
    }
    var newChecklistText by remember(stateKey) { mutableStateOf("") }
    var showChecklistInput by remember(stateKey) {
        mutableStateOf(!editingEvent?.parsedChecklist().isNullOrEmpty())
    }
    var attachments by remember(stateKey) {
        mutableStateOf(editingEvent?.parsedAttachments() ?: emptyList())
    }
    var isImportingAttachment by remember { mutableStateOf(false) }
    var attachmentFeedback by remember { mutableStateOf<String?>(null) }

    val handlePickedUri: (Uri?) -> Unit = { uri ->
        if (uri != null) {
            if (attachments.size >= 6) {
                attachmentFeedback = "Massimo 6 allegati per evento."
            } else {
                isImportingAttachment = true
                attachmentFeedback = null
                scope.launch {
                    val result = AttachmentStorage.importFromUri(context, uri)
                    isImportingAttachment = false
                    result.onSuccess { imported ->
                        attachments = attachments + imported
                    }.onFailure { err ->
                        attachmentFeedback = err.localizedMessage ?: "Impossibile allegare il file."
                    }
                }
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = handlePickedUri
    )
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = handlePickedUri
    )

    val effectiveAllDay = if (category == EventCategory.BIRTHDAY) true else allDay
    val accent = category.luminousColor()

    val existingCustomRules = remember(stateKey) { editingEvent?.customAlertRules() }
    var alertMode by remember(stateKey) {
        mutableStateOf(
            when {
                existingCustomRules == null -> AlertEditMode.DEFAULT
                existingCustomRules.isEmpty() -> AlertEditMode.DISABLED
                else -> AlertEditMode.CUSTOM
            }
        )
    }
    var customRules by remember(stateKey) {
        mutableStateOf(
            existingCustomRules ?: defaultAlertRulesFor(schedule, category, effectiveAllDay)
        )
    }

    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = sheetShape,
        tonalElevation = 0.dp,
        containerColor = Color.Transparent,
        scrimColor = appearance.backgroundDeep.copy(alpha = 0.20f),
        contentColor = TextPrimary,
        dragHandle = null
    ) {
        LiquidGlassOverlayBox(
            accent = accent,
            shape = sheetShape,
            cornerRadius = 28.dp,
            borderWidth = 1.35.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Subtle crystal handle pill
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 2.dp, bottom = 2.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(TextMuted.copy(alpha = 0.45f))
            )

            // Pinned Compact Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingEvent == null) "Nuovo evento" else "Modifica evento",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            val exportPreview = CalendarEvent(
                                id = editingEvent?.id ?: "",
                                title = title.trim().ifBlank { "Evento SmartCalendar" },
                                category = category.name,
                                startDate = startDate.toIsoString(),
                                endDate = endDate.toIsoString(),
                                allDay = effectiveAllDay,
                                startTime = if (effectiveAllDay) null else startTime.formatHHmm(),
                                endTime = if (effectiveAllDay) null else endTime?.formatHHmm(),
                                notes = notes.trim().takeIf { it.isNotEmpty() },
                                completed = completed,
                                recurrenceLabel = editingEvent?.recurrenceLabel,
                                attachments = EventAttachment.encodeList(attachments)
                            )
                            DeviceCalendarExporter.insertSingleEventViaIntent(context, exportPreview)
                        },
                        enabled = title.isNotBlank() || editingEvent != null,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.10f)
                            .testTag("editor_export_samsung_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EventAvailable,
                            contentDescription = "Esporta su Samsung Calendar",
                            tint = if (title.isNotBlank() || editingEvent != null) appearance.tertiaryAccent else TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            val sharePreview = CalendarEvent(
                                id = editingEvent?.id ?: "",
                                title = title.trim().ifBlank { "Evento SmartCalendar" },
                                category = category.name,
                                startDate = startDate.toIsoString(),
                                endDate = endDate.toIsoString(),
                                allDay = effectiveAllDay,
                                startTime = if (effectiveAllDay) null else startTime.formatHHmm(),
                                endTime = if (effectiveAllDay) null else endTime?.formatHHmm(),
                                notes = notes.trim().takeIf { it.isNotEmpty() },
                                completed = completed,
                                recurrenceLabel = editingEvent?.recurrenceLabel,
                                attachments = EventAttachment.encodeList(attachments)
                            )
                            EventShareHelper.shareEvent(context, sharePreview)
                        },
                        enabled = title.isNotBlank() || editingEvent != null,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.10f)
                            .testTag("editor_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Condividi evento",
                            tint = if (title.isNotBlank() || editingEvent != null) appearance.primaryAccent else TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (editingEvent != null) {
                        IconButton(
                            onClick = {
                                onDelete(editingEvent.id)
                                onDismiss()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.10f)
                                .testTag("delete_event_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Elimina evento",
                                tint = GlassError,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Compact body (fits on one screen; scrolls cleanly only if custom alerts or attachments expand)
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .let { if (reduceMotion) it else it.animateContentSize() },
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Unified borderless crystal input card: Title + Note
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            cornerRadius = 18.dp,
                            tintColor = accent,
                            baseAlpha = 0f,
                            highlightAlpha = 0.56f,
                            borderWidth = 0.95.dp
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (title.isEmpty()) {
                                Text(
                                    text = "Titolo evento (es. Verifica di Matematica)...",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = title,
                                onValueChange = { updatedTitle ->
                                    if (updatedTitle.length <= 120) {
                                        title = updatedTitle
                                        if (!subjectManuallyEdited) {
                                            val detected = SmartEventParser.detectSubject(updatedTitle, category)
                                            if (detected != null) {
                                                subject = detected
                                            }
                                        }
                                    }
                                },
                                singleLine = true,
                                cursorBrush = SolidColor(accent),
                                textStyle = TextStyle(
                                    fontFamily = PlusJakartaSansFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 16.sp,
                                    color = TextPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("editor_title_input")
                            )
                        }
                        if (title.isNotEmpty()) {
                            IconButton(
                                onClick = { title = "" },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Pulisci titolo",
                                    tint = TextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    GlassHairlineDivider()

                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (notes.isEmpty()) {
                            Text(
                                text = "Note opzionali (argomenti, aula, pagine...)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = notes,
                            onValueChange = { if (it.length <= 500) notes = it },
                            singleLine = true,
                            cursorBrush = SolidColor(accent),
                            textStyle = TextStyle(
                                fontFamily = PlusJakartaSansFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 14.sp,
                                color = TextSecondary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_notes_input")
                        )
                    }

                    GlassHairlineDivider()

                    // Materia / Subject inline field + quick-picks
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.School,
                                contentDescription = "Materia",
                                tint = appearance.skyHighlight,
                                modifier = Modifier.size(16.dp)
                            )
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (subject.isEmpty()) {
                                    Text(
                                        text = "Materia scolastica (opzionale, es. Matematica)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = subject,
                                    onValueChange = {
                                        if (it.length <= 50) {
                                            subject = it
                                            subjectManuallyEdited = it.isNotBlank()
                                        }
                                    },
                                    singleLine = true,
                                    cursorBrush = SolidColor(appearance.skyHighlight),
                                    textStyle = TextStyle(
                                        fontFamily = PlusJakartaSansFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 14.sp,
                                        color = TextPrimary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("editor_subject_input")
                                )
                            }
                            if (subject.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        subject = ""
                                        subjectManuallyEdited = true
                                    },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Rimuovi materia",
                                        tint = TextMuted,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }

                        if (knownSubjects.isNotEmpty() && subject.isBlank()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                knownSubjects.take(6).forEach { sub ->
                                    EditorGlassPill(
                                        label = sub,
                                        selected = false,
                                        tint = appearance.skyHighlight,
                                        onClick = {
                                            subject = sub
                                            subjectManuallyEdited = true
                                        },
                                        horizontalPadding = 10.dp
                                    )
                                }
                            }
                        }
                    }
                }

                // Equal-width single-row Category crystal pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EventCategory.entries.forEach { cat ->
                        val selected = cat == category
                        val catColor = cat.luminousColor()
                        EditorGlassPill(
                            label = cat.labelItalian,
                            selected = selected,
                            tint = catColor,
                            onClick = {
                                category = cat
                                if (cat == EventCategory.BIRTHDAY) {
                                    allDay = true
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("category_chip_${cat.name}")
                        )
                    }
                }

                // Grouped iOS 27 Date, All-Day & Time crystal card (hairline dividers instead of nested boxes)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            cornerRadius = 18.dp,
                            tintColor = accent,
                            baseAlpha = 0f,
                            borderWidth = 0.95.dp
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CompactDatePill(
                            prefix = "Dal",
                            date = startDate,
                            tint = appearance.primaryAccent,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                DatePickerDialog(
                                    context,
                                    { _, y, m, d ->
                                        val picked = AppDate(y, m + 1, d)
                                        startDate = picked
                                        if (endDate < picked) endDate = picked
                                        if (!recurrenceWeekdaysCustomized) {
                                            recurrenceWeekdays = setOf(picked.dayOfWeek())
                                        }
                                    },
                                    startDate.year,
                                    startDate.month - 1,
                                    startDate.day
                                ).show()
                            }
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(vertical = 8.dp)
                                .width(0.6.dp)
                                .background(GlassWhite.copy(alpha = 0.10f))
                        )
                        CompactDatePill(
                            prefix = "Al",
                            date = endDate,
                            tint = appearance.primaryAccent,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                DatePickerDialog(
                                    context,
                                    { _, y, m, d ->
                                        val picked = AppDate(y, m + 1, d)
                                        endDate = if (picked < startDate) startDate else picked
                                    },
                                    endDate.year,
                                    endDate.month - 1,
                                    endDate.day
                                ).show()
                            }
                        )
                    }

                    GlassHairlineDivider()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (category == EventCategory.BIRTHDAY) {
                                "Giornata intera (compleanno)"
                            } else {
                                "Giornata intera"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Medium
                        )
                        Switch(
                            checked = effectiveAllDay,
                            enabled = category != EventCategory.BIRTHDAY,
                            onCheckedChange = { allDay = it },
                            colors = glassSwitchColors(accent),
                            modifier = Modifier.testTag("editor_all_day_switch")
                        )
                    }

                    if (!effectiveAllDay) {
                        GlassHairlineDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CompactTimePill(
                                prefix = if (endTime == null) "Ore" else "Dalle",
                                timeText = startTime.formatHHmm(),
                                tint = appearance.primaryAccent,
                                isActive = true,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    TimePickerDialog(
                                        context,
                                        { _, h, min ->
                                            val picked = AppTime(h, min)
                                            startTime = picked
                                            val currentEnd = endTime
                                            if (currentEnd != null && currentEnd <= picked) {
                                                endTime = picked.plusMinutes(60)
                                            }
                                        },
                                        startTime.hour,
                                        startTime.minute,
                                        true
                                    ).show()
                                }
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .padding(vertical = 8.dp)
                                    .width(0.6.dp)
                                    .background(GlassWhite.copy(alpha = 0.10f))
                            )
                            CompactEndTimePill(
                                time = endTime,
                                tint = appearance.primaryAccent,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val pickerInitial = endTime ?: startTime.plusMinutes(60)
                                    TimePickerDialog(
                                        context,
                                        { _, h, min ->
                                            val picked = AppTime(h, min)
                                            endTime = if (picked <= startTime) startTime.plusMinutes(30) else picked
                                        },
                                        pickerInitial.hour,
                                        pickerInitial.minute,
                                        true
                                    ).show()
                                },
                                onClear = { endTime = null }
                            )
                        }
                    }
                }

                val effectiveAllDayForConflict = allDay || category == EventCategory.BIRTHDAY
                val timeConflicts = remember(
                    startDate,
                    startTime,
                    endTime,
                    effectiveAllDayForConflict,
                    editingEvent?.id,
                    existingEvents,
                    schedule
                ) {
                    if (effectiveAllDayForConflict) {
                        emptyList()
                    } else {
                        ProfessionalToolsEngine.findTimeConflicts(
                            date = startDate,
                            startTime = startTime,
                            endTime = endTime,
                            excludeEventId = editingEvent?.id,
                            events = existingEvents,
                            schedule = schedule
                        )
                    }
                }
                val freeSlotSuggestions = remember(
                    timeConflicts,
                    startDate,
                    startTime,
                    endTime,
                    existingEvents,
                    schedule,
                    editingEvent?.id
                ) {
                    if (timeConflicts.isEmpty()) {
                        emptyList()
                    } else {
                        val dur = endTime?.let { AppTime.durationMinutes(startTime, it) }?.coerceIn(30, 120) ?: 60
                        ProfessionalToolsEngine.suggestFreeSlots(
                            date = startDate,
                            durationMinutes = dur,
                            events = existingEvents,
                            schedule = schedule,
                            excludeEventId = editingEvent?.id,
                            maxSuggestions = 4
                        )
                    }
                }
                val weeklyLoadWarning = remember(startDate, existingEvents) {
                    ProfessionalToolsEngine.analyzeWeeklyOverload(startDate, existingEvents)
                }

                if (timeConflicts.isNotEmpty() || weeklyLoadWarning != null) {
                    val alertTint = if (timeConflicts.isNotEmpty()) GlassError else appearance.secondaryAccent
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(18.dp),
                                cornerRadius = 18.dp,
                                tintColor = alertTint,
                                baseAlpha = 0.12f,
                                borderWidth = 1.0.dp
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("editor_conflict_warning_card"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = "Avviso orario e carico",
                                tint = alertTint,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (timeConflicts.isNotEmpty()) {
                                    "Conflitto orario rilevato (${timeConflicts.size})"
                                } else {
                                    "Carico settimanale elevato"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = alertTint,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        timeConflicts.take(3).forEach { conflict ->
                            Text(
                                text = "• ${conflict.title} (${conflict.startTime.formatHHmm()}–${conflict.endTime.formatHHmm()})",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (freeSlotSuggestions.isNotEmpty()) {
                            Text(
                                text = "Sposta in uno slot libero:",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                freeSlotSuggestions.forEach { slot ->
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            startTime = slot.startTime
                                            endTime = slot.endTime
                                        },
                                        label = { Text(slot.label) },
                                        colors = transparentGlassFilterChipColors(appearance.tertiaryAccent),
                                        border = transparentGlassFilterChipBorder(false, appearance.tertiaryAccent),
                                        modifier = Modifier.liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                                    )
                                }
                            }
                        }

                        if (weeklyLoadWarning != null) {
                            Text(
                                text = weeklyLoadWarning.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }

                // Compact Notification Alerts glass card (zero clipped labels)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            cornerRadius = 18.dp,
                            tintColor = accent,
                            baseAlpha = 0f,
                            borderWidth = 0.95.dp
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = "Avvisi notifica",
                                tint = accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Avvisi",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            val conciseSummary = when (alertMode) {
                                AlertEditMode.DEFAULT -> schedule.reminderSummaryFor(category, allDay = effectiveAllDay)
                                AlertEditMode.DISABLED -> "Spenti"
                                AlertEditMode.CUSTOM -> "${customRules.size} personalizzati"
                            }
                            Text(
                                text = "· $conciseSummary",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "Default",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.09f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenNotificationSettings)
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EditorGlassPill(
                            label = "Usa default",
                            selected = alertMode == AlertEditMode.DEFAULT,
                            tint = accent,
                            horizontalPadding = 4.dp,
                            onClick = { alertMode = AlertEditMode.DEFAULT },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("alert_mode_default")
                        )
                        EditorGlassPill(
                            label = "Personalizza",
                            selected = alertMode == AlertEditMode.CUSTOM,
                            tint = appearance.tertiaryAccent,
                            horizontalPadding = 4.dp,
                            onClick = {
                                if (alertMode != AlertEditMode.CUSTOM && customRules.isEmpty()) {
                                    customRules = defaultAlertRulesFor(schedule, category, effectiveAllDay)
                                }
                                alertMode = AlertEditMode.CUSTOM
                            },
                            modifier = Modifier
                                .weight(1.06f)
                                .testTag("alert_mode_custom")
                        )
                        EditorGlassPill(
                            label = "Disattiva",
                            selected = alertMode == AlertEditMode.DISABLED,
                            tint = GlassError,
                            horizontalPadding = 4.dp,
                            onClick = { alertMode = AlertEditMode.DISABLED },
                            modifier = Modifier
                                .weight(0.94f)
                                .testTag("alert_mode_disabled")
                        )
                    }

                    AnimatedVisibility(visible = alertMode == AlertEditMode.CUSTOM) {
                        Column(
                            modifier = Modifier.padding(top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (customRules.isEmpty()) {
                                Text(
                                    text = "Nessun avviso configurato. Aggiungine uno qui sotto.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            } else {
                                customRules.forEachIndexed { index, rule ->
                                    CustomAlertRuleRow(
                                        rule = rule,
                                        accent = accent,
                                        onEditTime = { currentTime ->
                                            TimePickerDialog(
                                                context,
                                                { _, h, min ->
                                                    val updatedTime = AppTime(h, min)
                                                    val updatedRule = when (rule) {
                                                        is EventAlertRule.DaysBefore -> rule.copy(time = updatedTime)
                                                        is EventAlertRule.ExactDateTime -> rule.copy(time = updatedTime)
                                                        is EventAlertRule.MinutesBefore -> rule
                                                    }
                                                    customRules = customRules.toMutableList().apply {
                                                        set(index, updatedRule)
                                                    }
                                                },
                                                currentTime.hour,
                                                currentTime.minute,
                                                true
                                            ).show()
                                        },
                                        onEditDate = { currentDate ->
                                            DatePickerDialog(
                                                context,
                                                { _, y, m, d ->
                                                    val pickedDate = AppDate(y, m + 1, d)
                                                    if (rule is EventAlertRule.ExactDateTime) {
                                                        customRules = customRules.toMutableList().apply {
                                                            set(index, rule.copy(date = pickedDate))
                                                        }
                                                    }
                                                },
                                                currentDate.year,
                                                currentDate.month - 1,
                                                currentDate.day
                                            ).show()
                                        },
                                        onRemove = {
                                            customRules = customRules.filterIndexed { i, _ -> i != index }
                                        }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "+ Giorni:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                                listOf(14 to "14g", 7 to "7g", 3 to "3g", 2 to "2g", 1 to "1g", 0 to "Oggi").forEach { (days, label) ->
                                    EditorGlassPill(
                                        label = "+$label",
                                        selected = false,
                                        tint = accent,
                                        onClick = {
                                            val newRule = EventAlertRule.DaysBefore(
                                                days = days,
                                                time = schedule.notifyTimeFor(category)
                                            )
                                            if (newRule !in customRules) {
                                                customRules = customRules + newRule
                                            }
                                        },
                                        horizontalPadding = 10.dp
                                    )
                                }
                            }

                            if (!effectiveAllDay) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "+ Prima:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                    listOf(0 to "Ora esatta", 5 to "5m", 15 to "15m", 30 to "30m", 60 to "1h").forEach { (mins, label) ->
                                        EditorGlassPill(
                                            label = label,
                                            selected = false,
                                            tint = accent,
                                            onClick = {
                                                val newRule = EventAlertRule.MinutesBefore(mins)
                                                if (newRule !in customRules) {
                                                    customRules = customRules + newRule
                                                }
                                            },
                                            horizontalPadding = 10.dp
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.085f)
                                    .liquidGlassSurface(
                                        shape = RoundedCornerShape(12.dp),
                                        cornerRadius = 12.dp,
                                        tintColor = appearance.tertiaryAccent,
                                        baseAlpha = 0f,
                                        highlightAlpha = 0.58f
                                    )
                                    .clickable {
                                        val defaultTime = schedule.notifyTimeFor(category)
                                        DatePickerDialog(
                                            context,
                                            { _, y, m, d ->
                                                val pickedDate = AppDate(y, m + 1, d)
                                                TimePickerDialog(
                                                    context,
                                                    { _, h, min ->
                                                        val newRule = EventAlertRule.ExactDateTime(
                                                            date = pickedDate,
                                                            time = AppTime(h, min)
                                                        )
                                                        if (newRule !in customRules) {
                                                            customRules = customRules + newRule
                                                        }
                                                    },
                                                    defaultTime.hour,
                                                    defaultTime.minute,
                                                    true
                                                ).show()
                                            },
                                            startDate.year,
                                            startDate.month - 1,
                                            startDate.day
                                        ).show()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("add_exact_alert_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = appearance.tertiaryAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = " Aggiungi data e ora esatta",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = appearance.tertiaryAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Compact Recurrence card for new events (includes weekday picker when Weekly is chosen)
                if (editingEvent == null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(16.dp),
                                cornerRadius = 16.dp,
                                tintColor = appearance.tertiaryAccent,
                                baseAlpha = 0.08f,
                                highlightAlpha = 0.54f,
                                borderWidth = 1.05.dp
                            )
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Repeat,
                                contentDescription = "Ripetizione",
                                tint = appearance.tertiaryAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RecurrenceType.entries.forEach { rec ->
                                    val compactLabel = when (rec) {
                                        RecurrenceType.NONE -> "Mai"
                                        RecurrenceType.DAILY -> "Giorno"
                                        RecurrenceType.WEEKLY -> "Sett."
                                        RecurrenceType.MONTHLY -> "Mese"
                                        RecurrenceType.YEARLY -> "Anno"
                                    }
                                    EditorGlassPill(
                                        label = compactLabel,
                                        selected = recurrenceType == rec,
                                        tint = appearance.tertiaryAccent,
                                        onClick = { recurrenceType = rec },
                                        horizontalPadding = 10.dp
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = recurrenceType == RecurrenceType.WEEKLY) {
                            val weeklyLabels = listOf(
                                1 to "Lun",
                                2 to "Mar",
                                3 to "Mer",
                                4 to "Gio",
                                5 to "Ven",
                                6 to "Sab",
                                7 to "Dom"
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Giorni:",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextSecondary
                                    )
                                    weeklyLabels.forEach { (dayNum, dayLabel) ->
                                        val isDaySelected = dayNum in recurrenceWeekdays
                                        EditorGlassPill(
                                            label = dayLabel,
                                            selected = isDaySelected,
                                            tint = appearance.tertiaryAccent,
                                            onClick = {
                                                recurrenceWeekdaysCustomized = true
                                                recurrenceWeekdays = if (isDaySelected) {
                                                    if (recurrenceWeekdays.size > 1) {
                                                        recurrenceWeekdays - dayNum
                                                    } else {
                                                        recurrenceWeekdays
                                                    }
                                                } else {
                                                    recurrenceWeekdays + dayNum
                                                }
                                            },
                                            horizontalPadding = 10.dp,
                                            modifier = Modifier.testTag("recurrence_weekday_$dayNum")
                                        )
                                    }
                                }
                                val previewDates = remember(startDate, recurrenceWeekdays, recurrenceCount) {
                                    SmartEventParser.generateRecurrenceDates(
                                        startDate = startDate,
                                        recurrenceType = RecurrenceType.WEEKLY,
                                        weekdays = recurrenceWeekdays.sorted(),
                                        count = recurrenceCount
                                    )
                                }
                                val chosenDayText = weeklyLabels
                                    .filter { it.first in recurrenceWeekdays }
                                    .joinToString(", ") { it.second }
                                if (previewDates.isNotEmpty() && chosenDayText.isNotEmpty()) {
                                    Text(
                                        text = "Ogni $chosenDayText · ${previewDates.size} volte (dal ${previewDates.first().formatItalianShort()} al ${previewDates.last().formatItalianShort()})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = appearance.skyHighlight
                                    )
                                }
                            }
                        }

                        if (recurrenceType != RecurrenceType.NONE) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Volte:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary
                                )
                                listOf(2, 3, 4, 5, 8, 12).forEach { count ->
                                    EditorGlassPill(
                                        label = "${count}x",
                                        selected = recurrenceCount == count,
                                        tint = appearance.primaryAccent,
                                        onClick = { recurrenceCount = count },
                                        horizontalPadding = 10.dp
                                    )
                                }
                            }
                        }
                    }
                }

                // Compact single-row Attachments bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(16.dp),
                            cornerRadius = 16.dp,
                            tintColor = appearance.primaryAccent,
                            baseAlpha = 0f,
                            borderWidth = 0.9.dp
                        )
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AttachFile,
                                contentDescription = "Allegati",
                                tint = appearance.primaryAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Allegati (${attachments.size}/6)",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CompactAttachmentButton(
                                icon = Icons.Rounded.Photo,
                                label = "Foto",
                                tint = appearance.primaryAccent,
                                enabled = !isImportingAttachment && attachments.size < 6,
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.testTag("attach_photo_button")
                            )
                            CompactAttachmentButton(
                                icon = Icons.Rounded.Description,
                                label = "File",
                                tint = appearance.tertiaryAccent,
                                enabled = !isImportingAttachment && attachments.size < 6,
                                onClick = { filePickerLauncher.launch(arrayOf("*/*")) },
                                modifier = Modifier.testTag("attach_file_button")
                            )
                        }
                    }

                    if (isImportingAttachment) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GlassWaveBarsIndicator(
                                modifier = Modifier.size(16.dp),
                                tint = appearance.primaryAccent
                            )
                            Text(
                                text = "Salvataggio allegato...",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                        }
                    }

                    attachmentFeedback?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.labelMedium,
                            color = GlassError
                        )
                    }

                    if (attachments.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            attachments.forEach { att ->
                                AttachmentPreviewRow(
                                    attachment = att,
                                    onOpen = {
                                        AttachmentStorage.openAttachment(context, att)
                                            .onFailure { err ->
                                                attachmentFeedback = err.localizedMessage
                                                    ?: "Nessuna app disponibile per aprire il file."
                                            }
                                    },
                                    onRemove = {
                                        attachments = attachments.filterNot { it.id == att.id }
                                    }
                                )
                            }
                        }
                    }
                }
                // Checklist (sub-tasks) crystal card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(16.dp),
                            cornerRadius = 16.dp,
                            tintColor = appearance.tertiaryAccent,
                            baseAlpha = 0f,
                            borderWidth = 0.9.dp
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showChecklistInput = !showChecklistInput },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Checklist,
                                contentDescription = "Checklist sotto-attività",
                                tint = appearance.tertiaryAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            val doneCount = checklistItems.count { it.done }
                            Text(
                                text = if (checklistItems.isEmpty()) {
                                    "Checklist (sotto-attività)"
                                } else {
                                    "Checklist ($doneCount/${checklistItems.size})"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = if (showChecklistInput) "Nascondi" else "+ Aggiungi",
                            style = MaterialTheme.typography.labelMedium,
                            color = appearance.tertiaryAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    AnimatedVisibility(visible = showChecklistInput || checklistItems.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            checklistItems.forEach { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            checklistItems = checklistItems.map {
                                                if (it.id == item.id) it.copy(done = !it.done) else it
                                            }
                                        }
                                        .padding(horizontal = 4.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (item.done) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                        contentDescription = if (item.done) "Completato" else "Da completare",
                                        tint = if (item.done) appearance.tertiaryAccent else TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = item.text,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None
                                        ),
                                        color = if (item.done) TextMuted else TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            checklistItems = checklistItems.filterNot { it.id == item.id }
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Rimuovi punto checklist",
                                            tint = TextMuted,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }

                            if (showChecklistInput && checklistItems.size < 20) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .liquidGlassSurface(
                                            shape = RoundedCornerShape(12.dp),
                                            cornerRadius = 12.dp,
                                            tintColor = appearance.tertiaryAccent,
                                            baseAlpha = 0f,
                                            borderWidth = 0.8.dp
                                        )
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        if (newChecklistText.isEmpty()) {
                                            Text(
                                                text = "Aggiungi punto (es. Ripassa pag. 34)...",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextMuted
                                            )
                                        }
                                        BasicTextField(
                                            value = newChecklistText,
                                            onValueChange = { if (it.length <= 90) newChecklistText = it },
                                            singleLine = true,
                                            cursorBrush = SolidColor(appearance.tertiaryAccent),
                                            textStyle = TextStyle(
                                                fontFamily = PlusJakartaSansFamily,
                                                fontSize = 13.sp,
                                                color = TextPrimary
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("editor_checklist_input")
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            val clean = newChecklistText.trim()
                                            if (clean.isNotEmpty()) {
                                                checklistItems = checklistItems + ChecklistItem(
                                                    id = UUID.randomUUID().toString().take(8),
                                                    text = clean,
                                                    done = false
                                                )
                                                newChecklistText = ""
                                            }
                                        },
                                        enabled = newChecklistText.isNotBlank(),
                                        modifier = Modifier
                                            .size(32.dp)
                                            .testTag("editor_checklist_add_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "Aggiungi punto",
                                            tint = if (newChecklistText.isNotBlank()) appearance.tertiaryAccent else TextMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Pinned Bottom Primary Crystal Action Button
            GlassPrimaryCtaPill(
                text = if (editingEvent == null) "Salva nel calendario" else "Aggiorna evento",
                accent = accent,
                enabled = title.isNotBlank() && !isImportingAttachment,
                onClick = {
                    if (title.isNotBlank()) {
                        val encodedCustomAlerts = when (alertMode) {
                            AlertEditMode.DEFAULT -> null
                            AlertEditMode.DISABLED -> "NONE"
                            AlertEditMode.CUSTOM -> EventAlertRule.encodeList(
                                customRules,
                                EventAlertRule.EVENT_MAX_ENCODED_LENGTH
                            )
                        }
                        val finalChecklist = buildList {
                            addAll(checklistItems)
                            val pendingItem = newChecklistText.trim()
                            if (pendingItem.isNotEmpty() && size < 20) {
                                add(
                                    ChecklistItem(
                                        id = UUID.randomUUID().toString().take(8),
                                        text = pendingItem,
                                        done = false
                                    )
                                )
                            }
                        }
                        onSave(
                            editingEvent?.id,
                            title.trim(),
                            category,
                            startDate,
                            endDate,
                            effectiveAllDay,
                            if (effectiveAllDay) null else startTime,
                            if (effectiveAllDay) null else endTime,
                            notes.trim().takeIf { it.isNotEmpty() },
                            completed,
                            recurrenceType,
                            recurrenceCount,
                            if (recurrenceType == RecurrenceType.WEEKLY) recurrenceWeekdays.sorted() else emptyList(),
                            encodedCustomAlerts,
                            EventAttachment.encodeList(attachments),
                            ChecklistItem.encodeList(finalChecklist),
                            subject.trim().takeIf { it.isNotEmpty() },
                            editingEvent?.grade
                        )
                        onDismiss()
                    }
                },
                height = 50.dp,
                cornerRadius = 18.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_save_button")
            )
        }
        }
    }
}

@Composable
private fun EditorGlassPill(
    label: String,
    selected: Boolean,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: androidx.compose.ui.unit.Dp = 6.dp
) {
    Box(
        modifier = modifier
            .heightIn(min = 38.dp)
            .liquidJelly(squishAmount = 0.11f)
            .liquidGlassSurface(
                shape = RoundedCornerShape(12.dp),
                cornerRadius = 12.dp,
                tintColor = tint,
                baseAlpha = if (selected) 0.30f else 0.07f,
                highlightAlpha = if (selected) 0.68f else 0.46f,
                borderWidth = if (selected) 1.35.dp else 0.95.dp
            )
            .clickable(onClick = onClick)
            .padding(horizontal = horizontalPadding, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) TextPrimary else TextSecondary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun CompactAttachmentButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .heightIn(min = 38.dp)
            .liquidJelly(squishAmount = 0.115f)
            .liquidGlassSurface(
                shape = RoundedCornerShape(11.dp),
                cornerRadius = 11.dp,
                tintColor = tint,
                baseAlpha = 0.09f,
                highlightAlpha = 0.54f,
                borderWidth = 1.0.dp
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) tint else TextMuted,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (enabled) TextPrimary else TextMuted,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun CompactDatePill(
    prefix: String,
    date: AppDate,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .heightIn(min = 42.dp)
            .liquidJelly(squishAmount = 0.075f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.CalendarToday,
            contentDescription = prefix,
            tint = tint,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = "$prefix · ${date.formatItalianShort()}",
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CompactTimePill(
    prefix: String,
    timeText: String,
    tint: Color,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .heightIn(min = 42.dp)
            .liquidJelly(squishAmount = 0.075f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Schedule,
            contentDescription = prefix,
            tint = if (isActive) tint else TextMuted,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = "$prefix · $timeText",
            style = MaterialTheme.typography.bodyMedium,
            color = if (isActive) TextPrimary else TextSecondary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CompactEndTimePill(
    time: AppTime?,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onClear: () -> Unit
) {
    Row(
        modifier = modifier
            .heightIn(min = 42.dp)
            .liquidJelly(squishAmount = 0.075f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(start = 8.dp, end = if (time != null) 2.dp else 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = "Fine",
                tint = if (time != null) tint else TextMuted,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = time?.let { "Alle ${it.formatHHmm()}" } ?: "Fine: Fisso",
                style = MaterialTheme.typography.bodyMedium,
                color = if (time != null) TextPrimary else TextSecondary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (time != null) {
            IconButton(
                onClick = onClear,
                modifier = Modifier
                    .size(32.dp)
                    .liquidJelly(squishAmount = 0.11f)
                    .testTag("clear_end_time_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Rimuovi orario di fine",
                    tint = TextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun AttachmentPreviewRow(
    attachment: EventAttachment,
    onOpen: () -> Unit,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    val appearance = LocalAppAppearance.current
    val thumb by produceState<Bitmap?>(initialValue = null, attachment.id, attachment.localPath) {
        value = AttachmentStorage.loadThumbnailBitmap(context, attachment, maxDimPx = 192)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidJelly(squishAmount = 0.055f, enableTilt = false)
            .liquidGlassSurface(
                shape = RoundedCornerShape(12.dp),
                cornerRadius = 12.dp,
                tintColor = appearance.primaryAccent,
                baseAlpha = 0f
            )
            .clickable(onClick = onOpen)
            .padding(8.dp)
            .testTag("attachment_item_${attachment.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val bitmap = thumb
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = attachment.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(0.8.dp, appearance.primaryAccent.copy(alpha = 0.45f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (attachment.isImage) Icons.Rounded.Photo else Icons.Rounded.Description,
                    contentDescription = attachment.name,
                    tint = appearance.primaryAccent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = attachment.name,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val sizeText = attachment.formattedSize()
            Text(
                text = if (sizeText.isNotEmpty()) "$sizeText · Apri" else "Apri",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }

        IconButton(
            onClick = onRemove,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .liquidJelly(squishAmount = 0.10f)
                .testTag("remove_attachment_${attachment.id}")
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Rimuovi allegato",
                tint = GlassError
            )
        }
    }
}

@Composable
private fun CustomAlertRuleRow(
    rule: EventAlertRule,
    accent: Color,
    onEditTime: (AppTime) -> Unit,
    onEditDate: (AppDate) -> Unit,
    onRemove: () -> Unit
) {
    val appearance = LocalAppAppearance.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidJelly(squishAmount = 0.055f, enableTilt = false)
            .liquidGlassSurface(
                shape = RoundedCornerShape(12.dp),
                cornerRadius = 12.dp,
                tintColor = accent,
                baseAlpha = 0f
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (rule) {
                is EventAlertRule.DaysBefore -> {
                    val dayText = when (rule.days) {
                        0 -> "Stesso giorno"
                        1 -> "1 giorno prima"
                        else -> "${rule.days} giorni prima"
                    }
                    Text(
                        text = dayText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = rule.time.formatHHmm(),
                        style = MaterialTheme.typography.labelLarge,
                        color = appearance.primaryAccent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .liquidJelly(squishAmount = 0.10f)
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(8.dp),
                                cornerRadius = 8.dp,
                                tintColor = appearance.primaryAccent,
                                baseAlpha = 0f
                            )
                            .clickable { onEditTime(rule.time) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                is EventAlertRule.MinutesBefore -> {
                    Text(
                        text = rule.formatItalian(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                }
                is EventAlertRule.ExactDateTime -> {
                    Text(
                        text = rule.date.formatItalianShort(),
                        style = MaterialTheme.typography.labelLarge,
                        color = appearance.tertiaryAccent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .liquidJelly(squishAmount = 0.10f)
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(8.dp),
                                cornerRadius = 8.dp,
                                tintColor = appearance.tertiaryAccent,
                                baseAlpha = 0f
                            )
                            .clickable { onEditDate(rule.date) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                    Text(
                        text = rule.time.formatHHmm(),
                        style = MaterialTheme.typography.labelLarge,
                        color = appearance.primaryAccent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .liquidJelly(squishAmount = 0.10f)
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(8.dp),
                                cornerRadius = 8.dp,
                                tintColor = appearance.primaryAccent,
                                baseAlpha = 0f
                            )
                            .clickable { onEditTime(rule.time) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        IconButton(
            onClick = onRemove,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .liquidJelly(squishAmount = 0.10f)
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Rimuovi avviso",
                tint = TextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
