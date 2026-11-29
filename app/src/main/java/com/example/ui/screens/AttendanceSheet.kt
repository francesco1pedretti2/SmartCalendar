package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceRecord
import com.example.data.AttendanceType
import com.example.data.StudyToolsStore
import com.example.model.AppDate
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
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AttendanceSheet(
    records: List<AttendanceRecord>,
    annualSchoolHours: Int,
    today: AppDate,
    onDismiss: () -> Unit,
    onAddRecord: (AttendanceRecord) -> Unit,
    onToggleJustified: (String) -> Unit,
    onDeleteRecord: (String) -> Unit,
    onSetAnnualHours: (Int) -> Unit,
    onOpenRegisterPhotoScanner: () -> Unit
) {
    val appearance = LocalAppAppearance.current
    val reduceMotion = LocalLiquidGlassState.current.reduceMotion
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val summary = remember(records, annualSchoolHours) {
        StudyToolsStore.computeAttendanceSummary(records, annualSchoolHours)
    }

    val statusAccent = when {
        summary.isCritical -> GlassError
        summary.isWarning -> Color(0xFFFFAA00)
        else -> appearance.tertiaryAccent
    }

    var showAddDialog by remember { mutableStateOf(false) }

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
            accent = statusAccent,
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
                                    tintColor = statusAccent,
                                    baseAlpha = 0f
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (summary.isCritical || summary.isWarning) {
                                    Icons.Rounded.WarningAmber
                                } else {
                                    Icons.Rounded.EventBusy
                                },
                                contentDescription = null,
                                tint = statusAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Assenze, Ritardi e Soglia 25%",
                                style = MaterialTheme.typography.headlineSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Controllo presenze e giustificazioni pendenti",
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
                            contentDescription = "Chiudi registro assenze",
                            tint = TextMuted
                        )
                    }
                }

                // 25% Ministerial Ceiling Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(22.dp),
                            cornerRadius = 22.dp,
                            tintColor = statusAccent,
                            baseAlpha = 0.10f,
                            highlightAlpha = 0.56f,
                            borderWidth = 1.1.dp
                        )
                        .padding(14.dp)
                        .testTag("attendance_threshold_card"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = String.format(
                                    Locale.ITALIAN,
                                    "%.1f%% assenze annue",
                                    summary.missedAnnualPercent
                                ),
                                style = MaterialTheme.typography.titleLarge,
                                color = statusAccent,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = String.format(
                                    Locale.ITALIAN,
                                    "%.1f ore su %.0f ore max (25%% di %dh)",
                                    summary.totalHoursMissed,
                                    summary.maxAllowedHours,
                                    summary.annualSchoolHours
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        if (summary.pendingJustificationsCount > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .liquidGlassSurface(
                                        shape = RoundedCornerShape(10.dp),
                                        cornerRadius = 10.dp,
                                        tintColor = Color(0xFFFFAA00),
                                        baseAlpha = 0.22f
                                    )
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "${summary.pendingJustificationsCount} da giustif.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFFFAA00),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    LinearProgressIndicator(
                        progress = { (summary.usedBudgetPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                        color = statusAccent,
                        trackColor = GlassWhite.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(6.dp))
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${summary.absencesCount} assenze · ${summary.lateEntriesCount} ritardi · ${summary.earlyExitsCount} uscite",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Text(
                            text = String.format(
                                Locale.ITALIAN,
                                "Margine: %.1f h",
                                summary.remainingSafeHours
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = statusAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (summary.isCritical || summary.isWarning) {
                        Text(
                            text = if (summary.isCritical) {
                                "Attenzione: ti stai avvicinando molto al limite ministeriale del 25%!"
                            } else {
                                "Sei sopra il 18% di ore perse: tieni d'occhio ritardi e assenze."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = statusAccent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Annual school hours config
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            cornerRadius = 18.dp,
                            tintColor = appearance.primaryAccent,
                            baseAlpha = 0f
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Monte ore annuo istituto",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onSetAnnualHours((annualSchoolHours - 33).coerceAtLeast(500)) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("attendance_hours_minus")
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Diminuisci monte ore", tint = TextPrimary)
                            }
                            Text(
                                text = "${annualSchoolHours}h",
                                style = MaterialTheme.typography.titleSmall,
                                color = appearance.skyHighlight,
                                fontWeight = FontWeight.ExtraBold
                            )
                            IconButton(
                                onClick = { onSetAnnualHours((annualSchoolHours + 33).coerceAtMost(1400)) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("attendance_hours_plus")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Aumenta monte ore", tint = appearance.primaryAccent)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(891, 990, 1056, 1122).forEach { preset ->
                            val selected = annualSchoolHours == preset
                            FilterChip(
                                selected = selected,
                                onClick = { onSetAnnualHours(preset) },
                                label = { Text("${preset}h") },
                                colors = transparentGlassFilterChipColors(appearance.primaryAccent),
                                border = transparentGlassFilterChipBorder(selected, appearance.primaryAccent)
                            )
                        }
                    }
                }

                // Actions row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassPrimaryCtaPill(
                        text = "+ Segna voce",
                        accent = appearance.primaryAccent,
                        leadingIcon = Icons.Rounded.Add,
                        onClick = { showAddDialog = true },
                        height = 48.dp,
                        cornerRadius = 15.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("attendance_add_button")
                    )
                    GlassSecondaryCtaPill(
                        text = "Foto Registro AI",
                        accent = appearance.tertiaryAccent,
                        leadingIcon = Icons.Rounded.AutoAwesome,
                        onClick = {
                            onDismiss()
                            onOpenRegisterPhotoScanner()
                        },
                        height = 48.dp,
                        cornerRadius = 15.dp,
                        modifier = Modifier
                            .weight(1.1f)
                            .testTag("attendance_ai_scan_button")
                    )
                }

                // Recorded items list
                if (records.isEmpty()) {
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
                            text = "Nessuna assenza, ritardo o uscita anticipata registrata. Tutto al 100%!",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                } else {
                    Text(
                        text = "Storico presenze (${records.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    records.sortedByDescending { it.dateIso }.forEach { rec ->
                        val typeAccent = when (rec.type) {
                            AttendanceType.ABSENCE -> GlassError
                            AttendanceType.LATE_ENTRY -> Color(0xFFFFAA00)
                            AttendanceType.EARLY_EXIT -> appearance.secondaryAccent
                        }
                        val parsedDate = AppDate.parseIso(rec.dateIso)
                        val durationText = if (rec.minutesMissed >= 60 && rec.minutesMissed % 60 == 0) {
                            "${rec.minutesMissed / 60}h"
                        } else if (rec.minutesMissed >= 60) {
                            "${rec.minutesMissed / 60}h ${rec.minutesMissed % 60}m"
                        } else {
                            "${rec.minutesMissed}m"
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(16.dp),
                                    cornerRadius = 16.dp,
                                    tintColor = if (rec.justified) appearance.tertiaryAccent else typeAccent,
                                    baseAlpha = 0f,
                                    borderWidth = 0.95.dp
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (rec.justified) Icons.Rounded.CheckCircle else Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = if (rec.justified) appearance.tertiaryAccent else typeAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${rec.type.labelItalian} · ${parsedDate?.formatItalianShort() ?: rec.dateIso} ($durationText)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val detail = listOfNotNull(
                                    rec.subject?.takeIf { it.isNotBlank() },
                                    rec.note.takeIf { it.isNotBlank() }
                                ).joinToString(" · ")
                                if (detail.isNotBlank()) {
                                    Text(
                                        text = detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            FilterChip(
                                selected = rec.justified,
                                onClick = { onToggleJustified(rec.id) },
                                label = {
                                    Text(
                                        text = if (rec.justified) "Giustif." else "Da giust.",
                                        maxLines = 1
                                    )
                                },
                                colors = transparentGlassFilterChipColors(
                                    if (rec.justified) appearance.tertiaryAccent else Color(0xFFFFAA00)
                                ),
                                border = transparentGlassFilterChipBorder(
                                    rec.justified,
                                    if (rec.justified) appearance.tertiaryAccent else Color(0xFFFFAA00)
                                ),
                                modifier = Modifier.testTag("toggle_justified_${rec.id}")
                            )
                            IconButton(
                                onClick = { onDeleteRecord(rec.id) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("delete_attendance_${rec.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Elimina voce presenza",
                                    tint = GlassError
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }

    if (showAddDialog) {
        AddAttendanceDialog(
            today = today,
            onDismiss = { showAddDialog = false },
            onConfirm = { record ->
                onAddRecord(record)
                showAddDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddAttendanceDialog(
    today: AppDate,
    onDismiss: () -> Unit,
    onConfirm: (AttendanceRecord) -> Unit
) {
    val appearance = LocalAppAppearance.current
    var selectedType by remember { mutableStateOf(AttendanceType.ABSENCE) }
    var dateOffsetDays by remember { mutableIntStateOf(0) }
    var minutesMissed by remember { mutableIntStateOf(AttendanceType.ABSENCE.defaultMinutesMissed) }
    var justified by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = appearance.backgroundElevated.copy(alpha = 0.96f),
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = { Text("Segna presenza / assenza", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Tipo",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AttendanceType.entries.forEach { t ->
                        val active = selectedType == t
                        FilterChip(
                            selected = active,
                            onClick = {
                                selectedType = t
                                minutesMissed = t.defaultMinutesMissed
                            },
                            label = { Text(t.labelItalian) },
                            colors = transparentGlassFilterChipColors(appearance.primaryAccent),
                            border = transparentGlassFilterChipBorder(active, appearance.primaryAccent)
                        )
                    }
                }

                Text(
                    text = "Giorno (${today.plusDays(dateOffsetDays).formatItalianShort()})",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0 to "Oggi", -1 to "Ieri", -2 to "2 gg fa", -3 to "3 gg fa").forEach { (off, label) ->
                        val active = dateOffsetDays == off
                        FilterChip(
                            selected = active,
                            onClick = { dateOffsetDays = off },
                            label = { Text(label) },
                            colors = transparentGlassFilterChipColors(appearance.tertiaryAccent),
                            border = transparentGlassFilterChipBorder(active, appearance.tertiaryAccent)
                        )
                    }
                }

                Text(
                    text = "Durata persa",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(15 to "15m", 30 to "30m", 60 to "1h", 120 to "2h", 300 to "5h", 360 to "6h")
                        .forEach { (mins, label) ->
                            val active = minutesMissed == mins
                            FilterChip(
                                selected = active,
                                onClick = { minutesMissed = mins },
                                label = { Text(label) },
                                colors = transparentGlassFilterChipColors(appearance.secondaryAccent),
                                border = transparentGlassFilterChipBorder(active, appearance.secondaryAccent)
                            )
                        }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Già giustificata sul registro",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                    Switch(
                        checked = justified,
                        onCheckedChange = { justified = it }
                    )
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(160) },
                    label = { Text("Nota / Motivo (opzionale)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = appearance.primaryAccent,
                        unfocusedBorderColor = GlassWhite.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val chosenDate = today.plusDays(dateOffsetDays)
                    onConfirm(
                        AttendanceRecord(
                            id = "att_${UUID.randomUUID().toString().take(8)}",
                            type = selectedType,
                            dateIso = chosenDate.toIsoString(),
                            minutesMissed = minutesMissed,
                            justified = justified,
                            note = note.trim()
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
