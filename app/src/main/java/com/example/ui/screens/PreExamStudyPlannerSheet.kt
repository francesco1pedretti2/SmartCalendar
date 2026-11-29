package com.example.ui.screens

import android.app.DatePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.AiSchoolAssistant
import com.example.ai.StudyPlanResult
import com.example.ai.StudyPlanSessionDraft
import com.example.domain.ProfessionalToolsEngine
import com.example.model.AppDate
import com.example.model.CalendarEvent
import com.example.model.EventCategory
import com.example.model.SchoolScheduleSettings
import com.example.ui.components.GlassPrimaryCtaPill
import com.example.ui.components.GlassPulseBarIndicator
import com.example.ui.components.GlassSecondaryCtaPill
import com.example.ui.components.LiquidGlassOverlayBox
import com.example.ui.components.LocalLiquidGlassState
import com.example.ui.components.liquidGlassSurface
import com.example.ui.components.liquidJelly
import com.example.ui.components.luminousColor
import com.example.ui.components.transparentGlassFilterChipBorder
import com.example.ui.components.transparentGlassFilterChipColors
import com.example.ui.theme.GlassError
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PreExamStudyPlannerSheet(
    prefillExam: CalendarEvent?,
    allEvents: List<CalendarEvent>,
    schedule: SchoolScheduleSettings,
    today: AppDate,
    isOnline: Boolean,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirmScheduleSessions: (List<StudyPlanSessionDraft>) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appearance = LocalAppAppearance.current
    val reduceMotion = LocalLiquidGlassState.current.reduceMotion
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val upcomingExams = remember(allEvents, today) {
        allEvents.filter {
            !it.completed && it.categoryEnum == EventCategory.EXAM && it.startAppDate > today
        }.sortedBy { it.startDate }
            .take(6)
    }

    var examTitle by remember(prefillExam) {
        mutableStateOf(prefillExam?.title ?: upcomingExams.firstOrNull()?.title.orEmpty())
    }
    var subjectInput by remember(prefillExam) {
        mutableStateOf(
            prefillExam?.effectiveSubject()
                ?: upcomingExams.firstOrNull()?.effectiveSubject().orEmpty()
        )
    }
    var examDate by remember(prefillExam) {
        mutableStateOf(
            prefillExam?.startAppDate?.takeIf { it > today }
                ?: upcomingExams.firstOrNull()?.startAppDate
                ?: today.plusDays(5)
        )
    }
    var notesInput by remember(prefillExam) {
        mutableStateOf(prefillExam?.notes ?: upcomingExams.firstOrNull()?.notes.orEmpty())
    }
    var sessionMinutes by remember { mutableIntStateOf(45) }
    var maxSessions by remember { mutableIntStateOf(4) }

    val candidateSlots = remember(examDate, today, sessionMinutes, maxSessions, allEvents, schedule) {
        ProfessionalToolsEngine.computePreExamFreeSlots(
            examDate = examDate,
            today = today,
            sessionMinutes = sessionMinutes,
            maxSessions = maxSessions,
            events = allEvents,
            schedule = schedule
        )
    }

    var isGenerating by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var generatedPlan by remember { mutableStateOf<StudyPlanResult?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        focusedBorderColor = appearance.primaryAccent,
        unfocusedBorderColor = GlassWhite.copy(alpha = 0.25f),
        focusedLabelColor = appearance.primaryAccent,
        unfocusedLabelColor = TextSecondary
    )

    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = sheetShape,
        tonalElevation = 0.dp,
        containerColor = Color.Transparent,
        scrimColor = appearance.backgroundDeep.copy(alpha = 0.20f),
        dragHandle = null,
        contentColor = TextPrimary
    ) {
        LiquidGlassOverlayBox(
            accent = appearance.primaryAccent,
            shape = sheetShape,
            cornerRadius = 28.dp,
            borderWidth = 1.3.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(14.dp),
                                    cornerRadius = 14.dp,
                                    tintColor = appearance.primaryAccent,
                                    baseAlpha = 0f
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = appearance.tertiaryAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Piano di Studio AI",
                                style = MaterialTheme.typography.headlineSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Organizza le sessioni negli spazi liberi pre-verifica",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.09f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Chiudi pianificatore studio",
                            tint = TextMuted
                        )
                    }
                }

                if (generatedPlan == null) {
                    if (upcomingExams.isNotEmpty()) {
                        Text(
                            text = "Scegli una verifica in arrivo:",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            upcomingExams.forEach { exam ->
                                val selected = examTitle == exam.title && examDate == exam.startAppDate
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        examTitle = exam.title
                                        subjectInput = exam.effectiveSubject().orEmpty()
                                        examDate = exam.startAppDate
                                        notesInput = exam.notes.orEmpty()
                                    },
                                    label = {
                                        Text("${exam.title} (${exam.startAppDate.formatItalianShort()})")
                                    },
                                    colors = transparentGlassFilterChipColors(EventCategory.EXAM.luminousColor()),
                                    border = transparentGlassFilterChipBorder(selected, EventCategory.EXAM.luminousColor())
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = examTitle,
                        onValueChange = { examTitle = it.take(120) },
                        label = { Text("Titolo verifica / esame") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("planner_exam_title_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = subjectInput,
                            onValueChange = { subjectInput = it.take(50) },
                            label = { Text("Materia") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )

                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.07f)
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(14.dp),
                                    cornerRadius = 14.dp,
                                    tintColor = appearance.primaryAccent,
                                    baseAlpha = 0f
                                )
                                .clickable {
                                    DatePickerDialog(
                                        context,
                                        { _, y, m, d ->
                                            val picked = AppDate(y, m + 1, d)
                                            examDate = if (picked <= today) today.plusDays(1) else picked
                                        },
                                        examDate.year,
                                        examDate.month - 1,
                                        examDate.day
                                    ).show()
                                }
                                .padding(horizontal = 12.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = appearance.primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = examDate.formatItalianShort(),
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    OutlinedTextField(
                        value = notesInput,
                        onValueChange = { notesInput = it.take(800) },
                        label = { Text("Argomenti o capitoli da preparare (opzionale)") },
                        minLines = 2,
                        maxLines = 4,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Duration & count chips
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(30, 45, 60, 90).forEach { mins ->
                            FilterChip(
                                selected = sessionMinutes == mins,
                                onClick = { sessionMinutes = mins },
                                label = { Text("${mins} min") },
                                colors = transparentGlassFilterChipColors(appearance.primaryAccent),
                                border = transparentGlassFilterChipBorder(sessionMinutes == mins, appearance.primaryAccent)
                            )
                        }
                        listOf(3, 4, 5, 6).forEach { count ->
                            FilterChip(
                                selected = maxSessions == count,
                                onClick = { maxSessions = count },
                                label = { Text("$count sessioni") },
                                colors = transparentGlassFilterChipColors(appearance.tertiaryAccent),
                                border = transparentGlassFilterChipBorder(maxSessions == count, appearance.tertiaryAccent)
                            )
                        }
                    }

                    // Detected free slots preview
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(16.dp),
                                cornerRadius = 16.dp,
                                tintColor = appearance.tertiaryAccent,
                                baseAlpha = 0f
                            )
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = appearance.tertiaryAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Slot liberi rilevati (${candidateSlots.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (candidateSlots.isEmpty()) {
                            Text(
                                text = "Nessuno slot libero prima di questa data (scegli una data futura).",
                                style = MaterialTheme.typography.bodySmall,
                                color = GlassError
                            )
                        } else {
                            Text(
                                text = candidateSlots.joinToString(" · ") {
                                    "${it.date.formatItalianShort()} ${it.startTime.formatHHmm()}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

                    if (isGenerating) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            GlassPulseBarIndicator(
                                tint = appearance.tertiaryAccent,
                                reduceMotion = reduceMotion,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Creo piano di studio...",
                                style = MaterialTheme.typography.labelMedium,
                                color = appearance.skyHighlight
                            )
                        }
                    }

                    errorMessage?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = GlassError
                        )
                    }

                    GlassPrimaryCtaPill(
                        text = "Genera Piano di Studio AI",
                        accent = appearance.tertiaryAccent,
                        leadingIcon = Icons.Rounded.AutoAwesome,
                        enabled = !isGenerating && examTitle.isNotBlank() && candidateSlots.isNotEmpty(),
                        isLoading = isGenerating,
                        onClick = {
                            errorMessage = null
                            isGenerating = true
                            scope.launch {
                                val res = AiSchoolAssistant.generatePreExamStudyPlanWithAi(
                                    examTitle = examTitle,
                                    subject = subjectInput.takeIf { it.isNotBlank() },
                                    examDate = examDate,
                                    notes = notesInput,
                                    candidateSlots = candidateSlots,
                                    sessionMinutes = sessionMinutes,
                                    isOnline = isOnline
                                )
                                isGenerating = false
                                res.onSuccess { plan ->
                                    generatedPlan = plan
                                }.onFailure { err ->
                                    errorMessage = err.localizedMessage ?: "Impossibile generare il piano AI."
                                }
                            }
                        },
                        height = 50.dp,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("generate_study_plan_button")
                    )
                } else {
                    val plan = generatedPlan!!
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = plan.planTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            plan.aiAdvice?.let { advice ->
                                Text(
                                    text = advice,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = appearance.skyHighlight
                                )
                            }
                        }
                        GlassSecondaryCtaPill(
                            text = "Rigenera",
                            accent = appearance.primaryAccent,
                            leadingIcon = Icons.Rounded.Refresh,
                            onClick = { generatedPlan = null },
                            height = 38.dp,
                            cornerRadius = 12.dp
                        )
                    }

                    plan.sessions.forEach { session ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.05f)
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(16.dp),
                                    cornerRadius = 16.dp,
                                    tintColor = if (session.selected) appearance.tertiaryAccent else GlassWhite,
                                    baseAlpha = 0f,
                                    borderWidth = if (session.selected) 1.2.dp else 0.75.dp
                                )
                                .clickable {
                                    generatedPlan = plan.copy(
                                        sessions = plan.sessions.map {
                                            if (it.id == session.id) it.copy(selected = !it.selected) else it
                                        }
                                    )
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (session.selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = if (session.selected) "Inclusa" else "Esclusa",
                                tint = if (session.selected) appearance.tertiaryAccent else TextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = session.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${session.date.formatItalianFull()} · ${session.startTime.formatHHmm()}–${session.startTime.plusMinutes(session.durationMinutes).formatHHmm()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = appearance.primaryAccent,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (session.topicFocus.isNotBlank()) {
                                    Text(
                                        text = session.topicFocus,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                                if (session.checklist.isNotEmpty()) {
                                    Text(
                                        text = session.checklist.joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                            }
                        }
                    }

                    val selectedCount = plan.sessions.count { it.selected }
                    GlassPrimaryCtaPill(
                        text = if (selectedCount == 1) {
                            "Aggiungi 1 sessione al calendario"
                        } else {
                            "Aggiungi $selectedCount sessioni al calendario"
                        },
                        accent = appearance.tertiaryAccent,
                        leadingIcon = Icons.Rounded.EventAvailable,
                        enabled = selectedCount > 0 && !isSaving,
                        isLoading = isSaving,
                        onClick = { onConfirmScheduleSessions(plan.sessions) },
                        height = 50.dp,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("confirm_study_plan_button")
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}
