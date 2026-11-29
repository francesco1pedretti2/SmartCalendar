package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.StudyNoteItem
import com.example.domain.ClassmateShareCodec
import com.example.domain.ParsedEventDraft
import com.example.domain.SharePackage
import com.example.model.AppDate
import com.example.model.CalendarEvent
import com.example.model.SchoolLesson
import com.example.model.SchoolScheduleSettings
import com.example.ui.QrBitmapHelper
import com.example.ui.components.GlassPrimaryCtaPill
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
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class ShareTab(val label: String) {
    SEND("Invia QR / WhatsApp"),
    RECEIVE("Ricevi / Scansiona")
}

private enum class SharePayloadKind(val label: String) {
    TIMETABLE("Orario"),
    EVENTS("Compiti & Verifiche"),
    STUDY_NOTE("Appunto / Flashcard")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ClassmateShareSheet(
    schedule: SchoolScheduleSettings,
    allEvents: List<CalendarEvent>,
    studyNotes: List<StudyNoteItem>,
    today: AppDate,
    onDismiss: () -> Unit,
    onImportTimetable: (List<SchoolLesson>) -> Unit,
    onImportEvents: (List<ParsedEventDraft>) -> Unit,
    onImportStudyNote: (SharePackage.StudyNote) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val appearance = LocalAppAppearance.current
    val reduceMotion = LocalLiquidGlassState.current.reduceMotion
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var activeTab by remember { mutableStateOf(ShareTab.SEND) }
    var sendKind by remember { mutableStateOf(SharePayloadKind.EVENTS) }
    var selectedNoteIdx by remember { mutableIntStateOf(0) }
    var feedbackMsg by remember { mutableStateOf<String?>(null) }

    // Receive state
    var rawCodeInput by remember { mutableStateOf("") }
    var decodedPackage by remember { mutableStateOf<SharePackage?>(null) }
    var decodeError by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val weeklyLessons = remember(schedule.weeklyTimetable) {
        schedule.parsedLessons()
    }
    val shareableEvents = remember(allEvents, today) {
        val cutoff = today.plusDays(14)
        allEvents
            .filter { !it.completed && it.endAppDate >= today && it.startAppDate <= cutoff }
            .sortedWith(compareBy<CalendarEvent> { it.startDate }.thenBy { it.startTime ?: "00:00" })
            .take(16)
    }
    val selectedNote = studyNotes.getOrNull(selectedNoteIdx) ?: studyNotes.firstOrNull()

    val generatedPayload: String? = remember(sendKind, weeklyLessons, shareableEvents, selectedNote) {
        when (sendKind) {
            SharePayloadKind.TIMETABLE ->
                if (weeklyLessons.isEmpty()) null else ClassmateShareCodec.encodeTimetable(weeklyLessons)
            SharePayloadKind.EVENTS ->
                if (shareableEvents.isEmpty()) null else ClassmateShareCodec.encodeEvents(shareableEvents)
            SharePayloadKind.STUDY_NOTE ->
                selectedNote?.let { ClassmateShareCodec.encodeStudyNote(it) }
        }
    }

    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(generatedPayload) {
        qrBitmap = if (generatedPayload.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.Default) {
                QrBitmapHelper.generateQrBitmap(generatedPayload, sizePx = 680)
            }
        }
    }

    fun tryDecodeText(input: String) {
        val trimmed = input.trim()
        if (trimmed.isBlank()) {
            decodedPackage = null
            decodeError = null
            return
        }
        ClassmateShareCodec.decode(trimmed)
            .onSuccess { pkg ->
                decodedPackage = pkg
                decodeError = null
            }
            .onFailure { err ->
                decodedPackage = null
                decodeError = err.localizedMessage ?: "Codice o QR non valido."
            }
    }

