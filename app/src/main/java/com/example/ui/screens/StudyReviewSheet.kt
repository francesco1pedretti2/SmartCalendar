package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.ai.AiEventParser
import com.example.ai.AiSchoolAssistant
import com.example.ai.StudyReviewContent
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
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StudyReviewSheet(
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

    var topicInput by remember(initialTopic) { mutableStateOf(initialTopic) }
    var subjectInput by remember(initialSubject) { mutableStateOf(initialSubject.orEmpty()) }
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    var isGenerating by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var reviewContent by remember { mutableStateOf<StudyReviewContent?>(null) }
    val selectedAnswers = remember { mutableStateMapOf<Int, Int>() }

    fun loadImageUri(uri: Uri) {
        scope.launch {
            val bmp = AiEventParser.loadScaledBitmapFromUri(context, uri, maxDim = 1280)
            if (bmp != null) {
                selectedBitmap = bmp
                errorMessage = null
            } else {
                errorMessage = "Impossibile caricare la foto selezionata."
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) loadImageUri(uri)
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) loadImageUri(uri)
    }

    fun generateReview() {
        scope.launch {
            isGenerating = true
            errorMessage = null
            selectedAnswers.clear()
            val result = AiSchoolAssistant.generateStudyReviewWithAi(
                bitmap = selectedBitmap,
                topicOrNotes = topicInput,
                subjectHint = subjectInput.takeIf { it.isNotBlank() },
                isOnline = isOnline
            )
            isGenerating = false
            result.onSuccess { content ->
                reviewContent = content
            }.onFailure { err ->
                errorMessage = err.localizedMessage ?: "Impossibile generare il ripasso AI."
            }
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        focusedBorderColor = appearance.primaryAccent,
        unfocusedBorderColor = GlassWhite.copy(alpha = 0.28f),
        focusedLabelColor = appearance.primaryAccent,
        unfocusedLabelColor = TextSecondary
    )

    val sheetShape = RoundedCornerShape(28.dp)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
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
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 720.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .padding(bottom = 12.dp),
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
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = appearance.tertiaryAccent
                    )
                    Column {
                        Text(
                            text = "Ripasso e Quiz AI",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Da foto appunti, libro o argomento → punti chiave + 5 quiz",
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
                        contentDescription = "Chiudi ripasso AI",
                        tint = TextSecondary
                    )
                }
            }

            if (reviewContent == null) {
                OutlinedTextField(
                    value = subjectInput,
                    onValueChange = { subjectInput = it.take(50) },
                    label = { Text("Materia (opzionale)") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("study_review_subject_input")
                )

                if (knownSubjects.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        knownSubjects.take(8).forEach { s ->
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
                    value = topicInput,
                    onValueChange = { topicInput = it.take(1500) },
                    label = { Text("Argomento, capitolo o appunti") },
                    minLines = 2,
                    maxLines = 5,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("study_review_topic_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassSecondaryCtaPill(
                        text = "Foto appunti",
                        accent = appearance.primaryAccent,
                        leadingIcon = Icons.Rounded.PhotoLibrary,
                        enabled = !isGenerating,
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        height = 46.dp,
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("study_review_gallery_button")
                    )
                    GlassSecondaryCtaPill(
                        text = "Scatta foto",
                        accent = appearance.primaryAccent,
                        leadingIcon = Icons.Rounded.PhotoCamera,
                        enabled = !isGenerating,
                        onClick = {
                            val uri = createStudyScanUri(context)
                            if (uri != null) {
                                pendingCameraUri = uri
                                runCatching { cameraLauncher.launch(uri) }.onFailure {
                                    errorMessage = "Fotocamera non disponibile su questo dispositivo."
                                }
                            } else {
                                errorMessage = "Impossibile avviare la fotocamera."
                            }
                        },
                        height = 46.dp,
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("study_review_camera_button")
                    )
                }

                selectedBitmap?.let { bmp ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(16.dp))
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Anteprima foto appunti",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                        IconButton(
                            onClick = { selectedBitmap = null },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Rimuovi foto",
                                tint = TextPrimary
                            )
                        }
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
                            text = "Genero sintesi e quiz...",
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
                    text = "Genera ripasso + 5 quiz",
                    accent = appearance.tertiaryAccent,
                    leadingIcon = Icons.Rounded.AutoAwesome,
                    enabled = !isGenerating && (topicInput.isNotBlank() || selectedBitmap != null),
                    isLoading = isGenerating,
                    onClick = { generateReview() },
                    height = 50.dp,
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("generate_study_review_button")
                )
            } else {
                val content = reviewContent!!
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        content.subject?.let {
                            Text(
                                text = it.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = appearance.tertiaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = content.topicTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    GlassSecondaryCtaPill(
                        text = "Nuovo",
                        accent = appearance.primaryAccent,
                        leadingIcon = Icons.Rounded.Refresh,
                        onClick = {
                            reviewContent = null
                            selectedAnswers.clear()
                        },
                        height = 40.dp,
                        cornerRadius = 12.dp
                    )
                }

                // Punti chiave
                if (content.summaryPoints.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(18.dp),
                                cornerRadius = 18.dp,
                                tintColor = appearance.primaryAccent,
                                baseAlpha = 0f,
                                highlightAlpha = 0.52f,
                                borderWidth = 0.95.dp
                            )
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Punti chiave per il ripasso",
                            style = MaterialTheme.typography.titleSmall,
                            color = appearance.skyHighlight,
                            fontWeight = FontWeight.Bold
                        )
                        content.summaryPoints.forEachIndexed { idx, point ->
                            Text(
                                text = "${idx + 1}. $point",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                        }
                    }
                }

                // Mini Quiz
                if (content.questions.isNotEmpty()) {
                    val answeredCount = selectedAnswers.size
                    val correctCount = content.questions.indices.count { idx ->
                        selectedAnswers[idx] == content.questions[idx].correctIndex
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Mini Quiz (${content.questions.size} domande)",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Punteggio: $correctCount/$answeredCount",
                            style = MaterialTheme.typography.labelLarge,
                            color = appearance.tertiaryAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    content.questions.forEachIndexed { qIdx, q ->
                        val pickedIdx = selectedAnswers[qIdx]
                        val isAnswered = pickedIdx != null
                        val isRight = pickedIdx == q.correctIndex

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(18.dp),
                                    cornerRadius = 18.dp,
                                    tintColor = when {
                                        !isAnswered -> appearance.secondaryAccent
                                        isRight -> appearance.tertiaryAccent
                                        else -> GlassError
                                    },
                                    baseAlpha = 0f,
                                    borderWidth = 0.95.dp
                                )
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${qIdx + 1}. ${q.question}",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            q.options.forEachIndexed { optIdx, optText ->
                                val isPicked = pickedIdx == optIdx
                                val isCorrectOpt = optIdx == q.correctIndex
                                val optAccent = when {
                                    !isAnswered -> appearance.primaryAccent
                                    isCorrectOpt -> appearance.tertiaryAccent
                                    isPicked -> GlassError
                                    else -> GlassWhite.copy(alpha = 0.25f)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.055f)
                                        .liquidGlassSurface(
                                            shape = RoundedCornerShape(12.dp),
                                            cornerRadius = 12.dp,
                                            tintColor = optAccent,
                                            baseAlpha = if (isPicked || (isAnswered && isCorrectOpt)) 0.22f else 0f,
                                            borderWidth = if (isPicked || (isAnswered && isCorrectOpt)) 1.2.dp else 0.75.dp
                                        )
                                        .clickable(enabled = !isAnswered) {
                                            selectedAnswers[qIdx] = optIdx
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = optText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isAnswered && isCorrectOpt) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Risposta corretta",
                                            tint = appearance.tertiaryAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            if (isAnswered && q.explanation.isNotBlank()) {
                                Text(
                                    text = q.explanation,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isRight) appearance.tertiaryAccent else TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

private fun createStudyScanUri(context: Context): Uri? = runCatching {
    val dir = File(context.cacheDir, "scans").apply { mkdirs() }
    val file = File(dir, "study_${UUID.randomUUID()}.jpg")
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}.getOrNull()
