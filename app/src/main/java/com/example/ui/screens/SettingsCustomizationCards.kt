package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.EventCategory
import com.example.ui.CalendarViewMode
import com.example.ui.components.GlassHairlineDivider
import com.example.ui.components.GlitchText
import com.example.ui.components.LocalLiquidGlassState
import com.example.ui.components.PowerMotionStatus
import com.example.ui.components.glassSwitchColors
import com.example.ui.components.liquidGlassSurface
import com.example.ui.components.liquidJelly
import com.example.ui.components.transparentGlassFilterChipBorder
import com.example.ui.components.transparentGlassFilterChipColors
import com.example.ui.theme.AppAppearance
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.CalendarDensity
import com.example.ui.theme.CrystalColorPalette
import com.example.ui.theme.GlassIntensity
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.parseHexColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeAndColorsSettingsCard(
    appearance: AppAppearance,
    onSelectThemePreset: (AppThemePreset) -> Unit,
    onSelectCustomPrimary: (String?) -> Unit,
    onSelectCustomSecondary: (String?) -> Unit,
    onSelectCategoryColor: (EventCategory, String?) -> Unit,
    onResetColors: () -> Unit
) {
    val reduceMotion = LocalLiquidGlassState.current.reduceMotion
    var showCustomAccents by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = RoundedCornerShape(24.dp),
                cornerRadius = 24.dp,
                tintColor = appearance.primaryAccent,
                baseAlpha = 0f,
                borderWidth = 1.0.dp
            )
            .let { if (reduceMotion) it else it.animateContentSize() }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Palette,
                    contentDescription = null,
                    tint = appearance.primaryAccent
                )
                Column {
                    Text(
                        text = "Colori app ed eventi",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Tema cristallo, accenti e colori delle categorie",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
            IconButton(
                onClick = onResetColors,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.10f)
                    .testTag("reset_colors_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = "Ripristina colori predefiniti",
                    tint = appearance.primaryAccent
                )
            }
        }

        // 1. App Theme Presets
        Text(
            text = "Tema dell'app",
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold
        )

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppThemePreset.entries.forEach { preset ->
                val isSelected = appearance.themePreset == preset
                val pColor = parseHexColor(preset.primaryHex) ?: appearance.primaryAccent
                val sColor = parseHexColor(preset.secondaryHex) ?: appearance.secondaryAccent
                val tColor = parseHexColor(preset.tertiaryHex) ?: appearance.tertiaryAccent
                val isGlitch = preset == AppThemePreset.PIXEL_GLITCH

                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.09f)
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(14.dp),
                            cornerRadius = 14.dp,
                            tintColor = pColor,
                            baseAlpha = if (isSelected) (if (isGlitch) 0.38f else 0.28f) else 0f,
                            borderWidth = if (isSelected) (if (isGlitch) 1.5.dp else 1.25.dp) else 0.8.dp
                        )
                        .clickable { onSelectThemePreset(preset) }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("theme_preset_${preset.name}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(listOf(pColor, sColor, tColor))
                            )
                            .border(0.9.dp, GlassWhite.copy(alpha = 0.50f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Tema selezionato",
                                tint = appearance.backgroundDeep,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    Text(
                        text = if (isGlitch) "👾 ${preset.displayName}" else preset.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) {
                            if (isGlitch) Color(0xFF00FFCC) else TextPrimary
                        } else {
                            TextSecondary
                        },
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        if (appearance.isPixelGlitchTheme) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(16.dp),
                        cornerRadius = 16.dp,
                        tintColor = Color(0xFF00FFCC),
                        baseAlpha = 0.16f,
                        borderWidth = 1.3.dp
                    )
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "👾",
                    style = MaterialTheme.typography.headlineSmall
                )
                Column(modifier = Modifier.weight(1f)) {
                    GlitchText(
                        text = "PIXEL LIQUID GLITCH ATTIVO",
                        color = Color(0xFF00FFCC),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        isGlitchActive = true
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Grafica cyber dark #050508, accenti Neon Cyan & Pink, scanline CRT retrò e matrice a pixel liquidi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // 2. Custom App Accents + Event Category Colors grouped cleanly with hairline dividers
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    cornerRadius = 18.dp,
                    tintColor = appearance.secondaryAccent,
                    baseAlpha = 0f,
                    borderWidth = 0.85.dp
                )
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.045f, enableTilt = false)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showCustomAccents = !showCustomAccents }
                    .padding(vertical = 6.dp)
                    .testTag("toggle_custom_accents"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ColorLens,
                        contentDescription = null,
                        tint = appearance.primaryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Accenti personalizzati app",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (appearance.customPrimaryHex == null && appearance.customSecondaryHex == null) {
                                "Automatici (${appearance.themePreset.displayName})"
                            } else {
                                "Accento e bagliore personalizzati attivi"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = if (showCustomAccents) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (showCustomAccents) "Comprimi accenti" else "Espandi accenti",
                    tint = TextSecondary
                )
            }

            AnimatedVisibility(visible = showCustomAccents) {
                Column(
                    modifier = Modifier.padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AccentSwatchRow(
                        label = "Colore principale",
                        selectedHex = appearance.customPrimaryHex,
                        autoLabel = "Auto tema",
                        activePreviewColor = appearance.primaryAccent,
                        backgroundDeep = appearance.backgroundDeep,
                        testTagPrefix = "primary_accent",
                        onSelectHex = onSelectCustomPrimary
                    )
                    AccentSwatchRow(
                        label = "Bagliore secondario",
                        selectedHex = appearance.customSecondaryHex,
                        autoLabel = "Auto tema",
                        activePreviewColor = appearance.secondaryAccent,
                        backgroundDeep = appearance.backgroundDeep,
                        testTagPrefix = "secondary_accent",
                        onSelectHex = onSelectCustomSecondary
                    )
                }
            }

            GlassHairlineDivider()

            EventCategoryColorRow(
                category = EventCategory.EXAM,
                title = "Verifiche e interrogazioni",
                icon = Icons.Rounded.Quiz,
                appearance = appearance,
                onSelectHex = { hex -> onSelectCategoryColor(EventCategory.EXAM, hex) }
            )
            GlassHairlineDivider()
            EventCategoryColorRow(
                category = EventCategory.HOMEWORK,
                title = "Compiti",
                icon = Icons.AutoMirrored.Rounded.Assignment,
                appearance = appearance,
                onSelectHex = { hex -> onSelectCategoryColor(EventCategory.HOMEWORK, hex) }
            )
            GlassHairlineDivider()
            EventCategoryColorRow(
                category = EventCategory.BIRTHDAY,
                title = "Compleanni",
                icon = Icons.Rounded.Cake,
                appearance = appearance,
                onSelectHex = { hex -> onSelectCategoryColor(EventCategory.BIRTHDAY, hex) }
            )
            GlassHairlineDivider()
            EventCategoryColorRow(
                category = EventCategory.GENERAL,
                title = "Eventi generali",
                icon = Icons.Rounded.Event,
                appearance = appearance,
                onSelectHex = { hex -> onSelectCategoryColor(EventCategory.GENERAL, hex) }
            )
        }
    }
}

