package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Upload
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DeviceCalendarExporter
import com.example.data.DeviceCalendarImporter
import com.example.data.DeviceCalendarSource
import com.example.data.ImportedCalendarCandidate
import com.example.domain.ParsedEventDraft
import com.example.model.AppDate
import com.example.model.CalendarEvent
import com.example.ui.ImportExportTab
import com.example.ui.components.GlassPrimaryCtaPill
import com.example.ui.components.GlassPulseBarIndicator
import com.example.ui.components.GlassSecondaryCtaPill
import com.example.ui.components.LiquidGlassOverlayBox
import com.example.ui.components.liquidGlassSurface
import com.example.ui.components.liquidJelly
import com.example.ui.components.luminousColor
import com.example.ui.components.transparentGlassFilterChipBorder
import com.example.ui.components.transparentGlassFilterChipColors
import com.example.ui.theme.GlassError
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

private enum class UnifiedExportScope {
    UPCOMING,
    ALL
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CalendarImportExportSheet(
    initialTab: ImportExportTab,
    allEvents: List<CalendarEvent>,
    today: AppDate,
    preselectedIds: Set<String>?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirmImport: (List<ParsedEventDraft>) -> Unit,
    onExportFinished: (String) -> Unit
) {
    val appearance = LocalAppAppearance.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }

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
                            imageVector = Icons.Rounded.SwapVert,
                            contentDescription = null,
                            tint = appearance.tertiaryAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Importa / Esporta",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Calendario Samsung, Google sul telefono o file .ics",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .liquidJelly(squishAmount = 0.09f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Chiudi importa ed esporta",
                        tint = TextMuted
                    )
                }
            }

            // Unified segmented tab bar: Importa | Esporta
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(18.dp),
                        cornerRadius = 18.dp,
                        tintColor = appearance.secondaryAccent,
                        baseAlpha = 0f,
                        borderWidth = 0.9.dp
                    )
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val isImport = activeTab == ImportExportTab.IMPORT
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .liquidJelly(squishAmount = 0.08f)
                        .then(
                            if (isImport) {
                                Modifier.liquidGlassSurface(
                                    shape = RoundedCornerShape(14.dp),
                                    cornerRadius = 14.dp,
                                    tintColor = appearance.primaryAccent,
                                    baseAlpha = 0f,
                                    highlightAlpha = 0.62f,
                                    borderWidth = 0.95.dp
                                )
                            } else {
                                Modifier.clip(RoundedCornerShape(14.dp))
                            }
                        )
                        .clickable { activeTab = ImportExportTab.IMPORT }
                        .padding(vertical = 10.dp)
                        .testTag("tab_import"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = if (isImport) appearance.skyHighlight else TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Importa",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isImport) TextPrimary else TextSecondary,
                            fontWeight = if (isImport) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }

                val isExport = activeTab == ImportExportTab.EXPORT
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .liquidJelly(squishAmount = 0.08f)
                        .then(
                            if (isExport) {
                                Modifier.liquidGlassSurface(
                                    shape = RoundedCornerShape(14.dp),
                                    cornerRadius = 14.dp,
                                    tintColor = appearance.tertiaryAccent,
                                    baseAlpha = 0f,
                                    highlightAlpha = 0.62f,
                                    borderWidth = 0.95.dp
                                )
                            } else {
                                Modifier.clip(RoundedCornerShape(14.dp))
                            }
                        )
                        .clickable { activeTab = ImportExportTab.EXPORT }
                        .padding(vertical = 10.dp)
                        .testTag("tab_export"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Upload,
                            contentDescription = null,
                            tint = if (isExport) appearance.tertiaryAccent else TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Esporta",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isExport) TextPrimary else TextSecondary,
                            fontWeight = if (isExport) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            if (activeTab == ImportExportTab.IMPORT) {
                ImportTabBody(
                    existingEvents = allEvents,
                    isSaving = isSaving,
                    onConfirmImport = onConfirmImport
                )
            } else {
                ExportTabBody(
                    allEvents = allEvents,
                    today = today,
                    preselectedIds = preselectedIds,
                    onDismiss = onDismiss,
                    onExportFinished = onExportFinished
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImportTabBody(
    existingEvents: List<CalendarEvent>,
    isSaving: Boolean,
    onConfirmImport: (List<ParsedEventDraft>) -> Unit
) {
    val context = LocalContext.current
    val appearance = LocalAppAppearance.current
    val scope = rememberCoroutineScope()

    var hasCalPermission by remember {
        mutableStateOf(DeviceCalendarImporter.hasCalendarPermission(context))
    }
    var permissionDeniedNote by remember { mutableStateOf(false) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var activeSourceTitle by remember { mutableStateOf<String?>(null) }

    var deviceCalendars by remember { mutableStateOf<List<DeviceCalendarSource>>(emptyList()) }
    var selectedCalendarIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var candidates by remember { mutableStateOf<List<ImportedCalendarCandidate>>(emptyList()) }
    var selectedCandidateKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var skipDuplicates by remember { mutableStateOf(true) }

    fun applyCandidates(loaded: List<ImportedCalendarCandidate>) {
        candidates = loaded
        selectedCandidateKeys = loaded
            .filter { !skipDuplicates || !it.isAlreadyInSmartCalendar }
            .map { it.key }
            .toSet()
    }

    fun reloadEventsForCalendars(calIds: Set<Long>, cals: List<DeviceCalendarSource>) {
        if (calIds.isEmpty()) {
            candidates = emptyList()
            selectedCandidateKeys = emptySet()
            return
        }
        isLoading = true
        errorMessage = null
        scope.launch {
            val namesMap = cals.associate { it.id to it.displayName }
            val result = DeviceCalendarImporter.loadDeviceEvents(
                context = context,
                selectedCalendarIds = calIds,
                calendarNamesById = namesMap,
                existingEvents = existingEvents
            )
            isLoading = false
            result.onSuccess { loaded ->
                applyCandidates(loaded)
            }.onFailure { err ->
                errorMessage = err.localizedMessage ?: "Impossibile leggere gli eventi dal dispositivo."
            }
        }
    }

    fun loadFromDeviceCalendars() {
        isLoading = true
        errorMessage = null
        activeSourceTitle = "Calendario Samsung / Dispositivo"
        scope.launch {
            val calsResult = DeviceCalendarImporter.loadDeviceCalendars(context)
            calsResult.onSuccess { cals ->
                deviceCalendars = cals
                val defaultSelected = cals.filter { it.isSamsung }.map { it.id }.toSet()
                    .ifEmpty { cals.map { it.id }.toSet() }
                selectedCalendarIds = defaultSelected
                if (cals.isEmpty()) {
                    isLoading = false
                    candidates = emptyList()
                    selectedCandidateKeys = emptySet()
                } else {
                    reloadEventsForCalendars(defaultSelected, cals)
                }
            }.onFailure { err ->
                isLoading = false
                errorMessage = err.localizedMessage ?: "Impossibile accedere ai calendari."
            }
        }
    }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCalPermission = granted
        permissionDeniedNote = !granted
        if (granted) {
            loadFromDeviceCalendars()
        }
    }

    val icsPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            isLoading = true
            errorMessage = null
            activeSourceTitle = "File .ics"
            deviceCalendars = emptyList()
            selectedCalendarIds = emptySet()
            scope.launch {
                val res = DeviceCalendarImporter.importFromIcsUri(context, uri, existingEvents)
                isLoading = false
                res.onSuccess { loaded ->
                    applyCandidates(loaded)
                }.onFailure { err ->
                    errorMessage = err.localizedMessage ?: "File .ics non valido."
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (hasCalPermission) {
            loadFromDeviceCalendars()
        }
    }

    val visibleCandidates = remember(candidates, skipDuplicates) {
        if (skipDuplicates) candidates.filterNot { it.isAlreadyInSmartCalendar } else candidates
    }
    val duplicateCount = remember(candidates) {
        candidates.count { it.isAlreadyInSmartCalendar }
    }
    val readyToImportCount = visibleCandidates.count { it.key in selectedCandidateKeys }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassPrimaryCtaPill(
                text = "Calendario Samsung",
                accent = appearance.primaryAccent,
                leadingIcon = Icons.Rounded.CalendarMonth,
                onClick = {
                    if (DeviceCalendarImporter.hasCalendarPermission(context)) {
                        hasCalPermission = true
                        permissionDeniedNote = false
                        loadFromDeviceCalendars()
                    } else {
                        calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                    }
                },
                height = 48.dp,
                cornerRadius = 14.dp,
                modifier = Modifier
                    .weight(1.3f)
                    .testTag("import_from_device_button")
            )

            GlassSecondaryCtaPill(
                text = "File .ics",
                accent = appearance.tertiaryAccent,
                leadingIcon = Icons.Rounded.FileOpen,
                onClick = {
                    icsPickerLauncher.launch(arrayOf("text/calendar", "text/x-vcalendar", "*/*"))
                },
                height = 48.dp,
                cornerRadius = 14.dp,
                modifier = Modifier
                    .weight(1f)
                    .testTag("import_from_ics_button")
            )
        }

        if (permissionDeniedNote && !hasCalPermission) {
            val warnColor = appearance.colorFor(com.example.model.EventCategory.EXAM)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(16.dp),
                        cornerRadius = 16.dp,
                        tintColor = warnColor,
                        baseAlpha = 0f
                    )
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Permesso Calendario non attivo",
                    style = MaterialTheme.typography.titleSmall,
                    color = warnColor,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Per leggere gli eventi dal Calendario Samsung serve il permesso di lettura calendario. In alternativa puoi importare un file .ics senza permessi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        if (deviceCalendars.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(18.dp),
                        cornerRadius = 18.dp,
                        tintColor = appearance.primaryAccent,
                        baseAlpha = 0f
                    )
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Calendari trovati sul dispositivo (${deviceCalendars.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    deviceCalendars.forEach { cal ->
                        val isSelected = cal.id in selectedCalendarIds
                        val chipLabel = if (cal.isSamsung) {
                            "${cal.displayName} (Samsung)"
                        } else if (cal.accountName.isNotBlank() && !cal.accountName.equals(cal.displayName, ignoreCase = true)) {
                            "${cal.displayName} · ${cal.accountName.substringBefore('@')}"
                        } else {
                            cal.displayName
                        }
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                val updated = if (isSelected) {
                                    selectedCalendarIds - cal.id
                                } else {
                                    selectedCalendarIds + cal.id
                                }
                                selectedCalendarIds = updated
                                reloadEventsForCalendars(updated, deviceCalendars)
                            },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(cal.colorInt))
                                )
                            },
                            label = { Text(chipLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            colors = transparentGlassFilterChipColors(appearance.primaryAccent),
                            border = transparentGlassFilterChipBorder(isSelected, appearance.primaryAccent),
                            modifier = Modifier
                                .liquidJelly(squishAmount = 0.075f)
                                .testTag("device_cal_chip_${cal.id}")
                        )
                    }
                }
            }
        }

        errorMessage?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.bodyMedium,
                color = GlassError,
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(14.dp),
                        cornerRadius = 14.dp,
                        tintColor = GlassError,
                        baseAlpha = 0f
                    )
                    .padding(12.dp)
            )
        }

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassPulseBarIndicator(tint = appearance.primaryAccent)
            }
        } else if (activeSourceTitle != null) {
            if (candidates.isEmpty() && errorMessage == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            cornerRadius = 18.dp,
                            tintColor = appearance.tertiaryAccent,
                            baseAlpha = 0f
                        )
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Nessun evento trovato",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Prova a selezionare un altro calendario sul dispositivo o scegli un file .ics.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            } else if (candidates.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = skipDuplicates,
                        onClick = {
                            val next = !skipDuplicates
                            skipDuplicates = next
                            if (next) {
                                val nonDupKeys = candidates.filterNot { it.isAlreadyInSmartCalendar }.map { it.key }.toSet()
                                selectedCandidateKeys = selectedCandidateKeys.intersect(nonDupKeys)
                            }
                        },
                        label = {
                            Text(
                                if (duplicateCount > 0) {
                                    "Salta già presenti ($duplicateCount)"
                                } else {
                                    "Salta già presenti"
                                }
                            )
                        },
                        colors = transparentGlassFilterChipColors(appearance.tertiaryAccent),
                        border = transparentGlassFilterChipBorder(skipDuplicates, appearance.tertiaryAccent),
                        modifier = Modifier
                            .liquidJelly(squishAmount = 0.075f)
                            .testTag("import_skip_duplicates_chip")
                    )

                    val allVisibleSelected = visibleCandidates.isNotEmpty() &&
                        visibleCandidates.all { it.key in selectedCandidateKeys }
                    IconButton(
                        onClick = {
                            val visibleKeys = visibleCandidates.map { it.key }.toSet()
                            selectedCandidateKeys = if (allVisibleSelected) {
                                selectedCandidateKeys - visibleKeys
                            } else {
                                selectedCandidateKeys + visibleKeys
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .liquidJelly(squishAmount = 0.09f)
                            .testTag("import_select_all_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SelectAll,
                            contentDescription = if (allVisibleSelected) "Deseleziona tutti" else "Seleziona tutti",
                            tint = if (allVisibleSelected) appearance.tertiaryAccent else TextPrimary
                        )
                    }
                }

                if (visibleCandidates.isEmpty()) {
                    Text(
                        text = "Tutti i ${candidates.size} eventi trovati sono già presenti in SmartCalendar.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = appearance.tertiaryAccent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(16.dp),
                                cornerRadius = 16.dp,
                                tintColor = appearance.tertiaryAccent,
                                baseAlpha = 0f
                            )
                            .padding(14.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(visibleCandidates, key = { it.key }) { item ->
                            val isChecked = item.key in selectedCandidateKeys
                            val catColor = item.draft.category.luminousColor()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidJelly(squishAmount = 0.055f)
                                    .liquidGlassSurface(
                                        shape = RoundedCornerShape(14.dp),
                                        cornerRadius = 14.dp,
                                        tintColor = if (isChecked) catColor else GlassWhite,
                                        baseAlpha = 0f,
                                        borderWidth = if (isChecked) 1.2.dp else 0.75.dp
                                    )
                                    .clickable {
                                        selectedCandidateKeys = if (isChecked) {
                                            selectedCandidateKeys - item.key
                                        } else {
                                            selectedCandidateKeys + item.key
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (isChecked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = if (isChecked) "Selezionato" else "Non selezionato",
                                    tint = if (isChecked) appearance.tertiaryAccent else TextMuted,
                                    modifier = Modifier.size(20.dp)
                                )

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.draft.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val timeInfo = when {
                                        item.draft.isMultiDay ->
                                            "${item.draft.startDate.formatItalianShort()}–${item.draft.endDate.formatItalianShort()}"
                                        item.draft.allDay ->
                                            "${item.draft.startDate.formatItalianShort()} · Tutto il giorno"
                                        item.draft.startTime != null && item.draft.endTime != null ->
                                            "${item.draft.startDate.formatItalianShort()} · ${item.draft.startTime.formatHHmm()}–${item.draft.endTime.formatHHmm()}"
                                        item.draft.startTime != null ->
                                            "${item.draft.startDate.formatItalianShort()} · Ore ${item.draft.startTime.formatHHmm()}"
                                        else -> item.draft.startDate.formatItalianShort()
                                    }
                                    Text(
                                        text = "$timeInfo · ${item.sourceLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = item.draft.category.labelItalian,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = catColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (item.isAlreadyInSmartCalendar) {
                                        Text(
                                            text = "Già presente",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = appearance.skyHighlight
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                GlassPrimaryCtaPill(
                    text = if (readyToImportCount == 1) {
                        "Importa 1 evento"
                    } else {
                        "Importa $readyToImportCount eventi"
                    },
                    accent = appearance.primaryAccent,
                    leadingIcon = Icons.Rounded.Download,
                    isLoading = isSaving,
                    enabled = readyToImportCount > 0 && !isSaving,
                    onClick = {
                        val chosenDrafts = visibleCandidates
                            .filter { it.key in selectedCandidateKeys }
                            .map { it.draft }
                        if (chosenDrafts.isNotEmpty()) {
                            onConfirmImport(chosenDrafts)
                        }
                    },
                    height = 52.dp,
                    cornerRadius = 18.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("confirm_import_button")
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExportTabBody(
    allEvents: List<CalendarEvent>,
    today: AppDate,
    preselectedIds: Set<String>?,
    onDismiss: () -> Unit,
    onExportFinished: (String) -> Unit
) {
    val context = LocalContext.current
    val appearance = LocalAppAppearance.current
    val scope = rememberCoroutineScope()

    var exportScope by remember(preselectedIds) {
        mutableStateOf(if (preselectedIds != null) UnifiedExportScope.ALL else UnifiedExportScope.UPCOMING)
    }

    val sortedEvents = remember(allEvents, exportScope, today) {
        val filtered = when (exportScope) {
            UnifiedExportScope.UPCOMING -> allEvents.filter { !it.completed && it.endAppDate >= today }
            UnifiedExportScope.ALL -> allEvents
        }
        filtered.sortedWith(
            compareBy<CalendarEvent> { it.startDate }
                .thenByDescending { it.allDay }
                .thenBy { it.startTime ?: "00:00" }
                .thenBy { it.title }
        )
    }

    var selectedEventIds by remember(preselectedIds, allEvents) {
        mutableStateOf(
            if (preselectedIds != null) {
                preselectedIds.intersect(allEvents.map { it.id }.toSet())
            } else {
                allEvents
                    .filter { !it.completed && it.endAppDate >= today }
                    .mapNotNull { it.id.takeIf(String::isNotBlank) }
                    .toSet()
            }
        )
    }

    var hasWritePermission by remember {
        mutableStateOf(DeviceCalendarExporter.hasWriteCalendarPermission(context))
    }
    var permissionDeniedNote by remember { mutableStateOf(false) }

    var writableCalendars by remember { mutableStateOf<List<DeviceCalendarSource>>(emptyList()) }
    var targetCalendarId by remember { mutableStateOf<Long?>(null) }
    var skipDuplicates by remember { mutableStateOf(true) }
    var isLoadingCalendars by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun loadTargetCalendars() {
        isLoadingCalendars = true
        errorMessage = null
        scope.launch {
            val res = DeviceCalendarExporter.loadWritableCalendars(context)
            isLoadingCalendars = false
            res.onSuccess { cals ->
                writableCalendars = cals
                if (targetCalendarId == null || cals.none { it.id == targetCalendarId }) {
                    targetCalendarId = cals.firstOrNull { it.isSamsung }?.id ?: cals.firstOrNull()?.id
                }
            }.onFailure { err ->
                errorMessage = err.localizedMessage ?: "Impossibile leggere i calendari scrivibili."
            }
        }
    }

    val calendarWriteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.WRITE_CALENDAR] == true &&
            grants[Manifest.permission.READ_CALENDAR] == true
        hasWritePermission = granted
        permissionDeniedNote = !granted
        if (granted) {
            loadTargetCalendars()
        }
    }

    val saveIcsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/calendar")
    ) { uri ->
        if (uri != null) {
            val chosen = sortedEvents.filter { it.id in selectedEventIds }
            if (chosen.isNotEmpty()) {
                isExporting = true
                errorMessage = null
                scope.launch {
                    val res = DeviceCalendarExporter.saveIcsToUri(context, uri, chosen)
                    isExporting = false
                    res.onSuccess { count ->
                        onExportFinished("File .ics salvato ($count eventi)")
                    }.onFailure { err ->
                        errorMessage = err.localizedMessage ?: "Errore salvataggio file .ics"
                    }
                }
            }
        }
    }

    LaunchedEffect(hasWritePermission) {
        if (hasWritePermission && writableCalendars.isEmpty()) {
            loadTargetCalendars()
        }
    }

    val selectedEvents = remember(sortedEvents, selectedEventIds) {
        sortedEvents.filter { it.id in selectedEventIds }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = exportScope == UnifiedExportScope.UPCOMING,
                    onClick = {
                        exportScope = UnifiedExportScope.UPCOMING
                        if (preselectedIds == null) {
                            selectedEventIds = allEvents
                                .filter { !it.completed && it.endAppDate >= today }
                                .mapNotNull { it.id.takeIf(String::isNotBlank) }
                                .toSet()
                        }
                    },
                    label = { Text("Prossimi") },
                    colors = transparentGlassFilterChipColors(appearance.primaryAccent),
                    border = transparentGlassFilterChipBorder(exportScope == UnifiedExportScope.UPCOMING, appearance.primaryAccent),
                    modifier = Modifier
                        .liquidJelly(squishAmount = 0.075f)
                        .testTag("export_scope_upcoming")
                )
                FilterChip(
                    selected = exportScope == UnifiedExportScope.ALL,
                    onClick = {
                        exportScope = UnifiedExportScope.ALL
                        if (preselectedIds == null) {
                            selectedEventIds = allEvents
                                .mapNotNull { it.id.takeIf(String::isNotBlank) }
                                .toSet()
                        }
                    },
                    label = { Text("Tutti (${allEvents.size})") },
                    colors = transparentGlassFilterChipColors(appearance.primaryAccent),
                    border = transparentGlassFilterChipBorder(exportScope == UnifiedExportScope.ALL, appearance.primaryAccent),
                    modifier = Modifier
                        .liquidJelly(squishAmount = 0.075f)
                        .testTag("export_scope_all")
                )
            }

            val allVisibleSelected = sortedEvents.isNotEmpty() &&
                sortedEvents.all { it.id in selectedEventIds }
            IconButton(
                onClick = {
                    val scopeIds = sortedEvents.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                    selectedEventIds = if (allVisibleSelected) {
                        selectedEventIds - scopeIds
                    } else {
                        selectedEventIds + scopeIds
                    }
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .liquidJelly(squishAmount = 0.09f)
                    .testTag("export_select_all_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SelectAll,
                    contentDescription = if (allVisibleSelected) "Deseleziona tutti" else "Seleziona tutti",
                    tint = if (allVisibleSelected) appearance.tertiaryAccent else TextPrimary
                )
            }
        }

        if (sortedEvents.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(18.dp),
                        cornerRadius = 18.dp,
                        tintColor = appearance.tertiaryAccent,
                        baseAlpha = 0f
                    )
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Nessun evento da esportare",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Prova a selezionare «Tutti» oppure aggiungi un nuovo evento in calendario.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 210.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(sortedEvents, key = { it.id }) { ev ->
                    val isChecked = ev.id in selectedEventIds
                    val catColor = ev.categoryEnum.luminousColor()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidJelly(squishAmount = 0.055f)
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(14.dp),
                                cornerRadius = 14.dp,
                                tintColor = if (isChecked) catColor else GlassWhite,
                                baseAlpha = 0f,
                                borderWidth = if (isChecked) 1.2.dp else 0.75.dp
                            )
                            .clickable {
                                selectedEventIds = if (isChecked) {
                                    selectedEventIds - ev.id
                                } else {
                                    selectedEventIds + ev.id
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (isChecked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = if (isChecked) "Selezionato" else "Non selezionato",
                            tint = if (isChecked) appearance.tertiaryAccent else TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ev.title,
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val dateTimeLabel = when {
                                ev.isMultiDay ->
                                    "${ev.startAppDate.formatItalianShort()}–${ev.endAppDate.formatItalianShort()}"
                                ev.allDay ->
                                    "${ev.startAppDate.formatItalianShort()} · Tutto il giorno"
                                ev.startTime != null && ev.endTime != null ->
                                    "${ev.startAppDate.formatItalianShort()} · ${ev.startTime}–${ev.endTime}"
                                ev.startTime != null ->
                                    "${ev.startAppDate.formatItalianShort()} · Ore ${ev.startTime}"
                                else -> ev.startAppDate.formatItalianShort()
                            }
                            Text(
                                text = dateTimeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = ev.categoryEnum.labelItalian,
                            style = MaterialTheme.typography.labelSmall,
                            color = catColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = appearance.tertiaryAccent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Esportazione diretta su Samsung Calendar",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            }

            if (!hasWritePermission) {
                GlassPrimaryCtaPill(
                    text = "Scegli Calendario Samsung",
                    accent = appearance.primaryAccent,
                    leadingIcon = Icons.Rounded.Upload,
                    enabled = selectedEvents.isNotEmpty(),
                    onClick = {
                        calendarWriteLauncher.launch(
                            arrayOf(
                                Manifest.permission.READ_CALENDAR,
                                Manifest.permission.WRITE_CALENDAR
                            )
                        )
                    },
                    height = 48.dp,
                    cornerRadius = 14.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_to_samsung_button")
                )

                if (permissionDeniedNote) {
                    Text(
                        text = "Permesso scrittura calendario non concesso. Puoi comunque usare «Apri (.ics)» o «Salva .ics» qui sotto senza permessi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = appearance.colorFor(com.example.model.EventCategory.EXAM)
                    )
                }
            } else if (isLoadingCalendars) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    GlassPulseBarIndicator(tint = appearance.primaryAccent)
                }
            } else if (writableCalendars.isEmpty()) {
                Text(
                    text = "Nessun calendario locale o Samsung modificabile trovato sul dispositivo. Usa l'esportazione .ics qui sotto.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            } else {
                Text(
                    text = "Calendario di destinazione",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    writableCalendars.forEach { cal ->
                        val isSelected = cal.id == targetCalendarId
                        val chipLabel = if (cal.isSamsung) {
                            "${cal.displayName} (Samsung)"
                        } else if (cal.accountName.isNotBlank() && !cal.accountName.equals(cal.displayName, ignoreCase = true)) {
                            "${cal.displayName} · ${cal.accountName.substringBefore('@')}"
                        } else {
                            cal.displayName
                        }
                        FilterChip(
                            selected = isSelected,
                            onClick = { targetCalendarId = cal.id },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(cal.colorInt))
                                )
                            },
                            label = { Text(chipLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            colors = transparentGlassFilterChipColors(appearance.primaryAccent),
                            border = transparentGlassFilterChipBorder(isSelected, appearance.primaryAccent),
                            modifier = Modifier
                                .liquidJelly(squishAmount = 0.075f)
                                .testTag("export_target_cal_${cal.id}")
                        )
                    }
                }

                FilterChip(
                    selected = skipDuplicates,
                    onClick = { skipDuplicates = !skipDuplicates },
                    label = { Text("Salta già presenti su calendario") },
                    colors = transparentGlassFilterChipColors(appearance.tertiaryAccent),
                    border = transparentGlassFilterChipBorder(skipDuplicates, appearance.tertiaryAccent),
                    modifier = Modifier
                        .liquidJelly(squishAmount = 0.075f)
                        .testTag("export_skip_duplicates_chip")
                )

                GlassPrimaryCtaPill(
                    text = if (selectedEvents.size == 1) {
                        "Esporta 1 evento su calendario"
                    } else {
                        "Esporta ${selectedEvents.size} eventi su calendario"
                    },
                    accent = appearance.primaryAccent,
                    leadingIcon = Icons.Rounded.EventAvailable,
                    isLoading = isExporting,
                    enabled = targetCalendarId != null && selectedEvents.isNotEmpty() && !isExporting,
                    onClick = {
                        val calId = targetCalendarId ?: return@GlassPrimaryCtaPill
                        if (selectedEvents.isEmpty()) return@GlassPrimaryCtaPill
                        isExporting = true
                        errorMessage = null
                        scope.launch {
                            val res = DeviceCalendarExporter.exportEventsToDeviceCalendar(
                                context = context,
                                calendarId = calId,
                                events = selectedEvents,
                                skipDuplicates = skipDuplicates
                            )
                            isExporting = false
                            res.onSuccess { result ->
                                val msg = when {
                                    result.exportedCount == 0 && result.skippedDuplicates > 0 ->
                                        "Tutti i ${result.skippedDuplicates} eventi erano già presenti su Samsung Calendar"
                                    result.skippedDuplicates > 0 ->
                                        "Esportati ${result.exportedCount} eventi (${result.skippedDuplicates} già presenti)"
                                    result.exportedCount == 1 ->
                                        "Esportato 1 evento su calendario!"
                                    else ->
                                        "Esportati ${result.exportedCount} eventi su calendario!"
                                }
                                onExportFinished(msg)
                            }.onFailure { err ->
                                errorMessage = err.localizedMessage ?: "Errore durante l'esportazione."
                            }
                        }
                    },
                    height = 50.dp,
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("confirm_device_export_button")
                )
            }
        }

        errorMessage?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.bodyMedium,
                color = GlassError,
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(14.dp),
                        cornerRadius = 14.dp,
                        tintColor = GlassError,
                        baseAlpha = 0f
                    )
                    .padding(12.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassSecondaryCtaPill(
                text = "Apri (.ics)",
                accent = appearance.tertiaryAccent,
                leadingIcon = Icons.Rounded.FileOpen,
                enabled = selectedEvents.isNotEmpty() && !isExporting,
                onClick = {
                    if (selectedEvents.isEmpty()) return@GlassSecondaryCtaPill
                    DeviceCalendarExporter.openIcsInCalendarApp(context, selectedEvents)
                        .onSuccess { onDismiss() }
                        .onFailure { err ->
                            errorMessage = err.localizedMessage ?: "Impossibile aprire il file .ics."
                        }
                },
                height = 48.dp,
                cornerRadius = 14.dp,
                modifier = Modifier
                    .weight(1.15f)
                    .testTag("export_open_ics_button")
            )

            GlassSecondaryCtaPill(
                text = "Salva .ics",
                accent = appearance.primaryAccent,
                leadingIcon = Icons.Rounded.SaveAlt,
                enabled = selectedEvents.isNotEmpty() && !isExporting,
                onClick = {
                    if (selectedEvents.isEmpty()) return@GlassSecondaryCtaPill
                    saveIcsLauncher.launch("smartcalendar_eventi.ics")
                },
                height = 48.dp,
                cornerRadius = 14.dp,
                modifier = Modifier
                    .weight(1f)
                    .testTag("export_save_ics_button")
            )
        }
    }
}
