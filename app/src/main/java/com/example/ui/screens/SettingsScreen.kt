package com.example.ui.screens

import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppLockManager
import com.example.data.AppLockMode
import com.example.model.AppDate
import com.example.model.AppTime
import com.example.model.DaySchedule
import com.example.model.EventAlertRule
import com.example.model.EventCategory
import com.example.model.SchoolScheduleSettings
import com.example.model.UiState
import com.example.notifications.LiveNowBarManager
import com.example.notifications.OneUiQuickTileHelper
import com.example.ui.CalendarViewModel
import com.example.ui.components.AnimatedShimmerSweep
import com.example.ui.components.GlassHairlineDivider
import com.example.ui.components.GlassPrimaryCtaPill
import com.example.ui.components.GlassSecondaryCtaPill
import com.example.ui.components.LocalLiquidGlassState
import com.example.ui.components.PowerMotionStatus
import com.example.ui.components.glassPressBounce
import com.example.ui.components.glassSwitchColors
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
import kotlinx.coroutines.delay

@Composable
fun SettingsScreen(
    viewModel: CalendarViewModel,
    userEmail: String?,
    isGuestMode: Boolean = false,
    hasNotificationPermission: Boolean,
    powerStatus: PowerMotionStatus = PowerMotionStatus(),
    appLockManager: AppLockManager? = null,
    onRequestNotificationPermission: () -> Unit,
    onLinkGoogleAccount: (onError: (String) -> Unit, onFinished: () -> Unit) -> Unit = { _, onFinished -> onFinished() },
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val appearance = LocalAppAppearance.current
    val settingsReduceMotion = LocalLiquidGlassState.current.reduceMotion
    val schedule by viewModel.scheduleState.collectAsStateWithLifecycle()
    val eventsState by viewModel.eventsState.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val reduceAnimationsSetting by viewModel.reduceAnimationsSetting.collectAsStateWithLifecycle()
    val aiCheckEnabled by viewModel.aiCheckEnabled.collectAsStateWithLifecycle()
    val schoolMenuExpanded by viewModel.schoolMenuExpanded.collectAsStateWithLifecycle()
    val liveNowBarEnabled by viewModel.liveNowBarEnabled.collectAsStateWithLifecycle()
    val autoLiveLessonsEnabled by viewModel.autoLiveLessonsEnabled.collectAsStateWithLifecycle()
    val classQuietModeEnabled by viewModel.classQuietModeEnabled.collectAsStateWithLifecycle()

    LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            delay(3200)
            viewModel.clearStatusBanner()
        }
    }

    BackHandler {
        viewModel.closeSettings()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
        ) {
            // Pinned top Header with always-visible Home button even when scrolling
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        cornerRadius = 22.dp,
                        tintColor = appearance.secondaryAccent,
                        baseAlpha = 0f,
                        highlightAlpha = 0.56f,
                        borderWidth = 1.0.dp
                    )
            ) {
                AnimatedShimmerSweep(
                    tint = appearance.tertiaryAccent,
                    reduceMotion = settingsReduceMotion,
                    modifier = Modifier.matchParentSize()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .liquidJelly(reduceMotion = settingsReduceMotion, squishAmount = 0.095f)
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(14.dp),
                                cornerRadius = 14.dp,
                                tintColor = appearance.primaryAccent,
                                baseAlpha = 0f,
                                highlightAlpha = 0.62f,
                                borderWidth = 1.05.dp
                            )
                            .clickable(onClick = viewModel::closeSettings)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("settings_back_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Home,
                            contentDescription = "Torna alla Home",
                            tint = appearance.primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Home",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Impostazioni",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "Colori, vetro, notifiche e scuola",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {

            // 1. App & Event Colors Customization Card
            ThemeAndColorsSettingsCard(
                appearance = appearance,
                onSelectThemePreset = viewModel::setThemePreset,
                onSelectCustomPrimary = viewModel::setCustomPrimaryColor,
                onSelectCustomSecondary = viewModel::setCustomSecondaryColor,
                onSelectCategoryColor = viewModel::setCategoryColor,
                onResetColors = viewModel::resetColors
            )

            // 2. Personalization & Performance Card
            PersonalizationSettingsCard(
                appearance = appearance,
                aiCheckEnabled = aiCheckEnabled,
                reduceAnimationsSetting = reduceAnimationsSetting,
                powerStatus = powerStatus,
                onSelectGlassIntensity = viewModel::setGlassIntensity,
                onSelectCalendarDensity = viewModel::setCalendarDensity,
                onSelectDefaultViewMode = viewModel::setDefaultViewMode,
                onToggleShowMonthTitles = viewModel::setShowMonthEventTitles,
                onToggleStartWeekOnSunday = viewModel::setStartWeekOnSunday,
                onToggleAiCheck = viewModel::toggleAiCheck,
                onToggleReduceAnimations = viewModel::setReduceAnimations,
                onToggleAmoledBlack = viewModel::setAmoledBlackEnabled,
                onResetPersonalization = viewModel::resetPersonalization
            )

            // 3. Customizable Default Notification Arrivals Section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(24.dp),
                        cornerRadius = 24.dp,
                        tintColor = appearance.tertiaryAccent,
                        baseAlpha = 0f,
                        highlightAlpha = 0.54f,
                        borderWidth = 1.0.dp
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = appearance.tertiaryAccent
                        )
                        Column {
                            Text(
                                text = "Default arrivo notifiche",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Scegli anticipo e orario per ogni tipo di evento",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    IconButton(
                        onClick = viewModel::resetNotificationDefaults,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .liquidJelly(reduceMotion = settingsReduceMotion, squishAmount = 0.10f)
                            .testTag("reset_notifications_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "Ripristina default notifiche",
                            tint = appearance.tertiaryAccent
                        )
                    }
                }

                // 1. Verifiche e interrogazioni (EXAM)
                CategoryDaysNotificationCard(
                    title = "Verifiche e interrogazioni",
                    subtitle = schedule.reminderSummaryFor(EventCategory.EXAM),
                    icon = Icons.Rounded.Quiz,
                    accent = EventCategory.EXAM.luminousColor(),
                    rules = schedule.effectiveDateAlertRules(EventCategory.EXAM),
                    quickPresets = listOf(14, 7, 5, 3, 2, 1, 0),
                    defaultTime = schedule.notifyTimeFor(EventCategory.EXAM),
                    testTagPrefix = "notif_exam",
                    onUpdateRules = { updatedRules ->
                        viewModel.saveScheduleSettings(
                            schedule.withDateAlertRules(EventCategory.EXAM, updatedRules),
                            if (updatedRules.isEmpty()) "Avvisi verifiche disattivati" else "Preavvisi verifiche aggiornati"
                        )
                    }
                )

                // 2. Compiti (HOMEWORK)
                CategoryDaysNotificationCard(
                    title = "Compiti",
                    subtitle = schedule.reminderSummaryFor(EventCategory.HOMEWORK),
                    icon = Icons.AutoMirrored.Rounded.Assignment,
                    accent = EventCategory.HOMEWORK.luminousColor(),
                    rules = schedule.effectiveDateAlertRules(EventCategory.HOMEWORK),
                    quickPresets = listOf(7, 3, 2, 1, 0),
                    defaultTime = schedule.notifyTimeFor(EventCategory.HOMEWORK),
                    testTagPrefix = "notif_homework",
                    onUpdateRules = { updatedRules ->
                        viewModel.saveScheduleSettings(
                            schedule.withDateAlertRules(EventCategory.HOMEWORK, updatedRules),
                            if (updatedRules.isEmpty()) "Avvisi compiti disattivati" else "Preavvisi compiti aggiornati"
                        )
                    }
                )

                // 3. Compleanni (BIRTHDAY)
                CategoryDaysNotificationCard(
                    title = "Compleanni",
                    subtitle = schedule.reminderSummaryFor(EventCategory.BIRTHDAY),
                    icon = Icons.Rounded.Cake,
                    accent = EventCategory.BIRTHDAY.luminousColor(),
                    rules = schedule.effectiveDateAlertRules(EventCategory.BIRTHDAY),
                    quickPresets = listOf(7, 3, 1, 0),
                    defaultTime = schedule.notifyTimeFor(EventCategory.BIRTHDAY),
                    testTagPrefix = "notif_birthday",
                    onUpdateRules = { updatedRules ->
                        viewModel.saveScheduleSettings(
                            schedule.withDateAlertRules(EventCategory.BIRTHDAY, updatedRules),
                            if (updatedRules.isEmpty()) "Avvisi compleanni disattivati" else "Preavvisi compleanni aggiornati"
                        )
                    }
                )

                // 4. Date & Giornate intere (GENERAL all-day)
                CategoryDaysNotificationCard(
                    title = "Date e giornate intere",
                    subtitle = schedule.reminderSummaryFor(EventCategory.GENERAL, allDay = true),
                    icon = Icons.Rounded.CalendarMonth,
                    accent = EventCategory.GENERAL.luminousColor(),
                    rules = schedule.effectiveDateAlertRules(EventCategory.GENERAL),
                    quickPresets = listOf(7, 3, 1, 0),
                    defaultTime = schedule.notifyTimeFor(EventCategory.GENERAL),
                    testTagPrefix = "notif_dates",
                    onUpdateRules = { updatedRules ->
                        viewModel.saveScheduleSettings(
                            schedule.withDateAlertRules(EventCategory.GENERAL, updatedRules),
                            if (updatedRules.isEmpty()) "Avvisi date disattivati" else "Preavvisi date aggiornati"
                        )
                    }
                )

                // 5. Altri eventi con orario (GENERAL timed)
                TimedEventNotificationCard(
                    rules = schedule.effectiveTimedAlertRules(),
                    pillLabel = schedule.timedSummaryShortForPill(),
                    subtitle = schedule.reminderSummaryFor(EventCategory.GENERAL, allDay = false),
                    onUpdateRules = { updatedRules ->
                        viewModel.saveScheduleSettings(
                            schedule.withTimedAlertRules(updatedRules),
                            if (updatedRules.isEmpty()) "Avvisi eventi con orario disattivati" else "Preavvisi eventi con orario aggiornati"
                        )
                    }
                )

                if (!hasNotificationPermission) {
                    val examAccent = appearance.colorFor(EventCategory.EXAM)
                    GlassPrimaryCtaPill(
                        text = "Concedi permesso notifiche",
                        accent = examAccent,
                        onClick = onRequestNotificationPermission,
                        height = 48.dp,
                        cornerRadius = 16.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassSecondaryCtaPill(
                        text = "Testa Check-in",
                        accent = appearance.tertiaryAccent,
                        onClick = viewModel::sendTestCheckInNotification,
                        height = 44.dp,
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("test_checkin_notif_button")
                    )
                    GlassSecondaryCtaPill(
                        text = "Testa Verifica",
                        accent = appearance.colorFor(EventCategory.EXAM),
                        onClick = viewModel::sendTestExamNotification,
                        height = 44.dp,
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("test_exam_notif_button")
                    )
                }

                // 6. Riepilogo serale e zaino (Evening Digest)
                val digestContext = LocalContext.current
                val digestHour = schedule.eveningDigestHour.toInt().coerceIn(0, 23)
                val digestMinute = schedule.eveningDigestMinute.toInt().coerceIn(0, 59)
                val digestTimeLabel = String.format(java.util.Locale.ITALIAN, "%02d:%02d", digestHour, digestMinute)
                val digestAccent = appearance.secondaryAccent

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            cornerRadius = 18.dp,
                            tintColor = digestAccent,
                            baseAlpha = 0f,
                            highlightAlpha = 0.48f,
                            borderWidth = 0.9.dp
                        )
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = digestAccent
                            )
                            Column {
                                Text(
                                    text = "Riepilogo serale e zaino",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (schedule.eveningDigestEnabled) {
                                        "Ogni sera alle $digestTimeLabel: materie di domani, compiti e verifiche"
                                    } else {
                                        "Disattivato · attivalo per preparare lo zaino la sera"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        Switch(
                            checked = schedule.eveningDigestEnabled,
                            onCheckedChange = { enabled ->
                                viewModel.saveScheduleSettings(
                                    schedule.copy(eveningDigestEnabled = enabled),
                                    if (enabled) "Riepilogo serale attivato ($digestTimeLabel)" else "Riepilogo serale disattivato"
                                )
                            },
                            colors = glassSwitchColors(digestAccent),
                            modifier = Modifier.testTag("toggle_evening_digest")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .liquidJelly(reduceMotion = settingsReduceMotion, squishAmount = 0.08f)
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(14.dp),
                                    cornerRadius = 14.dp,
                                    tintColor = digestAccent,
                                    baseAlpha = 0f,
                                    borderWidth = 0.85.dp
                                )
                                .clickable(enabled = schedule.eveningDigestEnabled) {
                                    TimePickerDialog(
                                        digestContext,
                                        { _, h, m ->
                                            viewModel.saveScheduleSettings(
                                                schedule.copy(
                                                    eveningDigestHour = h.toLong(),
                                                    eveningDigestMinute = m.toLong()
                                                ),
                                                "Orario riepilogo serale: ${String.format("%02d:%02d", h, m)}"
                                            )
                                        },
                                        digestHour,
                                        digestMinute,
                                        true
                                    ).show()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("evening_digest_time_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = "Cambia orario riepilogo serale",
                                tint = if (schedule.eveningDigestEnabled) digestAccent else TextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = "Orario: $digestTimeLabel",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (schedule.eveningDigestEnabled) TextPrimary else TextMuted,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        GlassSecondaryCtaPill(
                            text = "Testa Riepilogo",
                            accent = digestAccent,
                            onClick = viewModel::sendTestEveningDigestNotification,
                            height = 44.dp,
                            cornerRadius = 14.dp,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("test_evening_digest_button")
                        )
                    }
                }

                // 7. Samsung Now Bar & Android 16 Live Updates Card
                val canPromoted = remember(hasNotificationPermission) {
                    LiveNowBarManager.canPostPromotedNotifications(context)
                }
                val nowBarAccent = appearance.skyHighlight
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            cornerRadius = 18.dp,
                            tintColor = nowBarAccent,
                            baseAlpha = 0f,
                            highlightAlpha = 0.50f,
                            borderWidth = 0.9.dp
                        )
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = nowBarAccent
                            )
                            Column {
                                Text(
                                    text = "Samsung Now Bar · Live Updates",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (canPromoted) {
                                        "Timer Focus, verifiche e lezioni in tempo reale su Now Bar"
                                    } else {
                                        "Abilita Notifiche Live in Samsung / Android per la Now Bar"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        Switch(
                            checked = liveNowBarEnabled,
                            onCheckedChange = viewModel::setLiveNowBarEnabled,
                            colors = glassSwitchColors(nowBarAccent),
                            modifier = Modifier.testTag("toggle_live_now_bar")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Lezioni e impegni automatici in Now Bar",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Mostra da solo la lezione o impegno in corso (-10 min)",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = autoLiveLessonsEnabled,
                            onCheckedChange = viewModel::setAutoLiveLessonsEnabled,
                            enabled = liveNowBarEnabled,
                            colors = glassSwitchColors(appearance.tertiaryAccent),
                            modifier = Modifier.testTag("toggle_auto_live_lessons")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassSecondaryCtaPill(
                            text = "Testa Now Bar",
                            accent = nowBarAccent,
                            onClick = {
                                val ok = LiveNowBarManager.showDemoNowBarNotification(context)
                                viewModel.showStatusMessage(
                                    if (ok) "Notifica Live inviata alla Now Bar / barra di stato!"
                                    else "Concedi prima il permesso notifiche."
                                )
                            },
                            height = 42.dp,
                            cornerRadius = 14.dp,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("test_now_bar_button")
                        )
                        GlassSecondaryCtaPill(
                            text = if (canPromoted) "Fissa prossima" else "Configura Samsung",
                            accent = appearance.tertiaryAccent,
                            onClick = {
                                if (!canPromoted) {
                                    LiveNowBarManager.openLiveNotificationSettings(context)
                                } else {
                                    val evs = (eventsState as? UiState.Success)?.data ?: emptyList()
                                    val candidate = LiveNowBarManager.pinCurrentOrNextToNowBar(context, evs, schedule)
                                    viewModel.showStatusMessage(
                                        if (candidate != null) "Now Bar attiva: ${candidate.title}"
                                        else "Nessuna lezione o impegno imminente da fissare."
                                    )
                                }
                            },
                            height = 42.dp,
                            cornerRadius = 14.dp,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("now_bar_action_button")
                        )
                    }
                    if (canPromoted) {
                        Text(
                            text = "Apri impostazioni Live Updates Samsung →",
                            style = MaterialTheme.typography.labelMedium,
                            color = nowBarAccent,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clickable { LiveNowBarManager.openLiveNotificationSettings(context) }
                                .padding(vertical = 2.dp)
                                .testTag("open_samsung_live_settings")
                        )
                    }
                }
            }

            // Modalità Classe "Anti-Distrazione"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        cornerRadius = 22.dp,
                        tintColor = if (classQuietModeEnabled) appearance.tertiaryAccent else appearance.primaryAccent,
                        baseAlpha = if (classQuietModeEnabled) 0.10f else 0f,
                        highlightAlpha = 0.54f,
                        borderWidth = 1.0.dp
                    )
                    .clickable { viewModel.setClassQuietModeEnabled(!classQuietModeEnabled) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = "Modalità Classe «Anti-Distrazione»",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Silenzia automaticamente i promemoria durante le ore di lezione dell'orario (lascia attiva la Now Bar).",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Switch(
                    checked = classQuietModeEnabled,
                    onCheckedChange = viewModel::setClassQuietModeEnabled,
                    colors = glassSwitchColors(appearance.tertiaryAccent),
                    modifier = Modifier.testTag("toggle_class_quiet_mode")
                )
            }

            // Galaxy A36 & One UI Tools Card
            GalaxyOneUiSettingsCard(
                amoledBlackEnabled = appearance.amoledBlackEnabled,
                accent = appearance.primaryAccent,
                tertiaryAccent = appearance.tertiaryAccent,
                onToggleAmoledBlack = viewModel::setAmoledBlackEnabled,
                onStatus = viewModel::showStatusMessage
            )

            // 4. Collapsible School Menu Card (compressed by default with a switch/levetta)
            val reduceMotionCard = LocalLiquidGlassState.current.reduceMotion
            val todayDate by viewModel.currentToday.collectAsStateWithLifecycle()
            val upcomingSkippedDates = remember(schedule.skippedSchoolDates, todayDate) {
                schedule.skippedSchoolDatesList().filter { it >= todayDate }
            }
            val activeSchoolDaysCount = schedule.allDays().count { it.enabled }
            val schoolSummary = buildString {
                append(if (schoolMenuExpanded) "Espanso" else "Compresso")
                append(" · $activeSchoolDaysCount giorni attivi")
                append(if (schedule.dailyCheckInEnabled) " · Check-in ON" else " · Check-in OFF")
                if (upcomingSkippedDates.isNotEmpty()) {
                    append(" · ${upcomingSkippedDates.size} a casa")
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(24.dp),
                        cornerRadius = 24.dp,
                        tintColor = appearance.primaryAccent,
                        baseAlpha = 0f,
                        highlightAlpha = 0.54f,
                        borderWidth = 1.0.dp
                    )
                    .let { if (reduceMotionCard) it else it.animateContentSize() }
                    .padding(16.dp)
                    .testTag("school_menu_card"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidJelly(reduceMotion = reduceMotionCard, squishAmount = 0.045f, enableTilt = false)
                        .clickable { viewModel.setSchoolMenuExpanded(!schoolMenuExpanded) },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.School,
                            contentDescription = null,
                            tint = appearance.primaryAccent
                        )
                        Column {
                            Text(
                                text = "Menu scuola e orario lezioni",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = schoolSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    Switch(
                        checked = schoolMenuExpanded,
                        onCheckedChange = viewModel::setSchoolMenuExpanded,
                        colors = glassSwitchColors(appearance.primaryAccent),
                        modifier = Modifier.testTag("toggle_school_menu_expand")
                    )
                }

                AnimatedVisibility(visible = schoolMenuExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Usato in background per chiederti compiti e verifiche subito dopo la fine delle lezioni (non mostrato nel calendario).",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidJelly(reduceMotion = reduceMotionCard, squishAmount = 0.045f, enableTilt = false)
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(16.dp),
                                    cornerRadius = 16.dp,
                                    tintColor = appearance.tertiaryAccent,
                                    baseAlpha = 0f,
                                    borderWidth = 0.85.dp
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(
                                    text = "Chiedi ogni giorno dopo scuola",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Avviso a fine lezioni per compiti, verifiche o eventi",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Switch(
                                checked = schedule.dailyCheckInEnabled,
                                onCheckedChange = { enabled ->
                                    viewModel.saveScheduleSettings(
                                        schedule.copy(dailyCheckInEnabled = enabled),
                                        if (enabled) "Check-in giornaliero attivato" else "Check-in giornaliero disattivato"
                                    )
                                },
                                colors = glassSwitchColors(appearance.tertiaryAccent),
                                modifier = Modifier.testTag("toggle_daily_checkin")
                            )
                        }

                        if (upcomingSkippedDates.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlassSurface(
                                        shape = RoundedCornerShape(16.dp),
                                        cornerRadius = 16.dp,
                                        tintColor = appearance.secondaryAccent,
                                        baseAlpha = 0f,
                                        borderWidth = 0.85.dp
                                    )
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Giorni a casa da scuola (orario e notifica spenti)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                @OptIn(ExperimentalLayoutApi::class)
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    upcomingSkippedDates.forEach { skippedDate ->
                                        FilterChip(
                                            selected = true,
                                            onClick = { viewModel.restoreSchoolForDate(skippedDate) },
                                            label = { Text(skippedDate.formatItalianDayMonth()) },
                                            trailingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "Riattiva scuola il ${skippedDate.formatItalianShort()}",
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            colors = transparentGlassFilterChipColors(selectedTint = appearance.secondaryAccent),
                                            border = transparentGlassFilterChipBorder(
                                                selected = true,
                                                selectedTint = appearance.secondaryAccent
                                            ),
                                            modifier = Modifier
                                                .liquidJelly(reduceMotion = reduceMotionCard, squishAmount = 0.085f)
                                                .testTag("skipped_school_chip_${skippedDate.toIsoString()}")
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            GlassSecondaryCtaPill(
                                text = "Ripristina orario",
                                accent = appearance.primaryAccent,
                                leadingIcon = Icons.Rounded.RestartAlt,
                                onClick = viewModel::resetDefaultSchedule,
                                height = 40.dp,
                                cornerRadius = 14.dp,
                                modifier = Modifier.testTag("reset_schedule_button")
                            )
                        }

                        val allDays = schedule.allDays()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(18.dp),
                                    cornerRadius = 18.dp,
                                    tintColor = appearance.primaryAccent,
                                    baseAlpha = 0f,
                                    highlightAlpha = 0.45f,
                                    borderWidth = 0.85.dp
                                )
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            allDays.forEachIndexed { idx, day ->
                                DayScheduleRow(
                                    day = day,
                                    accent = appearance.primaryAccent,
                                    onToggle = { enabled ->
                                        viewModel.saveScheduleSettings(
                                            schedule.withDaySchedule(day.copy(enabled = enabled)),
                                            "Orario scolastico salvato"
                                        )
                                    },
                                    onPickStart = {
                                        val current = AppTime.parse(day.startTime) ?: AppTime(8, 15)
                                        TimePickerDialog(
                                            context,
                                            { _, h, m ->
                                                val newStart = AppTime(h, m).formatHHmm()
                                                viewModel.saveScheduleSettings(
                                                    schedule.withDaySchedule(day.copy(startTime = newStart)),
                                                    "Orario scolastico salvato"
                                                )
                                            },
                                            current.hour,
                                            current.minute,
                                            true
                                        ).show()
                                    },
                                    onPickEnd = {
                                        val current = AppTime.parse(day.endTime) ?: AppTime(13, 20)
                                        TimePickerDialog(
                                            context,
                                            { _, h, m ->
                                                val newEnd = AppTime(h, m).formatHHmm()
                                                viewModel.saveScheduleSettings(
                                                    schedule.withDaySchedule(day.copy(endTime = newEnd)),
                                                    "Orario scolastico salvato"
                                                )
                                            },
                                            current.hour,
                                            current.minute,
                                            true
                                        ).show()
                                    }
                                )
                                if (idx < allDays.lastIndex) {
                                    GlassHairlineDivider()
                                }
                            }
                        }
                    }
                }
            }

            // 5. Security & Fingerprint / PIN App Lock Card
            if (appLockManager != null) {
                SecurityLockSettingsCard(
                    appLockManager = appLockManager,
                    onStatus = viewModel::showStatusMessage
                )
            }

            // Account / Local storage card
            var isLinkingGoogle by remember { mutableStateOf(false) }
            var linkGoogleError by remember { mutableStateOf<String?>(null) }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        cornerRadius = 22.dp,
                        tintColor = if (isGuestMode) appearance.tertiaryAccent else appearance.secondaryAccent,
                        baseAlpha = 0f,
                        highlightAlpha = 0.54f,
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
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isGuestMode) {
                            Icon(
                                imageVector = Icons.Rounded.PhoneAndroid,
                                contentDescription = null,
                                tint = appearance.tertiaryAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = if (isGuestMode) {
                                    "Modalità locale (senza account)"
                                } else {
                                    "Account Google sincronizzato"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isGuestMode) appearance.tertiaryAccent else TextMuted
                            )
                            Text(
                                text = if (isGuestMode) {
                                    "Salvato solo sul dispositivo"
                                } else {
                                    userEmail ?: "Utente autenticato"
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    GlassSecondaryCtaPill(
                        text = if (isGuestMode) "Cambia accesso" else "Esci",
                        accent = GlassError,
                        leadingIcon = Icons.AutoMirrored.Rounded.Logout,
                        onClick = onSignOut,
                        height = 42.dp,
                        cornerRadius = 14.dp,
                        modifier = Modifier.testTag("sign_out_button")
                    )
                }

                if (isGuestMode) {
                    Text(
                        text = "Accedi con Google quando vuoi per sincronizzare sul cloud tutti gli eventi già salvati sul telefono.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    if (!linkGoogleError.isNullOrBlank()) {
                        Text(
                            text = linkGoogleError!!,
                            style = MaterialTheme.typography.labelMedium,
                            color = GlassError
                        )
                    }
                    GlassPrimaryCtaPill(
                        text = "Collega account Google",
                        accent = appearance.primaryAccent,
                        isLoading = isLinkingGoogle,
                        enabled = !isLinkingGoogle,
                        onClick = {
                            linkGoogleError = null
                            isLinkingGoogle = true
                            onLinkGoogleAccount(
                                { msg -> linkGoogleError = msg },
                                { isLinkingGoogle = false }
                            )
                        },
                        height = 48.dp,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_link_google_button")
                    )
                }
            }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        AnimatedVisibility(
            visible = statusBanner != null,
            enter = if (settingsReduceMotion) EnterTransition.None else fadeIn() + expandVertically(),
            exit = if (settingsReduceMotion) ExitTransition.None else fadeOut() + shrinkVertically(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 78.dp, start = 20.dp, end = 20.dp)
                .widthIn(max = 600.dp)
        ) {
            statusBanner?.let { msg ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            cornerRadius = 18.dp,
                            tintColor = appearance.tertiaryAccent,
                            baseAlpha = 0.24f,
                            highlightAlpha = 0.68f,
                            borderWidth = 1.05.dp
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryDaysNotificationCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    rules: List<EventAlertRule.DaysBefore>,
    quickPresets: List<Int>,
    defaultTime: AppTime,
    testTagPrefix: String,
    onUpdateRules: (List<EventAlertRule.DaysBefore>) -> Unit
) {
    val context = LocalContext.current
    val appearance = LocalAppAppearance.current
    val reduceMotion = LocalLiquidGlassState.current.reduceMotion

    var expanded by remember(testTagPrefix) { mutableStateOf(false) }
    var editingRuleIndex by remember { mutableStateOf<Int?>(null) }
    var showAddRuleDialog by remember { mutableStateOf(false) }

    val distinctTimes = remember(rules) { rules.map { it.time.formatHHmm() }.distinct() }
    val pillLabel = when {
        rules.isEmpty() -> "Off"
        distinctTimes.size == 1 -> distinctTimes.first()
        else -> "${rules.size} avvisi"
    }

    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 220),
        label = "cat_chevron_rotation"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassPressBounce(reduceMotion = reduceMotion, pressedScale = 0.985f)
            .liquidGlassSurface(
                shape = RoundedCornerShape(18.dp),
                cornerRadius = 18.dp,
                tintColor = accent,
                baseAlpha = 0f,
                highlightAlpha = 0.48f,
                borderWidth = 0.85.dp
            )
            .let { if (reduceMotion) it else it.animateContentSize() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .glassPressBounce(reduceMotion = reduceMotion, pressedScale = 0.92f)
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(12.dp),
                            cornerRadius = 12.dp,
                            tintColor = accent,
                            baseAlpha = 0f,
                            highlightAlpha = 0.50f,
                            borderWidth = 0.85.dp
                        )
                        .clickable {
                            if (rules.isEmpty()) {
                                showAddRuleDialog = true
                            } else if (distinctTimes.size == 1) {
                                val current = rules.first().time
                                TimePickerDialog(
                                    context,
                                    { _, h, m ->
                                        val nextTime = AppTime(h, m)
                                        onUpdateRules(rules.map { it.copy(time = nextTime) })
                                    },
                                    current.hour,
                                    current.minute,
                                    true
                                ).show()
                            } else {
                                expanded = !expanded
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("${testTagPrefix}_time_pill"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = "Orari preavviso $title",
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = pillLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                }

                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("${testTagPrefix}_expand_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Comprimi opzioni $title" else "Espandi opzioni $title",
                        tint = TextSecondary,
                        modifier = Modifier.graphicsLayer { rotationZ = chevronRotation }
                    )
                }
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (rules.isEmpty()) {
                    Text(
                        text = "Nessun preavviso attivo. Aggiungine uno qualsiasi o scegli un preset rapido.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(14.dp),
                                cornerRadius = 14.dp,
                                tintColor = accent,
                                baseAlpha = 0f,
                                highlightAlpha = 0.42f,
                                borderWidth = 0.8.dp
                            )
                            .padding(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        rules.forEachIndexed { index, rule ->
                            val dayText = when (rule.days) {
                                0 -> "Stesso giorno"
                                1 -> "1 giorno prima"
                                else -> "${rule.days} giorni prima"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.04f, enableTilt = false)
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clickable { editingRuleIndex = index }
                                        .padding(vertical = 4.dp)
                                        .testTag("${testTagPrefix}_rule_edit_$index"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = dayText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Box(
                                        modifier = Modifier
                                            .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.10f)
                                            .liquidGlassSurface(
                                                shape = RoundedCornerShape(8.dp),
                                                cornerRadius = 8.dp,
                                                tintColor = accent,
                                                baseAlpha = 0f,
                                                highlightAlpha = 0.46f,
                                                borderWidth = 0.8.dp
                                            )
                                            .clickable {
                                                TimePickerDialog(
                                                    context,
                                                    { _, h, m ->
                                                        val updated = rules.toMutableList()
                                                        updated[index] = rule.copy(time = AppTime(h, m))
                                                        onUpdateRules(updated)
                                                    },
                                                    rule.time.hour,
                                                    rule.time.minute,
                                                    true
                                                ).show()
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                            .testTag("${testTagPrefix}_rule_time_$index")
                                    ) {
                                        Text(
                                            text = rule.time.formatHHmm(),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = accent,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        onUpdateRules(rules.filterIndexed { i, _ -> i != index })
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.10f)
                                        .testTag("${testTagPrefix}_rule_delete_$index")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Rimuovi preavviso $dayText",
                                        tint = TextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (index < rules.lastIndex) {
                                GlassHairlineDivider()
                            }
                        }
                    }
                }

                // Add unlimited pre-alert button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.08f)
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(12.dp),
                            cornerRadius = 12.dp,
                            tintColor = accent,
                            baseAlpha = 0f,
                            highlightAlpha = 0.56f,
                            borderWidth = 0.95.dp
                        )
                        .clickable { showAddRuleDialog = true }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("${testTagPrefix}_add_rule_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = "Aggiungi preavviso (giorni e ora)",
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Quick preset toggle chips
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickPresets.forEach { offset ->
                        val active = rules.any { it.days == offset }
                        val label = when (offset) {
                            0 -> "Stesso giorno"
                            1 -> "1g prima"
                            7 -> "1 sett."
                            14 -> "2 sett."
                            else -> "${offset}g"
                        }
                        FilterChip(
                            selected = active,
                            onClick = {
                                val updated = if (active) {
                                    rules.filterNot { it.days == offset }
                                } else {
                                    rules + EventAlertRule.DaysBefore(offset, defaultTime)
                                }
                                onUpdateRules(updated)
                            },
                            label = { Text(label) },
                            colors = transparentGlassFilterChipColors(selectedTint = accent),
                            border = transparentGlassFilterChipBorder(
                                selected = active,
                                selectedTint = accent
                            ),
                            modifier = Modifier
                                .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.085f)
                                .testTag("${testTagPrefix}_day_$offset")
                        )
                    }
                    FilterChip(
                        selected = rules.isEmpty(),
                        onClick = { onUpdateRules(emptyList()) },
                        label = { Text("Disattiva tutto") },
                        colors = transparentGlassFilterChipColors(
                            selectedTint = GlassError,
                            unselectedLabelColor = TextMuted
                        ),
                        border = transparentGlassFilterChipBorder(
                            selected = rules.isEmpty(),
                            selectedTint = GlassError
                        ),
                        modifier = Modifier
                            .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.085f)
                            .testTag("${testTagPrefix}_day_off")
                    )
                }
            }
        }
    }

    val editIndex = editingRuleIndex
    val editingRule = editIndex?.let { rules.getOrNull(it) }
    if (showAddRuleDialog || editingRule != null) {
        DateAlertRuleDialog(
            title = title,
            accent = accent,
            initialDays = editingRule?.days ?: 3,
            initialTime = editingRule?.time ?: defaultTime,
            isEditing = editingRule != null,
            onDismiss = {
                showAddRuleDialog = false
                editingRuleIndex = null
            },
            onConfirm = { newDays, newTime ->
                val newRule = EventAlertRule.DaysBefore(newDays, newTime)
                val updated = if (editIndex != null && editIndex in rules.indices) {
                    rules.toMutableList().apply { set(editIndex, newRule) }
                } else {
                    rules + newRule
                }
                showAddRuleDialog = false
                editingRuleIndex = null
                onUpdateRules(updated)
            }
        )
    }
}

