package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlipToBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ai.AiSchoolAssistant
import com.example.data.StudyNoteItem
import com.example.domain.BellSprintCard
import com.example.domain.ProfessionalToolsEngine
import com.example.model.AppDate
import com.example.model.CalendarEvent
import com.example.model.SchoolScheduleSettings
import com.example.ui.components.GlassPrimaryCtaPill
import com.example.ui.components.GlassPulseBarIndicator
import com.example.ui.components.GlassSecondaryCtaPill
import com.example.ui.components.LiquidGlassOverlayBox
import com.example.ui.components.LocalLiquidGlassState
import com.example.ui.components.liquidGlassSurface
import com.example.ui.components.liquidJelly
import com.example.ui.components.transparentGlassFilterChipBorder
import com.example.ui.components.transparentGlassFilterChipColors
import com.example.ui.theme.GlassError
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BellSprintSheet(
    allEvents: List<CalendarEvent>,
    schedule: SchoolScheduleSettings,
    studyNotes: List<StudyNoteItem>,
    today: AppDate,
    isOnline: Boolean,
    onDismiss: () -> Unit,
    onSprintCompleted: (subject: String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val appearance = LocalAppAppearance.current
    val reduceMotion = LocalLiquidGlassState.current.reduceMotion
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val initialTarget = remember(allEvents, schedule, today) {
        val cal = Calendar.getInstance()
        ProfessionalToolsEngine.pickNextBellSprintTarget(
            events = allEvents,
            schedule = schedule,
            today = today,
            currentHour = cal.get(Calendar.HOUR_OF_DAY),
            currentMinute = cal.get(Calendar.MINUTE)
        )
    }
    val knownSubjects = remember(schedule, allEvents, initialTarget) {
        (listOf(initialTarget.subject) + schedule.knownSubjects(allEvents))
            .distinctBy { it.lowercase() }
            .take(8)
    }

    var activeSubject by remember(initialTarget) { mutableStateOf(initialTarget.subject) }
    var activeReason by remember(initialTarget) { mutableStateOf(initialTarget.reasonLabel) }
    var cards by remember { mutableStateOf<List<BellSprintCard>>(emptyList()) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var knownCount by remember { mutableIntStateOf(0) }
    var showBack by remember { mutableStateOf(false) }
    var sprintDone by remember { mutableStateOf(false) }

    var secondsRemaining by remember { mutableIntStateOf(60) }
    var timerRunning by remember { mutableStateOf(false) }

    var isGenerating by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Load local flashcards for the selected subject when available; otherwise generate via AI when online
    fun loadCardsForSubject(subject: String, forceAi: Boolean = false) {
        val localCards = if (!forceAi) {
            studyNotes
                .filter { it.subject.equals(subject, ignoreCase = true) }
                .flatMap { it.flashcards }
                .take(3)
                .map { fc ->
                    BellSprintCard(
                        front = fc.front,
                        back = fc.back,
                        memoryTip = "Dalle tue flashcard salvate"
                    )
                }
        } else {
            emptyList()
        }

        currentIndex = 0
        knownCount = 0
        showBack = false
        sprintDone = false
        secondsRemaining = 60
        errorMessage = null

        if (localCards.isNotEmpty()) {
            cards = localCards
            timerRunning = true
            return
        }

        if (!isOnline) {
            cards = emptyList()
            timerRunning = false
            errorMessage = "Nessuna flashcard salvata per $subject e nessuna connessione Internet per crearle con l'AI."
            return
        }

        scope.launch {
            isGenerating = true
            timerRunning = false
            val res = AiSchoolAssistant.generateBellSprintCards(
                subject = subject,
                contextTitle = initialTarget.relatedExamTitle,
                isOnline = isOnline
            )
            isGenerating = false
            res.onSuccess { generated ->
                cards = generated.take(3)
                secondsRemaining = 60
                timerRunning = generated.isNotEmpty()
            }.onFailure { err ->
                cards = emptyList()
                errorMessage = err.localizedMessage ?: "Impossibile preparare il ripasso lampo."
            }
        }
    }

    LaunchedEffect(activeSubject) {
        loadCardsForSubject(activeSubject, forceAi = false)
    }

    LaunchedEffect(timerRunning, sprintDone) {
        while (timerRunning && !sprintDone && secondsRemaining > 0) {
            delay(1_000L)
            secondsRemaining = (secondsRemaining - 1).coerceAtLeast(0)
            if (secondsRemaining == 0) {
                timerRunning = false
            }
        }
    }

    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = sheetShape,
        tonalElevation = 0.dp,
        containerColor = Color.Transparent,
        scrimColor = appearance.backgroundDeep.copy(alpha = 0.22f),
        dragHandle = null,
        contentColor = TextPrimary
    ) {
        LiquidGlassOverlayBox(
            accent = appearance.tertiaryAccent,
            shape = sheetShape,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .testTag("bell_sprint_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(12.dp),
                                    cornerRadius = 12.dp,
                                    tintColor = appearance.tertiaryAccent,
                                    baseAlpha = 0.14f,
                                    highlightAlpha = 0.60f
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = appearance.tertiaryAccent
                            )
                        }
                        Column {
                            Text(
                                text = "Ripasso Lampo · Campanella",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = activeReason,
                                style = MaterialTheme.typography.labelSmall,
                                color = appearance.skyHighlight,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("bell_sprint_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Chiudi ripasso lampo",
                            tint = TextPrimary
                        )
                    }
                }

                // Subject selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    knownSubjects.forEach { sub ->
                        val selected = activeSubject.equals(sub, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (!activeSubject.equals(sub, ignoreCase = true)) {
                                    activeSubject = sub
                                    activeReason = if (sub.equals(initialTarget.subject, ignoreCase = true)) {
                                        initialTarget.reasonLabel
                                    } else {
                                        "Sprint 60s · $sub"
                                    }
                                }
                            },
                            label = { Text(sub) },
                            colors = transparentGlassFilterChipColors(appearance.tertiaryAccent),
                            border = transparentGlassFilterChipBorder(selected, appearance.tertiaryAccent),
                            modifier = Modifier.liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                        )
                    }
                }

                // 60-Second Sprint Countdown Bar
                val timerAccent = if (secondsRemaining <= 10) GlassError else appearance.tertiaryAccent
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            cornerRadius = 18.dp,
                            tintColor = timerAccent,
                            baseAlpha = 0.12f,
                            borderWidth = 1.0.dp
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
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
                            Icon(Icons.Rounded.Timer, contentDescription = null, tint = timerAccent, modifier = Modifier.size(18.dp))
                            Text(
                                text = "${secondsRemaining}s",
                                style = MaterialTheme.typography.titleLarge,
                                color = timerAccent,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "· Carta ${(currentIndex + 1).coerceAtMost(cards.size.coerceAtLeast(1))}/${cards.size.coerceAtLeast(3)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = timerRunning,
                                onClick = {
                                    if (secondsRemaining == 0) secondsRemaining = 60
                                    timerRunning = !timerRunning
                                },
                                label = { Text(if (timerRunning) "Pausa" else "Avvia 60s") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                                colors = transparentGlassFilterChipColors(timerAccent),
                                border = transparentGlassFilterChipBorder(timerRunning, timerAccent),
                                modifier = Modifier.testTag("bell_sprint_timer_button")
                            )
                            IconButton(
                                onClick = { loadCardsForSubject(activeSubject, forceAi = true) },
                                enabled = !isGenerating,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("bell_sprint_ai_generate_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = "Rigenera 3 carte lampo AI",
                                    tint = appearance.secondaryAccent
                                )
                            }
                        }
                    }

                    LinearProgressIndicator(
                        progress = { (secondsRemaining / 60f).coerceIn(0f, 1f) },
                        color = timerAccent,
                        trackColor = GlassWhite.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }

                if (isGenerating) {
                    GlassPulseBarIndicator(
                        tint = appearance.tertiaryAccent,
                        reduceMotion = reduceMotion,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                    )
                    Text(
                        text = "Preparo 3 domande lampo su $activeSubject...",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                errorMessage?.let { err ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(16.dp),
                                cornerRadius = 16.dp,
                                tintColor = GlassError,
                                baseAlpha = 0.14f,
                                borderWidth = 0.9.dp
                            )
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = GlassError, modifier = Modifier.size(18.dp))
                            Text(err, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }
                        if (isOnline) {
                            GlassSecondaryCtaPill(
                                text = "Riprova con AI",
                                accent = appearance.tertiaryAccent,
                                leadingIcon = Icons.Rounded.Refresh,
                                onClick = { loadCardsForSubject(activeSubject, forceAi = true) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                if (sprintDone) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(22.dp),
                                cornerRadius = 22.dp,
                                tintColor = appearance.tertiaryAccent,
                                baseAlpha = 0.16f,
                                highlightAlpha = 0.64f,
                                borderWidth = 1.2.dp
                            )
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = appearance.tertiaryAccent,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "Sprint completato!",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "$knownCount su ${cards.size} concetti fissati in ${60 - secondsRemaining}s · Pronto per $activeSubject!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GlassSecondaryCtaPill(
                                text = "Nuovo sprint",
                                accent = appearance.primaryAccent,
                                leadingIcon = Icons.Rounded.Refresh,
                                onClick = { loadCardsForSubject(activeSubject, forceAi = true) },
                                modifier = Modifier.weight(1f)
                            )
                            GlassPrimaryCtaPill(
                                text = "Fatto",
                                accent = appearance.tertiaryAccent,
                                leadingIcon = Icons.Rounded.CheckCircle,
                                onClick = {
                                    onSprintCompleted(activeSubject)
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("bell_sprint_done_button")
                            )
                        }
                    }
                } else if (cards.isNotEmpty() && currentIndex in cards.indices) {
                    val activeCard = cards[currentIndex]
                    // Flip Card
                    AnimatedContent(
                        targetState = showBack to currentIndex,
                        label = "bell_sprint_card_flip"
                    ) { (isBack, _) ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 190.dp)
                                .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.08f)
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(24.dp),
                                    cornerRadius = 24.dp,
                                    tintColor = if (isBack) appearance.tertiaryAccent else appearance.primaryAccent,
                                    baseAlpha = 0.14f,
                                    highlightAlpha = 0.62f,
                                    borderWidth = 1.2.dp
                                )
                                .clickable { showBack = !showBack }
                                .padding(18.dp)
                                .testTag("bell_sprint_flip_card"),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isBack) "RISPOSTA LAMPO" else "DOMANDA SPRINT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isBack) appearance.tertiaryAccent else appearance.skyHighlight,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    imageVector = Icons.Rounded.FlipToBack,
                                    contentDescription = "Gira carta",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Text(
                                text = if (isBack) activeCard.back else activeCard.front,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = if (isBack) FontWeight.Medium else FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp)
                            )

                            Text(
                                text = if (isBack && activeCard.memoryTip.isNotBlank()) {
                                    "Trucco: ${activeCard.memoryTip}"
                                } else if (!isBack) {
                                    "Tocca la scheda per vedere la risposta"
                                } else {
                                    ""
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isBack) appearance.tertiaryAccent else TextSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassSecondaryCtaPill(
                            text = if (showBack) "Da rivedere" else "Mostra risposta",
                            accent = appearance.secondaryAccent,
                            onClick = {
                                if (!showBack) {
                                    showBack = true
                                } else if (currentIndex + 1 < cards.size) {
                                    currentIndex += 1
                                    showBack = false
                                } else {
                                    sprintDone = true
                                    timerRunning = false
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("bell_sprint_review_button")
                        )

                        GlassPrimaryCtaPill(
                            text = "Lo so ✓",
                            accent = appearance.tertiaryAccent,
                            leadingIcon = Icons.Rounded.CheckCircle,
                            onClick = {
                                knownCount++
                                if (currentIndex + 1 < cards.size) {
                                    currentIndex += 1
                                    showBack = false
                                } else {
                                    sprintDone = true
                                    timerRunning = false
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("bell_sprint_know_button")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}
