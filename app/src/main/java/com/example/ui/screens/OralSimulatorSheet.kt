package com.example.ui.screens

import android.speech.tts.TextToSpeech
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.AiSchoolAssistant
import com.example.ai.OralExamEvaluation
import com.example.ai.OralExamQuestion
import com.example.model.CalendarEvent
import com.example.ui.components.GlassPrimaryCtaPill
import com.example.ui.components.GlassPulseBarIndicator
import com.example.ui.components.GlassSecondaryCtaPill
import com.example.ui.components.GlassWaveBarsIndicator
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
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OralSimulatorSheet(
    initialTopic: String,
    initialSubject: String?,
    knownSubjects: List<String>,
    isOnline: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appearance = LocalAppAppearance.current
    val reduceMotion = LocalLiquidGlassState.current.reduceMotion
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var subjectInput by remember(initialSubject) {
        mutableStateOf(initialSubject ?: knownSubjects.firstOrNull().orEmpty())
    }
    var topicInput by remember(initialTopic) { mutableStateOf(initialTopic) }
    var voiceEnabled by remember { mutableStateOf(true) }
    var showHint by remember { mutableStateOf(false) }

    var activeQuestion by remember { mutableStateOf<OralExamQuestion?>(null) }
    var studentAnswer by remember { mutableStateOf("") }
    var voiceBaseText by remember { mutableStateOf("") }
    var evaluation by remember { mutableStateOf<OralExamEvaluation?>(null) }
    var isLoadingQuestion by remember { mutableStateOf(false) }
    var isEvaluating by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // On-device Italian TextToSpeech for speaking professor questions
    var ttsReady by remember { mutableStateOf(false) }
    val ttsHolder = remember { arrayOfNulls<TextToSpeech>(1) }
    DisposableEffect(context) {
        val engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val res = ttsHolder[0]?.setLanguage(Locale.ITALIAN)
                ttsReady = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
            }
        }
        ttsHolder[0] = engine
        onDispose {
            runCatching {
                engine.stop()
                engine.shutdown()
            }
            ttsHolder[0] = null
        }
    }

    fun speakQuestion(text: String) {
        if (!voiceEnabled || !ttsReady) return
        runCatching {
            ttsHolder[0]?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "oral_q_${System.currentTimeMillis()}")
        }
    }

    val voiceController = rememberVoiceInputController(
        onListeningStarted = {
            voiceBaseText = studentAnswer
            errorMessage = null
            runCatching { ttsHolder[0]?.stop() }
        },
        onTranscriptUpdate = { spoken, isFinal ->
            val prefix = voiceBaseText.trim()
            val combined = if (prefix.isBlank()) spoken else "$prefix $spoken"
            studentAnswer = combined.take(3000)
            if (isFinal) {
                voiceBaseText = studentAnswer
            }
        },
        onErrorMessage = { msg -> errorMessage = msg }
    )

    fun askNewQuestion(previousVerdict: String? = null) {
        voiceController.stop()
        scope.launch {
            isLoadingQuestion = true
            errorMessage = null
            evaluation = null
            studentAnswer = ""
            showHint = false
            val res = AiSchoolAssistant.generateOralExamQuestion(
                subject = subjectInput,
                topic = topicInput,
                previousFeedback = previousVerdict,
                isOnline = isOnline
            )
            isLoadingQuestion = false
            res.onSuccess { q ->
                activeQuestion = q
                speakQuestion(q.question)
            }.onFailure { err ->
                errorMessage = err.localizedMessage ?: "Impossibile generare la domanda orale."
            }
        }
    }

    fun evaluateResponse() {
        val currentQ = activeQuestion ?: return
        voiceController.stop()
        scope.launch {
            isEvaluating = true
            errorMessage = null
            val res = AiSchoolAssistant.evaluateOralExamAnswer(
                subject = subjectInput,
                topic = topicInput,
                question = currentQ.question,
                studentAnswer = studentAnswer,
                isOnline = isOnline
            )
            isEvaluating = false
            res.onSuccess { ev ->
                evaluation = ev
            }.onFailure { err ->
                errorMessage = err.localizedMessage ?: "Impossibile valutare la risposta."
            }
        }
    }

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
            runCatching { ttsHolder[0]?.stop() }
            onDismiss()
        },
        sheetState = sheetState,
        shape = sheetShape,
        tonalElevation = 0.dp,
        containerColor = Color.Transparent,
        scrimColor = appearance.backgroundDeep.copy(alpha = 0.22f),
        dragHandle = null,
        contentColor = TextPrimary
    ) {
        LiquidGlassOverlayBox(
            accent = appearance.secondaryAccent,
            shape = sheetShape,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 720.dp)
                .testTag("oral_simulator_sheet")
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
                                    tintColor = appearance.secondaryAccent,
                                    baseAlpha = 0.14f,
                                    highlightAlpha = 0.60f
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = null,
                                tint = appearance.secondaryAccent
                            )
                        }
                        Column {
                            Text(
                                text = "Simulatore Interrogazione",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Domanda parlata, risposta a voce e voto AI 1–10",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                voiceEnabled = !voiceEnabled
                                if (!voiceEnabled) {
                                    runCatching { ttsHolder[0]?.stop() }
                                } else {
                                    activeQuestion?.question?.let(::speakQuestion)
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("oral_tts_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (voiceEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                                contentDescription = if (voiceEnabled) "Disattiva voce professore" else "Attiva voce professore",
                                tint = if (voiceEnabled) appearance.tertiaryAccent else TextMuted
                            )
                        }
                        IconButton(
                            onClick = {
                                voiceController.stop()
                                runCatching { ttsHolder[0]?.stop() }
                                onDismiss()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("oral_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Chiudi simulatore interrogazione",
                                tint = TextPrimary
                            )
                        }
                    }
                }

                // Subject quick pills
                if (knownSubjects.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        knownSubjects.take(8).forEach { sub ->
                            val selected = subjectInput.equals(sub, ignoreCase = true)
                            FilterChip(
                                selected = selected,
                                onClick = { subjectInput = sub },
                                label = { Text(sub) },
                                colors = transparentGlassFilterChipColors(appearance.primaryAccent),
                                border = transparentGlassFilterChipBorder(selected, appearance.primaryAccent),
                                modifier = Modifier.liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = subjectInput,
                        onValueChange = { subjectInput = it.take(50) },
                        label = { Text("Materia") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(0.42f)
                            .testTag("oral_subject_input")
                    )
                    OutlinedTextField(
                        value = topicInput,
                        onValueChange = { topicInput = it.take(240) },
                        label = { Text("Argomento (es. Leopardi)") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(0.58f)
                            .testTag("oral_topic_input")
                    )
                }

                GlassPrimaryCtaPill(
                    text = if (isLoadingQuestion) "Il prof sta formulando la domanda..." else if (activeQuestion == null) "Avvia Interrogazione AI" else "Nuova Domanda AI",
                    accent = appearance.secondaryAccent,
                    leadingIcon = if (activeQuestion == null) Icons.Rounded.AutoAwesome else Icons.Rounded.Refresh,
                    enabled = !isLoadingQuestion && !isEvaluating,
                    onClick = { askNewQuestion(evaluation?.verdict) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("oral_generate_question_button")
                )

                if (isLoadingQuestion || isEvaluating) {
                    GlassPulseBarIndicator(
                        tint = appearance.secondaryAccent,
                        reduceMotion = reduceMotion,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                    )
                }

                errorMessage?.let { err ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(14.dp),
                                cornerRadius = 14.dp,
                                tintColor = GlassError,
                                baseAlpha = 0.14f,
                                borderWidth = 0.9.dp
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = GlassError, modifier = Modifier.size(18.dp))
                        Text(err, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    }
                }

                // Active Question Card
                activeQuestion?.let { q ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(20.dp),
                                cornerRadius = 20.dp,
                                tintColor = appearance.primaryAccent,
                                baseAlpha = 0.12f,
                                highlightAlpha = 0.56f,
                                borderWidth = 1.05.dp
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
                                text = "DOMANDA DEL PROF · ${q.difficulty.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = appearance.skyHighlight,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (q.focusHint.isNotBlank()) {
                                    FilterChip(
                                        selected = showHint,
                                        onClick = { showHint = !showHint },
                                        label = { Text(if (showHint) "Nascondi indizio" else "Indizio") },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(14.dp))
                                        },
                                        colors = transparentGlassFilterChipColors(appearance.tertiaryAccent),
                                        border = transparentGlassFilterChipBorder(showHint, appearance.tertiaryAccent)
                                    )
                                }
                                IconButton(
                                    onClick = { speakQuestion(q.question) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("oral_replay_tts_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = "Riascolta la domanda",
                                        tint = appearance.skyHighlight
                                    )
                                }
                            }
                        }

                        Text(
                            text = q.question,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )

                        AnimatedVisibility(visible = showHint && q.focusHint.isNotBlank()) {
                            Text(
                                text = "Consiglio: ${q.focusHint}",
                                style = MaterialTheme.typography.bodySmall,
                                color = appearance.tertiaryAccent,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    // Spoken / Typed Answer Section
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(20.dp),
                                cornerRadius = 20.dp,
                                tintColor = if (voiceController.isListening) appearance.tertiaryAccent else appearance.secondaryAccent,
                                baseAlpha = 0.08f,
                                borderWidth = 1.0.dp
                            )
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (voiceController.isListening) "Sto ascoltando la tua esposizione..." else "Rispondi a voce o scrivi",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (voiceController.isListening) appearance.tertiaryAccent else TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Parla come davanti alla cattedra, poi chiedi il voto AI",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.12f)
                                    .liquidGlassSurface(
                                        shape = CircleShape,
                                        cornerRadius = 27.dp,
                                        tintColor = if (voiceController.isListening) GlassError else appearance.tertiaryAccent,
                                        baseAlpha = 0.22f,
                                        highlightAlpha = 0.68f,
                                        borderWidth = 1.3.dp
                                    )
                                    .clickable { voiceController.toggle() }
                                    .testTag("oral_mic_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (voiceController.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                    contentDescription = if (voiceController.isListening) "Ferma registrazione vocale" else "Rispondi parlando al microfono",
                                    tint = if (voiceController.isListening) GlassError else appearance.tertiaryAccent,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }

                        if (voiceController.isListening) {
                            GlassWaveBarsIndicator(
                                tint = appearance.tertiaryAccent,
                                reduceMotion = reduceMotion,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(22.dp)
                            )
                        }

                        OutlinedTextField(
                            value = studentAnswer,
                            onValueChange = { studentAnswer = it.take(3000) },
                            label = { Text("La tua risposta") },
                            minLines = 3,
                            maxLines = 6,
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("oral_answer_input")
                        )

                        GlassPrimaryCtaPill(
                            text = if (isEvaluating) "Valutazione in corso..." else "Valuta risposta e dai Voto AI",
                            accent = appearance.tertiaryAccent,
                            leadingIcon = Icons.Rounded.CheckCircle,
                            enabled = !isEvaluating && studentAnswer.trim().length >= 8,
                            onClick = ::evaluateResponse,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("oral_evaluate_button")
                        )
                    }
                }

                // Evaluation Result Card
                evaluation?.let { ev ->
                    val gradeColor = when {
                        ev.estimatedGrade >= 7.5 -> appearance.tertiaryAccent
                        ev.estimatedGrade >= 6.0 -> appearance.secondaryAccent
                        else -> GlassError
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(22.dp),
                                cornerRadius = 22.dp,
                                tintColor = gradeColor,
                                baseAlpha = 0.14f,
                                highlightAlpha = 0.60f,
                                borderWidth = 1.2.dp
                            )
                            .padding(14.dp)
                            .testTag("oral_evaluation_result"),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ESITO INTERROGAZIONE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = gradeColor,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = ev.verdict,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .liquidGlassSurface(
                                        shape = RoundedCornerShape(18.dp),
                                        cornerRadius = 18.dp,
                                        tintColor = gradeColor,
                                        baseAlpha = 0.24f,
                                        highlightAlpha = 0.72f,
                                        borderWidth = 1.4.dp
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = CalendarEvent.formatItalianGrade(ev.estimatedGrade),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = gradeColor,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        if (ev.strongPoints.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "Punti forti",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = appearance.tertiaryAccent,
                                    fontWeight = FontWeight.Bold
                                )
                                ev.strongPoints.forEach { pt ->
                                    Text("• $pt", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                }
                            }
                        }

                        if (ev.missingPoints.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "Cosa mancava",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = GlassError,
                                    fontWeight = FontWeight.Bold
                                )
                                ev.missingPoints.forEach { pt ->
                                    Text("• $pt", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }
                        }

                        if (ev.improvedAnswerHint.isNotBlank()) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "Risposta modello da 9",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = appearance.skyHighlight,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = ev.improvedAnswerHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                            }
                        }

                        if (ev.followUpQuestion.isNotBlank()) {
                            GlassSecondaryCtaPill(
                                text = "Domanda di rilancio: «${ev.followUpQuestion}»",
                                accent = appearance.primaryAccent,
                                leadingIcon = Icons.Rounded.RecordVoiceOver,
                                onClick = {
                                    val followUp = OralExamQuestion(
                                        question = ev.followUpQuestion,
                                        difficulty = "Approfondimento",
                                        focusHint = ev.missingPoints.firstOrNull().orEmpty()
                                    )
                                    activeQuestion = followUp
                                    evaluation = null
                                    studentAnswer = ""
                                    showHint = false
                                    speakQuestion(followUp.question)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("oral_followup_button")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}
