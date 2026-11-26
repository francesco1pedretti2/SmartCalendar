package com.example.ui.screens

import android.app.DatePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppDate
import com.example.model.EventCategory
import com.example.model.SchoolScheduleSettings
import com.example.ui.components.GlassPrimaryCtaPill
import com.example.ui.components.GlassSecondaryCtaPill
import com.example.ui.components.LiquidGlassOverlayBox
import com.example.ui.components.liquidGlassSurface
import com.example.ui.components.liquidJelly
import com.example.ui.components.luminousColor
import com.example.ui.components.transparentGlassFilterChipBorder
import com.example.ui.components.transparentGlassFilterChipColors
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AfterSchoolCheckInSheet(
    todaySchoolEnd: String?,
    schedule: SchoolScheduleSettings,
    onDismiss: () -> Unit,
    onNothingToday: () -> Unit,
    onSubmitQuickEvent: (text: String, category: EventCategory, date: AppDate) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val today = remember { AppDate.today() }
    val appearance = LocalAppAppearance.current

    var selectedCategory by remember { mutableStateOf(EventCategory.EXAM) }
    var targetDate by remember { mutableStateOf(today.plusDays(1)) }
    var inputText by remember { mutableStateOf("") }
    var addedCount by remember { mutableStateOf(0) }

    val accent = selectedCategory.luminousColor()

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
            accent = accent,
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        cornerRadius = 20.dp,
                        tintColor = appearance.tertiaryAccent,
                        baseAlpha = 0f,
                        highlightAlpha = 0.52f,
                        borderWidth = 0.9.dp
                    )
                    .padding(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.School,
                    contentDescription = "Check-in post scuola",
                    tint = appearance.tertiaryAccent,
                    modifier = Modifier.size(28.dp)
                )
                Column {
                    Text(
                        text = if (todaySchoolEnd != null) {
                            "Fine lezioni ($todaySchoolEnd)"
                        } else {
                            "Check-in post-scuola"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "Oggi sono state aggiunte verifiche, compiti o altri eventi? E per quando?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            if (addedCount > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircleOutline,
                        contentDescription = null,
                        tint = appearance.tertiaryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Aggiunti $addedCount elementi oggi. Puoi inserirne altri o chiudere.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = appearance.tertiaryAccent
                    )
                }
            }

            // Category quick picker
            Text(
                text = "Che cosa vuoi segnare?",
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    EventCategory.EXAM,
                    EventCategory.HOMEWORK,
                    EventCategory.GENERAL,
                    EventCategory.BIRTHDAY
                ).forEach { cat ->
                    val catAccent = cat.luminousColor()
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.labelItalian) },
                        colors = transparentGlassFilterChipColors(catAccent),
                        border = transparentGlassFilterChipBorder(selectedCategory == cat, catAccent),
                        modifier = Modifier
                            .liquidJelly(squishAmount = 0.08f)
                            .testTag("checkin_cat_${cat.name}")
                    )
                }
            }

            // When? Quick date chips + calendar picker
            Text(
                text = "Per quando?",
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val quickOptions = listOf(
                    "Domani" to today.plusDays(1),
                    "Tra 3 giorni" to today.plusDays(3),
                    "Tra 1 settimana" to today.plusDays(7)
                )
                quickOptions.forEach { (label, date) ->
                    FilterChip(
                        selected = targetDate == date,
                        onClick = { targetDate = date },
                        label = { Text("$label (${date.formatItalianShort()})") },
                        colors = transparentGlassFilterChipColors(appearance.primaryAccent),
                        border = transparentGlassFilterChipBorder(targetDate == date, appearance.primaryAccent),
                        modifier = Modifier.liquidJelly(squishAmount = 0.08f)
                    )
                }
                Row(
                    modifier = Modifier
                        .liquidJelly(squishAmount = 0.08f)
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(12.dp),
                            cornerRadius = 12.dp,
                            tintColor = appearance.primaryAccent,
                            baseAlpha = 0f
                        )
                        .clickable {
                            DatePickerDialog(
                                context,
                                { _, y, m, d -> targetDate = AppDate(y, m + 1, d) },
                                targetDate.year,
                                targetDate.month - 1,
                                targetDate.day
                            ).show()
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = "Scegli data",
                        tint = appearance.primaryAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = targetDate.formatItalianShort(),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(16.dp),
                        cornerRadius = 16.dp,
                        tintColor = accent,
                        baseAlpha = 0f,
                        highlightAlpha = 0.50f,
                        borderWidth = 0.9.dp
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Descrizione",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
                androidx.compose.foundation.layout.Box {
                    if (inputText.isEmpty()) {
                        Text(
                            text = when (selectedCategory) {
                                EventCategory.EXAM -> "Es. Verifica di Fisica dalle 9 alle 11"
                                EventCategory.HOMEWORK -> "Es. Esercizi di Latino pag. 42"
                                EventCategory.BIRTHDAY -> "Es. Compleanno di Luca"
                                EventCategory.GENERAL -> "Es. Assemblea d'istituto"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = { if (it.length <= 120) inputText = it },
                        singleLine = true,
                        cursorBrush = SolidColor(accent),
                        textStyle = TextStyle(
                            fontFamily = PlusJakartaSansFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("checkin_text_input")
                    )
                }
            }

            Text(
                text = schedule.reminderSummaryFor(selectedCategory),
                style = MaterialTheme.typography.bodyMedium,
                color = accent
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassSecondaryCtaPill(
                    text = if (addedCount == 0) "Niente oggi" else "Ho finito",
                    accent = appearance.secondaryAccent,
                    onClick = onNothingToday,
                    height = 50.dp,
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("checkin_nothing_button")
                )
                GlassPrimaryCtaPill(
                    text = "Aggiungi",
                    accent = accent,
                    enabled = inputText.isNotBlank(),
                    onClick = {
                        if (inputText.isNotBlank()) {
                            onSubmitQuickEvent(inputText.trim(), selectedCategory, targetDate)
                            inputText = ""
                            addedCount++
                        }
                    },
                    height = 50.dp,
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("checkin_add_button")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
        }
    }
}
