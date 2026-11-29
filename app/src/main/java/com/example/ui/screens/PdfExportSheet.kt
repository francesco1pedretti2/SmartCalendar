package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.ui.unit.dp
import com.example.data.StudyFocusSession
import com.example.domain.PdfReportGenerator
import com.example.domain.PdfReportType
import com.example.model.AppDate
import com.example.model.CalendarEvent
import com.example.model.SchoolScheduleSettings
import com.example.ui.components.GlassPrimaryCtaPill
import com.example.ui.components.GlassSecondaryCtaPill
import com.example.ui.components.LiquidGlassOverlayBox
import com.example.ui.components.LocalLiquidGlassState
import com.example.ui.components.liquidGlassSurface
import com.example.ui.components.liquidJelly
import com.example.ui.theme.GlassError
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfExportSheet(
    events: List<CalendarEvent>,
    schedule: SchoolScheduleSettings,
    focusSessions: List<StudyFocusSession>,
    today: AppDate,
    onDismiss: () -> Unit,
    onFinished: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appearance = LocalAppAppearance.current
    val reduceMotion = LocalLiquidGlassState.current.reduceMotion
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedType by remember { mutableStateOf(PdfReportType.GRADES_REPORT) }
    var isGenerating by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            isGenerating = true
            errorMessage = null
            scope.launch {
                val res = PdfReportGenerator.writeReportToUri(
                    context = context,
                    uri = uri,
                    type = selectedType,
                    events = events,
                    schedule = schedule,
                    focusSessions = focusSessions,
                    today = today
                )
                isGenerating = false
                res.onSuccess {
                    onDismiss()
                    onFinished("Report PDF «${selectedType.titleItalian}» salvato!")
                }.onFailure { err ->
                    errorMessage = err.localizedMessage ?: "Impossibile salvare il PDF."
                }
            }
        }
    }

    val previewStats = remember(selectedType, events, schedule, focusSessions, today) {
        when (selectedType) {
            PdfReportType.GRADES_REPORT -> {
                val graded = events.count { it.grade != null }
                "$graded voti registrati · ${focusSessions.sumOf { it.durationMinutes }} min Focus"
            }
            PdfReportType.TIMETABLE_REPORT -> {
                val lessons = schedule.parsedLessons().size
                "$lessons lezioni configurate · Zaino scolastico"
            }
            PdfReportType.EVENTS_REPORT -> {
                val upcoming = events.count { !it.completed && it.endAppDate >= today }
                "$upcoming eventi e compiti in programma"
            }
        }
    }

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
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = null,
                                tint = appearance.tertiaryAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Esporta Report PDF",
                                style = MaterialTheme.typography.headlineSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Genera documenti A4 pronti da condividere o stampare",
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
                            contentDescription = "Chiudi esportazione PDF",
                            tint = TextMuted
                        )
                    }
                }

                PdfReportType.entries.forEach { reportType ->
                    val isSel = selectedType == reportType
                    val icon = when (reportType) {
                        PdfReportType.GRADES_REPORT -> Icons.Rounded.Grade
                        PdfReportType.TIMETABLE_REPORT -> Icons.Rounded.Schedule
                        PdfReportType.EVENTS_REPORT -> Icons.Rounded.CalendarMonth
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.055f)
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(18.dp),
                                cornerRadius = 18.dp,
                                tintColor = if (isSel) appearance.tertiaryAccent else GlassWhite,
                                baseAlpha = if (isSel) 0.08f else 0f,
                                borderWidth = if (isSel) 1.3.dp else 0.85.dp
                            )
                            .clickable { selectedType = reportType }
                            .padding(14.dp)
                            .testTag("pdf_type_${reportType.name}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isSel) appearance.tertiaryAccent else TextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = reportType.titleItalian,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = reportType.subtitleItalian,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Icon(
                            imageVector = if (isSel) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = if (isSel) "Selezionato" else "Non selezionato",
                            tint = if (isSel) appearance.tertiaryAccent else TextMuted
                        )
                    }
                }

                Text(
                    text = "Contenuto incluso: $previewStats",
                    style = MaterialTheme.typography.labelMedium,
                    color = appearance.skyHighlight,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                errorMessage?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = GlassError
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassPrimaryCtaPill(
                        text = "Condividi PDF",
                        accent = appearance.primaryAccent,
                        leadingIcon = Icons.Rounded.Share,
                        enabled = !isGenerating,
                        isLoading = isGenerating,
                        onClick = {
                            isGenerating = true
                            errorMessage = null
                            scope.launch {
                                val res = PdfReportGenerator.generateReportFile(
                                    context = context,
                                    type = selectedType,
                                    events = events,
                                    schedule = schedule,
                                    focusSessions = focusSessions,
                                    today = today
                                )
                                isGenerating = false
                                res.onSuccess { file ->
                                    PdfReportGenerator.sharePdfFile(context, file, selectedType.titleItalian)
                                        .onSuccess {
                                            onDismiss()
                                            onFinished("Report PDF pronto per la condivisione")
                                        }
                                        .onFailure { err ->
                                            errorMessage = err.localizedMessage ?: "Nessuna app trovata per aprire o condividere PDF."
                                        }
                                }.onFailure { err ->
                                    errorMessage = err.localizedMessage ?: "Errore generazione PDF."
                                }
                            }
                        },
                        height = 50.dp,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("share_pdf_button")
                    )

                    GlassSecondaryCtaPill(
                        text = "Salva PDF",
                        accent = appearance.tertiaryAccent,
                        leadingIcon = Icons.Rounded.SaveAlt,
                        enabled = !isGenerating,
                        onClick = {
                            savePdfLauncher.launch(selectedType.suggestedFileName)
                        },
                        height = 50.dp,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_pdf_button")
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}
