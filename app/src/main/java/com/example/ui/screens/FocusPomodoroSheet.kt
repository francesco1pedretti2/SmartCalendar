package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.StudyFocusSession
import com.example.data.StudyToolsStore
import com.example.model.AppDate
import com.example.model.CalendarEvent
import com.example.notifications.FocusPresetOption
import com.example.notifications.FocusTimerController
import com.example.ui.components.GlassPrimaryCtaPill
import com.example.ui.components.GlassSecondaryCtaPill
import com.example.ui.components.LiquidGlassOverlayBox
import com.example.ui.components.LocalLiquidGlassState
import com.example.ui.components.liquidGlassSurface
import com.example.ui.components.liquidJelly
import com.example.ui.components.transparentGlassFilterChipBorder
import com.example.ui.components.transparentGlassFilterChipColors
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FocusPomodoroSheet(
    initialSubject: String,
    linkedEvent: CalendarEvent?,
    knownSubjects: List<String>,
    focusSessions: List<StudyFocusSession>,
    today: AppDate,
    onDismiss: () -> Unit,
    onSessionCompleted: (subject: String, durationMinutes: Int, linkedEvent: CalendarEvent?) -> Unit
) {
    val context = LocalContext.current
    val appearance = LocalAppAppearance.current
    val reduceMotion = LocalLiquidGlassState.current.reduceMotion
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(initialSubject, linkedEvent?.id) {
        FocusTimerController.ensureLoaded(context)
        if (initialSubject.isNotBlank() || linkedEvent != null) {
            FocusTimerController.bindSubjectAndEvent(
                context = context,
                subject = initialSubject,
                eventId = linkedEvent?.id,
                eventTitle = linkedEvent?.title
            )
        }
    }

    val timerState by FocusTimerController.state.collectAsStateWithLifecycle()
    val selectedPreset = timerState.preset
    val isBreakPhase = timerState.isBreakPhase
    val isRunning = timerState.isRunning
    val selectedSubject = timerState.subject
    val phaseTotalSeconds = timerState.phaseTotalSeconds

    var remainingSeconds by remember(timerState) {
        mutableIntStateOf(timerState.remainingSecondsAt(System.currentTimeMillis()))
    }

    LaunchedEffect(timerState.isRunning, timerState.endTimeMillis, timerState.pausedRemainingSeconds) {
        if (!timerState.isRunning) {
            remainingSeconds = timerState.remainingSecondsAt(System.currentTimeMillis())
            return@LaunchedEffect
        }
        while (true) {
            val now = System.currentTimeMillis()
            if (FocusTimerController.handleFinishIfElapsed(context, now) { sub, mins ->
                    onSessionCompleted(sub, mins, linkedEvent)
                }
            ) {
                break
            }
            remainingSeconds = timerState.remainingSecondsAt(now)
            delay(500L)
        }
    }

    val focusStats = remember(focusSessions, today) {
        StudyToolsStore.aggregateFocusStats(focusSessions, today)
    }
    val progress = remember(remainingSeconds, phaseTotalSeconds) {
        if (phaseTotalSeconds <= 0) 0f
        else 1f - (remainingSeconds.toFloat() / phaseTotalSeconds.toFloat()).coerceIn(0f, 1f)
    }
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(if (reduceMotion) 0 else 350),
        label = "focus_timer_ring"
    )
    val phaseAccent = if (isBreakPhase) appearance.tertiaryAccent else appearance.primaryAccent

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
            accent = phaseAccent,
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
                // Header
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
                                    tintColor = phaseAccent,
                                    baseAlpha = 0f
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isBreakPhase) Icons.Rounded.Coffee else Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = phaseAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Timer Focus Pomodoro",
                                style = MaterialTheme.typography.headlineSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = linkedEvent?.title ?: "Sessioni cronometrate per materia",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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
                            contentDescription = "Chiudi timer focus",
                            tint = TextMuted
                        )
                    }
                }

                // Preset selector
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FocusPresetOption.entries.forEach { preset ->
                        val isSel = selectedPreset == preset
                        FilterChip(
                            selected = isSel,
                            onClick = { FocusTimerController.selectPreset(context, preset) },
                            label = { Text(preset.label) },
                            colors = transparentGlassFilterChipColors(appearance.primaryAccent),
                            border = transparentGlassFilterChipBorder(isSel, appearance.primaryAccent),
                            modifier = Modifier
                                .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.07f)
                                .testTag("focus_preset_${preset.name}")
                        )
                    }
                }

                // Subject selector
                val subjectChoices = remember(knownSubjects, initialSubject) {
                    (listOf("Studio Generale") + knownSubjects + initialSubject)
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .distinctBy { it.lowercase() }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    subjectChoices.forEach { sub ->
                        val selected = selectedSubject.equals(sub, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = { FocusTimerController.selectSubject(context, sub) },
                            label = { Text(sub) },
                            colors = transparentGlassFilterChipColors(appearance.tertiaryAccent),
                            border = transparentGlassFilterChipBorder(selected, appearance.tertiaryAccent),
                            modifier = Modifier.liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                        )
                    }
                }

                // Center Countdown Ring
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(24.dp),
                            cornerRadius = 24.dp,
                            tintColor = phaseAccent,
                            baseAlpha = 0f,
                            highlightAlpha = 0.56f,
                            borderWidth = 1.1.dp
                        )
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(176.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val strokeWidth = 12.dp.toPx()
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
                                        listOf(
                                            phaseAccent,
                                            appearance.tertiaryAccent,
                                            appearance.secondaryAccent,
                                            phaseAccent
                                        )
                                    ),
                                    startAngle = -90f,
                                    sweepAngle = (360f * animatedProgress).coerceIn(0f, 360f),
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = Size(diameter, diameter),
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (isBreakPhase) "PAUSA" else "FOCUS",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = phaseAccent,
                                    fontWeight = FontWeight.Bold
                                )
                                val mins = (remainingSeconds / 60).coerceAtLeast(0)
                                val secs = (remainingSeconds % 60).coerceAtLeast(0)
                                Text(
                                    text = String.format("%02d:%02d", mins, secs),
                                    style = MaterialTheme.typography.displayMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.testTag("focus_timer_readout")
                                )
                                Text(
                                    text = selectedSubject,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GlassPrimaryCtaPill(
                                text = when {
                                    isRunning -> "Pausa"
                                    remainingSeconds < phaseTotalSeconds -> "Riprendi"
                                    isBreakPhase -> "Avvia Pausa"
                                    else -> "Avvia Focus (Now Bar)"
                                },
                                accent = phaseAccent,
                                leadingIcon = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                onClick = {
                                    if (isRunning) {
                                        FocusTimerController.pause(context)
                                    } else {
                                        FocusTimerController.startOrResume(context)
                                    }
                                },
                                height = 48.dp,
                                cornerRadius = 15.dp,
                                modifier = Modifier
                                    .weight(1.35f)
                                    .testTag("focus_play_pause_button")
                            )

                            GlassSecondaryCtaPill(
                                text = "Reset",
                                accent = appearance.secondaryAccent,
                                leadingIcon = Icons.Rounded.Refresh,
                                onClick = { FocusTimerController.stopAndReset(context) },
                                height = 48.dp,
                                cornerRadius = 15.dp,
                                modifier = Modifier
                                    .weight(0.85f)
                                    .testTag("focus_reset_button")
                            )
                        }

                        if (!isBreakPhase) {
                            val elapsedMinutes = ((phaseTotalSeconds - remainingSeconds) / 60).coerceAtLeast(1)
                            val canLogNow = remainingSeconds < phaseTotalSeconds || !isRunning
                            Row(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                                    .liquidGlassSurface(
                                        shape = RoundedCornerShape(12.dp),
                                        cornerRadius = 12.dp,
                                        tintColor = appearance.tertiaryAccent,
                                        baseAlpha = 0f
                                    )
                                    .clickable(enabled = canLogNow) {
                                        val minsToLog = if (remainingSeconds == phaseTotalSeconds) {
                                            selectedPreset.focusMinutes
                                        } else {
                                            elapsedMinutes
                                        }
                                        FocusTimerController.stopAndReset(context)
                                        onSessionCompleted(selectedSubject, minsToLog, linkedEvent)
                                        FocusTimerController.togglePhase(context)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                    .testTag("focus_complete_now_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = appearance.tertiaryAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (remainingSeconds == phaseTotalSeconds) {
                                        "Registra sessione rapida (+${selectedPreset.focusMinutes} min)"
                                    } else {
                                        "Completa ora e registra (+${elapsedMinutes} min)"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = appearance.tertiaryAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Focus stats summary
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            cornerRadius = 18.dp,
                            tintColor = appearance.secondaryAccent,
                            baseAlpha = 0f
                        )
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Tempo di studio registrato",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Oggi ${focusStats.todayMinutes}m · 7g ${focusStats.weekMinutes}m",
                            style = MaterialTheme.typography.labelMedium,
                            color = appearance.skyHighlight,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (focusStats.minutesBySubject.isEmpty()) {
                        Text(
                            text = "Nessuna sessione ancora registrata. Completa un Pomodoro per vedere il grafico per materia.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    } else {
                        val maxSub = focusStats.minutesBySubject.maxOf { it.second }.coerceAtLeast(1)
                        focusStats.minutesBySubject.take(4).forEach { (sub, mins) ->
                            val hrs = mins / 60
                            val rem = mins % 60
                            val fmt = if (hrs > 0) "${hrs}h ${rem}m" else "${mins} min"
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = fmt,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = appearance.tertiaryAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (mins.toFloat() / maxSub.toFloat()).coerceIn(0f, 1f) },
                                    color = appearance.tertiaryAccent,
                                    trackColor = GlassWhite.copy(alpha = 0.14f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}
