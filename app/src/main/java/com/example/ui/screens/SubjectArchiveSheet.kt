package com.example.ui.screens

import android.content.Context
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import com.example.ai.AiEventParser
import com.example.ai.AiSchoolAssistant
import com.example.ai.BlackboardAnalysisResult
import com.example.data.AttachmentStorage
import com.example.data.StudyNoteItem
import com.example.data.StudyToolsStore
import com.example.data.SubjectFolderSummary
import com.example.data.SubjectMaterialItem
import com.example.domain.ProfessionalToolsEngine
import com.example.model.AppDate
import com.example.model.AppTime
import com.example.model.CalendarEvent
import com.example.model.EventAttachment
import com.example.model.SchoolScheduleSettings
import com.example.ui.components.GlassPrimaryCtaPill
import com.example.ui.components.GlassPulseBarIndicator
import com.example.ui.components.GlassSecondaryCtaPill
import com.example.ui.components.LiquidGlassOverlayBox
import com.example.ui.components.LocalLiquidGlassState
import com.example.ui.components.liquidGlassSurface
import com.example.ui.components.liquidJelly
import com.example.ui.theme.GlassError
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubjectArchiveSheet(
    knownSubjects: List<String>,
    materials: List<SubjectMaterialItem>,
    notes: List<StudyNoteItem>,
    events: List<CalendarEvent>,
    schedule: SchoolScheduleSettings = SchoolScheduleSettings.defaultForUser(""),
    isOnline: Boolean = false,
    today: AppDate,
    onDismiss: () -> Unit,
    onAddMaterial: (SubjectMaterialItem) -> Unit,
    onDeleteMaterial: (String) -> Unit,
    onSaveBlackboardCapture: (SubjectMaterialItem, BlackboardAnalysisResult?) -> Unit = { mat, _ ->
        onAddMaterial(mat)
    },
    onOpenQuickNotes: () -> Unit,
    onOpenFocusForSubject: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appearance = LocalAppAppearance.current
    val reduceMotion = LocalLiquidGlassState.current.reduceMotion
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var searchQuery by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf<String?>(null) }
    var customFolderName by remember { mutableStateOf("") }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showQuickNoteDialog by remember { mutableStateOf(false) }
    var quickNoteTitle by remember { mutableStateOf("") }
    var quickNoteBody by remember { mutableStateOf("") }
    var previewAttachment by remember { mutableStateOf<EventAttachment?>(null) }
    var statusFeedback by remember { mutableStateOf<String?>(null) }
    var isAnalyzingBoard by remember { mutableStateOf(false) }
    var pendingBoardCameraUri by remember { mutableStateOf<Uri?>(null) }

    val nowTime = remember { AppTime.now() }
    val autoDetectedSubject = remember(schedule, today, nowTime) {
        ProfessionalToolsEngine.detectCurrentSubjectForPhoto(
            schedule = schedule,
            today = today,
            currentHour = nowTime.hour,
            currentMinute = nowTime.minute
        )
    }

    val extraFolders = remember(customFolderName) {
        if (customFolderName.isBlank()) emptyList() else listOf(customFolderName.trim())
    }
    val folders = remember(knownSubjects, extraFolders, materials, notes, events, today) {
        StudyToolsStore.buildSubjectFolders(
            knownSubjects = (knownSubjects + extraFolders).distinctBy { it.lowercase(Locale.ITALIAN) },
            materials = materials,
            notes = notes,
            events = events,
            today = today
        )
    }

    val filteredFolders = remember(folders, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.ITALIAN)
        if (q.isBlank()) folders else folders.filter { it.subject.lowercase(Locale.ITALIAN).contains(q) }
    }

    val activeFolder: SubjectFolderSummary? = remember(folders, selectedSubject) {
        val target = selectedSubject ?: return@remember null
        folders.firstOrNull { it.subject.equals(target, ignoreCase = true) }
    }

    val handleBlackboardUri: (Uri?) -> Unit = { uri ->
        if (uri != null) {
            scope.launch {
                isAnalyzingBoard = true
                statusFeedback = "Salvataggio e lettura lavagna in corso..."
                val importedRes = AttachmentStorage.importFromUri(context, uri)
                importedRes.onSuccess { att ->
                    val folderHint = activeFolder?.subject
                        ?: selectedSubject
                        ?: autoDetectedSubject
                        ?: knownSubjects.firstOrNull()
                        ?: "Generale"
                    val bmp = AiEventParser.loadScaledBitmapFromUri(context, uri, maxDim = 1400)
                    val aiResult = if (isOnline && bmp != null) {
                        AiSchoolAssistant.analyzeBlackboardPhotoWithAi(
                            bitmap = bmp,
                            detectedSubjectHint = folderHint,
                            knownSubjects = knownSubjects,
                            isOnline = true
                        ).getOrNull()
                    } else null

                    val targetSubject = activeFolder?.subject
                        ?: selectedSubject
                        ?: aiResult?.subject
                        ?: autoDetectedSubject
                        ?: folderHint

                    val material = SubjectMaterialItem(
                        id = att.id,
                        subject = targetSubject,
                        title = aiResult?.title ?: "Lavagna ${today.formatItalianShort()}",
                        mimeType = att.mimeType,
                        localPath = att.localPath,
                        sizeBytes = att.sizeBytes,
                        noteText = aiResult?.summaryPoints?.joinToString(" · ") ?: "",
                        addedAtMillis = System.currentTimeMillis()
                    )
                    onSaveBlackboardCapture(material, aiResult)
                    selectedSubject = targetSubject
                    statusFeedback = if (aiResult != null) {
                        "Lavagna salvata in $targetSubject (+${aiResult.flashcards.size} flashcard AI)!"
                    } else {
                        "Foto lavagna salvata nella cartella $targetSubject"
                    }
                }.onFailure { err ->
                    statusFeedback = err.localizedMessage ?: "Impossibile acquisire la foto."
                }
                isAnalyzingBoard = false
            }
        }
    }

    val importUriToActiveFolder: (Uri?) -> Unit = { uri ->
        val folderName = activeFolder?.subject ?: selectedSubject ?: "Generale"
        if (uri != null) {
            scope.launch {
                val res = AttachmentStorage.importFromUri(context, uri)
                res.onSuccess { att ->
                    onAddMaterial(
                        SubjectMaterialItem(
                            id = att.id,
                            subject = folderName,
                            title = att.name,
                            mimeType = att.mimeType,
                            localPath = att.localPath,
                            sizeBytes = att.sizeBytes,
                            addedAtMillis = System.currentTimeMillis()
                        )
                    )
                    statusFeedback = "Salvato nella cartella $folderName"
                }.onFailure { err ->
                    statusFeedback = err.localizedMessage ?: "Impossibile importare il file."
                }
            }
        }
    }

    val blackboardCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { ok ->
        val uri = pendingBoardCameraUri
        if (ok && uri != null) {
            handleBlackboardUri(uri)
        }
    }
    val blackboardGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = handleBlackboardUri
    )
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = importUriToActiveFolder
    )
    val docPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = importUriToActiveFolder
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
                        if (activeFolder != null) {
                            IconButton(
                                onClick = { selectedSubject = null; statusFeedback = null },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.08f)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Torna alle cartelle",
                                    tint = appearance.primaryAccent
                                )
                            }
                        } else {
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
                                    imageVector = Icons.Rounded.FolderOpen,
                                    contentDescription = null,
                                    tint = appearance.primaryAccent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = activeFolder?.subject ?: "Cartelle per Materia",
                                style = MaterialTheme.typography.headlineSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (activeFolder != null) {
                                    "${activeFolder.totalItemsCount} materiali e appunti · ${activeFolder.upcomingEventsCount} impegni"
                                } else {
                                    "Foto lavagna, PDF, allegati e appunti ordinati"
                                },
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
                            contentDescription = "Chiudi cartelle",
                            tint = TextMuted
                        )
                    }
                }

                statusFeedback?.let { msg ->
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
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                    }
                }

                if (isAnalyzingBoard) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(16.dp),
                                cornerRadius = 16.dp,
                                tintColor = appearance.tertiaryAccent,
                                baseAlpha = 0f
                            )
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GlassPulseBarIndicator(
                            tint = appearance.tertiaryAccent,
                            reduceMotion = reduceMotion,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Trascrivo lavagna, archivio nella materia e creo flashcard AI...",
                            style = MaterialTheme.typography.bodySmall,
                            color = appearance.skyHighlight
                        )
                    }
                }

                if (activeFolder == null) {
                    // Foto Lavagna "Zero Sforzo" (Auto-Materia AI)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(20.dp),
                                cornerRadius = 20.dp,
                                tintColor = appearance.tertiaryAccent,
                                baseAlpha = 0.10f,
                                highlightAlpha = 0.56f,
                                borderWidth = 1.05.dp
                            )
                            .padding(14.dp)
                            .testTag("blackboard_zero_effort_card"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Foto Lavagna «Zero Sforzo» AI",
                            style = MaterialTheme.typography.titleSmall,
                            color = appearance.tertiaryAccent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (autoDetectedSubject != null) {
                                "Ora rilevata: $autoDetectedSubject · Scatta la lavagna: la archivio qui con riassunto e flashcard."
                            } else {
                                "Scatta la lavagna: riconosco la materia dall'orario e genero appunti + flashcard in automatico."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GlassPrimaryCtaPill(
                                text = "Scatta Lavagna",
                                accent = appearance.tertiaryAccent,
                                leadingIcon = Icons.Rounded.CameraAlt,
                                enabled = !isAnalyzingBoard,
                                onClick = {
                                    val tempUri = createArchiveTempPhotoUri(context)
                                    if (tempUri != null) {
                                        pendingBoardCameraUri = tempUri
                                        blackboardCameraLauncher.launch(tempUri)
                                    } else {
                                        statusFeedback = "Impossibile preparare la fotocamera."
                                    }
                                },
                                height = 44.dp,
                                cornerRadius = 14.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("blackboard_camera_button")
                            )
                            GlassSecondaryCtaPill(
                                text = "Da Galleria",
                                accent = appearance.primaryAccent,
                                leadingIcon = Icons.Rounded.AutoAwesome,
                                enabled = !isAnalyzingBoard,
                                onClick = {
                                    blackboardGalleryLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                height = 44.dp,
                                cornerRadius = 14.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("blackboard_gallery_button")
                            )
                        }
                    }
                    // Search + New folder row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(14.dp),
                                    cornerRadius = 14.dp,
                                    tintColor = appearance.secondaryAccent,
                                    baseAlpha = 0f
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontFamily = PlusJakartaSansFamily,
                                    fontSize = 14.sp,
                                    color = TextPrimary
                                ),
                                cursorBrush = SolidColor(appearance.primaryAccent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("archive_search_input"),
                                decorationBox = { inner ->
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "Cerca materia...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextMuted
                                        )
                                    }
                                    inner()
                                }
                            )
                        }

                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.08f)
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(14.dp),
                                    cornerRadius = 14.dp,
                                    tintColor = appearance.tertiaryAccent,
                                    baseAlpha = 0f
                                )
                                .clickable { showNewFolderDialog = true }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("archive_new_folder_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Nuova materia",
                                tint = appearance.tertiaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Nuova",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    filteredFolders.forEach { folder ->
                        SubjectFolderCard(
                            folder = folder,
                            accent = appearance.primaryAccent,
                            secondaryAccent = appearance.tertiaryAccent,
                            onClick = { selectedSubject = folder.subject }
                        )
                    }
                } else {
                    // Inside selected folder: Action buttons
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassPrimaryCtaPill(
                            text = "Lavagna AI",
                            accent = appearance.tertiaryAccent,
                            leadingIcon = Icons.Rounded.CameraAlt,
                            enabled = !isAnalyzingBoard,
                            onClick = {
                                val tempUri = createArchiveTempPhotoUri(context)
                                if (tempUri != null) {
                                    pendingBoardCameraUri = tempUri
                                    blackboardCameraLauncher.launch(tempUri)
                                } else {
                                    blackboardGalleryLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            },
                            height = 44.dp,
                            cornerRadius = 14.dp,
                            modifier = Modifier.testTag("archive_blackboard_ai_btn")
                        )
                        GlassSecondaryCtaPill(
                            text = "+ Foto",
                            accent = appearance.primaryAccent,
                            leadingIcon = Icons.Rounded.Photo,
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            height = 44.dp,
                            cornerRadius = 14.dp,
                            modifier = Modifier.testTag("archive_add_photo_btn")
                        )
                        GlassSecondaryCtaPill(
                            text = "+ PDF / File",
                            accent = appearance.secondaryAccent,
                            leadingIcon = Icons.Rounded.Description,
                            onClick = { docPickerLauncher.launch(arrayOf("*/*")) },
                            height = 44.dp,
                            cornerRadius = 14.dp,
                            modifier = Modifier.testTag("archive_add_file_btn")
                        )
                        GlassSecondaryCtaPill(
                            text = "+ Nota",
                            accent = appearance.tertiaryAccent,
                            leadingIcon = Icons.Rounded.NoteAdd,
                            onClick = { showQuickNoteDialog = true },
                            height = 44.dp,
                            cornerRadius = 14.dp
                        )
                        GlassSecondaryCtaPill(
                            text = "Focus",
                            accent = appearance.skyHighlight,
                            leadingIcon = Icons.Rounded.Timer,
                            onClick = {
                                onDismiss()
                                onOpenFocusForSubject(activeFolder.subject)
                            },
                            height = 44.dp,
                            cornerRadius = 14.dp
                        )
                    }

                    if (activeFolder.averageGrade != null) {
                        Text(
                            text = String.format(Locale.ITALIAN, "Media materia: %.2f · Verifiche in arrivo: %d", activeFolder.averageGrade, activeFolder.examsCount),
                            style = MaterialTheme.typography.labelMedium,
                            color = appearance.tertiaryAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Folder custom materials
                    if (activeFolder.materials.isNotEmpty()) {
                        Text(
                            text = "Materiali salvati (${activeFolder.materials.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = appearance.skyHighlight,
                            fontWeight = FontWeight.Bold
                        )
                        activeFolder.materials.forEach { mat ->
                            MaterialItemRow(
                                title = mat.title,
                                subtitle = if (mat.noteText.isNotBlank()) mat.noteText else if (mat.isImage) "Foto lavagna" else "Documento",
                                attachment = mat.toAttachmentOrNull(),
                                accent = appearance.primaryAccent,
                                onOpen = {
                                    val att = mat.toAttachmentOrNull()
                                    if (att != null && att.isImage) {
                                        previewAttachment = att
                                    } else if (att != null) {
                                        AttachmentStorage.openAttachment(context, att)
                                    }
                                },
                                onDelete = { onDeleteMaterial(mat.id) }
                            )
                        }
                    }

                    // Attachments linked to events of this subject
                    if (activeFolder.eventAttachments.isNotEmpty()) {
                        Text(
                            text = "Allegati dagli impegni (${activeFolder.eventAttachments.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = appearance.secondaryAccent,
                            fontWeight = FontWeight.Bold
                        )
                        activeFolder.eventAttachments.forEach { ref ->
                            MaterialItemRow(
                                title = ref.attachment.name,
                                subtitle = "${ref.eventTitle} · ${AppDate.parseIso(ref.eventDateIso)?.formatItalianShort() ?: ref.eventDateIso}",
                                attachment = ref.attachment,
                                accent = appearance.secondaryAccent,
                                onOpen = {
                                    if (ref.attachment.isImage) {
                                        previewAttachment = ref.attachment
                                    } else {
                                        AttachmentStorage.openAttachment(context, ref.attachment)
                                    }
                                },
                                onDelete = null
                            )
                        }
                    }

                    // Study notes & flashcards for this subject
                    if (activeFolder.notes.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Appunti e Flashcard (${activeFolder.notes.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = appearance.tertiaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Apri Flashcard →",
                                style = MaterialTheme.typography.labelMedium,
                                color = appearance.primaryAccent,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clickable {
                                        onDismiss()
                                        onOpenQuickNotes()
                                    }
                                    .padding(4.dp)
                            )
                        }
                        activeFolder.notes.forEach { note ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlassSurface(
                                        shape = RoundedCornerShape(14.dp),
                                        cornerRadius = 14.dp,
                                        tintColor = appearance.tertiaryAccent,
                                        baseAlpha = 0f
                                    )
                                    .clickable {
                                        onDismiss()
                                        onOpenQuickNotes()
                                    }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Style,
                                    contentDescription = null,
                                    tint = appearance.tertiaryAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = note.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${note.summaryPoints.size} punti chiave · ${note.flashcards.size} flashcard",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    if (activeFolder.totalItemsCount == 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(16.dp),
                                    cornerRadius = 16.dp,
                                    tintColor = appearance.secondaryAccent,
                                    baseAlpha = 0f
                                )
                                .padding(16.dp)
                        ) {
                            Text(
                                text = "Cartella ancora vuota. Aggiungi foto della lavagna, PDF o appunti con i pulsanti qui sopra!",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }

    if (showNewFolderDialog) {
        var draftFolder by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            containerColor = appearance.backgroundElevated.copy(alpha = 0.96f),
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Nuova cartella materia") },
            text = {
                OutlinedTextField(
                    value = draftFolder,
                    onValueChange = { draftFolder = it },
                    label = { Text("Nome materia (es. Informatica)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = appearance.primaryAccent,
                        unfocusedBorderColor = GlassWhite.copy(alpha = 0.25f)
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val clean = draftFolder.trim()
                        if (clean.isNotBlank()) {
                            customFolderName = clean
                            selectedSubject = clean
                        }
                        showNewFolderDialog = false
                    }
                ) {
                    Text("Crea", color = appearance.primaryAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) {
                    Text("Annulla", color = TextSecondary)
                }
            }
        )
    }

    if (showQuickNoteDialog) {
        val folderName = activeFolder?.subject ?: "Generale"
        AlertDialog(
            onDismissRequest = { showQuickNoteDialog = false },
            containerColor = appearance.backgroundElevated.copy(alpha = 0.96f),
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Nota veloce · $folderName") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = quickNoteTitle,
                        onValueChange = { quickNoteTitle = it },
                        label = { Text("Titolo (es. Formule derivate)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = appearance.primaryAccent,
                            unfocusedBorderColor = GlassWhite.copy(alpha = 0.25f)
                        )
                    )
                    OutlinedTextField(
                        value = quickNoteBody,
                        onValueChange = { quickNoteBody = it },
                        label = { Text("Contenuto o link risorsa") },
                        minLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = appearance.primaryAccent,
                            unfocusedBorderColor = GlassWhite.copy(alpha = 0.25f)
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val title = quickNoteTitle.trim().ifBlank { "Nota $folderName" }
                        val body = quickNoteBody.trim()
                        if (body.isNotBlank() || quickNoteTitle.isNotBlank()) {
                            onAddMaterial(
                                SubjectMaterialItem(
                                    id = "mat_${UUID.randomUUID().toString().take(10)}",
                                    subject = folderName,
                                    title = title,
                                    mimeType = "text/plain",
                                    localPath = "",
                                    noteText = body,
                                    addedAtMillis = System.currentTimeMillis()
                                )
                            )
                            quickNoteTitle = ""
                            quickNoteBody = ""
                            statusFeedback = "Nota aggiunta in $folderName"
                        }
                        showQuickNoteDialog = false
                    }
                ) {
                    Text("Salva", color = appearance.tertiaryAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showQuickNoteDialog = false }) {
                    Text("Annulla", color = TextSecondary)
                }
            }
        )
    }

    previewAttachment?.let { att ->
        Dialog(onDismissRequest = { previewAttachment = null }) {
            val bmp by produceState<Bitmap?>(initialValue = null, att.localPath) {
                value = AttachmentStorage.loadThumbnailBitmap(context, att, maxDimPx = 1280)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        cornerRadius = 22.dp,
                        tintColor = appearance.primaryAccent,
                        baseAlpha = 0f
                    )
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = att.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (bmp != null) {
                    Image(
                        bitmap = bmp!!.asImageBitmap(),
                        contentDescription = att.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                } else {
                    Text(
                        text = "Caricamento anteprima...",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { AttachmentStorage.openAttachment(context, att) }) {
                        Text("Apri / Condividi", color = appearance.tertiaryAccent)
                    }
                    TextButton(onClick = { previewAttachment = null }) {
                        Text("Chiudi", color = TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun SubjectFolderCard(
    folder: SubjectFolderSummary,
    accent: Color,
    secondaryAccent: Color,
    onClick: () -> Unit
) {
    val reduceMotion = LocalLiquidGlassState.current.reduceMotion
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.05f)
            .liquidGlassSurface(
                shape = RoundedCornerShape(18.dp),
                cornerRadius = 18.dp,
                tintColor = accent,
                baseAlpha = 0f,
                highlightAlpha = 0.50f
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag("subject_folder_${folder.subject}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .liquidGlassSurface(
                    shape = RoundedCornerShape(12.dp),
                    cornerRadius = 12.dp,
                    tintColor = secondaryAccent,
                    baseAlpha = 0f
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Folder,
                contentDescription = null,
                tint = secondaryAccent,
                modifier = Modifier.size(22.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = folder.subject,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val avgPart = folder.averageGrade?.let { String.format(Locale.ITALIAN, " · Media %.1f", it) }.orEmpty()
            Text(
                text = "${folder.materials.size + folder.eventAttachments.size} file · ${folder.notes.size} appunti$avgPart",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
        if (folder.examsCount > 0) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFFFAA00).copy(alpha = 0.16f))
                    .border(0.8.dp, Color(0xFFFFAA00).copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "${folder.examsCount} ver.",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFFAA00),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun MaterialItemRow(
    title: String,
    subtitle: String,
    attachment: EventAttachment?,
    accent: Color,
    onOpen: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val context = LocalContext.current
    val thumb by produceState<Bitmap?>(initialValue = null, attachment?.localPath) {
        value = if (attachment != null && attachment.isImage) {
            AttachmentStorage.loadThumbnailBitmap(context, attachment, maxDimPx = 180)
        } else null
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = RoundedCornerShape(14.dp),
                cornerRadius = 14.dp,
                tintColor = accent,
                baseAlpha = 0f
            )
            .clickable(enabled = attachment != null, onClick = onOpen)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (thumb != null) {
            Image(
                bitmap = thumb!!.asImageBitmap(),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (attachment?.isImage == true) Icons.Rounded.CameraAlt else Icons.Rounded.Description,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (onDelete != null) {
            IconButton(
                onClick = onDelete,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Elimina materiale",
                    tint = GlassError
                )
            }
        }
    }
}

private fun createArchiveTempPhotoUri(context: Context): Uri? = runCatching {
    val dir = File(context.cacheDir, "scans").apply { mkdirs() }
    val file = File(dir, "board_${UUID.randomUUID()}.jpg")
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}.getOrNull()

