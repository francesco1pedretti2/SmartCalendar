package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StudyFocusSession
import com.example.data.StudyToolsStore
import com.example.domain.DailyWorkloadBar
import com.example.domain.ProfessionalToolsEngine
import com.example.domain.RescheduleMove
import com.example.domain.StressDaySummary
import com.example.domain.StressLevel
import com.example.domain.StudyStatsCalculator
import com.example.domain.StudyStatsSummary
import com.example.model.AppDate
import com.example.model.CalendarEvent
import com.example.model.EventCategory
import com.example.model.SchoolScheduleSettings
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
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

private enum class SearchStatsSection {
    STATS,
    RESULTS
}

@Composable
fun SearchAndStatsView(
    allEvents: List<CalendarEvent>,
    today: AppDate,
    schedule: SchoolScheduleSettings,
    selectedEventIds: Set<String>,
    isSelectionMode: Boolean,
    onSelectEvent: (CalendarEvent) -> Unit,
    onLongClickEvent: (CalendarEvent) -> Unit,
    onToggleCompleted: (CalendarEvent) -> Unit,
    onShareEvent: (CalendarEvent) -> Unit,
    onQuickDelete: (CalendarEvent) -> Unit,
    onOpenDateInCalendar: (AppDate) -> Unit,
    onOpenGrades: (() -> Unit)? = null,
    focusSessions: List<StudyFocusSession> = emptyList(),
    onOpenFocusTimer: (() -> Unit)? = null,
    onApplyStressRebalance: ((List<RescheduleMove>) -> Unit)? = null
) {
    val appearance = LocalAppAppearance.current
    val reduceMotion = LocalLiquidGlassState.current.reduceMotion

    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<EventCategory?>(null) }
    var onlyPending by remember { mutableStateOf(false) }
    var manualSection by remember { mutableStateOf(SearchStatsSection.STATS) }

    val effectiveSection = if (query.isNotBlank() || selectedCategory != null || onlyPending) {
        SearchStatsSection.RESULTS
    } else {
        manualSection
    }

    val stats = remember(allEvents, today) {
        StudyStatsCalculator.compute(allEvents, today)
    }
    val filteredEvents = remember(allEvents, query, selectedCategory, onlyPending, today) {
        StudyStatsCalculator.filterEvents(
            events = allEvents,
            query = query,
            categoryFilter = selectedCategory,
            includeCompleted = !onlyPending,
            today = today
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "search_header") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Global Search Input Pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(20.dp),
                            cornerRadius = 20.dp,
                            tintColor = appearance.primaryAccent,
                            baseAlpha = 0f,
                            highlightAlpha = 0.58f,
                            borderWidth = 1.05.dp
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = appearance.primaryAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = "Cerca titolo, materia, note o data...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            cursorBrush = SolidColor(appearance.primaryAccent),
                            textStyle = TextStyle(
                                fontFamily = PlusJakartaSansFamily,
                                fontSize = 15.sp,
                                color = TextPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("global_search_input")
                        )
                    }
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = { query = "" },
                            modifier = Modifier
                                .size(36.dp)
                                .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.09f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Svuota ricerca",
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Segmented View Switch + Category Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = effectiveSection == SearchStatsSection.STATS,
                        onClick = {
                            query = ""
                            selectedCategory = null
                            onlyPending = false
                            manualSection = SearchStatsSection.STATS
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.QueryStats, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("Statistiche") },
                        colors = transparentGlassFilterChipColors(appearance.tertiaryAccent),
                        border = transparentGlassFilterChipBorder(
                            selected = effectiveSection == SearchStatsSection.STATS,
                            selectedTint = appearance.tertiaryAccent
                        ),
                        modifier = Modifier
                            .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.07f)
                            .testTag("mode_stats_tab")
                    )

                    FilterChip(
                        selected = effectiveSection == SearchStatsSection.RESULTS && selectedCategory == null && !onlyPending,
                        onClick = {
                            selectedCategory = null
                            onlyPending = false
                            manualSection = SearchStatsSection.RESULTS
                        },
                        label = { Text("Tutti (${allEvents.size})") },
                        colors = transparentGlassFilterChipColors(appearance.primaryAccent),
                        border = transparentGlassFilterChipBorder(
                            selected = effectiveSection == SearchStatsSection.RESULTS && selectedCategory == null && !onlyPending,
                            selectedTint = appearance.primaryAccent
                        ),
                        modifier = Modifier
                            .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.07f)
                            .testTag("mode_search_tab")
                    )

                    FilterChip(
                        selected = onlyPending,
                        onClick = { onlyPending = !onlyPending },
                        label = { Text("Da completare") },
                        colors = transparentGlassFilterChipColors(appearance.secondaryAccent),
                        border = transparentGlassFilterChipBorder(
                            selected = onlyPending,
                            selectedTint = appearance.secondaryAccent
                        ),
                        modifier = Modifier.liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.07f)
                    )

                    EventCategory.entries.forEach { cat ->
                        val isSelected = selectedCategory == cat
                        val catColor = cat.luminousColor()
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedCategory = if (isSelected) null else cat
                            },
                            label = { Text(cat.labelItalian) },
                            colors = transparentGlassFilterChipColors(catColor),
                            border = transparentGlassFilterChipBorder(selected = isSelected, selectedTint = catColor),
                            modifier = Modifier.liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.07f)
                        )
                    }
                }
            }
        }

        if (effectiveSection == SearchStatsSection.STATS) {
            item(key = "stats_progress_hero") {
                StudyProgressHeroCard(
                    stats = stats,
                    reduceMotion = reduceMotion,
                    onJumpToNextExam = {
                        stats.nextExamDate?.let(onOpenDateInCalendar)
                    },
                    onOpenGrades = onOpenGrades
                )
            }

            item(key = "stats_weekly_workload") {
                WeeklyWorkloadChartCard(
                    bars = stats.dailyWorkload7Days,
                    reduceMotion = reduceMotion,
                    onSelectBarDate = onOpenDateInCalendar
                )
            }

            item(key = "stats_category_breakdown") {
                CategoryBreakdownCard(
                    stats = stats,
                    reduceMotion = reduceMotion,
                    onSelectCategory = { cat ->
                        selectedCategory = cat
                    }
                )
            }

            item(key = "stats_focus_pomodoro") {
                FocusStudyStatsCard(
                    focusSessions = focusSessions,
                    today = today,
                    reduceMotion = reduceMotion,
                    onOpenFocusTimer = onOpenFocusTimer
                )
            }

            item(key = "stats_stress_radar_14") {
                StressRadar14Card(
                    allEvents = allEvents,
                    schedule = schedule,
                    today = today,
                    reduceMotion = reduceMotion,
                    onSelectDay = onOpenDateInCalendar,
                    onApplyRebalance = onApplyStressRebalance
                )
            }

            item(key = "stats_weekly_conflicts") {
                WeeklyInsightsAndConflictsCard(
                    allEvents = allEvents,
                    schedule = schedule,
                    today = today,
                    reduceMotion = reduceMotion,
                    onOpenDateInCalendar = onOpenDateInCalendar
                )
            }
        } else {
            item(key = "results_count_banner") {
                Text(
                    text = if (filteredEvents.isEmpty()) {
                        "Nessun evento corrisponde alla ricerca"
                    } else {
                        "${filteredEvents.size} ${if (filteredEvents.size == 1) "risultato trovato" else "risultati trovati"}"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = appearance.skyHighlight,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            if (filteredEvents.isNotEmpty()) {
                items(
                    items = filteredEvents,
                    key = { it.id.ifBlank { "${it.title}_${it.startDate}_${it.startTime}" } }
                ) { event ->
                    SearchResultGlassCard(
                        event = event,
                        alertSummary = event.effectiveAlertSummary(schedule),
                        isSelected = event.id in selectedEventIds,
                        isSelectionMode = isSelectionMode,
                        onClick = { onSelectEvent(event) },
                        onLongClick = { onLongClickEvent(event) },
                        onToggleCompleted = { onToggleCompleted(event) },
                        onShare = { onShareEvent(event) },
                        onQuickDelete = { onQuickDelete(event) },
                        onJumpToDate = { onOpenDateInCalendar(event.startAppDate) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StudyProgressHeroCard(
    stats: StudyStatsSummary,
    reduceMotion: Boolean,
    onJumpToNextExam: () -> Unit,
    onOpenGrades: (() -> Unit)? = null
) {
    val appearance = LocalAppAppearance.current
    val animatedRate by animateFloatAsState(
        targetValue = stats.completionRate,
        animationSpec = tween(if (reduceMotion) 0 else 720),
        label = "study_completion_ring"
    )
    val percentText = "${(animatedRate * 100f).roundToInt()}%"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = RoundedCornerShape(24.dp),
                cornerRadius = 24.dp,
                tintColor = appearance.tertiaryAccent,
                baseAlpha = 0f,
                highlightAlpha = 0.56f,
                borderWidth = 1.1.dp
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier.size(96.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = 10.dp.toPx()
                    val diameter = size.minDimension - strokeWidth
                    val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                    drawArc(
                        color = GlassWhite.copy(alpha = 0.14f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = Size(diameter, diameter),
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                appearance.primaryAccent,
                                appearance.tertiaryAccent,
                                appearance.secondaryAccent,
                                appearance.primaryAccent
                            )
                        ),
                        startAngle = -90f,
                        sweepAngle = (360f * animatedRate).coerceIn(0f, 360f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = Size(diameter, diameter),
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = percentText,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Studio",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Statistiche Studio",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (stats.totalTrackedTasks == 0) {
                        "Aggiungi verifiche o compiti per monitorare i progressi"
                    } else {
                        "${stats.completedTasks} su ${stats.totalTrackedTasks} compiti e verifiche completati"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatMiniPill(
                        label = "Verifiche",
                        value = stats.upcomingExamsCount.toString(),
                        tint = EventCategory.EXAM.luminousColor()
                    )
                    StatMiniPill(
                        label = "Compiti",
                        value = stats.upcomingHomeworkCount.toString(),
                        tint = EventCategory.HOMEWORK.luminousColor()
                    )
                    StatMiniPill(
                        label = "7 gg",
                        value = stats.eventsNext7Days.toString(),
                        tint = appearance.primaryAccent
                    )
                }
                if (onOpenGrades != null) {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(12.dp),
                                cornerRadius = 12.dp,
                                tintColor = appearance.tertiaryAccent,
                                baseAlpha = 0f,
                                borderWidth = 0.85.dp
                            )
                            .clickable(onClick = onOpenGrades)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("stats_open_grades_pill"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Grade,
                            contentDescription = null,
                            tint = appearance.tertiaryAccent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Apri Voti e Medie",
                            style = MaterialTheme.typography.labelMedium,
                            color = appearance.tertiaryAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        val examColor = EventCategory.EXAM.luminousColor()
        val nextTitle = stats.nextExamTitle
        val nextDays = stats.nextExamDaysUntil
        if (nextTitle != null && nextDays != null) {
            val countdownLabel = when (nextDays) {
                0 -> "Oggi"
                1 -> "Domani"
                else -> "Tra $nextDays giorni"
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(16.dp),
                        cornerRadius = 16.dp,
                        tintColor = examColor,
                        baseAlpha = 0.16f,
                        highlightAlpha = 0.58f
                    )
                    .clickable(onClick = onJumpToNextExam)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.School,
                        contentDescription = null,
                        tint = examColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Prossima verifica · $countdownLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = examColor,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = nextTitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = stats.nextExamDate?.formatItalianShort().orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun StatMiniPill(label: String, value: String, tint: Color) {
    Row(
        modifier = Modifier
            .liquidGlassSurface(
                shape = RoundedCornerShape(10.dp),
                cornerRadius = 10.dp,
                tintColor = tint,
                baseAlpha = 0f
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = tint,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
    }
}

@Composable
private fun WeeklyWorkloadChartCard(
    bars: List<DailyWorkloadBar>,
    reduceMotion: Boolean,
    onSelectBarDate: (AppDate) -> Unit
) {
    val appearance = LocalAppAppearance.current
    val examColor = EventCategory.EXAM.luminousColor()
    val homeworkColor = EventCategory.HOMEWORK.luminousColor()
    val otherColor = EventCategory.GENERAL.luminousColor()
    val maxDayCount = remember(bars) { bars.maxOfOrNull { it.total }?.coerceAtLeast(1) ?: 1 }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = RoundedCornerShape(22.dp),
                cornerRadius = 22.dp,
                tintColor = appearance.primaryAccent,
                baseAlpha = 0f,
                highlightAlpha = 0.50f
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Carico prossimi 7 giorni",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Tocca un giorno per aprire il calendario",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LegendDot("Verifiche", examColor)
                LegendDot("Compiti", homeworkColor)
                LegendDot("Altro", otherColor)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            bars.forEach { bar ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.075f)
                        .clickable { onSelectBarDate(bar.date) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (bar.total > 0) bar.total.toString() else "·",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (bar.total > 0) TextPrimary else TextMuted,
                        fontWeight = FontWeight.Bold
                    )

                    Canvas(
                        modifier = Modifier
                            .width(18.dp)
                            .height(74.dp)
                    ) {
                        val cr = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                        drawRoundRect(
                            color = GlassWhite.copy(alpha = 0.10f),
                            cornerRadius = cr
                        )
                        if (bar.total > 0) {
                            val totalHeight = (bar.total.toFloat() / maxDayCount.toFloat()) * size.height
                            var cursorY = size.height
                            val segments = listOf(
                                bar.other to otherColor,
                                bar.homework to homeworkColor,
                                bar.exams to examColor
                            )
                            segments.forEach { (count, segColor) ->
                                if (count > 0) {
                                    val segH = ((count.toFloat() / bar.total.toFloat()) * totalHeight).coerceAtLeast(6f)
                                    val topY = (cursorY - segH).coerceAtLeast(0f)
                                    drawRoundRect(
                                        color = segColor,
                                        topLeft = Offset(0f, topY),
                                        size = Size(size.width, cursorY - topY),
                                        cornerRadius = cr
                                    )
                                    cursorY = topY
                                }
                            }
                        }
                    }

                    Text(
                        text = bar.dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (bar.dayLabel == "Oggi") appearance.tertiaryAccent else TextSecondary,
                        fontWeight = if (bar.dayLabel == "Oggi") FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = TextSecondary
        )
    }
}

@Composable
private fun CategoryBreakdownCard(
    stats: StudyStatsSummary,
    reduceMotion: Boolean,
    onSelectCategory: (EventCategory) -> Unit
) {
    val appearance = LocalAppAppearance.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = RoundedCornerShape(22.dp),
                cornerRadius = 22.dp,
                tintColor = appearance.secondaryAccent,
                baseAlpha = 0f,
                highlightAlpha = 0.48f
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Riepilogo per categoria",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            fontWeight = FontWeight.Bold
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            EventCategory.entries.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { cat ->
                        val color = cat.luminousColor()
                        val count = stats.categoryCounts[cat] ?: 0
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.07f)
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(14.dp),
                                    cornerRadius = 14.dp,
                                    tintColor = color,
                                    baseAlpha = 0f
                                )
                                .clickable { onSelectCategory(cat) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = cat.labelItalian,
                                style = MaterialTheme.typography.labelLarge,
                                color = color,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = count.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusStudyStatsCard(
    focusSessions: List<StudyFocusSession>,
    today: AppDate,
    reduceMotion: Boolean,
    onOpenFocusTimer: (() -> Unit)? = null
) {
    val appearance = LocalAppAppearance.current
    val summary = remember(focusSessions, today) {
        StudyToolsStore.aggregateFocusStats(focusSessions, today)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = RoundedCornerShape(22.dp),
                cornerRadius = 22.dp,
                tintColor = appearance.tertiaryAccent,
                baseAlpha = 0f,
                highlightAlpha = 0.50f
            )
            .padding(16.dp)
            .testTag("stats_focus_summary_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = null,
                    tint = appearance.tertiaryAccent,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "Ore di Studio Focus",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${summary.totalSessions} sessioni completate",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
            if (onOpenFocusTimer != null) {
                GlassSecondaryCtaPill(
                    text = "Avvia Focus",
                    accent = appearance.tertiaryAccent,
                    leadingIcon = Icons.Rounded.Timer,
                    onClick = onOpenFocusTimer,
                    height = 40.dp,
                    cornerRadius = 12.dp,
                    modifier = Modifier.testTag("stats_start_focus_button")
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatMiniPill("Oggi", "${summary.todayMinutes}m", appearance.tertiaryAccent)
            StatMiniPill("7 giorni", "${summary.weekMinutes}m", appearance.primaryAccent)
            StatMiniPill("Totale", "${summary.totalMinutes}m", appearance.secondaryAccent)
        }

        if (summary.minutesBySubject.isEmpty()) {
            Text(
                text = "Completa una sessione Pomodoro per tracciare i minuti per materia.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        } else {
            val maxMin = summary.minutesBySubject.maxOf { it.second }.coerceAtLeast(1)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                summary.minutesBySubject.take(4).forEach { (subject, mins) ->
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = subject,
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "$mins min",
                                style = MaterialTheme.typography.labelSmall,
                                color = appearance.tertiaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (mins.toFloat() / maxMin.toFloat()).coerceIn(0f, 1f) },
                            color = appearance.tertiaryAccent,
                            trackColor = GlassWhite.copy(alpha = 0.12f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StressRadar14Card(
    allEvents: List<CalendarEvent>,
    schedule: SchoolScheduleSettings,
    today: AppDate,
    reduceMotion: Boolean,
    onSelectDay: (AppDate) -> Unit,
    onApplyRebalance: ((List<RescheduleMove>) -> Unit)?
) {
    val appearance = LocalAppAppearance.current
    val report = remember(allEvents, schedule, today) {
        ProfessionalToolsEngine.computeStressRadar14Days(today, allEvents, schedule)
    }

    fun stressColor(level: StressLevel): Color = when (level) {
        StressLevel.GREEN -> appearance.tertiaryAccent
        StressLevel.YELLOW -> appearance.secondaryAccent
        StressLevel.RED -> GlassError
    }

    val headerTint = when {
        report.redDaysCount > 0 -> GlassError
        report.yellowDaysCount >= 2 -> appearance.secondaryAccent
        else -> appearance.tertiaryAccent
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = RoundedCornerShape(22.dp),
                cornerRadius = 22.dp,
                tintColor = headerTint,
                baseAlpha = 0f,
                highlightAlpha = 0.52f,
                borderWidth = 1.05.dp
            )
            .padding(16.dp)
            .testTag("stress_radar_14_card"),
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
                    imageVector = Icons.Rounded.Traffic,
                    contentDescription = null,
                    tint = headerTint,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "Semaforo «Settimana Impossibile»",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Radar stress prossimi 14 giorni",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // Week 1 & Week 2 Traffic-Light Summary Pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "Prossimi 7 gg" to report.week1Level,
                "Settimana 2" to report.week2Level
            ).forEach { (label, level) ->
                val c = stressColor(level)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(12.dp),
                            cornerRadius = 12.dp,
                            tintColor = c,
                            baseAlpha = 0.14f,
                            borderWidth = 0.9.dp
                        )
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(c)
                        )
                        Text(
                            text = level.labelItalian,
                            style = MaterialTheme.typography.labelMedium,
                            color = c,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 14-day heatmap grid (2 rows of 7 days)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            report.days.chunked(7).forEachIndexed { weekIdx, weekDays ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    weekDays.forEach { day: StressDaySummary ->
                        val c = stressColor(day.level)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.08f)
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(12.dp),
                                    cornerRadius = 12.dp,
                                    tintColor = c,
                                    baseAlpha = if (day.stressScore > 0) 0.16f else 0.06f,
                                    borderWidth = if (day.level == StressLevel.RED) 1.15.dp else 0.75.dp
                                )
                                .clickable { onSelectDay(day.date) }
                                .padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            val shortDay = when (day.date.dayOfWeek()) {
                                1 -> "Lun"
                                2 -> "Mar"
                                3 -> "Mer"
                                4 -> "Gio"
                                5 -> "Ven"
                                6 -> "Sab"
                                else -> "Dom"
                            }
                            Text(
                                text = shortDay,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = TextSecondary
                            )
                            Text(
                                text = day.date.day.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(c)
                            )
                        }
                    }
                }
            }
        }

        Text(
            text = report.summaryMessage,
            style = MaterialTheme.typography.bodySmall,
            color = TextPrimary,
            fontWeight = FontWeight.Medium
        )

        if (report.suggestedMoves.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(14.dp),
                        cornerRadius = 14.dp,
                        tintColor = appearance.tertiaryAccent,
                        baseAlpha = 0.10f,
                        borderWidth = 0.85.dp
                    )
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Piano automatico salva-settimana:",
                    style = MaterialTheme.typography.labelSmall,
                    color = appearance.tertiaryAccent,
                    fontWeight = FontWeight.Bold
                )
                report.suggestedMoves.take(3).forEach { move ->
                    val timeTxt = move.suggestedStartTime?.formatHHmm()?.let { " ore $it" }.orEmpty()
                    Text(
                        text = "• ${move.eventTitle}: ${move.fromDate.formatItalianShort()} → ${move.toDate.formatItalianShort()}$timeTxt",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onApplyRebalance != null) {
                GlassSecondaryCtaPill(
                    text = "Alleggerisci e ridistribuisci (${report.suggestedMoves.size})",
                    accent = appearance.tertiaryAccent,
                    leadingIcon = Icons.Rounded.AutoFixHigh,
                    onClick = { onApplyRebalance(report.suggestedMoves) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stress_radar_rebalance_button")
                )
            }
        }
    }
}

private data class UpcomingConflictItem(
    val date: AppDate,
    val eventTitle: String,
    val conflictTitle: String,
    val timeLabel: String
)

@Composable
private fun WeeklyInsightsAndConflictsCard(
    allEvents: List<CalendarEvent>,
    schedule: SchoolScheduleSettings,
    today: AppDate,
    reduceMotion: Boolean,
    onOpenDateInCalendar: (AppDate) -> Unit
) {
    val appearance = LocalAppAppearance.current
    val overload = remember(allEvents, today) {
        ProfessionalToolsEngine.analyzeWeeklyOverload(today, allEvents)
    }
    val upcomingConflicts = remember(allEvents, schedule, today) {
        val found = mutableListOf<UpcomingConflictItem>()
        val seenPairs = HashSet<String>()
        for (offset in 0..6) {
            val date = today.plusDays(offset)
            val timedEvents = allEvents.filter { ev ->
                !ev.completed && !ev.allDay && ev.occursOn(date) && ev.startAppTime != null
            }
            timedEvents.forEach { ev ->
                val startT = ev.startAppTime ?: return@forEach
                val conflicts = ProfessionalToolsEngine.findTimeConflicts(
                    date = date,
                    startTime = startT,
                    endTime = ev.endAppTime,
                    excludeEventId = ev.id,
                    events = allEvents,
                    schedule = schedule
                )
                conflicts.forEach { c ->
                    val pairKey = listOf(ev.title, c.title).sorted().joinToString("|") + "@${date.toIsoString()}"
                    if (seenPairs.add(pairKey)) {
                        found.add(
                            UpcomingConflictItem(
                                date = date,
                                eventTitle = ev.title,
                                conflictTitle = c.title,
                                timeLabel = "${c.startTime.formatHHmm()}–${c.endTime.formatHHmm()}"
                            )
                        )
                    }
                }
            }
        }
        found.take(4)
    }

    val tint = if (upcomingConflicts.isNotEmpty() || overload?.isOverloaded == true) {
        GlassError
    } else {
        appearance.primaryAccent
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = RoundedCornerShape(22.dp),
                cornerRadius = 22.dp,
                tintColor = tint,
                baseAlpha = 0f,
                highlightAlpha = 0.48f
            )
            .padding(16.dp)
            .testTag("stats_weekly_conflicts_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(19.dp)
            )
            Text(
                text = "Controllo Conflitti & Carico",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        }

        if (overload != null) {
            Text(
                text = overload.message,
                style = MaterialTheme.typography.bodySmall,
                color = appearance.secondaryAccent,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (upcomingConflicts.isEmpty()) {
            Text(
                text = "Nessuna sovrapposizione oraria nei prossimi 7 giorni.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        } else {
            upcomingConflicts.forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.05f)
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(12.dp),
                            cornerRadius = 12.dp,
                            tintColor = GlassError,
                            baseAlpha = 0.12f,
                            borderWidth = 0.8.dp
                        )
                        .clickable { onOpenDateInCalendar(item.date) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${item.eventTitle} ↔ ${item.conflictTitle}",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${item.date.formatItalianShort()} · ${item.timeLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = GlassError
                        )
                    }
                    Text(
                        text = "Apri",
                        style = MaterialTheme.typography.labelMedium,
                        color = appearance.skyHighlight,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SearchResultGlassCard(
    event: CalendarEvent,
    alertSummary: String,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleCompleted: () -> Unit,
    onShare: () -> Unit,
    onQuickDelete: () -> Unit,
    onJumpToDate: () -> Unit
) {
    val appearance = LocalAppAppearance.current
    val reduceMotion = LocalLiquidGlassState.current.reduceMotion
    val cat = event.categoryEnum
    val accent = cat.luminousColor()
    val effectiveTint = if (isSelected) appearance.tertiaryAccent else accent

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
            .liquidGlassSurface(
                shape = RoundedCornerShape(18.dp),
                cornerRadius = 18.dp,
                tintColor = effectiveTint,
                baseAlpha = 0f,
                highlightAlpha = if (isSelected) 0.72f else 0.50f,
                borderWidth = if (isSelected) 1.6.dp else 1.0.dp
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (cat == EventCategory.HOMEWORK) {
                            Icons.AutoMirrored.Rounded.Assignment
                        } else {
                            Icons.Rounded.CalendarMonth
                        },
                        contentDescription = cat.labelItalian,
                        tint = accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${cat.labelItalian.uppercase()} · ${event.startAppDate.formatItalianShort()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                    event.startTime?.takeIf { !event.allDay }?.let { t ->
                        Text(
                            text = "· $t",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (event.completed) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (event.completed) TextMuted else TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!event.notes.isNullOrBlank()) {
                    Text(
                        text = event.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!isSelectionMode && (cat == EventCategory.HOMEWORK || cat == EventCategory.EXAM)) {
                IconButton(
                    onClick = onToggleCompleted,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.09f)
                ) {
                    Icon(
                        imageVector = if (event.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = "Segna completato",
                        tint = if (event.completed) appearance.tertiaryAccent else TextSecondary
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = alertSummary,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (!isSelectionMode) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onJumpToDate,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.09f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = "Apri giorno nel calendario",
                            tint = appearance.primaryAccent
                        )
                    }
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.09f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Condividi",
                            tint = appearance.skyHighlight
                        )
                    }
                    IconButton(
                        onClick = onQuickDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.09f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Elimina",
                            tint = GlassError
                        )
                    }
                }
            }
        }
    }
}
