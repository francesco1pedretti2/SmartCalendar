package com.example.ui.screens

import android.app.TimePickerDialog
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backpack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.ai.AiEventParser
import com.example.ai.AiSchoolAssistant
import com.example.ai.TimetableImageInput
import com.example.model.AppDate
import com.example.model.AppTime
import com.example.model.CalendarEvent
import com.example.model.SchoolLesson
import com.example.model.SchoolScheduleSettings
import com.example.ui.components.GlassPrimaryCtaPill
import com.example.ui.components.GlassPulseBarIndicator
import com.example.ui.components.GlassSecondaryCtaPill
import com.example.ui.components.LiquidGlassOverlayBox
import com.example.ui.components.LocalLiquidGlassState
import com.example.ui.components.glassSwitchColors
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
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

private val QUICK_SUBJECT_SUGGESTIONS = listOf(
    "Matematica",
    "Italiano",
    "Inglese",
    "Storia",
    "Filosofia",
    "Fisica",
    "Scienze",
    "Latino",
    "Informatica",
    "Arte"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimetableAndBackpackSheet(
    schedule: SchoolScheduleSettings,
    allEvents: List<CalendarEvent>,
    today: AppDate,
    isOnline: Boolean,
    onDismiss: () -> Unit,
    onSaveLessons: (List<SchoolLesson>, Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appearance = LocalAppAppearance.current
    val reduceMotion = LocalLiquidGlassState.current.reduceMotion
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedDay by remember { mutableIntStateOf(today.dayOfWeek().coerceIn(1, 7)) }
    var lessons by remember(schedule.weeklyTimetable) { mutableStateOf(schedule.parsedLessons()) }

    var isScanning by remember { mutableStateOf(false) }
    var scanError by remember { mutableStateOf<String?>(null) }
    var scanPreviewLessons by remember { mutableStateOf<List<SchoolLesson>?>(null) }
    var scanPreviewNote by remember { mutableStateOf<String?>(null) }
    var syncSchoolHours by remember { mutableStateOf(true) }

    var pendingCameraDay by remember { mutableStateOf<Int?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var editingLesson by remember { mutableStateOf<SchoolLesson?>(null) }
    var showLessonDialog by remember { mutableStateOf(false) }

    val tomorrowDate = remember(today) { today.plusDays(1) }
    val tomorrowEvents = remember(allEvents, tomorrowDate) {
        allEvents.filter { it.occursOn(tomorrowDate) }
    }
    val previewSchedule = remember(schedule, lessons) {
        schedule.withWeeklyLessons(lessons, syncSchoolHoursFromLessons = false)
    }
    val tomorrowBackpack = remember(previewSchedule, tomorrowDate, tomorrowEvents) {
        previewSchedule.tomorrowBackpackItems(tomorrowDate, tomorrowEvents)
    }

    fun launchAiScan(uris: List<Uri>, forcedDay: Int?) {
        if (uris.isEmpty()) return
        scope.launch {
            isScanning = true
            scanError = null
            val inputs = uris.take(7).mapNotNull { uri ->
                val bmp = AiEventParser.loadScaledBitmapFromUri(context, uri, maxDim = 1400)
                bmp?.let { TimetableImageInput(dayOfWeek = forcedDay, bitmap = it) }
            }
            if (inputs.isEmpty()) {
                isScanning = false
                scanError = "Impossibile leggere le immagini selezionate."
                return@launch
            }
            val result = AiSchoolAssistant.parseTimetableImagesWithAi(inputs, isOnline = isOnline)
            isScanning = false
            result.onSuccess { scanned ->
                scanPreviewLessons = scanned.lessons
                scanPreviewNote = scanned.aiNote
                scanned.lessons.firstOrNull()?.dayOfWeek?.let { firstDay ->
                    if (forcedDay == null) selectedDay = firstDay
                }
            }.onFailure { err ->
                scanError = err.localizedMessage ?: "Impossibile estrarre l'orario dall'immagine."
            }
        }
    }

    val dayMultiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        if (uris.isNotEmpty()) {
            launchAiScan(uris, forcedDay = selectedDay)
        }
    }

    val fullWeekPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            launchAiScan(listOf(uri), forcedDay = null)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            launchAiScan(listOf(uri), forcedDay = pendingCameraDay)
        }
    }

    fun startCameraScan(forcedDay: Int?) {
        val uri = createTimetableScanUri(context)
        if (uri == null) {
            scanError = "Impossibile avviare la fotocamera."
            return
        }
        pendingCameraDay = forcedDay
        pendingCameraUri = uri
        runCatching { cameraLauncher.launch(uri) }.onFailure {
            scanError = "Fotocamera non disponibile su questo dispositivo."
        }
    }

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
            accent = appearance.primaryAccent,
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
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = appearance.primaryAccent
                    )
                    Column {
                        Text(
                            text = "Orario settimanale e Zaino",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Scansiona screenshot per giorno, foto intera o modifica a mano",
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
                        contentDescription = "Chiudi orario",
                        tint = TextSecondary
                    )
                }
            }

            // 1. Zaino di domani card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        cornerRadius = 20.dp,
                        tintColor = appearance.tertiaryAccent,
                        baseAlpha = 0f,
                        highlightAlpha = 0.56f,
                        borderWidth = 1.0.dp
                    )
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Backpack,
                        contentDescription = null,
                        tint = appearance.tertiaryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Zaino di domani (${tomorrowDate.formatItalianDayMonth()})",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                when {
                    previewSchedule.isSchoolSkippedOn(tomorrowDate) -> {
                        Text(
                            text = "Domani è segnato come giorno a casa da scuola.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    tomorrowBackpack.isEmpty() -> {
                        Text(
                            text = "Nessuna lezione o compito salvato per domani. Aggiungi le materie qui sotto!",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    else -> {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            tomorrowBackpack.forEach { entry ->
                                Box(
                                    modifier = Modifier
                                        .liquidGlassSurface(
                                            shape = RoundedCornerShape(10.dp),
                                            cornerRadius = 10.dp,
                                            tintColor = appearance.tertiaryAccent,
                                            baseAlpha = 0.14f,
                                            borderWidth = 0.8.dp
                                        )
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = entry,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. AI Scanner Card (Per day screenshot OR Full Week photo)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        cornerRadius = 20.dp,
                        tintColor = appearance.secondaryAccent,
                        baseAlpha = 0f,
                        highlightAlpha = 0.54f,
                        borderWidth = 1.0.dp
                    )
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = appearance.secondaryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Importa orario con AI",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = "Scegli il giorno qui sotto per caricare gli screenshot solo di quel giorno (es. ${italianDayName(selectedDay)}), oppure carica una foto della tabella settimanale completa.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassSecondaryCtaPill(
                        text = "Screenshot ${AppDate.italianDayShort(selectedDay)}",
                        accent = appearance.secondaryAccent,
                        leadingIcon = Icons.Rounded.PhotoLibrary,
                        enabled = !isScanning,
                        onClick = {
                            dayMultiPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        height = 46.dp,
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("scan_day_screenshots_button")
                    )
                    GlassSecondaryCtaPill(
                        text = "Foto ${AppDate.italianDayShort(selectedDay)}",
                        accent = appearance.secondaryAccent,
                        leadingIcon = Icons.Rounded.PhotoCamera,
                        enabled = !isScanning,
                        onClick = { startCameraScan(forcedDay = selectedDay) },
                        height = 46.dp,
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("scan_day_camera_button")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassSecondaryCtaPill(
                        text = "Tabella settimana",
                        accent = appearance.primaryAccent,
                        leadingIcon = Icons.Rounded.AutoAwesome,
                        enabled = !isScanning,
                        onClick = {
                            fullWeekPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        height = 46.dp,
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("scan_full_week_gallery_button")
                    )
                    GlassSecondaryCtaPill(
                        text = "Scatta settimana",
                        accent = appearance.primaryAccent,
                        leadingIcon = Icons.Rounded.PhotoCamera,
                        enabled = !isScanning,
                        onClick = { startCameraScan(forcedDay = null) },
                        height = 46.dp,
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("scan_full_week_camera_button")
                    )
                }

                if (isScanning) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassPulseBarIndicator(
                            tint = appearance.secondaryAccent,
                            reduceMotion = reduceMotion,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Lettura AI in corso...",
                            style = MaterialTheme.typography.labelMedium,
                            color = appearance.skyHighlight
                        )
                    }
                }

                scanError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = GlassError
                    )
                }

                // Scanned Preview Confirmation Block
                scanPreviewLessons?.let { detected ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(16.dp),
                                cornerRadius = 16.dp,
                                tintColor = appearance.tertiaryAccent,
                                baseAlpha = 0.12f,
                                borderWidth = 1.0.dp
                            )
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Trovate ${detected.size} lezioni${scanPreviewNote?.let { " · $it" } ?: ""}",
                            style = MaterialTheme.typography.titleSmall,
                            color = appearance.tertiaryAccent,
                            fontWeight = FontWeight.Bold
                        )

                        detected.take(12).forEach { lesson ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${AppDate.italianDayShort(lesson.dayOfWeek)} ${lesson.startTime}–${lesson.endTime} · ${lesson.subject}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        val next = detected.filterNot { it.id == lesson.id }
                                        scanPreviewLessons = next.takeIf { it.isNotEmpty() }
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Rimuovi lezione rilevata",
                                        tint = GlassError,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        if (detected.size > 12) {
                            Text(
                                text = "+ altre ${detected.size - 12} lezioni rilevate",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Aggiorna orari entrata/uscita scuola",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = syncSchoolHours,
                                onCheckedChange = { syncSchoolHours = it },
                                colors = glassSwitchColors(appearance.tertiaryAccent)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GlassSecondaryCtaPill(
                                text = "Unisci",
                                accent = appearance.primaryAccent,
                                onClick = {
                                    val merged = SchoolLesson.normalizeAndSort(lessons + detected)
                                    lessons = merged
                                    onSaveLessons(merged, syncSchoolHours)
                                    scanPreviewLessons = null
                                },
                                height = 44.dp,
                                cornerRadius = 12.dp,
                                modifier = Modifier.weight(1f)
                            )
                            GlassPrimaryCtaPill(
                                text = "Sostituisci giorni letti",
                                accent = appearance.tertiaryAccent,
                                onClick = {
                                    val scannedDays = detected.map { it.dayOfWeek }.toSet()
                                    val kept = lessons.filterNot { it.dayOfWeek in scannedDays }
                                    val updated = SchoolLesson.normalizeAndSort(kept + detected)
                                    lessons = updated
                                    onSaveLessons(updated, syncSchoolHours)
                                    scanPreviewLessons = null
                                },
                                height = 44.dp,
                                cornerRadius = 12.dp,
                                modifier = Modifier
                                    .weight(1.4f)
                                    .testTag("apply_scanned_timetable_button")
                            )
                        }
                    }
                }
            }

            // 3. Day Selector (LUN..DOM) + Day's Lessons List
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                (1..7).forEach { dow ->
                    val count = lessons.count { it.dayOfWeek == dow }
                    val isSelected = selectedDay == dow
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedDay = dow },
                        label = {
                            Text(
                                if (count > 0) "${AppDate.italianDayShort(dow)} ($count)"
                                else AppDate.italianDayShort(dow)
                            )
                        },
                        colors = transparentGlassFilterChipColors(appearance.primaryAccent),
                        border = transparentGlassFilterChipBorder(isSelected, appearance.primaryAccent),
                        modifier = Modifier
                            .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.08f)
                            .testTag("timetable_day_chip_$dow")
                    )
                }
            }

            val dayLessons = remember(lessons, selectedDay) {
                lessons.filter { it.dayOfWeek == selectedDay }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        cornerRadius = 20.dp,
                        tintColor = appearance.primaryAccent,
                        baseAlpha = 0f,
                        highlightAlpha = 0.48f,
                        borderWidth = 0.95.dp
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
                        text = italianDayName(selectedDay),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    GlassSecondaryCtaPill(
                        text = "Aggiungi ora",
                        accent = appearance.primaryAccent,
                        leadingIcon = Icons.Rounded.Add,
                        onClick = {
                            val nextStart = dayLessons.lastOrNull()?.endTime ?: "08:15"
                            val parsedNext = AppTime.parse(nextStart) ?: AppTime(8, 15)
                            editingLesson = SchoolLesson(
                                id = "man_${UUID.randomUUID().toString().take(12)}",
                                dayOfWeek = selectedDay,
                                startTime = parsedNext.formatHHmm(),
                                endTime = parsedNext.plusMinutes(55).formatHHmm(),
                                subject = ""
                            )
                            showLessonDialog = true
                        },
                        height = 40.dp,
                        cornerRadius = 12.dp,
                        modifier = Modifier.testTag("add_lesson_button")
                    )
                }

                if (dayLessons.isEmpty()) {
                    Text(
                        text = "Nessuna lezione configurata per ${italianDayName(selectedDay).lowercase()}. Tocca \"Aggiungi ora\" o carica uno screenshot.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    dayLessons.forEach { lesson ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(14.dp),
                                    cornerRadius = 14.dp,
                                    tintColor = appearance.primaryAccent,
                                    baseAlpha = 0f,
                                    borderWidth = 0.8.dp
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "${lesson.startTime} – ${lesson.endTime}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = appearance.skyHighlight,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = lesson.subject,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                val detailParts = listOfNotNull(
                                    lesson.room.takeIf { it.isNotBlank() },
                                    lesson.materials.takeIf { it.isNotBlank() }?.let { "Zaino: $it" }
                                )
                                if (detailParts.isNotEmpty()) {
                                    Text(
                                        text = detailParts.joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        editingLesson = lesson
                                        showLessonDialog = true
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.09f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Modifica lezione",
                                        tint = appearance.primaryAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val updated = lessons.filterNot { it.id == lesson.id }
                                        lessons = updated
                                        onSaveLessons(updated, false)
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.09f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Elimina lezione",
                                        tint = GlassError,
                                        modifier = Modifier.size(18.dp)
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

    if (showLessonDialog && editingLesson != null) {
        LessonEditorDialog(
            initialLesson = editingLesson!!,
            onDismiss = { showLessonDialog = false },
            onSave = { saved ->
                val updated = SchoolLesson.normalizeAndSort(
                    lessons.filterNot { it.id == saved.id } + saved
                )
                lessons = updated
                selectedDay = saved.dayOfWeek
                onSaveLessons(updated, syncSchoolHours)
                showLessonDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LessonEditorDialog(
    initialLesson: SchoolLesson,
    onDismiss: () -> Unit,
    onSave: (SchoolLesson) -> Unit
) {
    val context = LocalContext.current
    val appearance = LocalAppAppearance.current
    var dayOfWeek by remember { mutableIntStateOf(initialLesson.dayOfWeek) }
    var subject by remember { mutableStateOf(initialLesson.subject) }
    var startTime by remember { mutableStateOf(initialLesson.startTime) }
    var endTime by remember { mutableStateOf(initialLesson.endTime) }
    var room by remember { mutableStateOf(initialLesson.room) }
    var materials by remember { mutableStateOf(initialLesson.materials) }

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
        title = { Text(if (initialLesson.subject.isBlank()) "Nuova lezione" else "Modifica lezione") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (1..7).forEach { dow ->
                        FilterChip(
                            selected = dayOfWeek == dow,
                            onClick = { dayOfWeek = dow },
                            label = { Text(AppDate.italianDayShort(dow)) },
                            colors = transparentGlassFilterChipColors(appearance.primaryAccent),
                            border = transparentGlassFilterChipBorder(dayOfWeek == dow, appearance.primaryAccent)
                        )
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
                        .testTag("lesson_subject_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    QUICK_SUBJECT_SUGGESTIONS.forEach { sugg ->
                        FilterChip(
                            selected = subject.equals(sugg, ignoreCase = true),
                            onClick = { subject = sugg },
                            label = { Text(sugg) },
                            colors = transparentGlassFilterChipColors(appearance.tertiaryAccent),
                            border = transparentGlassFilterChipBorder(
                                subject.equals(sugg, ignoreCase = true),
                                appearance.tertiaryAccent
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassSecondaryCtaPill(
                        text = "Inizio: $startTime",
                        accent = appearance.primaryAccent,
                        onClick = {
                            val parsed = AppTime.parse(startTime) ?: AppTime(8, 15)
                            TimePickerDialog(
                                context,
                                { _, h, m -> startTime = AppTime(h, m).formatHHmm() },
                                parsed.hour,
                                parsed.minute,
                                true
                            ).show()
                        },
                        height = 44.dp,
                        cornerRadius = 12.dp,
                        modifier = Modifier.weight(1f)
                    )
                    GlassSecondaryCtaPill(
                        text = "Fine: $endTime",
                        accent = appearance.primaryAccent,
                        onClick = {
                            val parsed = AppTime.parse(endTime) ?: AppTime(9, 15)
                            TimePickerDialog(
                                context,
                                { _, h, m -> endTime = AppTime(h, m).formatHHmm() },
                                parsed.hour,
                                parsed.minute,
                                true
                            ).show()
                        },
                        height = 44.dp,
                        cornerRadius = 12.dp,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it.take(30) },
                    label = { Text("Aula / Lab (opzionale)") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = materials,
                    onValueChange = { materials = it.take(100) },
                    label = { Text("Cosa portare nello zaino (opzionale)") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = subject.isNotBlank(),
                onClick = {
                    onSave(
                        initialLesson.copy(
                            dayOfWeek = dayOfWeek,
                            startTime = startTime,
                            endTime = endTime,
                            subject = subject.trim(),
                            room = room.trim(),
                            materials = materials.trim()
                        )
                    )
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

private fun italianDayName(dayOfWeek: Int): String = when (dayOfWeek) {
    1 -> "Lunedì"
    2 -> "Martedì"
    3 -> "Mercoledì"
    4 -> "Giovedì"
    5 -> "Venerdì"
    6 -> "Sabato"
    7 -> "Domenica"
    else -> "Lunedì"
}

private fun createTimetableScanUri(context: Context): Uri? = runCatching {
    val dir = File(context.cacheDir, "scans").apply { mkdirs() }
    val file = File(dir, "timetable_${UUID.randomUUID()}.jpg")
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}.getOrNull()
