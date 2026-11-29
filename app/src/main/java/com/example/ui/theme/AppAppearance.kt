package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.EventCategory
import com.example.ui.CalendarViewMode

enum class AppThemePreset(
    val displayName: String,
    val primaryHex: String,
    val secondaryHex: String,
    val tertiaryHex: String,
    val skyHex: String,
    val deepHex: String,
    val surfaceHex: String,
    val elevatedHex: String
) {
    DIAMOND_CYAN(
        displayName = "Cristallo Diamante",
        primaryHex = "#38BDF8",
        secondaryHex = "#2563EB",
        tertiaryHex = "#00E5B4",
        skyHex = "#7DD3FC",
        deepHex = "#02040B",
        surfaceHex = "#050C1B",
        elevatedHex = "#0A162E"
    ),
    PIXEL_GLITCH(
        displayName = "Pixel Glitch",
        primaryHex = "#00FFCC",
        secondaryHex = "#FF007F",
        tertiaryHex = "#00E5FF",
        skyHex = "#70FFDF",
        deepHex = "#050508",
        surfaceHex = "#080E18",
        elevatedHex = "#101B2B"
    ),
    AURORA_VIOLET(
        displayName = "Nebulosa Ametista",
        primaryHex = "#C084FC",
        secondaryHex = "#6366F1",
        tertiaryHex = "#38BDF8",
        skyHex = "#E9D5FF",
        deepHex = "#05030D",
        surfaceHex = "#0B071B",
        elevatedHex = "#140E2E"
    ),
    EMERALD_ABYSS(
        displayName = "Smeraldo Notturno",
        primaryHex = "#00E5B4",
        secondaryHex = "#0EA5E9",
        tertiaryHex = "#34D399",
        skyHex = "#A7F3D0",
        deepHex = "#020807",
        surfaceHex = "#051310",
        elevatedHex = "#0A221C"
    ),
    SOLAR_AMBER(
        displayName = "Oro Ossidiana",
        primaryHex = "#FBBF24",
        secondaryHex = "#F97316",
        tertiaryHex = "#38BDF8",
        skyHex = "#FDE68A",
        deepHex = "#0A0602",
        surfaceHex = "#140E05",
        elevatedHex = "#221809"
    ),
    CRIMSON_RUBY(
        displayName = "Rubino Siderale",
        primaryHex = "#FB7185",
        secondaryHex = "#E11D48",
        tertiaryHex = "#F59E0B",
        skyHex = "#FECDD3",
        deepHex = "#0B0306",
        surfaceHex = "#16060C",
        elevatedHex = "#240A14"
    ),
    ARCTIC_SILVER(
        displayName = "Ghiaccio Platino",
        primaryHex = "#E2E8F0",
        secondaryHex = "#60A5FA",
        tertiaryHex = "#2DD4BF",
        skyHex = "#F8FAFC",
        deepHex = "#030508",
        surfaceHex = "#090E17",
        elevatedHex = "#131B2A"
    );

    companion object {
        fun fromRaw(raw: String?): AppThemePreset =
            entries.firstOrNull { it.name == raw } ?: PIXEL_GLITCH
    }
}

enum class GlassIntensity(
    val labelItalian: String,
    val baseScale: Float,
    val highlightScale: Float
) {
    SOFT("Leggero", 0.76f, 0.78f),
    BALANCED("Bilanciato", 1.0f, 0.96f),
    CRYSTAL("Cristallo intenso", 1.30f, 1.24f);

    companion object {
        fun fromRaw(raw: String?): GlassIntensity =
            entries.firstOrNull { it.name == raw } ?: BALANCED
    }
}

enum class CalendarDensity(
    val labelItalian: String,
    val cellHeightDp: Dp,
    val maxMonthPills: Int
) {
    COMPACT("Compatta", 56.dp, 1),
    STANDARD("Standard", 68.dp, 2),
    SPACIOUS("Ampia", 82.dp, 3);

    companion object {
        fun fromRaw(raw: String?): CalendarDensity =
            entries.firstOrNull { it.name == raw } ?: STANDARD
    }
}

data class ColorSwatchOption(
    val name: String,
    val hex: String
) {
    val color: Color get() = parseHexColor(hex) ?: AuroraCyan
}

object CrystalColorPalette {
    val swatches: List<ColorSwatchOption> = listOf(
        ColorSwatchOption("Neon Cyan", "#00FFCC"),
        ColorSwatchOption("Neon Pink", "#FF007F"),
        ColorSwatchOption("Neon Blue", "#00E5FF"),
        ColorSwatchOption("Neon Amber", "#FFAA00"),
        ColorSwatchOption("Celeste", "#38BDF8"),
        ColorSwatchOption("Blu Zaffiro", "#3B82F6"),
        ColorSwatchOption("Verde Acqua", "#00E5B4"),
        ColorSwatchOption("Smeraldo", "#34D399"),
        ColorSwatchOption("Ametista", "#A855F7"),
        ColorSwatchOption("Rosa Diamante", "#F472B6"),
        ColorSwatchOption("Rubino", "#FB7185"),
        ColorSwatchOption("Oro", "#FBBF24"),
        ColorSwatchOption("Ambra", "#FB923C"),
        ColorSwatchOption("Platino", "#E2E8F0")
    )

