package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.SmartEventParser
import com.example.domain.StudyStatsCalculator
import com.example.domain.SubjectGradeSummary
import com.example.model.AppDate
import com.example.model.CalendarEvent
import com.example.model.EventCategory
import com.example.model.SchoolScheduleSettings
import com.example.ui.components.GlassPrimaryCtaPill
import com.example.ui.components.GlassSecondaryCtaPill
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
import java.util.Locale

@Composable
fun GradesDashboardView(
    allEvents: List<CalendarEvent>,
    schedule: SchoolScheduleSettings,
    today: AppDate,
    onAddGradedExam: (subject: String, title: String, grade: Double, date: AppDate) -> Unit,
    onUpdateExistingGrade: (eventId: String, subject: String?, grade: Double?) -> Unit,
    onSaveSubjectTarget: (subject: String, target: Double) -> Unit,
    onOpenEvent: (CalendarEvent) -> Unit
) {
    val appearance = LocalAppAppearance.current
    val reduceMotion = LocalLiquidGlassState.current.reduceMotion

    val overview = remember(allEvents, schedule) {
        StudyStatsCalculator.computeGradesOverview(allEvents, schedule)
    }
    val knownSubjects = remember(allEvents, schedule) {
        schedule.knownSubjects(allEvents)
    }
    val ungradedExams = remember(allEvents) {
        allEvents.filter { it.categoryEnum == EventCategory.EXAM && it.grade == null }
            .sortedByDescending { it.startDate }
            .take(8)
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var preselectedEvent by remember { mutableStateOf<CalendarEvent?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "grades_hero") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(24.dp),
                        cornerRadius = 24.dp,
                        tintColor = appearance.tertiaryAccent,
                        baseAlpha = 0f,
                        highlightAlpha = 0.58f,
                        borderWidth = 1.1.dp
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Media generale",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary
                        )
                        val overallText = overview.overallAverage?.let {
                            String.format(Locale.ITALIAN, "%.2f", it)
                        } ?: "—"
                        Text(
                            text = overallText,
                            style = MaterialTheme.typography.displaySmall,
                            color = if ((overview.overallAverage ?: 0.0) >= 6.0) {
                                appearance.tertiaryAccent
                            } else {
                                TextPrimary
                            },
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (overview.totalGradedCount == 0) {
                                "Registra i voti delle verifiche per calcolare le medie"
                            } else {
                                "${overview.totalGradedCount} ${if (overview.totalGradedCount == 1) "voto registrato" else "voti registrati"} · ${overview.subjectSummaries.size} materie"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }

                    Icon(
                        imageVector = Icons.Rounded.Grade,
                        contentDescription = null,
                        tint = appearance.tertiaryAccent,
                        modifier = Modifier.size(38.dp)
                    )
                }

                GlassPrimaryCtaPill(
                    text = "Registra voto",
                    accent = appearance.primaryAccent,
                    leadingIcon = Icons.Rounded.Add,
                    onClick = {
                        preselectedEvent = null
                        showAddDialog = true
                    },
                    height = 48.dp,
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_grade_button")
                )
            }
        }

        if (overview.subjectSummaries.isEmpty()) {
            item(key = "grades_empty") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(22.dp),
                            cornerRadius = 22.dp,
                            tintColor = appearance.primaryAccent,
                            baseAlpha = 0f,
                            highlightAlpha = 0.48f
                        )
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.School,
                        contentDescription = null,
                        tint = appearance.skyHighlight,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = "Nessun voto ancora inserito",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Aggiungi un voto qui sopra oppure aprendo qualsiasi verifica dal calendario: vedrai subito la media per materia e quanto ti serve al prossimo compito.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        } else {
            items(
                items = overview.subjectSummaries,
                key = { it.subject }
            ) { summary ->
                SubjectGradeCard(
                    summary = summary,
                    reduceMotion = reduceMotion,
                    onAdjustTarget = { delta ->
                        val next = (summary.targetAverage + delta).coerceIn(4.0, 10.0)
                        onSaveSubjectTarget(summary.subject, next)
                    },
                    onTapGradeEvent = { ev ->
                        preselectedEvent = ev
                        showAddDialog = true
                    },
                    onOpenEventDetail = onOpenEvent
                )
            }
        }
    }

    if (showAddDialog) {
        RecordGradeDialog(
            editingEvent = preselectedEvent,
            ungradedExams = ungradedExams,
            knownSubjects = knownSubjects,
            today = today,
            onDismiss = { showAddDialog = false },
            onSaveNew = { subject, title, grade ->
                onAddGradedExam(subject, title, grade, today)
                showAddDialog = false
            },
            onUpdateEventGrade = { eventId, subject, grade ->
                onUpdateExistingGrade(eventId, subject, grade)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun SubjectGradeCard(
    summary: SubjectGradeSummary,
    reduceMotion: Boolean,
    onAdjustTarget: (Double) -> Unit,
    onTapGradeEvent: (CalendarEvent) -> Unit,
    onOpenEventDetail: (CalendarEvent) -> Unit
) {
    val appearance = LocalAppAppearance.current
    val targetMet = summary.average >= summary.targetAverage
    val accent = if (targetMet) appearance.tertiaryAccent else EventCategory.EXAM.luminousColor()
    val avgFormatted = String.format(Locale.ITALIAN, "%.2f", summary.average)
    val targetFormatted = CalendarEvent.formatItalianGrade(summary.targetAverage)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = RoundedCornerShape(22.dp),
                cornerRadius = 22.dp,
                tintColor = accent,
                baseAlpha = 0f,
                highlightAlpha = 0.52f,
                borderWidth = 1.0.dp
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.subject,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${summary.gradedEvents.size} ${if (summary.gradedEvents.size == 1) "voto" else "voti"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = avgFormatted,
                    style = MaterialTheme.typography.headlineSmall,
                    color = accent,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Obiettivo $targetFormatted",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }

        LinearProgressIndicator(
            progress = { (summary.average / 10.0).toFloat().coerceIn(0f, 1f) },
            color = accent,
            trackColor = GlassWhite.copy(alpha = 0.14f),
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp))
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.TrendingUp,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = summary.statusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
        }

        // Recorded grade chips (tap to edit/remove)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            summary.gradedEvents.forEach { ev ->
                val gradeLabel = ev.formattedGrade() ?: ""
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.08f)
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(12.dp),
                            cornerRadius = 12.dp,
                            tintColor = accent,
                            baseAlpha = 0.14f,
                            borderWidth = 0.85.dp
                        )
                        .clickable { onTapGradeEvent(ev) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = gradeLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = ev.startAppDate.formatItalianShort(),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // Target stepper
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Media obiettivo:",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onAdjustTarget(-0.5) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.09f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Abbassa obiettivo",
                        tint = TextPrimary
                    )
                }
                Text(
                    text = targetFormatted,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = { onAdjustTarget(+0.5) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.09f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Alza obiettivo",
                        tint = appearance.tertiaryAccent
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecordGradeDialog(
    editingEvent: CalendarEvent?,
    ungradedExams: List<CalendarEvent>,
    knownSubjects: List<String>,
    today: AppDate,
    onDismiss: () -> Unit,
    onSaveNew: (subject: String, title: String, grade: Double) -> Unit,
    onUpdateEventGrade: (eventId: String, subject: String?, grade: Double?) -> Unit
) {
    val appearance = LocalAppAppearance.current
    var selectedExistingEvent by remember { mutableStateOf(editingEvent) }
    var subject by remember {
        mutableStateOf(
            editingEvent?.effectiveSubject()
                ?: editingEvent?.let { SmartEventParser.detectSubject(it.title, it.categoryEnum) }
                ?: knownSubjects.firstOrNull().orEmpty()
        )
    }
    var title by remember { mutableStateOf(editingEvent?.title.orEmpty()) }
    var gradeValue by remember { mutableDoubleStateOf(editingEvent?.grade ?: 7.0) }

    val subjectSuggestions = remember(knownSubjects) {
        (knownSubjects + listOf("Matematica", "Italiano", "Inglese", "Storia", "Fisica", "Scienze"))
            .distinctBy { it.lowercase() }
            .take(10)
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        focusedBorderColor = appearance.primaryAccent,
        unfocusedBorderColor = GlassWhite.copy(alpha = 0.28f),
        focusedLabelColor = appearance.primaryAccent,
        unfocusedLabelColor = TextSecondary
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = appearance.backgroundSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextPrimary,
        title = {
            Text(
                if (editingEvent != null) "Modifica voto" else "Registra voto",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (editingEvent == null && ungradedExams.isNotEmpty()) {
                    Text(
                        text = "Collega a una verifica già in calendario (opzionale):",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedExistingEvent == null,
                            onClick = { selectedExistingEvent = null },
                            label = { Text("Nuova voce") },
                            colors = transparentGlassFilterChipColors(appearance.primaryAccent),
                            border = transparentGlassFilterChipBorder(
                                selectedExistingEvent == null,
                                appearance.primaryAccent
                            )
                        )
                        ungradedExams.forEach { exam ->
                            val isChosen = selectedExistingEvent?.id == exam.id
                            FilterChip(
                                selected = isChosen,
                                onClick = {
                                    selectedExistingEvent = exam
                                    subject = exam.effectiveSubject()
                                        ?: SmartEventParser.detectSubject(exam.title, exam.categoryEnum)
                                        ?: subject
                                    title = exam.title
                                },
                                label = {
                                    Text(
                                        "${exam.title.take(18)} (${exam.startAppDate.formatItalianShort()})",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = transparentGlassFilterChipColors(appearance.tertiaryAccent),
                                border = transparentGlassFilterChipBorder(isChosen, appearance.tertiaryAccent)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it.take(50) },
                    label = { Text("Materia") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("grade_subject_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    subjectSuggestions.forEach { s ->
                        val isSel = subject.equals(s, ignoreCase = true)
                        FilterChip(
                            selected = isSel,
                            onClick = { subject = s },
                            label = { Text(s) },
                            colors = transparentGlassFilterChipColors(appearance.primaryAccent),
                            border = transparentGlassFilterChipBorder(isSel, appearance.primaryAccent)
                        )
                    }
                }

                if (selectedExistingEvent == null) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(100) },
                        label = { Text("Titolo verifica (opzionale)") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Interactive grade picker (1.0..10.0)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Voto: ${CalendarEvent.formatItalianGrade(gradeValue)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = appearance.tertiaryAccent,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { gradeValue = (gradeValue - 0.25).coerceAtLeast(1.0) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Diminuisci voto", tint = TextPrimary)
                        }
                        IconButton(
                            onClick = { gradeValue = (gradeValue + 0.25).coerceAtMost(10.0) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Aumenta voto", tint = appearance.tertiaryAccent)
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(4.0, 5.0, 6.0, 6.5, 7.0, 7.5, 8.0, 8.5, 9.0, 10.0).forEach { preset ->
                        val active = kotlin.math.abs(gradeValue - preset) < 0.05
                        FilterChip(
                            selected = active,
                            onClick = { gradeValue = preset },
                            label = { Text(CalendarEvent.formatItalianGrade(preset)) },
                            colors = transparentGlassFilterChipColors(appearance.tertiaryAccent),
                            border = transparentGlassFilterChipBorder(active, appearance.tertiaryAccent)
                        )
                    }
                }

                if (editingEvent != null) {
                    GlassSecondaryCtaPill(
                        text = "Rimuovi voto",
                        accent = GlassError,
                        leadingIcon = Icons.Rounded.DeleteOutline,
                        onClick = {
                            onUpdateEventGrade(editingEvent.id, subject.trim().takeIf { it.isNotBlank() }, null)
                        },
                        height = 42.dp,
                        cornerRadius = 12.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = subject.isNotBlank() || selectedExistingEvent != null,
                onClick = {
                    val targetEvent = selectedExistingEvent
                    val cleanSubject = subject.trim().take(50).takeIf { it.isNotBlank() }
                    if (targetEvent != null) {
                        onUpdateEventGrade(targetEvent.id, cleanSubject, gradeValue)
                    } else if (cleanSubject != null) {
                        onSaveNew(
                            cleanSubject,
                            title.trim().ifBlank { "Verifica di $cleanSubject" },
                            gradeValue
                        )
                    }
                }
            ) {
                Text("Salva", color = appearance.tertiaryAccent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annulla", color = TextSecondary)
            }
        }
    )
}