@Composable
private fun AccentSwatchRow(
    label: String,
    selectedHex: String?,
    autoLabel: String,
    activePreviewColor: Color,
    backgroundDeep: Color,
    testTagPrefix: String,
    onSelectHex: (String?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
            FilterChip(
                selected = selectedHex == null,
                onClick = { onSelectHex(null) },
                label = { Text(autoLabel) },
                colors = transparentGlassFilterChipColors(selectedTint = activePreviewColor),
                border = transparentGlassFilterChipBorder(
                    selected = selectedHex == null,
                    selectedTint = activePreviewColor
                ),
                modifier = Modifier
                    .liquidJelly(squishAmount = 0.085f)
                    .testTag("${testTagPrefix}_auto")
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CrystalColorPalette.swatches.forEachIndexed { idx, swatch ->
                val isSelected = selectedHex.equals(swatch.hex, ignoreCase = true)
                ColorCrystalOrb(
                    color = swatch.color,
                    label = swatch.name,
                    isSelected = isSelected,
                    checkTint = backgroundDeep,
                    onClick = { onSelectHex(swatch.hex) },
                    modifier = Modifier.testTag("${testTagPrefix}_swatch_$idx")
                )
            }
        }
    }
}

@Composable
private fun EventCategoryColorRow(
    category: EventCategory,
    title: String,
    icon: ImageVector,
    appearance: AppAppearance,
    onSelectHex: (String?) -> Unit
) {
    val activeColor = appearance.colorFor(category)
    val activeHex = appearance.hexFor(category)
    var expanded by remember(category) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .liquidJelly(squishAmount = 0.045f, enableTilt = false)
                .clip(RoundedCornerShape(10.dp))
                .clickable { expanded = !expanded }
                .padding(vertical = 4.dp)
                .testTag("category_color_row_${category.name}"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = activeColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(activeColor)
                        .border(1.dp, GlassWhite.copy(alpha = 0.60f), CircleShape)
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Chiudi colori $title" else "Cambia colore $title",
                    tint = TextSecondary
                )
            }
        }

        AnimatedVisibility(visible = expanded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CrystalColorPalette.swatches.forEachIndexed { idx, swatch ->
                    val isSelected = activeHex.equals(swatch.hex, ignoreCase = true)
                    ColorCrystalOrb(
                        color = swatch.color,
                        label = "$title: ${swatch.name}",
                        isSelected = isSelected,
                        checkTint = appearance.backgroundDeep,
                        onClick = { onSelectHex(swatch.hex) },
                        modifier = Modifier.testTag("cat_color_${category.name}_$idx")
                    )
                }
            }
        }
    }
}

