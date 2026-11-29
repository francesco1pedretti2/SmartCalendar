package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.ai.AiEventParser
import com.example.ai.AiSchoolAssistant
import com.example.ai.ExtractedAttendanceItem
import com.example.ai.ExtractedGradeItem
import com.example.domain.ParsedEventDraft
import com.example.model.AppDate
import com.example.model.CalendarEvent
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
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

private data class SelectableGrade(
    val item: ExtractedGradeItem,
    val selected: Boolean = true
)

private data class SelectableAttendance(
    val item: ExtractedAttendanceItem,
    val selected: Boolean = true
)

private data class SelectableRegisterEvent(
    val draft: ParsedEventDraft,
    val selected: Boolean = true
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RegisterPhotoImportSheet(
    knownSubjects: List<String>,
    today: AppDate,
    isOnline: Boolean,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirmImport: (
        grades: List<ExtractedGradeItem>,
        attendance: List<ExtractedAttendanceItem>,
        events: List<ParsedEventDraft>
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appearance = LocalAppAppearance.current
    val reduceMotion = LocalLiquidGlassState.current.reduceMotion
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var modeHint by remember { mutableStateOf("Auto") }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isScanning by remember { mutableStateOf(false) }
    var docSummary by remember { mutableStateOf<String?>(null) }
    var scanError by remember { mutableStateOf<String?>(null) }

    val extractedGrades = remember { mutableStateListOf<SelectableGrade>() }
    val extractedAttendance = remember { mutableStateListOf<SelectableAttendance>() }
    val extractedEvents = remember { mutableStateListOf<SelectableRegisterEvent>() }

    val subjectPalette = remember(knownSubjects) {
        (knownSubjects + listOf("Matematica", "Italiano", "Inglese", "Storia", "Fisica", "Scienze", "Informatica"))
            .distinctBy { it.lowercase() }
            .take(12)
    }

    fun analyzeBitmap(bitmap: Bitmap) {
        scope.launch {
            isScanning = true
            scanError = null
            docSummary = null
            extractedGrades.clear()
            extractedAttendance.clear()
            extractedEvents.clear()

            val res = AiSchoolAssistant.analyzeSchoolDocumentPhotoWithAi(
                bitmap = bitmap,
                knownSubjects = knownSubjects,
                today = today,
                modeHint = modeHint,
                isOnline = isOnline
            )
            isScanning = false
            res.onSuccess { doc ->
                docSummary = "${doc.documentType} · ${doc.summaryNote}"
                extractedGrades.addAll(doc.grades.map { SelectableGrade(it, true) })
                extractedAttendance.addAll(doc.attendance.map { SelectableAttendance(it, true) })
                extractedEvents.addAll(doc.events.map { SelectableRegisterEvent(it, true) })
            }.onFailure { err ->
                scanError = err.localizedMessage ?: "Impossibile analizzare questa immagine."
            }
        }
    }

    fun handleUri(uri: Uri) {
        scope.launch {
            isScanning = true
            scanError = null
            val bmp = AiEventParser.loadScaledBitmapFromUri(context, uri, maxDim = 1500)
            if (bmp == null) {
                isScanning = false
                scanError = "Impossibile caricare la foto selezionata."
                return@launch
            }
            previewBitmap = bmp
            analyzeBitmap(bmp)
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { ok ->
        val uri = pendingCameraUri
        if (ok && uri != null) {
            handleUri(uri)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            handleUri(uri)
        }
    }

    val selectedGradesCount = extractedGrades.count { it.selected }
    val selectedAttCount = extractedAttendance.count { it.selected }
    val selectedEvCount = extractedEvents.count { it.selected }
    val totalSelected = selectedGradesCount + selectedAttCount + selectedEvCount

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
                                imageVector = Icons.Rounded.DocumentScanner,
                                contentDescription = null,
                                tint = appearance.tertiaryAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Lettore Foto Registro AI",
                                style = MaterialTheme.typography.headlineSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Invia foto voti, assenze o diario: inserisco tutto nelle materie giuste",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.08f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Chiudi lettore foto registro",
                            tint = TextMuted
                        )
                    }
                }

                // Mode hint selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Auto", "Solo Voti", "Assenze/Ritardi", "Diario").forEach { mode ->
                        val active = modeHint == mode
                        FilterChip(
                            selected = active,
                            onClick = { modeHint = mode },
                            label = { Text(mode) },
                            colors = transparentGlassFilterChipColors(appearance.primaryAccent),
                            border = transparentGlassFilterChipBorder(active, appearance.primaryAccent),
                            modifier = Modifier.testTag("register_mode_${mode.lowercase()}")
                        )
                    }
                }

                // Camera + Gallery triggers
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassPrimaryCtaPill(
                        text = "Fotocamera",
                        accent = appearance.primaryAccent,
                        leadingIcon = Icons.Rounded.PhotoCamera,
                        enabled = !isScanning && !isSaving,
                        onClick = {
                            val tempUri = createRegisterTempScanUri(context)
                            if (tempUri != null) {
                                pendingCameraUri = tempUri
                                takePictureLauncher.launch(tempUri)
                            } else {
                                scanError = "Impossibile preparare la fotocamera."
                            }
                        },
                        height = 48.dp,
                        cornerRadius = 15.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("register_camera_button")
                    )

                    GlassSecondaryCtaPill(
                        text = "Galleria / Screen",
                        accent = appearance.tertiaryAccent,
                        leadingIcon = Icons.Rounded.PhotoLibrary,
                        enabled = !isScanning && !isSaving,
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        height = 48.dp,
                        cornerRadius = 15.dp,
                        modifier = Modifier
                            .weight(1.1f)
                            .testTag("register_gallery_button")
                    )
                }

                previewBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Anteprima immagine registro",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 150.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                }

                if (isScanning) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(16.dp),
                                cornerRadius = 16.dp,
                                tintColor = appearance.tertiaryAccent,
                                baseAlpha = 0f
                            )
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassPulseBarIndicator(
                            tint = appearance.tertiaryAccent,
                            reduceMotion = reduceMotion,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Analisi AI in corso: riconosco voti, materie, assenze e date...",
                            style = MaterialTheme.typography.bodySmall,
                            color = appearance.skyHighlight
                        )
                    }
                }

                scanError?.let { err ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(14.dp),
                                cornerRadius = 14.dp,
                                tintColor = GlassError,
                                baseAlpha = 0.14f
                            )
                            .padding(12.dp)
                    ) {
                        Text(text = err, style = MaterialTheme.typography.bodySmall, color = GlassError)
                    }
                }

                docSummary?.let { note ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(14.dp),
                                cornerRadius = 14.dp,
                                tintColor = appearance.tertiaryAccent,
                                baseAlpha = 0.10f
                            )
                            .padding(12.dp)
                    ) {
                        Text(text = note, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    }
                }

                // 1. Extracted Grades
                if (extractedGrades.isNotEmpty()) {
                    Text(
                        text = "Voti rilevati (${extractedGrades.size}) · tocca materia per cambiarla",
                        style = MaterialTheme.typography.titleSmall,
                        color = appearance.tertiaryAccent,
                        fontWeight = FontWeight.Bold
                    )
                    extractedGrades.forEachIndexed { idx, entry ->
                        val gItem = entry.item
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(16.dp),
                                    cornerRadius = 16.dp,
                                    tintColor = if (entry.selected) appearance.tertiaryAccent else appearance.primaryAccent,
                                    baseAlpha = if (entry.selected) 0.10f else 0f
                                )
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Checkbox(
                                    checked = entry.selected,
                                    onCheckedChange = { checked ->
                                        extractedGrades[idx] = entry.copy(selected = checked)
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = appearance.tertiaryAccent)
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Grade,
                                    contentDescription = null,
                                    tint = appearance.tertiaryAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${gItem.subject} · ${CalendarEvent.formatItalianGrade(gItem.grade)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${gItem.title} · ${gItem.date.formatItalianShort()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                subjectPalette.forEach { candidateSub ->
                                    val isCur = gItem.subject.equals(candidateSub, ignoreCase = true)
                                    FilterChip(
                                        selected = isCur,
                                        onClick = {
                                            extractedGrades[idx] = entry.copy(
                                                item = gItem.copy(subject = candidateSub)
                                            )
                                        },
                                        label = { Text(candidateSub) },
                                        colors = transparentGlassFilterChipColors(appearance.primaryAccent),
                                        border = transparentGlassFilterChipBorder(isCur, appearance.primaryAccent)
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Extracted Attendance
                if (extractedAttendance.isNotEmpty()) {
                    Text(
                        text = "Assenze e Ritardi rilevati (${extractedAttendance.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color(0xFFFFAA00),
                        fontWeight = FontWeight.Bold
                    )
                    extractedAttendance.forEachIndexed { idx, entry ->
                        val att = entry.item
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(16.dp),
                                    cornerRadius = 16.dp,
                                    tintColor = Color(0xFFFFAA00),
                                    baseAlpha = if (entry.selected) 0.08f else 0f
                                )
                                .clickable {
                                    extractedAttendance[idx] = entry.copy(selected = !entry.selected)
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(
                                checked = entry.selected,
                                onCheckedChange = { checked ->
                                    extractedAttendance[idx] = entry.copy(selected = checked)
                                },
                                colors = CheckboxDefaults.colors(checkedColor = Color(0xFFFFAA00))
                            )
                            Icon(
                                imageVector = Icons.Rounded.EventBusy,
                                contentDescription = null,
                                tint = Color(0xFFFFAA00),
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${att.type.labelItalian} · ${att.date.formatItalianShort()} (${att.minutesMissed}m)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = buildString {
                                        append(if (att.justified) "Giustificata" else "Da giustificare")
                                        if (att.note.isNotBlank()) append(" · ${att.note}")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            FilterChip(
                                selected = att.justified,
                                onClick = {
                                    extractedAttendance[idx] = entry.copy(
                                        item = att.copy(justified = !att.justified)
                                    )
                                },
                                label = { Text(if (att.justified) "Giust." else "Da giust.") },
                                colors = transparentGlassFilterChipColors(appearance.tertiaryAccent),
                                border = transparentGlassFilterChipBorder(att.justified, appearance.tertiaryAccent)
                            )
                        }
                    }
                }

                // 3. Extracted Events / Diary
                if (extractedEvents.isNotEmpty()) {
                    Text(
                        text = "Compiti / Verifiche rilevati (${extractedEvents.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = appearance.skyHighlight,
                        fontWeight = FontWeight.Bold
                    )
                    extractedEvents.forEachIndexed { idx, entry ->
                        val d = entry.draft
                        val evAccent = d.category.luminousColor()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(16.dp),
                                    cornerRadius = 16.dp,
                                    tintColor = evAccent,
                                    baseAlpha = if (entry.selected) 0.08f else 0f
                                )
                                .clickable {
                                    extractedEvents[idx] = entry.copy(selected = !entry.selected)
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(
                                checked = entry.selected,
                                onCheckedChange = { checked ->
                                    extractedEvents[idx] = entry.copy(selected = checked)
                                },
                                colors = CheckboxDefaults.colors(checkedColor = evAccent)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = d.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append(d.category.labelItalian)
                                        append(" · ${d.startDate.formatItalianShort()}")
                                        d.subject?.let { append(" · $it") }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }

                if (extractedGrades.isNotEmpty() || extractedAttendance.isNotEmpty() || extractedEvents.isNotEmpty()) {
                    GlassPrimaryCtaPill(
                        text = "Inserisci Tutto Automaticamente ($totalSelected)",
                        accent = appearance.tertiaryAccent,
                        leadingIcon = Icons.Rounded.AutoAwesome,
                        enabled = totalSelected > 0 && !isSaving && !isScanning,
                        isLoading = isSaving,
                        onClick = {
                            onConfirmImport(
                                extractedGrades.filter { it.selected }.map { it.item },
                                extractedAttendance.filter { it.selected }.map { it.item },
                                extractedEvents.filter { it.selected }.map { it.draft }
                            )
                        },
                        height = 50.dp,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("register_confirm_import_button")
                    )
                } else if (previewBitmap == null && !isScanning && scanError == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(16.dp),
                                cornerRadius = 16.dp,
                                tintColor = appearance.primaryAccent,
                                baseAlpha = 0f
                            )
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = appearance.tertiaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Carica uno screenshot del registro elettronico (voti, medie, assenze o agenda) oppure scatta una foto: l'AI riconosce le materie e aggiorna la tua media automaticamente.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

private fun createRegisterTempScanUri(context: Context): Uri? = runCatching {
    val dir = File(context.cacheDir, "scans").apply { mkdirs() }
    val file = File(dir, "reg_${UUID.randomUUID()}.jpg")
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}.getOrNull()
