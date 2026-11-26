package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.example.domain.ParsedEventDraft
import com.example.model.AppDate
import com.example.model.AppTime
import com.example.model.EventCategory
import com.example.model.SchoolScheduleSettings
import com.example.ui.components.GlassPulseBarIndicator
import com.example.ui.components.GlassWaveBarsIndicator
import com.example.ui.components.LiquidGlassOverlayBox
import com.example.ui.components.LocalLiquidGlassState
import com.example.ui.components.liquidGlassSurface
import com.example.ui.components.liquidJelly
import com.example.ui.components.luminousColor
import com.example.ui.theme.GlassError
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

private data class ScannedDraftSelection(
    val id: String,
    val draft: ParsedEventDraft,
    val selected: Boolean = true
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiaryScannerSheet(
    selectedDate: AppDate,
    today: AppDate,
    schedule: SchoolScheduleSettings,
    isOnline: Boolean,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirmImport: (List<ParsedEventDraft>) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appearance = LocalAppAppearance.current
    val reduceMotion = LocalLiquidGlassState.current.reduceMotion
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isScanning by remember { mutableStateOf(false) }
    var aiSummaryNote by remember { mutableStateOf<String?>(null) }
    var scanError by remember { mutableStateOf<String?>(null) }
    val scannedItems = remember { mutableStateListOf<ScannedDraftSelection>() }

    fun runVisionScan(bitmap: Bitmap) {
        scope.launch {
            isScanning = true
            scanError = null
            aiSummaryNote = null
            scannedItems.clear()
            val result = AiEventParser.parseImageWithAi(
                bitmap = bitmap,
                selectedDate = selectedDate,
                today = today,
                nowTime = AppTime.now(),
                schedule = schedule,
                isOnline = isOnline
            )
            isScanning = false
            result.onSuccess { parsed ->
                aiSummaryNote = parsed.note
                scannedItems.addAll(
                    parsed.drafts.mapIndexed { idx, draft ->
                        ScannedDraftSelection(
                            id = "${idx}_${draft.title}",
                            draft = draft,
                            selected = true
                        )
                    }
                )
            }.onFailure { err ->
                scanError = err.localizedMessage ?: "Impossibile leggere i compiti dalla foto."
            }
        }
    }

    fun handlePickedUri(uri: Uri) {
        scope.launch {
            isScanning = true
            scanError = null
            val bmp = AiEventParser.loadScaledBitmapFromUri(context, uri, maxDim = 1280)
            if (bmp == null) {
                isScanning = false
                scanError = "Impossibile caricare l'immagine selezionata."
                return@launch
            }
            previewBitmap = bmp
            runVisionScan(bmp)
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            handlePickedUri(uri)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            handlePickedUri(uri)
        }
    }

    val sheetShape = RoundedCornerShape(28.dp)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        scrimColor = appearance.backgroundDeep.copy(alpha = 0.20f),
        dragHandle = null
    ) {
        LiquidGlassOverlayBox(
            accent = appearance.primaryAccent,
            shape = sheetShape,
            cornerRadius = 28.dp,
            borderWidth = 1.3.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(13.dp),
                                cornerRadius = 13.dp,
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
                            text = "Scansiona diario o lavagna",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Estrae automaticamente compiti, verifiche e date",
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
                        contentDescription = "Chiudi scanner",
                        tint = TextPrimary
                    )
                }
            }

            // Capture / Gallery Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.08f)
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(16.dp),
                            cornerRadius = 16.dp,
                            tintColor = appearance.primaryAccent,
                            baseAlpha = 0.24f,
                            highlightAlpha = 0.64f,
                            borderWidth = 1.1.dp
                        )
                        .clickable(enabled = !isScanning && !isSaving) {
                            val uri = createTempScanUri(context)
                            if (uri != null) {
                                pendingCameraUri = uri
                                runCatching { takePictureLauncher.launch(uri) }.onFailure {
                                    scanError = "Fotocamera non disponibile su questo dispositivo."
                                }
                            } else {
                                scanError = "Impossibile preparare il file foto temporaneo."
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                        .testTag("scanner_take_photo_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoCamera,
                        contentDescription = null,
                        tint = appearance.primaryAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Scatta foto",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.08f)
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(16.dp),
                            cornerRadius = 16.dp,
                            tintColor = appearance.tertiaryAccent,
                            baseAlpha = 0.24f,
                            highlightAlpha = 0.64f,
                            borderWidth = 1.1.dp
                        )
                        .clickable(enabled = !isScanning && !isSaving) {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                        .testTag("scanner_pick_gallery_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        tint = appearance.tertiaryAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Galleria",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Preview + Status
            previewBitmap?.let { bmp ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            cornerRadius = 18.dp,
                            tintColor = appearance.secondaryAccent,
                            baseAlpha = 0f
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Anteprima foto diario",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isScanning) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(Color.Black.copy(alpha = 0.45f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                GlassPulseBarIndicator(
                                    tint = appearance.tertiaryAccent,
                                    reduceMotion = reduceMotion
                                )
                                Text(
                                    text = "Lettura AI in corso...",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = scanError != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(14.dp),
                            cornerRadius = 14.dp,
                            tintColor = GlassError,
                            baseAlpha = 0f
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = scanError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    previewBitmap?.let { bmp ->
                        IconButton(
                            onClick = { runVisionScan(bmp) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.09f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Riprova scansione",
                                tint = appearance.tertiaryAccent
                            )
                        }
                    }
                }
            }

            if (aiSummaryNote != null && scannedItems.isNotEmpty()) {
                Text(
                    text = aiSummaryNote.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = appearance.tertiaryAccent,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (scannedItems.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(scannedItems, key = { _, item -> item.id }) { idx, item ->
                        val cat = item.draft.category
                        val catColor = cat.luminousColor()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.055f)
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(16.dp),
                                    cornerRadius = 16.dp,
                                    tintColor = if (item.selected) catColor else Color.Transparent,
                                    baseAlpha = 0f,
                                    borderWidth = if (item.selected) 1.2.dp else 0.75.dp
                                )
                                .clickable {
                                    scannedItems[idx] = item.copy(selected = !item.selected)
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(
                                checked = item.selected,
                                onCheckedChange = { checked ->
                                    scannedItems[idx] = item.copy(selected = checked)
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = catColor,
                                    uncheckedColor = TextMuted
                                )
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = item.draft.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val dateStr = item.draft.startDate.formatItalianShort()
                                val timeStr = item.draft.startTime?.let { " · ${it.formatHHmm()}" } ?: ""
                                Text(
                                    text = "$dateStr$timeStr",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                                if (item.draft.notes.isNotBlank()) {
                                    Text(
                                        text = item.draft.notes,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .liquidGlassSurface(
                                        shape = RoundedCornerShape(10.dp),
                                        cornerRadius = 10.dp,
                                        tintColor = catColor,
                                        baseAlpha = 0.22f
                                    )
                                    .clickable {
                                        val entries = EventCategory.entries
                                        val nextCat = entries[(entries.indexOf(cat) + 1) % entries.size]
                                        scannedItems[idx] = item.copy(
                                            draft = item.draft.copy(
                                                category = nextCat,
                                                allDay = if (nextCat == EventCategory.BIRTHDAY) true else item.draft.allDay
                                            )
                                        )
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = cat.labelItalian,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = catColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                val selectedDrafts = scannedItems.filter { it.selected }.map { it.draft }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.08f)
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            cornerRadius = 18.dp,
                            tintColor = appearance.tertiaryAccent,
                            baseAlpha = if (selectedDrafts.isNotEmpty()) 0.32f else 0f,
                            highlightAlpha = 0.72f,
                            borderWidth = 1.2.dp
                        )
                        .clickable(enabled = selectedDrafts.isNotEmpty() && !isSaving) {
                            onConfirmImport(selectedDrafts)
                        }
                        .padding(vertical = 13.dp)
                        .testTag("confirm_diary_scan_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSaving) {
                        GlassWaveBarsIndicator(
                            tint = appearance.tertiaryAccent,
                            reduceMotion = reduceMotion,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Text(
                            text = if (selectedDrafts.isEmpty()) {
                                "Seleziona almeno un impegno"
                            } else {
                                "Aggiungi selezionati (${selectedDrafts.size})"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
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
                        text = "Inquadra una pagina del diario, gli appunti o la lavagna: potrai controllare ed editare ogni voce prima di salvarla.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
        }
    }
}

private fun createTempScanUri(context: Context): Uri? = runCatching {
    val dir = File(context.cacheDir, "scans").apply { mkdirs() }
    val file = File(dir, "scan_${UUID.randomUUID()}.jpg")
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}.getOrNull()