@Composable
private fun ColorCrystalOrb(
    color: Color,
    label: String,
    isSelected: Boolean,
    checkTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .liquidJelly(squishAmount = 0.11f)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(if (isSelected) 34.dp else 28.dp)
                .clip(CircleShape)
                .background(color)
                .border(
                    width = if (isSelected) 2.2.dp else 1.dp,
                    color = if (isSelected) GlassWhite else GlassWhite.copy(alpha = 0.45f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = checkTint,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonalizationSettingsCard(
    appearance: AppAppearance,
    aiCheckEnabled: Boolean,
    reduceAnimationsSetting: Boolean,
    powerStatus: PowerMotionStatus,
    onSelectGlassIntensity: (GlassIntensity) -> Unit,
    onSelectCalendarDensity: (CalendarDensity) -> Unit,
    onSelectDefaultViewMode: (CalendarViewMode) -> Unit,
    onToggleShowMonthTitles: (Boolean) -> Unit,
    onToggleStartWeekOnSunday: (Boolean) -> Unit,
    onToggleAiCheck: () -> Unit,
    onToggleReduceAnimations: (Boolean) -> Unit,
    onToggleAmoledBlack: (Boolean) -> Unit = {},
    onResetPersonalization: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = RoundedCornerShape(24.dp),
                cornerRadius = 24.dp,
                tintColor = appearance.tertiaryAccent,
                baseAlpha = 0f,
                borderWidth = 1.0.dp
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = appearance.tertiaryAccent
                )
                Column {
                    Text(
                        text = "Personalizzazione e prestazioni",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Vetro, griglia calendario, avvio e animazioni",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
            IconButton(
                onClick = onResetPersonalization,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .liquidJelly(squishAmount = 0.10f)
                    .testTag("reset_personalization_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = "Ripristina personalizzazione",
                    tint = appearance.tertiaryAccent
                )
            }
        }

        // Glass Intensity
        Text(
            text = "Intensità effetto cristallo",
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GlassIntensity.entries.forEach { intensity ->
                val selected = appearance.glassIntensity == intensity
                FilterChip(
                    selected = selected,
                    onClick = { onSelectGlassIntensity(intensity) },
                    label = { Text(intensity.labelItalian) },
                    colors = transparentGlassFilterChipColors(selectedTint = appearance.primaryAccent),
                    border = transparentGlassFilterChipBorder(
                        selected = selected,
                        selectedTint = appearance.primaryAccent
                    ),
                    modifier = Modifier
                        .liquidJelly(squishAmount = 0.085f)
                        .testTag("glass_intensity_${intensity.name}")
                )
            }
        }

        // Calendar Grid Density
        Text(
            text = "Dimensione celle calendario",
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CalendarDensity.entries.forEach { density ->
                val selected = appearance.calendarDensity == density
                FilterChip(
                    selected = selected,
                    onClick = { onSelectCalendarDensity(density) },
                    label = { Text(density.labelItalian) },
                    colors = transparentGlassFilterChipColors(selectedTint = appearance.tertiaryAccent),
                    border = transparentGlassFilterChipBorder(
                        selected = selected,
                        selectedTint = appearance.tertiaryAccent
                    ),
                    modifier = Modifier
                        .liquidJelly(squishAmount = 0.085f)
                        .testTag("calendar_density_${density.name}")
                )
            }
        }

        // Default Startup View Mode
        Text(
            text = "Vista iniziale all'apertura",
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                CalendarViewMode.MONTH to "Calendario Mese",
                CalendarViewMode.DAY_TIMELINE to "Orari Giorno",
                CalendarViewMode.UPCOMING to "Prossimi eventi"
            ).forEach { (mode, label) ->
                val selected = appearance.defaultViewMode == mode
                FilterChip(
                    selected = selected,
                    onClick = { onSelectDefaultViewMode(mode) },
                    label = { Text(label) },
                    colors = transparentGlassFilterChipColors(selectedTint = appearance.primaryAccent),
                    border = transparentGlassFilterChipBorder(
                        selected = selected,
                        selectedTint = appearance.primaryAccent
                    ),
                    modifier = Modifier
                        .liquidJelly(squishAmount = 0.085f)
                        .testTag("default_view_${mode.name}")
                )
            }
        }

        // Grouped switch tiles inside ONE sleek hairline-divided crystal group
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    cornerRadius = 18.dp,
                    tintColor = appearance.tertiaryAccent,
                    baseAlpha = 0f,
                    borderWidth = 0.85.dp
                )
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            PersonalizationSwitchTile(
                title = "Titoli eventi nelle celle del mese",
                subtitle = "Se disattivato mostra barre e indicatori minimali",
                checked = appearance.showMonthEventTitles,
                accent = appearance.primaryAccent,
                testTag = "toggle_month_titles",
                onCheckedChange = onToggleShowMonthTitles
            )
            GlassHairlineDivider()
            PersonalizationSwitchTile(
                title = "Inizia la settimana da Domenica",
                subtitle = "Cambia le colonne nella griglia mensile",
                checked = appearance.startWeekOnSunday,
                accent = appearance.primaryAccent,
                testTag = "toggle_week_sunday",
                onCheckedChange = onToggleStartWeekOnSunday
            )
            GlassHairlineDivider()
            PersonalizationSwitchTile(
                title = "Nero puro Super AMOLED (#000000)",
                subtitle = "Sfondo nero assoluto per risparmiare batteria sullo schermo Galaxy AMOLED",
                checked = appearance.amoledBlackEnabled,
                accent = appearance.primaryAccent,
                testTag = "toggle_amoled_black",
                onCheckedChange = onToggleAmoledBlack
            )
            GlassHairlineDivider()
            PersonalizationSwitchTile(
                title = "Controllo AI veloce e offline",
                subtitle = "Analisi istantanea sul dispositivo anche offline; Gemini veloce per testi complessi",
                checked = aiCheckEnabled,
                accent = appearance.tertiaryAccent,
                testTag = "settings_toggle_ai_check",
                onCheckedChange = { onToggleAiCheck() }
            )
            GlassHairlineDivider()
            PersonalizationSwitchTile(
                title = "Riduci animazioni ed effetti sfondo",
                subtitle = "Si attiva anche automaticamente in risparmio energetico o sotto il 20%",
                checked = reduceAnimationsSetting,
                accent = appearance.primaryAccent,
                testTag = "toggle_reduce_animations",
                onCheckedChange = onToggleReduceAnimations
            )
        }

        val statusText = when {
            powerStatus.isPowerSaveMode ->
                "Risparmio energetico attivo · Effetti fermi"
            powerStatus.isLowBattery ->
                "Batteria al ${powerStatus.batteryPercent}% · Effetti fermi"
            reduceAnimationsSetting ->
                "Riduzione animazioni attiva manualmente"
            powerStatus.batteryPercent != null ->
                "Batteria al ${powerStatus.batteryPercent}% · Effetti attivi a 120Hz"
            else ->
                "Riduzione automatica pronta sotto il 20% di batteria"
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.BatterySaver,
                contentDescription = null,
                tint = if (powerStatus.isAutoReduced || reduceAnimationsSetting) appearance.tertiaryAccent else TextMuted,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                color = if (powerStatus.isAutoReduced || reduceAnimationsSetting) appearance.tertiaryAccent else TextSecondary
            )
        }
    }
}

@Composable
private fun PersonalizationSwitchTile(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidJelly(squishAmount = 0.042f, enableTilt = false)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = glassSwitchColors(accent),
            modifier = Modifier.testTag(testTag)
        )
    }
}