@Composable
private fun DateAlertRuleDialog(
    title: String,
    accent: Color,
    initialDays: Int,
    initialTime: AppTime,
    isEditing: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Int, AppTime) -> Unit
) {
    val context = LocalContext.current
    val appearance = LocalAppAppearance.current
    var daysText by remember(initialDays, isEditing) { mutableStateOf(initialDays.toString()) }
    var pickedTime by remember(initialTime, isEditing) { mutableStateOf(initialTime) }
    val parsedDays = daysText.trim().toIntOrNull()
    val isValid = parsedDays != null && parsedDays in 0..EventAlertRule.MAX_DAYS_BEFORE

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        containerColor = appearance.backgroundElevated.copy(alpha = 0.96f),
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = { Text(if (isEditing) "Modifica preavviso · $title" else "Nuovo preavviso · $title") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Imposta qualsiasi anticipo (da 0 a 365 giorni) e l'orario preciso della notifica. Puoi aggiungere più orari anche nello stesso giorno.",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = daysText,
                    onValueChange = { raw ->
                        if (raw.length <= 3 && raw.all { it.isDigit() }) {
                            daysText = raw
                        }
                    },
                    singleLine = true,
                    label = { Text("Giorni prima (0 = stesso giorno, max 365)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        focusedLabelColor = accent,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_days_input")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .liquidJelly(squishAmount = 0.08f)
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(12.dp),
                            cornerRadius = 12.dp,
                            tintColor = accent,
                            baseAlpha = 0f
                        )
                        .clickable {
                            TimePickerDialog(
                                context,
                                { _, h, m -> pickedTime = AppTime(h, m) },
                                pickedTime.hour,
                                pickedTime.minute,
                                true
                            ).show()
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("custom_days_time_picker"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = "Orario notifica",
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Orario notifica",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = pickedTime.formatHHmm(),
                        style = MaterialTheme.typography.titleMedium,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (parsedDays != null) {
                        onConfirm(parsedDays.coerceIn(0, EventAlertRule.MAX_DAYS_BEFORE), pickedTime)
                    }
                },
                enabled = isValid,
                modifier = Modifier.testTag("custom_days_confirm_button")
            ) {
                Text(
                    text = if (isEditing) "Salva" else "Aggiungi",
                    color = if (isValid) accent else TextMuted,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annulla", color = TextSecondary)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimedEventNotificationCard(
    rules: List<EventAlertRule.MinutesBefore>,
    pillLabel: String,
    subtitle: String,
    onUpdateRules: (List<EventAlertRule.MinutesBefore>) -> Unit
) {
    val appearance = LocalAppAppearance.current
    val accent = appearance.primaryAccent
    val presets = listOf(
        0 to "All'ora esatta",
        10 to "10 min prima",
        15 to "15 min prima",
        30 to "30 min prima",
        60 to "1 ora prima",
        120 to "2 ore prima",
        1440 to "1g prima"
    )
    var expanded by remember { mutableStateOf(false) }
    var editingRuleIndex by remember { mutableStateOf<Int?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    val reduceMotion = LocalLiquidGlassState.current.reduceMotion

    val timedChevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 220),
        label = "timed_chevron_rotation"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassPressBounce(reduceMotion = reduceMotion, pressedScale = 0.985f)
            .liquidGlassSurface(
                shape = RoundedCornerShape(18.dp),
                cornerRadius = 18.dp,
                tintColor = accent,
                baseAlpha = 0f,
                highlightAlpha = 0.48f,
                borderWidth = 0.85.dp
            )
            .let { if (reduceMotion) it else it.animateContentSize() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.EventNote,
                    contentDescription = "Altri eventi con orario",
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "Altri eventi con orario",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .glassPressBounce(reduceMotion = reduceMotion, pressedScale = 0.94f)
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(12.dp),
                            cornerRadius = 12.dp,
                            tintColor = accent,
                            baseAlpha = 0f,
                            highlightAlpha = 0.50f,
                            borderWidth = 0.85.dp
                        )
                        .clickable { showAddDialog = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("notif_timed_custom_pill"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = "Aggiungi anticipo evento con orario",
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = pillLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                }

                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("notif_timed_expand_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Comprimi opzioni orario" else "Espandi opzioni orario",
                        tint = TextSecondary,
                        modifier = Modifier.graphicsLayer { rotationZ = timedChevronRotation }
                    )
                }
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (rules.isEmpty()) {
                    Text(
                        text = "Nessun preavviso attivo per eventi con orario.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(14.dp),
                                cornerRadius = 14.dp,
                                tintColor = accent,
                                baseAlpha = 0f,
                                highlightAlpha = 0.42f,
                                borderWidth = 0.8.dp
                            )
                            .padding(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        rules.forEachIndexed { index, rule ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.04f, enableTilt = false)
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clickable { editingRuleIndex = index }
                                        .padding(vertical = 4.dp)
                                        .testTag("notif_timed_rule_edit_$index"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = rule.formatItalian(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        onUpdateRules(rules.filterIndexed { i, _ -> i != index })
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.10f)
                                        .testTag("notif_timed_rule_delete_$index")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Rimuovi preavviso ${rule.formatItalian()}",
                                        tint = TextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (index < rules.lastIndex) {
                                GlassHairlineDivider()
                            }
                        }
                    }
                }

                // Add unlimited timed pre-alert button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.08f)
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(12.dp),
                            cornerRadius = 12.dp,
                            tintColor = accent,
                            baseAlpha = 0f,
                            highlightAlpha = 0.56f,
                            borderWidth = 0.95.dp
                        )
                        .clickable { showAddDialog = true }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("notif_timed_add_rule_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = "Aggiungi preavviso (minuti, ore o giorni)",
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { (mins, label) ->
                        val active = rules.any { it.minutes == mins }
                        FilterChip(
                            selected = active,
                            onClick = {
                                val updated = if (active) {
                                    rules.filterNot { it.minutes == mins }
                                } else {
                                    rules + EventAlertRule.MinutesBefore(mins)
                                }
                                onUpdateRules(updated)
                            },
                            label = { Text(label) },
                            colors = transparentGlassFilterChipColors(selectedTint = accent),
                            border = transparentGlassFilterChipBorder(
                                selected = active,
                                selectedTint = accent
                            ),
                            modifier = Modifier
                                .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.085f)
                                .testTag("notif_timed_$mins")
                        )
                    }
                    FilterChip(
                        selected = rules.isEmpty(),
                        onClick = { onUpdateRules(emptyList()) },
                        label = { Text("Disattiva tutto") },
                        colors = transparentGlassFilterChipColors(
                            selectedTint = GlassError,
                            unselectedLabelColor = TextMuted
                        ),
                        border = transparentGlassFilterChipBorder(
                            selected = rules.isEmpty(),
                            selectedTint = GlassError
                        ),
                        modifier = Modifier
                            .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.085f)
                            .testTag("notif_timed_-1")
                    )
                }
            }
        }
    }

    val editIndex = editingRuleIndex
    val editingRule = editIndex?.let { rules.getOrNull(it) }
    if (showAddDialog || editingRule != null) {
        CustomTimedAlertDialog(
            initialMinutes = editingRule?.minutes ?: 45,
            isEditing = editingRule != null,
            accent = accent,
            onDismiss = {
                showAddDialog = false
                editingRuleIndex = null
            },
            onConfirm = { newMinutes ->
                val newRule = EventAlertRule.MinutesBefore(newMinutes)
                val updated = if (editIndex != null && editIndex in rules.indices) {
                    rules.toMutableList().apply { set(editIndex, newRule) }
                } else {
                    rules + newRule
                }
                showAddDialog = false
                editingRuleIndex = null
                onUpdateRules(updated)
            }
        )
    }
}

