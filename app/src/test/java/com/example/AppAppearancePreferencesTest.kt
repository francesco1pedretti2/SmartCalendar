package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.UiPreferences
import com.example.model.EventCategory
import com.example.ui.CalendarViewMode
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.CalendarDensity
import com.example.ui.theme.CrystalColorPalette
import com.example.ui.theme.GlassIntensity
import com.example.ui.theme.parseHexColorArgbInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppAppearancePreferencesTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("smartcalendar_ui_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun defaultsHaveCompressedSchoolMenuAndDiamondTheme() {
        val prefs = UiPreferences(context)
        assertFalse(prefs.schoolMenuExpandedFlow.value)

        val appearance = prefs.appearanceFlow.value
        assertEquals(AppThemePreset.DIAMOND_CYAN, appearance.themePreset)
        assertNull(appearance.customPrimaryHex)
        assertNull(appearance.customSecondaryHex)
        assertEquals(GlassIntensity.BALANCED, appearance.glassIntensity)
        assertEquals(CalendarDensity.STANDARD, appearance.calendarDensity)
        assertTrue(appearance.showMonthEventTitles)
        assertFalse(appearance.startWeekOnSunday)
        assertEquals(CalendarViewMode.MONTH, appearance.defaultViewMode)
        assertEquals(
            CrystalColorPalette.defaultHexFor(EventCategory.EXAM),
            appearance.hexFor(EventCategory.EXAM)
        )
    }

    @Test
    fun themeCustomColorsPersonalizationAndSchoolTogglePersistAcrossInstances() {
        val prefs1 = UiPreferences(context)
        prefs1.setSchoolMenuExpanded(true)
        prefs1.setThemePreset(AppThemePreset.AURORA_VIOLET)
        prefs1.setCustomPrimaryHex("#FB7185")
        prefs1.setCustomSecondaryHex("#34D399")
        prefs1.setCategoryColorHex(EventCategory.EXAM, "#A855F7")
        prefs1.setCategoryColorHex(EventCategory.BIRTHDAY, "#38BDF8")
        prefs1.setGlassIntensity(GlassIntensity.CRYSTAL)
        prefs1.setCalendarDensity(CalendarDensity.SPACIOUS)
        prefs1.setShowMonthEventTitles(false)
        prefs1.setStartWeekOnSunday(true)
        prefs1.setDefaultViewMode(CalendarViewMode.UPCOMING)

        val prefs2 = UiPreferences(context)
        assertTrue(prefs2.schoolMenuExpandedFlow.value)

        val reloaded = prefs2.appearanceFlow.value
        assertEquals(AppThemePreset.AURORA_VIOLET, reloaded.themePreset)
        assertEquals("#FB7185", reloaded.customPrimaryHex)
        assertEquals("#34D399", reloaded.customSecondaryHex)
        assertEquals("#A855F7", reloaded.hexFor(EventCategory.EXAM))
        assertEquals("#38BDF8", reloaded.hexFor(EventCategory.BIRTHDAY))
        assertEquals(GlassIntensity.CRYSTAL, reloaded.glassIntensity)
        assertEquals(CalendarDensity.SPACIOUS, reloaded.calendarDensity)
        assertFalse(reloaded.showMonthEventTitles)
        assertTrue(reloaded.startWeekOnSunday)
        assertEquals(CalendarViewMode.UPCOMING, reloaded.defaultViewMode)

        assertEquals(
            parseHexColorArgbInt("#A855F7"),
            UiPreferences.readWidgetCategoryColorArgb(context, EventCategory.EXAM)
        )

        prefs2.resetColors()
        val afterColorReset = UiPreferences(context).appearanceFlow.value
        assertEquals(AppThemePreset.DIAMOND_CYAN, afterColorReset.themePreset)
        assertNull(afterColorReset.customPrimaryHex)
        assertEquals(
            CrystalColorPalette.defaultHexFor(EventCategory.EXAM),
            afterColorReset.hexFor(EventCategory.EXAM)
        )
        // Personalization remains untouched when only colors reset
        assertEquals(GlassIntensity.CRYSTAL, afterColorReset.glassIntensity)
        assertTrue(afterColorReset.startWeekOnSunday)

        prefs2.resetPersonalization()
        val afterPersReset = UiPreferences(context).appearanceFlow.value
        assertEquals(GlassIntensity.BALANCED, afterPersReset.glassIntensity)
        assertEquals(CalendarDensity.STANDARD, afterPersReset.calendarDensity)
        assertTrue(afterPersReset.showMonthEventTitles)
        assertFalse(afterPersReset.startWeekOnSunday)
        assertEquals(CalendarViewMode.MONTH, afterPersReset.defaultViewMode)
    }
}