    fun handleQrImageUri(uri: Uri?) {
        if (uri == null) return
        scope.launch {
            feedbackMsg = "Lettura QR in corso..."
            val decodedText = QrBitmapHelper.decodeQrFromUri(context, uri)
            if (decodedText.isNullOrBlank()) {
                feedbackMsg = null
                decodeError = "Nessun QR Code SmartCalendar riconosciuto nell'immagine. Riprova avvicinando o ritagliando il QR."
                decodedPackage = null
            } else {
                feedbackMsg = "QR Code riconosciuto!"
                rawCodeInput = decodedText
                tryDecodeText(decodedText)
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (success && uri != null) {
            handleQrImageUri(uri)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = ::handleQrImageUri
    )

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
                                    tintColor = appearance.primaryAccent,
                                    baseAlpha = 0f
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCode2,
                                contentDescription = null,
                                tint = appearance.primaryAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Scambio con i compagni",
                                style = MaterialTheme.typography.headlineSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Passa orario, compiti o flashcard via QR o WhatsApp",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Chiudi",
                            tint = TextMuted
                        )
                    }
                }

                // Mode Tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShareTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        FilterChip(
                            selected = selected,
                            onClick = { activeTab = tab; feedbackMsg = null },
                            label = { Text(tab.label) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (tab == ShareTab.SEND) Icons.Rounded.QrCode2 else Icons.Rounded.QrCodeScanner,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = transparentGlassFilterChipColors(selectedTint = appearance.primaryAccent),
                            border = transparentGlassFilterChipBorder(
                                selected = selected,
                                selectedTint = appearance.primaryAccent
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                                .testTag("share_tab_${tab.name}")
                        )
                    }
                }

                feedbackMsg?.let { msg ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(14.dp),
                                cornerRadius = 14.dp,
                                tintColor = appearance.tertiaryAccent,
                                baseAlpha = 0f
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(text = msg, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    }
                }

                if (activeTab == ShareTab.SEND) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SharePayloadKind.entries.forEach { kind ->
                            val selected = sendKind == kind
                            FilterChip(
                                selected = selected,
                                onClick = { sendKind = kind },
                                label = { Text(kind.label) },
                                colors = transparentGlassFilterChipColors(selectedTint = appearance.secondaryAccent),
                                border = transparentGlassFilterChipBorder(
                                    selected = selected,
                                    selectedTint = appearance.secondaryAccent
                                )
                            )
                        }
                    }

                    if (sendKind == SharePayloadKind.STUDY_NOTE && studyNotes.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            studyNotes.forEachIndexed { idx, note ->
                                val selected = idx == selectedNoteIdx
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedNoteIdx = idx },
                                    label = {
                                        Text(
                                            text = "${note.subject}: ${note.title}",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = transparentGlassFilterChipColors(selectedTint = appearance.tertiaryAccent),
                                    border = transparentGlassFilterChipBorder(
                                        selected = selected,
                                        selectedTint = appearance.tertiaryAccent
                                    )
                                )
                            }
                        }
                    }

                    val payload = generatedPayload
                    val bmp = qrBitmap
                    if (payload == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(18.dp),
                                    cornerRadius = 18.dp,
                                    tintColor = appearance.secondaryAccent,
                                    baseAlpha = 0f
                                )
                                .padding(16.dp)
                        ) {
                            Text(
                                text = when (sendKind) {
                                    SharePayloadKind.TIMETABLE -> "Nessuna lezione configurata nell'orario settimanale."
                                    SharePayloadKind.EVENTS -> "Nessun compito o verifica attiva nei prossimi 14 giorni."
                                    SharePayloadKind.STUDY_NOTE -> "Nessun appunto o flashcard salvato da condividere."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(22.dp),
                                    cornerRadius = 22.dp,
                                    tintColor = appearance.primaryAccent,
                                    baseAlpha = 0f
                                )
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (bmp != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(Color.White)
                                        .padding(14.dp)
                                ) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "QR Code SmartCalendar",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(220.dp)
                                    )
                                }
                            }
                            Text(
                                text = when (sendKind) {
                                    SharePayloadKind.TIMETABLE -> "Orario (${weeklyLessons.size} lezioni)"
                                    SharePayloadKind.EVENTS -> "${shareableEvents.size} impegni prossimi 14 giorni"
                                    SharePayloadKind.STUDY_NOTE -> selectedNote?.let { "${it.title} (${it.flashcards.size} flashcard)" }.orEmpty()
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Fai inquadrare questo QR da un compagno oppure invia il codice su WhatsApp.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GlassPrimaryCtaPill(
                                    text = "Invia WhatsApp",
                                    accent = appearance.primaryAccent,
                                    leadingIcon = Icons.Rounded.Share,
                                    onClick = {
                                        val message = "Ecco il pacchetto SmartCalendar da importare:\n\n$payload"
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, message)
                                        }
                                        context.startActivity(
                                            Intent.createChooser(shareIntent, "Condividi con i compagni")
                                        )
                                    },
                                    height = 46.dp,
                                    cornerRadius = 14.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("share_whatsapp_button")
                                )
                                GlassSecondaryCtaPill(
                                    text = "Copia",
                                    accent = appearance.tertiaryAccent,
                                    leadingIcon = Icons.Rounded.ContentCopy,
                                    onClick = {
                                        clipboard.setText(AnnotatedString(payload))
                                        feedbackMsg = "Codice copiato negli appunti!"
                                    },
                                    height = 46.dp,
                                    cornerRadius = 14.dp,
                                    modifier = Modifier
                                        .weight(0.65f)
                                        .testTag("share_copy_button")
                                )
                            }
                        }
                    }
                } else {
                    // RECEIVE TAB
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassPrimaryCtaPill(
                            text = "Scatta QR",
                            accent = appearance.primaryAccent,
                            leadingIcon = Icons.Rounded.CameraAlt,
                            onClick = {
                                val scanDir = File(context.cacheDir, "scans").apply { mkdirs() }
                                val targetFile = File(scanDir, "qr_scan_${System.currentTimeMillis()}.jpg")
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    targetFile
                                )
                                pendingCameraUri = uri
                                takePictureLauncher.launch(uri)
                            },
                            height = 46.dp,
                            cornerRadius = 14.dp,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("receive_camera_qr_button")
                        )
                        GlassSecondaryCtaPill(
                            text = "Foto / Screen",
                            accent = appearance.secondaryAccent,
                            leadingIcon = Icons.Rounded.PhotoLibrary,
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            height = 46.dp,
                            cornerRadius = 14.dp,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("receive_gallery_qr_button")
                        )
                    }

                    OutlinedTextField(
                        value = rawCodeInput,
                        onValueChange = {
                            rawCodeInput = it
                            tryDecodeText(it)
                        },
                        label = { Text("Oppure incolla codice SC1:... da WhatsApp") },
                        minLines = 2,
                        maxLines = 4,
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    val pasted = clipboard.getText()?.text.orEmpty()
                                    if (pasted.isNotBlank()) {
                                        rawCodeInput = pasted
                                        tryDecodeText(pasted)
                                    } else {
                                        feedbackMsg = "Appunti vuoti."
                                    }
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentPaste,
                                    contentDescription = "Incolla codice",
                                    tint = appearance.tertiaryAccent
                                )
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = appearance.primaryAccent,
                            unfocusedBorderColor = GlassWhite.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("receive_code_input")
                    )

                    decodeError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = GlassError
                        )
                    }

                    decodedPackage?.let { pkg ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(18.dp),
                                    cornerRadius = 18.dp,
                                    tintColor = appearance.tertiaryAccent,
                                    baseAlpha = 0f
                                )
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = appearance.tertiaryAccent
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = pkg.summaryTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (pkg.summarySubtitle.isNotBlank()) {
                                        Text(
                                            text = pkg.summarySubtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }

                            GlassPrimaryCtaPill(
                                text = "Importa in SmartCalendar",
                                accent = appearance.tertiaryAccent,
                                onClick = {
                                    when (pkg) {
                                        is SharePackage.Timetable -> {
                                            onImportTimetable(pkg.lessons)
                                            onDismiss()
                                        }
                                        is SharePackage.Events -> {
                                            onImportEvents(pkg.drafts)
                                        }
                                        is SharePackage.StudyNote -> {
                                            onImportStudyNote(pkg)
                                        }
                                    }
                                },
                                height = 48.dp,
                                cornerRadius = 14.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("import_decoded_package_button")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}
