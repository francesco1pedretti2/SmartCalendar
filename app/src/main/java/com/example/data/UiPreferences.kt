package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.model.EventCategory
import com.example.ui.CalendarViewMode
import com.example.ui.theme.AppAppearance
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.CalendarDensity
import com.example.ui.theme.CrystalColorPalette
import com.example.ui.theme.GlassIntensity
import com.example.ui.theme.parseHexColorArgbInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class WidgetThemeColors(
    val primaryArgb: Int,
    val secondaryArgb: Int,
    val tertiaryArgb: Int,
    val deepArgb: Int,
    val surfaceArgb: Int
)

class UiPreferences(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _reduceAnimationsFlow = MutableStateFlow(
        prefs.getBoolean(KEY_REDUCE_ANIMATIONS, false)
    )
    val reduceAnimationsFlow: StateFlow<Boolean> = _reduceAnimationsFlow.asStateFlow()

    private val _aiCheckEnabledFlow = MutableStateFlow(
        prefs.getBoolean(KEY_AI_CHECK_ENABLED, true)
    )
    val aiCheckEnabledFlow: StateFlow<Boolean> = _aiCheckEnabledFlow.asStateFlow()

    private val _schoolMenuExpandedFlow = MutableStateFlow(
        prefs.getBoolean(KEY_SCHOOL_MENU_EXPANDED, false)
    )
    val schoolMenuExpandedFlow: StateFlow<Boolean> = _schoolMenuExpandedFlow.asStateFlow()

    private val _guestModeFlow = MutableStateFlow(
        prefs.getBoolean(KEY_GUEST_MODE, false)
    )
    val guestModeFlow: StateFlow<Boolean> = _guestModeFlow.asStateFlow()

    private val _appearanceFlow = MutableStateFlow(readAppearance(prefs))
    val appearanceFlow: StateFlow<AppAppearance> = _appearanceFlow.asStateFlow()

    fun setGuestMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_GUEST_MODE, enabled).apply()
        _guestModeFlow.value = enabled
    }

    fun setReduceAnimations(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REDUCE_ANIMATIONS, enabled).apply()
        _reduceAnimationsFlow.value = enabled
    }

    fun setAiCheckEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AI_CHECK_ENABLED, enabled).apply()
        _aiCheckEnabledFlow.value = enabled
    }

    fun setSchoolMenuExpanded(expanded: Boolean) {
        prefs.edit().putBoolean(KEY_SCHOOL_MENU_EXPANDED, expanded).apply()
        _schoolMenuExpandedFlow.value = expanded
    }

    fun setThemePreset(preset: AppThemePreset) {
        prefs.edit().putString(KEY_THEME_PRESET, preset.name).apply()
        _appearanceFlow.value = _appearanceFlow.value.copy(themePreset = preset)
    }

    fun setCustomPrimaryHex(hex: String?) {
        prefs.edit().putNullableString(KEY_CUSTOM_PRIMARY_HEX, hex).apply()
        _appearanceFlow.value = _appearanceFlow.value.copy(customPrimaryHex = hex)
    }

    fun setCustomSecondaryHex(hex: String?) {
        prefs.edit().putNullableString(KEY_CUSTOM_SECONDARY_HEX, hex).apply()
        _appearanceFlow.value = _appearanceFlow.value.copy(customSecondaryHex = hex)
    }

    fun setCategoryColorHex(category: EventCategory, hex: String?) {
        val key = keyForCategory(category)
        prefs.edit().putNullableString(key, hex).apply()
        _appearanceFlow.value = _appearanceFlow.value.withCategoryColor(category, hex)
    }

    fun setGlassIntensity(intensity: GlassIntensity) {
        prefs.edit().putString(KEY_GLASS_INTENSITY, intensity.name).apply()
        _appearanceFlow.value = _appearanceFlow.value.copy(glassIntensity = intensity)
    }

    fun setCalendarDensity(density: CalendarDensity) {
        prefs.edit().putString(KEY_CALENDAR_DENSITY, density.name).apply()
        _appearanceFlow.value = _appearanceFlow.value.copy(calendarDensity = density)
    }

    fun setShowMonthEventTitles(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_MONTH_TITLES, show).apply()
        _appearanceFlow.value = _appearanceFlow.value.copy(showMonthEventTitles = show)
    }

    fun setStartWeekOnSunday(onSunday: Boolean) {
        prefs.edit().putBoolean(KEY_START_WEEK_SUNDAY, onSunday).apply()
        _appearanceFlow.value = _appearanceFlow.value.copy(startWeekOnSunday = onSunday)
    }

    fun setDefaultViewMode(mode: CalendarViewMode) {
        prefs.edit().putString(KEY_DEFAULT_VIEW_MODE, mode.name).apply()
        _appearanceFlow.value = _appearanceFlow.value.copy(defaultViewMode = mode)
    }

    fun resetColors() {
        prefs.edit()
            .remove(KEY_THEME_PRESET)
            .remove(KEY_CUSTOM_PRIMARY_HEX)
            .remove(KEY_CUSTOM_SECONDARY_HEX)
            .remove(KEY_COLOR_EXAM)
            .remove(KEY_COLOR_HOMEWORK)
            .remove(KEY_COLOR_BIRTHDAY)
            .remove(KEY_COLOR_GENERAL)
            .apply()
        _appearanceFlow.value = _appearanceFlow.value.resetColors()
    }

    fun resetPersonalization() {
        prefs.edit()
            .remove(KEY_GLASS_INTENSITY)
            .remove(KEY_CALENDAR_DENSITY)
            .remove(KEY_SHOW_MONTH_TITLES)
            .remove(KEY_START_WEEK_SUNDAY)
            .remove(KEY_DEFAULT_VIEW_MODE)
            .apply()
        _appearanceFlow.value = _appearanceFlow.value.copy(
            glassIntensity = GlassIntensity.BALANCED,
            calendarDensity = CalendarDensity.STANDARD,
            showMonthEventTitles = true,
            startWeekOnSunday = false,
            defaultViewMode = CalendarViewMode.MONTH
        )
    }

    private fun SharedPreferences.Editor.putNullableString(key: String, value: String?): SharedPreferences.Editor =
        if (value.isNullOrBlank()) remove(key) else putString(key, value)

    companion object {
        private const val PREFS_NAME = "smartcalendar_ui_prefs"
        private const val KEY_REDUCE_ANIMATIONS = "reduce_animations"
        private const val KEY_AI_CHECK_ENABLED = "ai_check_enabled"
        private const val KEY_SCHOOL_MENU_EXPANDED = "school_menu_expanded"
        private const val KEY_GUEST_MODE = "guest_mode_enabled"
        private const val KEY_THEME_PRESET = "theme_preset"
        private const val KEY_CUSTOM_PRIMARY_HEX = "custom_primary_hex"
        private const val KEY_CUSTOM_SECONDARY_HEX = "custom_secondary_hex"
        private const val KEY_COLOR_EXAM = "color_exam_hex"
        private const val KEY_COLOR_HOMEWORK = "color_homework_hex"
        private const val KEY_COLOR_BIRTHDAY = "color_birthday_hex"
        private const val KEY_COLOR_GENERAL = "color_general_hex"
        private const val KEY_GLASS_INTENSITY = "glass_intensity"
        private const val KEY_CALENDAR_DENSITY = "calendar_density"
        private const val KEY_SHOW_MONTH_TITLES = "show_month_titles"
        private const val KEY_START_WEEK_SUNDAY = "start_week_sunday"
        private const val KEY_DEFAULT_VIEW_MODE = "default_view_mode"

        private fun keyForCategory(category: EventCategory): String = when (category) {
            EventCategory.EXAM -> KEY_COLOR_EXAM
            EventCategory.HOMEWORK -> KEY_COLOR_HOMEWORK
            EventCategory.BIRTHDAY -> KEY_COLOR_BIRTHDAY
            EventCategory.GENERAL -> KEY_COLOR_GENERAL
        }

        private fun readAppearance(prefs: SharedPreferences): AppAppearance {
            val viewModeRaw = prefs.getString(KEY_DEFAULT_VIEW_MODE, null)
            val viewMode = CalendarViewMode.entries.firstOrNull { it.name == viewModeRaw } ?: CalendarViewMode.MONTH
            return AppAppearance(
                themePreset = AppThemePreset.fromRaw(prefs.getString(KEY_THEME_PRESET, null)),
                customPrimaryHex = prefs.getString(KEY_CUSTOM_PRIMARY_HEX, null),
                customSecondaryHex = prefs.getString(KEY_CUSTOM_SECONDARY_HEX, null),
                examColorHex = prefs.getString(KEY_COLOR_EXAM, null),
                homeworkColorHex = prefs.getString(KEY_COLOR_HOMEWORK, null),
                birthdayColorHex = prefs.getString(KEY_COLOR_BIRTHDAY, null),
                generalColorHex = prefs.getString(KEY_COLOR_GENERAL, null),
                glassIntensity = GlassIntensity.fromRaw(prefs.getString(KEY_GLASS_INTENSITY, null)),
                calendarDensity = CalendarDensity.fromRaw(prefs.getString(KEY_CALENDAR_DENSITY, null)),
                showMonthEventTitles = prefs.getBoolean(KEY_SHOW_MONTH_TITLES, true),
                startWeekOnSunday = prefs.getBoolean(KEY_START_WEEK_SUNDAY, false),
                defaultViewMode = viewMode
            )
        }

        fun readWidgetCategoryColorArgb(context: Context, category: EventCategory): Int {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val customHex = prefs.getString(keyForCategory(category), null)
            val preset = AppThemePreset.fromRaw(prefs.getString(KEY_THEME_PRESET, null))
            val fallbackHex = if (preset == AppThemePreset.PIXEL_GLITCH) {
                when (category) {
                    EventCategory.EXAM -> "#FFAA00"
                    EventCategory.HOMEWORK -> "#00FFCC"
                    EventCategory.BIRTHDAY -> "#FF007F"
                    EventCategory.GENERAL -> "#00E5FF"
                }
            } else {
                CrystalColorPalette.defaultHexFor(category)
            }
            return parseHexColorArgbInt(customHex)
                ?: parseHexColorArgbInt(fallbackHex)
                ?: 0xFF38BDF8.toInt()
        }

        fun readWidgetThemeColors(context: Context): WidgetThemeColors {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val preset = AppThemePreset.fromRaw(prefs.getString(KEY_THEME_PRESET, null))
            val customPrimary = prefs.getString(KEY_CUSTOM_PRIMARY_HEX, null)
            val customSecondary = prefs.getString(KEY_CUSTOM_SECONDARY_HEX, null)
            return WidgetThemeColors(
                primaryArgb = parseHexColorArgbInt(customPrimary)
                    ?: parseHexColorArgbInt(preset.primaryHex)
                    ?: 0xFF38BDF8.toInt(),
                secondaryArgb = parseHexColorArgbInt(customSecondary)
                    ?: parseHexColorArgbInt(preset.secondaryHex)
                    ?: 0xFF2563EB.toInt(),
                tertiaryArgb = parseHexColorArgbInt(preset.tertiaryHex) ?: 0xFF00E5B4.toInt(),
                deepArgb = parseHexColorArgbInt(preset.deepHex) ?: 0xFF02040B.toInt(),
                surfaceArgb = parseHexColorArgbInt(preset.surfaceHex) ?: 0xFF050C1B.toInt()
            )
        }

        fun preload(context: Context): Boolean {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return prefs.getBoolean(KEY_GUEST_MODE, false)
        }
    }
}