    fun defaultHexFor(category: EventCategory): String = when (category) {
        EventCategory.EXAM -> "#FBBF24"
        EventCategory.HOMEWORK -> "#00E5B4"
        EventCategory.BIRTHDAY -> "#F472B6"
        EventCategory.GENERAL -> "#38BDF8"
    }
}

@Immutable
data class AppAppearance(
    val themePreset: AppThemePreset = AppThemePreset.PIXEL_GLITCH,
    val customPrimaryHex: String? = null,
    val customSecondaryHex: String? = null,
    val examColorHex: String? = null,
    val homeworkColorHex: String? = null,
    val birthdayColorHex: String? = null,
    val generalColorHex: String? = null,
    val glassIntensity: GlassIntensity = GlassIntensity.BALANCED,
    val calendarDensity: CalendarDensity = CalendarDensity.STANDARD,
    val showMonthEventTitles: Boolean = true,
    val startWeekOnSunday: Boolean = false,
    val defaultViewMode: CalendarViewMode = CalendarViewMode.MONTH,
    val amoledBlackEnabled: Boolean = false
) {
    val isPixelGlitchTheme: Boolean
        get() = themePreset == AppThemePreset.PIXEL_GLITCH

    val primaryAccent: Color
        get() = parseHexColor(customPrimaryHex) ?: parseHexColor(themePreset.primaryHex) ?: AuroraCyan

    val secondaryAccent: Color
        get() = parseHexColor(customSecondaryHex) ?: parseHexColor(themePreset.secondaryHex) ?: AuroraBlue

    val tertiaryAccent: Color
        get() = parseHexColor(themePreset.tertiaryHex) ?: AuroraAqua

    val skyHighlight: Color
        get() = parseHexColor(themePreset.skyHex) ?: AuroraSkyLight

    val backgroundDeep: Color
        get() = if (amoledBlackEnabled) Color(0xFF000000) else (parseHexColor(themePreset.deepHex) ?: MidnightDeep)

    val backgroundSurface: Color
        get() = if (amoledBlackEnabled) Color(0xFF050608) else (parseHexColor(themePreset.surfaceHex) ?: MidnightSurface)

    val backgroundElevated: Color
        get() = if (amoledBlackEnabled) Color(0xFF0B0D12) else (parseHexColor(themePreset.elevatedHex) ?: MidnightElevated)

    fun hexFor(category: EventCategory): String = when (category) {
        EventCategory.EXAM -> examColorHex ?: if (isPixelGlitchTheme) "#FFAA00" else CrystalColorPalette.defaultHexFor(EventCategory.EXAM)
        EventCategory.HOMEWORK -> homeworkColorHex ?: if (isPixelGlitchTheme) "#00FFCC" else CrystalColorPalette.defaultHexFor(EventCategory.HOMEWORK)
        EventCategory.BIRTHDAY -> birthdayColorHex ?: if (isPixelGlitchTheme) "#FF007F" else CrystalColorPalette.defaultHexFor(EventCategory.BIRTHDAY)
        EventCategory.GENERAL -> generalColorHex ?: if (isPixelGlitchTheme) "#00E5FF" else CrystalColorPalette.defaultHexFor(EventCategory.GENERAL)
    }

    fun colorFor(category: EventCategory): Color =
        parseHexColor(hexFor(category)) ?: when (category) {
            EventCategory.BIRTHDAY -> if (isPixelGlitchTheme) Color(0xFFFF007F) else BirthdayDiamond
            EventCategory.EXAM -> if (isPixelGlitchTheme) Color(0xFFFFAA00) else ExamAmber
            EventCategory.HOMEWORK -> if (isPixelGlitchTheme) Color(0xFF00FFCC) else HomeworkCyan
            EventCategory.GENERAL -> if (isPixelGlitchTheme) Color(0xFF00E5FF) else GeneralViolet
        }

    fun withCategoryColor(category: EventCategory, hex: String?): AppAppearance = when (category) {
        EventCategory.EXAM -> copy(examColorHex = hex)
        EventCategory.HOMEWORK -> copy(homeworkColorHex = hex)
        EventCategory.BIRTHDAY -> copy(birthdayColorHex = hex)
        EventCategory.GENERAL -> copy(generalColorHex = hex)
    }

    fun resetColors(): AppAppearance = copy(
        themePreset = AppThemePreset.PIXEL_GLITCH,
        customPrimaryHex = null,
        customSecondaryHex = null,
        examColorHex = null,
        homeworkColorHex = null,
        birthdayColorHex = null,
        generalColorHex = null
    )

    companion object {
        val Default = AppAppearance()
    }
}

fun parseHexColor(raw: String?): Color? {
    val clean = raw?.trim()?.removePrefix("#") ?: return null
    val argb = when (clean.length) {
        6 -> clean.toLongOrNull(16)?.or(0xFF000000L)
        8 -> clean.toLongOrNull(16)
        else -> null
    } ?: return null
    return Color(argb)
}

fun parseHexColorArgbInt(raw: String?): Int? {
    val clean = raw?.trim()?.removePrefix("#") ?: return null
    val argb = when (clean.length) {
        6 -> clean.toLongOrNull(16)?.or(0xFF000000L)
        8 -> clean.toLongOrNull(16)
        else -> null
    } ?: return null
    return argb.toInt()
}

val LocalAppAppearance = staticCompositionLocalOf { AppAppearance.Default }
