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
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.PictureAsPdf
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import kotlin.math.roundToInt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.domain.ProfessionalToolsEngine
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
    onOpenEvent: (CalendarEvent) -> Unit,
    onOpenPdfExport: (() -> Unit)? = null,
    onScheduleRecoverySession: ((subject: String, targetGrade: Double) -> Unit)? = null,
    onOpenRegisterPhotoImport: (() -> Unit)? = null,
    onScheduleTermRecoveryPlan: ((com.example.domain.TermRecoveryPlan) -> Unit)? = null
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
    var selectedTermEndDate by remember(today) {
        mutableStateOf(ProfessionalToolsEngine.suggestDefaultTermEndDate(today))
    }
    val termRecoveryPlan = remember(allEvents, schedule, selectedTermEndDate, today) {
        ProfessionalToolsEngine.computeInsufficientSubjectsRecoveryPlan(
            events = allEvents,
            schedule = schedule,
            termEndDate = selectedTermEndDate,
            today = today
        )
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

                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassPrimaryCtaPill(
                        text = "Registra voto",
                        accent = appearance.primaryAccent,
                        leadingIcon = Icons.Rounded.Add,
                        onClick = {
                            preselectedEvent = null
                            showAddDialog = true
                        },
                        height = 46.dp,
                        cornerRadius = 15.dp,
                        modifier = Modifier.testTag("add_grade_button")
                    )
                    if (onOpenRegisterPhotoImport != null) {
                        GlassSecondaryCtaPill(
                            text = "Foto Voti AI",
                            accent = appearance.secondaryAccent,
                            leadingIcon = Icons.Rounded.AutoGraph,
                            onClick = onOpenRegisterPhotoImport,
                            height = 46.dp,
                            cornerRadius = 15.dp,
                            modifier = Modifier.testTag("grades_photo_ai_button")
                        )
                    }
                    if (onOpenPdfExport != null) {
                        GlassSecondaryCtaPill(
                            text = "Pagella PDF",
                            accent = appearance.tertiaryAccent,
                            leadingIcon = Icons.Rounded.PictureAsPdf,
                            onClick = onOpenPdfExport,
                            height = 46.dp,
                            cornerRadius = 15.dp,
                            modifier = Modifier.testTag("grades_export_pdf_button")
                        )
                    }
                }
            }
        }

        if (overview.subjectSummaries.isNotEmpty()) {
            item(key = "term_recovery_plan") {
                TermRecoveryPlanCard(
                    plan = termRecoveryPlan,
                    today = today,
                    selectedTermEndDate = selectedTermEndDate,
                    onSelectTermEndDate = { selectedTermEndDate = it },
                    onScheduleTermPlan = onScheduleTermRecoveryPlan
                )
            }
        }

        item(key = "grades_simulator") {
            GradeTargetSimulatorCard(
                allEvents = allEvents,
                subjectSummaries = overview.subjectSummaries,
                knownSubjects = knownSubjects,
                reduceMotion = reduceMotion,
                onScheduleRecoverySession = onScheduleRecoverySession
            )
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
private fun TermRecoveryPlanCard(
    plan: com.example.domain.TermRecoveryPlan,
    today: AppDate,
    selectedTermEndDate: AppDate,
    onSelectTermEndDate: (AppDate) -> Unit,
    onScheduleTermPlan: ((com.example.domain.TermRecoveryPlan) -> Unit)?
) {
    val appearance = LocalAppAppearance.current
    val hasInsufficient = plan.items.any { it.currentAverage < 6.0 }
    val cardAccent = when {
        hasInsufficient -> GlassError
        plan.items.isNotEmpty() -> androidx.compose.ui.graphics.Color(0xFFFFAA00)
        else -> appearance.tertiaryAccent
    }

    val presets = remember(today) {
        val defaultEnd = ProfessionalToolsEngine.suggestDefaultTermEndDate(today)
        val q1Year = if (today.month >= 9) today.year + 1 else today.year
        val q1End = AppDate(q1Year, 1, 31)
        val yearEnd = AppDate(q1Year, 6, 8)
        listOf(
            defaultEnd to if (defaultEnd.month == 1) "Fine 1º Q (31 Gen)" else "Fine Anno (8 Giu)",
            q1End to "31 Gen",
            yearEnd to "8 Giu"
        ).distinctBy { it.first }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = RoundedCornerShape(22.dp),
                cornerRadius = 22.dp,
                tintColor = cardAccent,
                baseAlpha = if (hasInsufficient) 0.10f else 0f,
                highlightAlpha = 0.56f,
                borderWidth = 1.05.dp
            )
            .padding(14.dp)
            .testTag("term_recovery_plan_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Piano Recupero Fine Quadrimestre",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = plan.summaryMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (hasInsufficient) GlassError else TextSecondary
                )
            }
            Text(
                text = "${plan.daysRemaining}g",
                style = MaterialTheme.typography.titleMedium,
                color = cardAccent,
                fontWeight = FontWeight.ExtraBold
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presets.forEach { (presetDate, label) ->
                val active = presetDate == selectedTermEndDate
                FilterChip(
                    selected = active,
                    onClick = { onSelectTermEndDate(presetDate) },
                    label = { Text(label) },
                    colors = transparentGlassFilterChipColors(cardAccent),
                    border = transparentGlassFilterChipBorder(active, cardAccent)
                )
            }
        }

        plan.items.take(4).forEach { item ->
            val avgTxt = String.format(Locale.ITALIAN, "%.2f", item.currentAverage)
            val neededTxt = item.neededNextGradeForPass?.let { CalendarEvent.formatItalianGrade(it) } ?: "6"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(14.dp),
                        cornerRadius = 14.dp,
                        tintColor = cardAccent,
                        baseAlpha = 0.08f
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${item.subject} · Media $avgTxt",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.urgencyLabel} · Serve $neededTxt al prossimo voto · ${item.recommendedWeeklyHours}h/sett",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 2
                    )
                }
            }
        }

        if (plan.items.isNotEmpty() && onScheduleTermPlan != null) {
            GlassPrimaryCtaPill(
                text = "Pianifica Recupero Prioritario",
                accent = cardAccent,
                leadingIcon = Icons.Rounded.EventAvailable,
                onClick = { onScheduleTermPlan(plan) },
                height = 46.dp,
                cornerRadius = 14.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("schedule_term_recovery_button")
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GradeTargetSimulatorCard(
    allEvents: List<CalendarEvent>,
    subjectSummaries: List<SubjectGradeSummary>,
    knownSubjects: List<String>,
    reduceMotion: Boolean,
    onScheduleRecoverySession: ((subject: String, targetGrade: Double) -> Unit)? = null
) {
    val appearance = LocalAppAppearance.current
    val scopeChoices = remember(subjectSummaries, knownSubjects) {
        val subjects = (subjectSummaries.map { it.subject } + knownSubjects)
            .distinctBy { it.lowercase() }
            .take(8)
        listOf("Media generale") + subjects
    }
    var selectedScope by remember { mutableStateOf("Media generale") }
    var targetAverage by remember { mutableDoubleStateOf(7.0) }
    var remainingTests by remember { mutableIntStateOf(1) }
    var whatIfNextGrade by remember { mutableDoubleStateOf(7.0) }
    var whatIfActive by remember { mutableStateOf(true) }
    var hypotheticalGrades by remember { mutableStateOf<List<Double>>(emptyList()) }

    val baseGrades = remember(allEvents, selectedScope) {
        if (selectedScope == "Media generale") {
            allEvents.mapNotNull { it.grade?.takeIf { g -> g in 1.0..10.0 } }
        } else {
            allEvents.filter { ev ->
                val sub = ev.effectiveSubject() ?: SmartEventParser.detectSubject(ev.title, ev.categoryEnum)
                sub != null && sub.equals(selectedScope, ignoreCase = true)
            }.mapNotNull { it.grade?.takeIf { g -> g in 1.0..10.0 } }
        }
    }

    val effectiveSimulated = remember(whatIfActive, whatIfNextGrade, hypotheticalGrades) {
        if (whatIfActive) listOf(whatIfNextGrade) + hypotheticalGrades else hypotheticalGrades
    }

    val simResult = remember(baseGrades, effectiveSimulated, targetAverage, remainingTests) {
        ProfessionalToolsEngine.simulateGrades(
            currentGrades = baseGrades,
            hypotheticalGrades = effectiveSimulated,
            targetAverage = targetAverage,
            remainingTestsCount = remainingTests
        )
    }

    val neededBaseOnly = remember(baseGrades, targetAverage, remainingTests) {
        ProfessionalToolsEngine.simulateGrades(
            currentGrades = baseGrades,
            hypotheticalGrades = emptyList(),
            targetAverage = targetAverage,
            remainingTestsCount = remainingTests
        )
    }

    val neededGrade = neededBaseOnly.neededAverageOnRemaining
    val (safetyLabel, accent) = when {
        simResult.targetMet -> "Al sicuro · Obiettivo centrato" to appearance.tertiaryAccent
        neededGrade != null && neededGrade <= 8.25 -> "Recuperabile con costanza" to appearance.secondaryAccent
        else -> "Zona critica · Serve recupero" to GlassError
    }

    val recoveryTargetSubject = if (selectedScope != "Media generale") {
        selectedScope
    } else {
        subjectSummaries.minByOrNull { it.average }?.subject ?: knownSubjects.firstOrNull() ?: "Studio Generale"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = RoundedCornerShape(22.dp),
                cornerRadius = 22.dp,
                tintColor = accent,
                baseAlpha = 0f,
                highlightAlpha = 0.54f,
                borderWidth = 1.05.dp
            )
            .padding(14.dp)
            .testTag("grade_target_simulator_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoGraph,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "Calcolatore «Salva-Media» (What-If)",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = safetyLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Scope picker
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            scopeChoices.forEach { scope ->
                val isSel = selectedScope == scope
                FilterChip(
                    selected = isSel,
                    onClick = { selectedScope = scope },
                    label = { Text(scope) },
                    colors = transparentGlassFilterChipColors(appearance.primaryAccent),
                    border = transparentGlassFilterChipBorder(isSel, appearance.primaryAccent),
                    modifier = Modifier.liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                )
            }
        }

        // Interactive What-If Next Test Slider (Salva-Media)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassSurface(
                    shape = RoundedCornerShape(16.dp),
                    cornerRadius = 16.dp,
                    tintColor = appearance.primaryAccent,
                    baseAlpha = 0.10f,
                    borderWidth = 0.85.dp
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Se alla prossima prova prendo:",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                FilterChip(
                    selected = whatIfActive,
                    onClick = { whatIfActive = !whatIfActive },
                    label = {
                        Text(
                            text = if (whatIfActive) CalendarEvent.formatItalianGrade(whatIfNextGrade) else "Disattivato",
                            fontWeight = FontWeight.ExtraBold
                        )
                    },
                    colors = transparentGlassFilterChipColors(appearance.tertiaryAccent),
                    border = transparentGlassFilterChipBorder(whatIfActive, appearance.tertiaryAccent)
                )
            }

            Slider(
                value = whatIfNextGrade.toFloat(),
                onValueChange = { raw ->
                    whatIfActive = true
                    whatIfNextGrade = ((raw * 4f).roundToInt() / 4.0).coerceIn(3.0, 10.0)
                },
                valueRange = 3.0f..10.0f,
                steps = 27,
                colors = SliderDefaults.colors(
                    thumbColor = appearance.tertiaryAccent,
                    activeTrackColor = appearance.tertiaryAccent,
                    inactiveTrackColor = GlassWhite.copy(alpha = 0.16f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("what_if_next_grade_slider")
            )
        }

        // Target & remaining tests controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Obiettivo:",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                IconButton(
                    onClick = { targetAverage = (targetAverage - 0.25).coerceAtLeast(5.0) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Abbassa obiettivo simulatore", tint = TextPrimary)
                }
                Text(
                    text = CalendarEvent.formatItalianGrade(targetAverage),
                    style = MaterialTheme.typography.titleSmall,
                    color = accent,
                    fontWeight = FontWeight.ExtraBold
                )
                IconButton(
                    onClick = { targetAverage = (targetAverage + 0.25).coerceAtMost(10.0) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Alza obiettivo simulatore", tint = accent)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(1, 2, 3).forEach { count ->
                    val active = remainingTests == count
                    FilterChip(
                        selected = active,
                        onClick = { remainingTests = count },
                        label = { Text(if (count == 1) "1 prova" else "$count prove") },
                        colors = transparentGlassFilterChipColors(appearance.tertiaryAccent),
                        border = transparentGlassFilterChipBorder(active, appearance.tertiaryAccent)
                    )
                }
            }
        }

        // Extra hypothetical grades
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (hypotheticalGrades.isEmpty()) {
                        "Aggiungi altre prove simulate (opzionale):"
                    } else {
                        "Prove extra (${hypotheticalGrades.size}/3):"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                if (hypotheticalGrades.isNotEmpty()) {
                    Text(
                        text = "Azzera",
                        style = MaterialTheme.typography.labelSmall,
                        color = GlassError,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { hypotheticalGrades = emptyList() }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            if (hypotheticalGrades.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    hypotheticalGrades.forEachIndexed { idx, g ->
                        FilterChip(
                            selected = true,
                            onClick = {
                                hypotheticalGrades = hypotheticalGrades.toMutableList().apply { removeAt(idx) }
                            },
                            label = { Text("+ ${CalendarEvent.formatItalianGrade(g)}") },
                            trailingIcon = {
                                Icon(Icons.Rounded.Close, contentDescription = "Rimuovi voto simulato", modifier = Modifier.size(14.dp))
                            },
                            colors = transparentGlassFilterChipColors(appearance.tertiaryAccent),
                            border = transparentGlassFilterChipBorder(true, appearance.tertiaryAccent)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(5.0, 6.0, 6.5, 7.0, 7.5, 8.0, 9.0, 10.0).forEach { g ->
                    FilterChip(
                        selected = false,
                        enabled = hypotheticalGrades.size < 3,
                        onClick = {
                            if (hypotheticalGrades.size < 3) {
                                hypotheticalGrades = hypotheticalGrades + g
                            }
                        },
                        label = { Text("+${CalendarEvent.formatItalianGrade(g)}") },
                        colors = transparentGlassFilterChipColors(appearance.primaryAccent),
                        border = transparentGlassFilterChipBorder(false, appearance.primaryAccent)
                    )
                }
            }
        }

        // Live Before -> After Result + Risk Gauge
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassSurface(
                    shape = RoundedCornerShape(14.dp),
                    cornerRadius = 14.dp,
                    tintColor = accent,
                    baseAlpha = 0.14f,
                    borderWidth = 0.9.dp
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val currentTxt = simResult.currentAverage?.let { String.format(Locale.ITALIAN, "%.2f", it) } ?: "—"
            val resultTxt = simResult.resultingAverage?.let { String.format(Locale.ITALIAN, "%.2f", it) } ?: "—"
            val delta = if (simResult.currentAverage != null && simResult.resultingAverage != null) {
                simResult.resultingAverage - simResult.currentAverage
            } else null
            val deltaTxt = delta?.let { d ->
                val sign = if (d >= 0) "+" else ""
                " ($sign${String.format(Locale.ITALIAN, "%.2f", d)})"
            }.orEmpty()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Attuale: $currentTxt",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                Text(
                    text = "Nuova media: $resultTxt$deltaTxt",
                    style = MaterialTheme.typography.titleSmall,
                    color = accent,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            LinearProgressIndicator(
                progress = { (((simResult.resultingAverage ?: 0.0) / 10.0).toFloat()).coerceIn(0f, 1f) },
                color = accent,
                trackColor = GlassWhite.copy(alpha = 0.14f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
            )

            Text(
                text = simResult.statusText,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
                fontWeight = FontWeight.Medium
            )
        }

        if (onScheduleRecoverySession != null) {
            GlassSecondaryCtaPill(
                text = "Pianifica recupero $recoveryTargetSubject (45m)",
                accent = accent,
                leadingIcon = Icons.Rounded.EventAvailable,
                onClick = { onScheduleRecoverySession(recoveryTargetSubject, targetAverage) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("what_if_schedule_recovery_button")
            )
        }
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
