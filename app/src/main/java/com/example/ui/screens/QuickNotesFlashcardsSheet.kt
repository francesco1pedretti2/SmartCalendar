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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.AiSchoolAssistant
import com.example.data.StudyNoteItem
import com.example.domain.DueFlashcardEntry
import com.example.domain.ProfessionalToolsEngine
import com.example.model.AppDate
import com.example.ui.components.GlassPrimaryCtaPill
import com.example.ui.components.GlassPulseBarIndicator
import com.example.ui.components.GlassSecondaryCtaPill
import com.example.ui.components.LiquidGlassOverlayBox
import com.example.ui.components.LocalLiquidGlassState
import com.example.ui.components.liquidGlassSurface
import com.example.ui.components.liquidJelly
import com.example.ui.components.transparentGlassFilterChipBorder
import com.example.ui.components.transparentGlassFilterChipColors
import com.example.ui.rememberVoiceInputController
import com.example.ui.theme.GlassError
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickNotesFlashcardsSheet(
    savedNotes: List<StudyNoteItem>,
    knownSubjects: List<String>,
    today: AppDate = AppDate.today(),
    isOnline: Boolean,
    onDismiss: () -> Unit,
    onSaveNote: (StudyNoteItem) -> Unit,
    onDeleteNote: (String) -> Unit,
    onToggleFlashcardMastered: (noteId: String, cardId: String) -> Unit,
    onReviewFlashcardSm2: (noteId: String, cardId: String, quality: Int) -> Unit = { _, _, _ -> },
    onLaunchQuizForNote: (topic: String, subject: String?) -> Unit
) {
    val scope = rememberCoroutineScope()
    val appearance = LocalAppAppearance.current
    val reduceMotion = LocalLiquidGlassState.current.reduceMotion
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var subjectInput by remember { mutableStateOf(knownSubjects.firstOrNull().orEmpty()) }
    var notesInput by remember { mutableStateOf("") }
    var voiceBaseText by remember { mutableStateOf("") }
    var isGenerating by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var activeDeckId by remember { mutableStateOf<String?>(null) }
    var sm2QueueActive by remember { mutableStateOf(false) }
    var sm2ShowBack by remember { mutableStateOf(false) }
    var cardIndex by remember { mutableIntStateOf(0) }
    var showBack by remember { mutableStateOf(false) }

    val dueEntries: List<DueFlashcardEntry> = remember(savedNotes, today) {
        ProfessionalToolsEngine.dueFlashcards(savedNotes, today)
    }

    val activeNote = remember(savedNotes, activeDeckId) {
        savedNotes.firstOrNull { it.id == activeDeckId }
    }

    val voiceController = rememberVoiceInputController(
        onListeningStarted = {
            voiceBaseText = notesInput
            errorMessage = null
        },
        onTranscriptUpdate = { spoken, isFinal ->
            val prefix = voiceBaseText.trim()
            val combined = if (prefix.isBlank()) spoken else "$prefix $spoken"
            notesInput = combined.take(3500)
            if (isFinal) {
                voiceBaseText = notesInput
            }
        },
        onErrorMessage = { msg -> errorMessage = msg }
    )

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
        onDismissRequest = {
            voiceController.stop()
            onDismiss()
        },
        sheetState = sheetState,
        shape = sheetShape,
        tonalElevation = 0.dp,
        containerColor = Color.Transparent,
        scrimColor = appearance.backgroundDeep.copy(alpha = 0.20f),
        dragHandle = null,
        contentColor = TextPrimary
    ) {
        LiquidGlassOverlayBox(
            accent = appearance.tertiaryAccent,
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
                                    tintColor = appearance.tertiaryAccent,
                                    baseAlpha = 0f
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Style,
                                contentDescription = null,
                                tint = appearance.tertiaryAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Appunti e Flashcard",
                                style = MaterialTheme.typography.headlineSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Detta o scrivi appunti per ottenere riassunto + carte",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            voiceController.stop()
                            onDismiss()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.09f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Chiudi appunti e flashcard",
                            tint = TextMuted
                        )
                    }
                }

                if (sm2QueueActive) {
                    val currentDue = dueEntries.firstOrNull()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ripasso Intelligente (SM-2)",
                                style = MaterialTheme.typography.titleMedium,
                                color = appearance.tertiaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (dueEntries.isEmpty()) {
                                    "Tutte le carte in scadenza ripassate per oggi!"
                                } else {
                                    "${dueEntries.size} ${if (dueEntries.size == 1) "carta" else "carte"} da ripassare oggi"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        GlassSecondaryCtaPill(
                            text = "Mazzi",
                            accent = appearance.primaryAccent,
                            leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
                            onClick = { sm2QueueActive = false; sm2ShowBack = false },
                            height = 38.dp,
                            cornerRadius = 12.dp
                        )
                    }

                    if (currentDue == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(18.dp),
                                    cornerRadius = 18.dp,
                                    tintColor = appearance.tertiaryAccent,
                                    baseAlpha = 0.12f
                                )
                                .padding(18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Ottimo lavoro! Nessun'altra flashcard in scadenza oggi.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        Text(
                            text = "${currentDue.subject.uppercase()} · ${currentDue.noteTitle}",
                            style = MaterialTheme.typography.labelSmall,
                            color = appearance.skyHighlight,
                            fontWeight = FontWeight.Bold
                        )
                        AnimatedContent(targetState = sm2ShowBack, label = "sm2_flip") { isBack ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 172.dp)
                                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                                    .liquidGlassSurface(
                                        shape = RoundedCornerShape(22.dp),
                                        cornerRadius = 22.dp,
                                        tintColor = if (isBack) appearance.tertiaryAccent else appearance.primaryAccent,
                                        baseAlpha = if (isBack) 0.10f else 0f,
                                        highlightAlpha = 0.62f,
                                        borderWidth = 1.2.dp
                                    )
                                    .clickable { sm2ShowBack = !sm2ShowBack }
                                    .padding(18.dp)
                                    .testTag("sm2_flashcard_box"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (isBack) "RISPOSTA · VALUTA RICORDO" else "DOMANDA · TOCCA PER GIRARE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isBack) appearance.tertiaryAccent else appearance.skyHighlight,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (isBack) currentDue.card.back else currentDue.card.front,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                Triple("Ripeti", 0, GlassError),
                                Triple("Difficile", 2, Color(0xFFFFAA00)),
                                Triple("Bene", 3, appearance.primaryAccent),
                                Triple("Facile", 5, appearance.tertiaryAccent)
                            ).forEach { (label, quality, pillTint) ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.07f)
                                        .liquidGlassSurface(
                                            shape = RoundedCornerShape(14.dp),
                                            cornerRadius = 14.dp,
                                            tintColor = pillTint,
                                            baseAlpha = 0.14f,
                                            borderWidth = 0.9.dp
                                        )
                                        .clickable {
                                            onReviewFlashcardSm2(currentDue.noteId, currentDue.card.id, quality)
                                            sm2ShowBack = false
                                        }
                                        .padding(vertical = 10.dp)
                                        .testTag("sm2_rate_$quality"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                } else if (activeNote == null) {
                    if (savedNotes.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.05f)
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(18.dp),
                                    cornerRadius = 18.dp,
                                    tintColor = if (dueEntries.isNotEmpty()) appearance.tertiaryAccent else appearance.primaryAccent,
                                    baseAlpha = if (dueEntries.isNotEmpty()) 0.10f else 0f
                                )
                                .clickable(enabled = dueEntries.isNotEmpty()) {
                                    sm2QueueActive = true
                                    sm2ShowBack = false
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                .testTag("sm2_due_banner"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Da ripassare oggi (SM-2): ${dueEntries.size} carte",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (dueEntries.isNotEmpty()) appearance.tertiaryAccent else TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (dueEntries.isNotEmpty()) {
                                        "Ripetizione spaziata intelligente per ricordare a lungo"
                                    } else {
                                        "Tutte le flashcard sono in pari per oggi!"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            if (dueEntries.isNotEmpty()) {
                                GlassPrimaryCtaPill(
                                    text = "Avvia",
                                    accent = appearance.tertiaryAccent,
                                    onClick = {
                                        sm2QueueActive = true
                                        sm2ShowBack = false
                                    },
                                    height = 38.dp,
                                    cornerRadius = 12.dp,
                                    modifier = Modifier.testTag("sm2_start_queue_button")
                                )
                            }
                        }
                    }
                    // Composer mode + saved decks list
                    OutlinedTextField(
                        value = subjectInput,
                        onValueChange = { subjectInput = it.take(50) },
                        label = { Text("Materia (es. Storia, Biologia)") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (knownSubjects.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            knownSubjects.take(7).forEach { s ->
                                val selected = subjectInput.equals(s, ignoreCase = true)
                                FilterChip(
                                    selected = selected,
                                    onClick = { subjectInput = s },
                                    label = { Text(s) },
                                    colors = transparentGlassFilterChipColors(appearance.primaryAccent),
                                    border = transparentGlassFilterChipBorder(selected, appearance.primaryAccent)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = notesInput,
                        onValueChange = { notesInput = it.take(3500) },
                        label = { Text("Appunti rapidi o trascrizione vocale") },
                        minLines = 3,
                        maxLines = 6,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_notes_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassSecondaryCtaPill(
                            text = if (voiceController.isListening) "Ferma dettatura" else "Detta appunti",
                            accent = if (voiceController.isListening) GlassError else appearance.primaryAccent,
                            leadingIcon = if (voiceController.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            onClick = { voiceController.toggle() },
                            height = 48.dp,
                            cornerRadius = 14.dp,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("notes_voice_dictate_button")
                        )

                        GlassPrimaryCtaPill(
                            text = "Crea Flashcard AI",
                            accent = appearance.tertiaryAccent,
                            leadingIcon = Icons.Rounded.AutoAwesome,
                            enabled = !isGenerating && notesInput.trim().length >= 10,
                            isLoading = isGenerating,
                            onClick = {
                                voiceController.stop()
                                errorMessage = null
                                isGenerating = true
                                scope.launch {
                                    val res = AiSchoolAssistant.generateNotesSummaryAndFlashcardsWithAi(
                                        subjectHint = subjectInput.takeIf { it.isNotBlank() },
                                        rawNotes = notesInput,
                                        isOnline = isOnline
                                    )
                                    isGenerating = false
                                    res.onSuccess { ai ->
                                        val note = StudyNoteItem(
                                            id = "note_${System.currentTimeMillis()}",
                                            subject = ai.subject ?: subjectInput.ifBlank { "Generale" },
                                            title = ai.topicTitle,
                                            rawContent = notesInput.trim(),
                                            summaryPoints = ai.summaryPoints,
                                            flashcards = ai.flashcards,
                                            updatedAtMillis = System.currentTimeMillis()
                                        )
                                        onSaveNote(note)
                                        notesInput = ""
                                        activeDeckId = note.id
                                        cardIndex = 0
                                        showBack = false
                                    }.onFailure { err ->
                                        errorMessage = err.localizedMessage ?: "Impossibile creare le flashcard AI."
                                    }
                                }
                            },
                            height = 48.dp,
                            cornerRadius = 14.dp,
                            modifier = Modifier
                                .weight(1.15f)
                                .testTag("create_flashcards_button")
                        )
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
                                text = "Genero riassunto e flashcard...",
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

                    if (savedNotes.isNotEmpty()) {
                        Text(
                            text = "Mazzi salvati (${savedNotes.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        savedNotes.forEach { note ->
                            val masteredCount = note.flashcards.count { it.mastered }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.055f)
                                    .liquidGlassSurface(
                                        shape = RoundedCornerShape(16.dp),
                                        cornerRadius = 16.dp,
                                        tintColor = appearance.primaryAccent,
                                        baseAlpha = 0f
                                    )
                                    .clickable {
                                        activeDeckId = note.id
                                        cardIndex = 0
                                        showBack = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${note.subject.uppercase()} · ${note.flashcards.size} flashcard ($masteredCount ok)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = appearance.tertiaryAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = note.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteNote(note.id) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Elimina appunto",
                                        tint = GlassError
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Active Flashcard Deck + Summary Viewer
                    val cards = activeNote.flashcards
                    val safeIdx = if (cards.isEmpty()) 0 else cardIndex.coerceIn(0, cards.lastIndex)
                    val masteredCount = cards.count { it.mastered }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeNote.subject.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = appearance.tertiaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = activeNote.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        GlassSecondaryCtaPill(
                            text = "Tutti",
                            accent = appearance.primaryAccent,
                            leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
                            onClick = { activeDeckId = null },
                            height = 38.dp,
                            cornerRadius = 12.dp
                        )
                    }

                    if (cards.isNotEmpty()) {
                        val currentCard = cards[safeIdx]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Carta ${safeIdx + 1} di ${cards.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                            Text(
                                text = "Imparate: $masteredCount/${cards.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = appearance.tertiaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (masteredCount.toFloat() / cards.size.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f) },
                            color = appearance.tertiaryAccent,
                            trackColor = GlassWhite.copy(alpha = 0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                        )

                        // Interactive flip card
                        AnimatedContent(
                            targetState = showBack,
                            label = "flashcard_flip"
                        ) { isBack ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 172.dp)
                                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                                    .liquidGlassSurface(
                                        shape = RoundedCornerShape(22.dp),
                                        cornerRadius = 22.dp,
                                        tintColor = if (isBack) appearance.tertiaryAccent else appearance.primaryAccent,
                                        baseAlpha = if (isBack) 0.10f else 0f,
                                        highlightAlpha = 0.62f,
                                        borderWidth = 1.2.dp
                                    )
                                    .clickable { showBack = !showBack }
                                    .padding(18.dp)
                                    .testTag("flashcard_face_box"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (isBack) "RISPOSTA · TOCCA PER DOMANDA" else "DOMANDA · TOCCA PER GIRARE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isBack) appearance.tertiaryAccent else appearance.skyHighlight,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (isBack) currentCard.back else currentCard.front,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    cardIndex = if (safeIdx > 0) safeIdx - 1 else cards.lastIndex
                                    showBack = false
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Carta precedente",
                                    tint = TextPrimary
                                )
                            }

                            GlassPrimaryCtaPill(
                                text = if (currentCard.mastered) "Imparata!" else "Segna imparata",
                                accent = if (currentCard.mastered) appearance.tertiaryAccent else appearance.primaryAccent,
                                leadingIcon = Icons.Rounded.CheckCircle,
                                onClick = {
                                    onToggleFlashcardMastered(activeNote.id, currentCard.id)
                                },
                                height = 44.dp,
                                cornerRadius = 14.dp,
                                modifier = Modifier.weight(1f)
                            )

                            IconButton(
                                onClick = {
                                    cardIndex = if (safeIdx < cards.lastIndex) safeIdx + 1 else 0
                                    showBack = false
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "Prossima carta",
                                    tint = TextPrimary
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                Triple("Ripeti", 0, GlassError),
                                Triple("Difficile", 2, Color(0xFFFFAA00)),
                                Triple("Bene", 3, appearance.primaryAccent),
                                Triple("Facile", 5, appearance.tertiaryAccent)
                            ).forEach { (label, quality, pillTint) ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                                        .liquidGlassSurface(
                                            shape = RoundedCornerShape(12.dp),
                                            cornerRadius = 12.dp,
                                            tintColor = pillTint,
                                            baseAlpha = 0.12f,
                                            borderWidth = 0.85.dp
                                        )
                                        .clickable {
                                            onReviewFlashcardSm2(activeNote.id, currentCard.id, quality)
                                            cardIndex = if (safeIdx < cards.lastIndex) safeIdx + 1 else 0
                                            showBack = false
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        currentCard.nextReviewDateIso?.let { nextIso ->
                            val parsedNext = AppDate.parseIso(nextIso)
                            Text(
                                text = "Prossimo ripasso SM-2: ${parsedNext?.formatItalianShort() ?: nextIso}",
                                style = MaterialTheme.typography.labelSmall,
                                color = appearance.skyHighlight,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    if (activeNote.summaryPoints.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(18.dp),
                                    cornerRadius = 18.dp,
                                    tintColor = appearance.primaryAccent,
                                    baseAlpha = 0f
                                )
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Punti chiave",
                                style = MaterialTheme.typography.titleSmall,
                                color = appearance.skyHighlight,
                                fontWeight = FontWeight.Bold
                            )
                            activeNote.summaryPoints.forEachIndexed { idx, p ->
                                Text(
                                    text = "${idx + 1}. $p",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                            }
                        }
                    }

                    GlassSecondaryCtaPill(
                        text = "Metti alla prova con Quiz AI (5 domande)",
                        accent = appearance.tertiaryAccent,
                        leadingIcon = Icons.Rounded.Quiz,
                        onClick = {
                            onDismiss()
                            onLaunchQuizForNote(
                                activeNote.rawContent.ifBlank { activeNote.title },
                                activeNote.subject
                            )
                        },
                        height = 46.dp,
                        cornerRadius = 14.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}