private enum class TimedAlertUnit {
    MINUTES,
    HOURS,
    DAYS
}

@Composable
private fun CustomTimedAlertDialog(
    initialMinutes: Int,
    isEditing: Boolean,
    accent: Color,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val appearance = LocalAppAppearance.current
    val initialUnit = when {
        initialMinutes > 0 && initialMinutes % 1440 == 0 -> TimedAlertUnit.DAYS
        initialMinutes > 0 && initialMinutes % 60 == 0 -> TimedAlertUnit.HOURS
        else -> TimedAlertUnit.MINUTES
    }
    var selectedUnit by remember(initialMinutes, isEditing) { mutableStateOf(initialUnit) }
    var textValue by remember(initialMinutes, isEditing) {
        val defaultVal = when (initialUnit) {
            TimedAlertUnit.DAYS -> (initialMinutes / 1440).toString()
            TimedAlertUnit.HOURS -> (initialMinutes / 60).toString()
            TimedAlertUnit.MINUTES -> initialMinutes.coerceAtLeast(0).toString()
        }
        mutableStateOf(defaultVal)
    }

    val numeric = textValue.trim().toIntOrNull()
    val resolvedMinutes: Int? = when {
        numeric == null -> null
        selectedUnit == TimedAlertUnit.DAYS ->
            if (numeric in 1..365) (numeric * 1440).coerceIn(0, EventAlertRule.MAX_MINUTES_BEFORE) else null
        selectedUnit == TimedAlertUnit.HOURS ->
            if (numeric in 1..8760) (numeric * 60).coerceIn(0, EventAlertRule.MAX_MINUTES_BEFORE) else null
        else ->
            if (numeric in 0..EventAlertRule.MAX_MINUTES_BEFORE) numeric else null
    }
    val isValid = resolvedMinutes != null

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        containerColor = appearance.backgroundElevated.copy(alpha = 0.96f),
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = { Text(if (isEditing) "Modifica preavviso" else "Nuovo preavviso") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Scegli con quanti minuti, ore o giorni di anticipo ricevere la notifica (0 minuti = all'ora esatta, fino a 365 giorni).",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = selectedUnit == TimedAlertUnit.MINUTES,
                        onClick = { selectedUnit = TimedAlertUnit.MINUTES },
                        label = { Text("Minuti") },
                        colors = transparentGlassFilterChipColors(selectedTint = accent),
                        border = transparentGlassFilterChipBorder(
                            selected = selectedUnit == TimedAlertUnit.MINUTES,
                            selectedTint = accent
                        ),
                        modifier = Modifier
                            .liquidJelly(squishAmount = 0.085f)
                            .testTag("custom_timed_unit_minutes")
                    )
                    FilterChip(
                        selected = selectedUnit == TimedAlertUnit.HOURS,
                        onClick = { selectedUnit = TimedAlertUnit.HOURS },
                        label = { Text("Ore") },
                        colors = transparentGlassFilterChipColors(selectedTint = accent),
                        border = transparentGlassFilterChipBorder(
                            selected = selectedUnit == TimedAlertUnit.HOURS,
                            selectedTint = accent
                        ),
                        modifier = Modifier
                            .liquidJelly(squishAmount = 0.085f)
                            .testTag("custom_timed_unit_hours")
                    )
                    FilterChip(
                        selected = selectedUnit == TimedAlertUnit.DAYS,
                        onClick = { selectedUnit = TimedAlertUnit.DAYS },
                        label = { Text("Giorni") },
                        colors = transparentGlassFilterChipColors(selectedTint = accent),
                        border = transparentGlassFilterChipBorder(
                            selected = selectedUnit == TimedAlertUnit.DAYS,
                            selectedTint = accent
                        ),
                        modifier = Modifier
                            .liquidJelly(squishAmount = 0.085f)
                            .testTag("custom_timed_unit_days")
                    )
                }
                OutlinedTextField(
                    value = textValue,
                    onValueChange = { raw ->
                        if (raw.length <= 6 && raw.all { it.isDigit() }) {
                            textValue = raw
                        }
                    },
                    singleLine = true,
                    label = {
                        Text(
                            when (selectedUnit) {
                                TimedAlertUnit.MINUTES -> "Minuti prima (0–525600)"
                                TimedAlertUnit.HOURS -> "Ore prima (1–8760)"
                                TimedAlertUnit.DAYS -> "Giorni prima (1–365)"
                            }
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        focusedLabelColor = accent,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_timed_value_input")
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { resolvedMinutes?.let(onConfirm) },
                enabled = isValid,
                modifier = Modifier.testTag("custom_timed_confirm_button")
            ) {
                Text(
                    text = if (isEditing) "Salva" else "Aggiungi",
                    color = if (isValid) accent else TextMuted,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annulla", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun DayScheduleRow(
    day: DaySchedule,
    accent: Color,
    onToggle: (Boolean) -> Unit,
    onPickStart: () -> Unit,
    onPickEnd: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = AppDate.italianDayShort(day.dayOfWeek),
            style = MaterialTheme.typography.titleMedium,
            color = if (day.enabled) TextPrimary else TextMuted,
            modifier = Modifier.widthIn(min = 42.dp)
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TimePill(
                text = day.startTime,
                enabled = day.enabled,
                accent = accent,
                onClick = onPickStart
            )
            Text("–", color = TextMuted)
            TimePill(
                text = day.endTime,
                enabled = day.enabled,
                accent = accent,
                onClick = onPickEnd
            )
        }

        Switch(
            checked = day.enabled,
            onCheckedChange = onToggle,
            colors = glassSwitchColors(accent)
        )
    }
}

@Composable
private fun TimePill(
    text: String,
    enabled: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .liquidJelly(squishAmount = 0.095f)
            .liquidGlassSurface(
                shape = RoundedCornerShape(10.dp),
                cornerRadius = 10.dp,
                tintColor = if (enabled) accent else TextMuted,
                baseAlpha = 0f,
                highlightAlpha = if (enabled) 0.48f else 0.25f,
                borderWidth = 0.85.dp
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) TextPrimary else TextMuted
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SecurityLockSettingsCard(
    appLockManager: AppLockManager,
    onStatus: (String) -> Unit
) {
    val context = LocalContext.current
    val appearance = LocalAppAppearance.current
    val lockMode by appLockManager.lockModeFlow.collectAsStateWithLifecycle()
    val biometricEnabled by appLockManager.biometricEnabledFlow.collectAsStateWithLifecycle()
    val hasPin by appLockManager.hasPinFlow.collectAsStateWithLifecycle()
    val canBiometric = remember { AppLockManager.canUseBiometricOrDeviceCredential(context) }

    var showPinDialog by remember { mutableStateOf(false) }
    var newPinInput by remember { mutableStateOf("") }
    var pinDialogError by remember { mutableStateOf<String?>(null) }

    val accent = appearance.secondaryAccent
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = RoundedCornerShape(24.dp),
                cornerRadius = 24.dp,
                tintColor = accent,
                baseAlpha = 0f,
                highlightAlpha = 0.54f,
                borderWidth = 1.0.dp
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = accent
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Sicurezza · Impronta Digitale e PIN",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = lockMode.descriptionItalian,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AppLockMode.entries.forEach { mode ->
                val selected = lockMode == mode
                FilterChip(
                    selected = selected,
                    onClick = {
                        if (mode != AppLockMode.OFF && !hasPin && (!biometricEnabled || !canBiometric)) {
                            onStatus("Imposta prima un PIN a 4 cifre o abilita l'impronta sul telefono")
                            showPinDialog = true
                        } else {
                            appLockManager.setLockMode(mode)
                            onStatus("Blocco app: ${mode.labelItalian}")
                        }
                    },
                    label = { Text(mode.labelItalian) },
                    colors = transparentGlassFilterChipColors(selectedTint = accent),
                    border = transparentGlassFilterChipBorder(
                        selected = selected,
                        selectedTint = accent
                    ),
                    modifier = Modifier.testTag("lock_mode_${mode.name}")
                )
            }
        }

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
                    imageVector = Icons.Rounded.Fingerprint,
                    contentDescription = null,
                    tint = if (canBiometric) appearance.tertiaryAccent else TextMuted,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "Sblocco con impronta / blocco schermo",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = if (canBiometric) {
                            "Sensore impronta Samsung / credenziali pronto"
                        } else {
                            "Nessuna impronta o blocco configurato su Android"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
            Switch(
                checked = biometricEnabled && canBiometric,
                enabled = canBiometric,
                onCheckedChange = { enabled ->
                    appLockManager.setBiometricEnabled(enabled)
                    onStatus(if (enabled) "Sblocco biometrico attivato" else "Sblocco biometrico disattivato")
                },
                colors = glassSwitchColors(appearance.tertiaryAccent),
                modifier = Modifier.testTag("toggle_biometric_lock")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassSecondaryCtaPill(
                text = if (hasPin) "Cambia PIN 4 cifre" else "Imposta PIN 4 cifre",
                accent = accent,
                onClick = {
                    newPinInput = ""
                    pinDialogError = null
                    showPinDialog = true
                },
                height = 42.dp,
                cornerRadius = 14.dp,
                modifier = Modifier
                    .weight(1f)
                    .testTag("configure_pin_button")
            )
            if (hasPin) {
                GlassSecondaryCtaPill(
                    text = "Rimuovi PIN",
                    accent = GlassError,
                    onClick = {
                        appLockManager.clearPin()
                        if (!biometricEnabled || !canBiometric) {
                            appLockManager.setLockMode(AppLockMode.OFF)
                        }
                        onStatus("PIN rimosso")
                    },
                    height = 42.dp,
                    cornerRadius = 14.dp,
                    modifier = Modifier
                        .weight(0.75f)
                        .testTag("clear_pin_button")
                )
            }
        }
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = appearance.backgroundElevated.copy(alpha = 0.96f),
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text(if (hasPin) "Cambia PIN a 4 cifre" else "Nuovo PIN a 4 cifre") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Serve come sblocco di riserva insieme all'impronta digitale.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = newPinInput,
                        onValueChange = { raw ->
                            if (raw.length <= 4 && raw.all { it.isDigit() }) {
                                newPinInput = raw
                                pinDialogError = null
                            }
                        },
                        singleLine = true,
                        label = { Text("Inserisci 4 cifre") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accent,
                            focusedLabelColor = accent,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_pin_input")
                    )
                    pinDialogError?.let { err ->
                        Text(text = err, style = MaterialTheme.typography.bodySmall, color = GlassError)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (appLockManager.setPin(newPinInput)) {
                            if (lockMode == AppLockMode.OFF) {
                                appLockManager.setLockMode(AppLockMode.SENSITIVE_ONLY)
                            }
                            showPinDialog = false
                            onStatus("PIN salvato · Protezione attiva")
                        } else {
                            pinDialogError = "Inserisci esattamente 4 cifre."
                        }
                    },
                    modifier = Modifier.testTag("settings_pin_save_button")
                ) {
                    Text("Salva PIN", color = appearance.tertiaryAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) {
                    Text("Annulla", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun GalaxyOneUiSettingsCard(
    amoledBlackEnabled: Boolean,
    accent: Color,
    tertiaryAccent: Color,
    onToggleAmoledBlack: (Boolean) -> Unit,
    onStatus: (String) -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = RoundedCornerShape(24.dp),
                cornerRadius = 24.dp,
                tintColor = accent,
                baseAlpha = 0f,
                highlightAlpha = 0.52f,
                borderWidth = 1.0.dp
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.PhoneAndroid,
                contentDescription = null,
                tint = accent
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Galaxy A36 · Samsung One UI",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Pannello Rapido, Nero Super AMOLED, Routine e Multi-finestra 120Hz",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // Quick Settings Tiles
        Text(
            text = "Pulsanti Pannello Rapido Samsung",
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassSecondaryCtaPill(
                text = "+ Tile Focus",
                accent = accent,
                leadingIcon = Icons.Rounded.Widgets,
                onClick = {
                    OneUiQuickTileHelper.requestAddFocusTile(context) { msg -> onStatus(msg) }
                },
                height = 42.dp,
                cornerRadius = 14.dp,
                modifier = Modifier
                    .weight(1f)
                    .testTag("add_qs_tile_focus_button")
            )
            GlassSecondaryCtaPill(
                text = "+ Tile Now Bar",
                accent = tertiaryAccent,
                leadingIcon = Icons.Rounded.Bolt,
                onClick = {
                    OneUiQuickTileHelper.requestAddNowBarTile(context) { msg -> onStatus(msg) }
                },
                height = 42.dp,
                cornerRadius = 14.dp,
                modifier = Modifier
                    .weight(1f)
                    .testTag("add_qs_tile_now_bar_button")
            )
        }

        GlassHairlineDivider()

        // Pure AMOLED Black quick switch
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DarkMode,
                    contentDescription = null,
                    tint = tertiaryAccent,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "Nero puro Super AMOLED (#000000)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Spegne i pixel neri sullo schermo AMOLED dell'A36",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
            Switch(
                checked = amoledBlackEnabled,
                onCheckedChange = onToggleAmoledBlack,
                colors = glassSwitchColors(tertiaryAccent),
                modifier = Modifier.testTag("galaxy_toggle_amoled_black")
            )
        }

        GlassHairlineDivider()

        // Modes & Routines + Shortcuts
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "Modalità e Routine · Scorciatoie icona",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Tieni premuta l'icona app o seleziona SmartCalendar in Routine (Focus 25m, Fissa Now Bar)",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
        GlassSecondaryCtaPill(
            text = "Apri Modalità e Routine Samsung",
            accent = accent,
            onClick = {
                val routinesIntent = context.packageManager
                    .getLaunchIntentForPackage("com.samsung.android.app.routines")
                    ?.apply { addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK) }
                if (routinesIntent != null && runCatching { context.startActivity(routinesIntent) }.isSuccess) {
                    onStatus("Scegli \"Apri app\" o un'azione rapida di SmartCalendar.")
                } else {
                    onStatus("Apri Impostazioni telefono -> Modalità e Routine -> Aggiungi azione -> SmartCalendar.")
                }
            },
            height = 42.dp,
            cornerRadius = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("open_samsung_routines_button")
        )
    }
}


