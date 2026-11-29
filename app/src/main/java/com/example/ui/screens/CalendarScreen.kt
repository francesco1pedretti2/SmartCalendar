package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.ViewDay
import androidx.compose.material3.Badge
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppLockMode
import com.example.data.StudyToolsStore
import com.example.domain.ParsedEventDraft
import com.example.domain.ProfessionalToolsEngine
import com.example.domain.SmartEventParser
import com.example.model.AppDate
import com.example.model.AppTime
import com.example.model.CalendarEvent
import com.example.model.EventCategory
import com.example.model.SchoolScheduleSettings
import com.example.model.UiState
import com.example.notifications.LiveNowBarManager
import com.example.ui.AiCheckState
import com.example.ui.CalendarViewMode
import com.example.ui.CalendarViewModel
import com.example.ui.EventShareHelper
import com.example.ui.ImportExportTab
import com.example.ui.rememberVoiceInputController
import com.example.ui.components.AnimatedShimmerSweep
import com.example.ui.components.AuroraWaveGraphic
import com.example.ui.components.CrystalEmptyDayIllustration
import com.example.ui.components.GlassBreathingAura
import com.example.ui.components.GlassPulseBarIndicator
import com.example.ui.components.GlassWaveBarsIndicator
import com.example.ui.components.GlitchText
import com.example.ui.components.LiquidGlassOverlayBox
import com.example.ui.components.LocalLiquidGlassState
import com.example.ui.components.animatedGlassBlur
import com.example.ui.components.liquidGlassSurface
import com.example.ui.components.liquidJelly
import com.example.ui.components.luminousColor
import com.example.ui.components.transparentGlassFilterChipBorder
import com.example.ui.components.transparentGlassFilterChipColors
import com.example.ui.theme.GlassError
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun CalendarScreen(
    viewModel: CalendarViewModel,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    appLockMode: AppLockMode = AppLockMode.OFF,
    isSensitiveUnlocked: Boolean = true,
    onRequireSensitiveUnlock: (() -> Unit) -> Unit = { it() }
) {
    val eventsState by viewModel.eventsState.collectAsStateWithLifecycle()
    val schedule by viewModel.scheduleState.collectAsStateWithLifecycle()
    val selectedDate by viewModel.selectedDate.collectAsStateWithLifecycle()
    val visibleMonth by viewModel.visibleMonth.collectAsStateWithLifecycle()
    val periodNavDirection by viewModel.periodNavDirection.collectAsStateWithLifecycle()
    val viewMode by viewModel.calendarViewMode.collectAsStateWithLifecycle()
    val showCheckIn by viewModel.showCheckInSheet.collectAsStateWithLifecycle()
    val showDiaryScanner by viewModel.showDiaryScanner.collectAsStateWithLifecycle()
    val showTimetableSheet by viewModel.showTimetableSheet.collectAsStateWithLifecycle()
    val studyReviewPrefill by viewModel.studyReviewPrefill.collectAsStateWithLifecycle()
    val focusSessions by viewModel.focusSessionsState.collectAsStateWithLifecycle()
    val studyNotes by viewModel.studyNotesState.collectAsStateWithLifecycle()
    val subjectMaterials by viewModel.subjectMaterialsState.collectAsStateWithLifecycle()
    val focusTimerPrefill by viewModel.focusTimerPrefill.collectAsStateWithLifecycle()
    val showStudyPlannerSheet by viewModel.showStudyPlannerSheet.collectAsStateWithLifecycle()
    val studyPlannerPrefillEvent by viewModel.studyPlannerPrefillEvent.collectAsStateWithLifecycle()
    val showQuickNotesSheet by viewModel.showQuickNotesSheet.collectAsStateWithLifecycle()
    val showPdfExportSheet by viewModel.showPdfExportSheet.collectAsStateWithLifecycle()
    val showSubjectArchiveSheet by viewModel.showSubjectArchiveSheet.collectAsStateWithLifecycle()
    val showClassmateShareSheet by viewModel.showClassmateShareSheet.collectAsStateWithLifecycle()
    val oralSimulatorPrefill by viewModel.oralSimulatorPrefill.collectAsStateWithLifecycle()
    val showBellSprintSheet by viewModel.showBellSprintSheet.collectAsStateWithLifecycle()
    val showAttendanceSheet by viewModel.showAttendanceSheet.collectAsStateWithLifecycle()
    val showRegisterPhotoImportSheet by viewModel.showRegisterPhotoImportSheet.collectAsStateWithLifecycle()
    val attendanceRecords by viewModel.attendanceRecordsState.collectAsStateWithLifecycle()
    val annualSchoolHours by viewModel.annualSchoolHoursState.collectAsStateWithLifecycle()
    val importExportTab by viewModel.importExportTab.collectAsStateWithLifecycle()
    val exportPreselectedIds by viewModel.exportPreselectedIds.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val openEditorFromWidget by viewModel.openEditorFromWidgetSignal.collectAsStateWithLifecycle()

    val guardSensitive: (() -> Unit) -> Unit = { action ->
        if (appLockMode == AppLockMode.SENSITIVE_ONLY && !isSensitiveUnlocked) {
            onRequireSensitiveUnlock(action)
        } else {
            action()
        }
    }

    val context = LocalContext.current
    var editorTargetEvent by remember { mutableStateOf<CalendarEvent?>(null) }
    var showManualEditor by remember { mutableStateOf(false) }
    var selectedEventIds by remember { mutableStateOf(emptySet<String>()) }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    LaunchedEffect(openEditorFromWidget) {
        if (openEditorFromWidget) {
            editorTargetEvent = null
            showManualEditor = true
            viewModel.consumeWidgetEditorSignal()
        }
    }

    LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            delay(3200)
            viewModel.clearStatusBanner()
        }
    }

    val allEvents = (eventsState as? UiState.Success)?.data ?: emptyList()

    LaunchedEffect(allEvents) {
        if (selectedEventIds.isNotEmpty()) {
            val validIds = allEvents.mapTo(HashSet(allEvents.size)) { it.id }
            val filtered = selectedEventIds.intersect(validIds)
            if (filtered != selectedEventIds) {
                selectedEventIds = filtered
            }
        }
    }

    val selectedDayEvents = remember(allEvents, selectedDate) {
        allEvents
            .filter { it.occursOn(selectedDate) }
            .sortedWith(
                compareByDescending<CalendarEvent> { it.allDay }
                    .thenBy { it.startTime ?: "00:00" }
            )
    }

    val today by viewModel.currentToday.collectAsStateWithLifecycle()
    val upcomingEvents = remember(allEvents, today) {
        allEvents
            .filter { !it.completed && it.endAppDate >= today }
            .sortedWith(
                compareBy<CalendarEvent> { it.startDate }
                    .thenByDescending { it.allDay }
                    .thenBy { it.startTime ?: "00:00" }
                    .thenBy { it.title }
            )
    }
    val isAtToday = selectedDate == today &&
        visibleMonth.first == today.year &&
        visibleMonth.second == today.month

    val isSelectionMode = selectedEventIds.isNotEmpty()
    val toggleEventSelection: (String) -> Unit = { eventId ->
        if (eventId.isNotBlank()) {
            selectedEventIds = if (eventId in selectedEventIds) {
                selectedEventIds - eventId
            } else {
                selectedEventIds + eventId
            }
        }
    }

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    BackHandler(enabled = isSelectionMode && !drawerState.isOpen) {
        selectedEventIds = emptySet()
    }

    BackHandler(
        enabled = (viewMode == CalendarViewMode.SEARCH_STATS || viewMode == CalendarViewMode.GRADES) &&
            !drawerState.isOpen &&
            !isSelectionMode
    ) {
        viewModel.setCalendarViewMode(CalendarViewMode.MONTH)
    }

    val dueFlashcardsCount = remember(studyNotes, today) {
        ProfessionalToolsEngine.dueFlashcards(studyNotes, today).size
    }
    val attendanceSummary = remember(attendanceRecords, annualSchoolHours) {
        StudyToolsStore.computeAttendanceSummary(attendanceRecords, annualSchoolHours)
    }

    val screenReduceMotion = LocalLiquidGlassState.current.reduceMotion
    val hasActiveOverlay = drawerState.isOpen ||
        showManualEditor ||
        showCheckIn ||
        showDiaryScanner ||
        showTimetableSheet ||
        studyReviewPrefill != null ||
        focusTimerPrefill != null ||
        showStudyPlannerSheet ||
        showQuickNotesSheet ||
        showPdfExportSheet ||
        showSubjectArchiveSheet ||
        showClassmateShareSheet ||
        oralSimulatorPrefill != null ||
        showBellSprintSheet ||
        showAttendanceSheet ||
        showRegisterPhotoImportSheet ||
        importExportTab != null

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !isSelectionMode && (
            drawerState.isOpen ||
                viewMode == CalendarViewMode.UPCOMING ||
                viewMode == CalendarViewMode.SEARCH_STATS ||
                viewMode == CalendarViewMode.GRADES
            ),
        drawerContent = {
            SmartCalendarDrawerSheet(
                viewMode = viewMode,
                upcomingCount = upcomingEvents.size,
                dueFlashcardsCount = dueFlashcardsCount,
                attendancePendingCount = attendanceSummary.pendingJustificationsCount,
                attendanceCritical = attendanceSummary.isCritical || attendanceSummary.isWarning,
                onSelectViewMode = { mode ->
                    scope.launch { drawerState.close() }
                    if (mode == CalendarViewMode.GRADES) {
                        guardSensitive { viewModel.setCalendarViewMode(mode) }
                    } else {
                        viewModel.setCalendarViewMode(mode)
                    }
                },
                onOpenTimetable = {
                    scope.launch { drawerState.close() }
                    viewModel.openTimetableSheet()
                },
                onOpenStudyReview = {
                    scope.launch { drawerState.close() }
                    viewModel.openStudyReviewSheet()
                },
                onOpenFocusTimer = {
                    scope.launch { drawerState.close() }
                    viewModel.openFocusTimerSheet()
                },
                onOpenStudyPlanner = {
                    scope.launch { drawerState.close() }
                    viewModel.openStudyPlannerSheet()
                },
                onOpenQuickNotes = {
                    scope.launch { drawerState.close() }
                    guardSensitive { viewModel.openQuickNotesSheet() }
                },
                onOpenSubjectArchive = {
                    scope.launch { drawerState.close() }
                    guardSensitive { viewModel.openSubjectArchiveSheet() }
                },
                onOpenClassmateShare = {
                    scope.launch { drawerState.close() }
                    viewModel.openClassmateShareSheet()
                },
                onOpenOralSimulator = {
                    scope.launch { drawerState.close() }
                    viewModel.openOralSimulatorSheet()
                },
                onOpenBellSprint = {
                    scope.launch { drawerState.close() }
                    viewModel.openBellSprintSheet()
                },
                onOpenAttendance = {
                    scope.launch { drawerState.close() }
                    guardSensitive { viewModel.openAttendanceSheet() }
                },
                onOpenRegisterPhotoImport = {
                    scope.launch { drawerState.close() }
                    guardSensitive { viewModel.openRegisterPhotoImportSheet() }
                },
                onOpenDiaryScanner = {
                    scope.launch { drawerState.close() }
                    viewModel.openDiaryScanner()
                },
                onOpenCheckIn = {
                    scope.launch { drawerState.close() }
                    viewModel.openCheckInSheet()
                },
                onOpenPdfExport = {
                    scope.launch { drawerState.close() }
                    viewModel.openPdfExportSheet()
                },
                onOpenImportExport = {
                    scope.launch { drawerState.close() }
                    viewModel.openImportExportSheet(ImportExportTab.IMPORT)
                },
                onOpenSettings = {
                    scope.launch { drawerState.close() }
                    viewModel.openSettings()
                }
            )
        }
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .animatedGlassBlur(
                    blurred = hasActiveOverlay,
                    maxRadius = 14.dp,
                    reduceMotion = screenReduceMotion
                )
                .statusBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            val isCompactMultiWindow = maxHeight < 540.dp
            val isNarrowMultiWindow = maxWidth < 365.dp

            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
            ) {
                // 1. Minimal Slim Top Bar OR Contextual Multi-Selection Bar with smooth animated morph
                AnimatedContent(
                    targetState = isSelectionMode,
                    transitionSpec = {
                        if (screenReduceMotion) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            (slideInVertically(tween(155)) { -it / 2 } + fadeIn(tween(140))) togetherWith
                                (slideOutVertically(tween(130)) { -it / 2 } + fadeOut(tween(115)))
                        }
                    },
                    label = "topbar_selection_transition"
                ) { selectionActive ->
                    if (selectionActive) {
                        val activeScopeEvents = when (viewMode) {
                            CalendarViewMode.UPCOMING -> upcomingEvents
                            CalendarViewMode.SEARCH_STATS,
                            CalendarViewMode.GRADES -> allEvents
                            else -> selectedDayEvents
                        }
                        SelectionTopBar(
                            selectedCount = selectedEventIds.size,
                            allSelected = activeScopeEvents.isNotEmpty() &&
                                activeScopeEvents.all { it.id in selectedEventIds },
                            onClearSelection = { selectedEventIds = emptySet() },
                            onSelectAllDay = {
                                val scopeIds = activeScopeEvents.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                                selectedEventIds = if (scopeIds.isNotEmpty() && scopeIds.all { it in selectedEventIds }) {
                                    selectedEventIds - scopeIds
                                } else {
                                    selectedEventIds + scopeIds
                                }
                            },
                            onShareSelected = {
                                val chosen = allEvents.filter { it.id in selectedEventIds }
                                EventShareHelper.shareEventsBatch(context, chosen)
                                selectedEventIds = emptySet()
                            },
                            onExportSelected = {
                                val ids = selectedEventIds.toSet()
                                selectedEventIds = emptySet()
                                viewModel.openExportSheet(ids)
                            },
                            onMarkSelectedCompleted = {
                                viewModel.markEventsCompletedBatch(selectedEventIds, true)
                                selectedEventIds = emptySet()
                            },
                            onDeleteSelected = {
                                viewModel.deleteEventsBatch(selectedEventIds)
                                selectedEventIds = emptySet()
                            }
                        )
                    } else {
                        CalendarTopBar(
                            year = visibleMonth.first,
                            month = visibleMonth.second,
                            selectedDate = selectedDate,
                            todayDay = today.day,
                            viewMode = viewMode,
                            isAtToday = isAtToday,
                            periodNavDirection = periodNavDirection,
                            isCompactHeight = isCompactMultiWindow,
                            isNarrowWidth = isNarrowMultiWindow,
                            onOpenMenu = { scope.launch { drawerState.open() } },
                            onToggleSearchStats = {
                                viewModel.setCalendarViewMode(
                                    if (viewMode == CalendarViewMode.SEARCH_STATS) {
                                        CalendarViewMode.MONTH
                                    } else {
                                        CalendarViewMode.SEARCH_STATS
                                    }
                                )
                            },
                            onPreviousPeriod = viewModel::previousPeriod,
                            onNextPeriod = viewModel::nextPeriod,
                            onJumpToday = viewModel::jumpToToday
                        )
                    }
                }

                if (!hasNotificationPermission) {
                    val examTint = LocalAppAppearance.current.colorFor(EventCategory.EXAM)
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 14.dp, vertical = 3.dp)
                            .fillMaxWidth()
                            .liquidJelly(squishAmount = 0.055f)
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(14.dp),
                                cornerRadius = 14.dp,
                                tintColor = examTint,
                                baseAlpha = 0f,
                                highlightAlpha = 0.52f
                            )
                            .clickable(onClick = onRequestNotificationPermission)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = "Attiva notifiche",
                                tint = examTint,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Attiva notifiche per compiti, verifiche e avvisi",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                        }
                        Text(
                            text = "Attiva",
                            style = MaterialTheme.typography.labelLarge,
                            color = examTint,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                AnimatedVisibility(
                    visible = statusBanner != null,
                    enter = if (screenReduceMotion) androidx.compose.animation.EnterTransition.None else fadeIn() + expandVertically(),
                    exit = if (screenReduceMotion) androidx.compose.animation.ExitTransition.None else fadeOut() + shrinkVertically(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    statusBanner?.let { msg ->
                        val bannerAccent = LocalAppAppearance.current.tertiaryAccent
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(18.dp),
                                    cornerRadius = 18.dp,
                                    tintColor = bannerAccent,
                                    baseAlpha = 0f,
                                    highlightAlpha = 0.62f,
                                    borderWidth = 1.2.dp
                                )
                                .clickable { viewModel.clearStatusBanner() }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                        }
                    }
                }

                // 2. Main Calendar Body (Month View OR Hourly Day Timeline View OR Upcoming)
                AnimatedContent(
                    targetState = viewMode,
                    transitionSpec = {
                        if (screenReduceMotion) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            (fadeIn(tween(165)) +
                                scaleIn(initialScale = 0.975f, animationSpec = tween(175, easing = FastOutSlowInEasing))) togetherWith
                                (fadeOut(tween(125)) +
                                    scaleOut(targetScale = 0.985f, animationSpec = tween(125)))
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    label = "view_mode_transition"
                ) { activeViewMode ->
                    when (activeViewMode) {
                        CalendarViewMode.MONTH -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                item(key = "month_grid") {
                                    val reduceMotion = LocalLiquidGlassState.current.reduceMotion
                                    SwipeablePeriodContainer(
                                        reduceMotion = reduceMotion,
                                        onSwipeRightToPrevious = viewModel::previousPeriod,
                                        onSwipeLeftToNext = viewModel::nextPeriod,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        AnimatedContent(
                                            targetState = visibleMonth,
                                            transitionSpec = {
                                                if (reduceMotion) {
                                                    EnterTransition.None togetherWith ExitTransition.None
                                                } else {
                                                    val dir = periodNavDirection
                                                    (slideInHorizontally(tween(175, easing = FastOutSlowInEasing)) { width ->
                                                        if (dir >= 0) width / 3 else -width / 3
                                                    } + fadeIn(tween(150)) + scaleIn(initialScale = 0.97f, animationSpec = tween(175))) togetherWith
                                                        (slideOutHorizontally(tween(135)) { width ->
                                                            if (dir >= 0) -width / 3 else width / 3
                                                        } + fadeOut(tween(125)) + scaleOut(targetScale = 0.97f, animationSpec = tween(125)))
                                                }
                                            },
                                            label = "month_transition"
                                        ) { (year, month) ->
                                            RealDiamondMonthGrid(
                                                year = year,
                                                month = month,
                                                today = today,
                                                selectedDate = selectedDate,
                                                events = allEvents,
                                                compactMultiWindow = isCompactMultiWindow,
                                                onSelectDate = viewModel::selectDate
                                            )
                                        }
                                    }
                                }

                                item(key = "selected_day_header") {
                                    val appearance = LocalAppAppearance.current
                                    val isSchoolSkipped = schedule.isSchoolSkippedOn(selectedDate)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .let { if (screenReduceMotion) it else it.animateContentSize(spring(dampingRatio = 0.78f, stiffness = 620f)) },
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 4.dp, vertical = 2.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AnimatedContent(
                                                targetState = selectedDate to selectedDayEvents.size,
                                                transitionSpec = {
                                                    if (screenReduceMotion) {
                                                        EnterTransition.None togetherWith ExitTransition.None
                                                    } else {
                                                        (fadeIn(tween(130)) + slideInVertically(tween(145)) { it / 5 }) togetherWith
                                                            (fadeOut(tween(105)) + slideOutVertically(tween(105)) { -it / 5 })
                                                    }
                                                },
                                                modifier = Modifier.weight(1f),
                                                label = "selected_day_header_anim"
                                            ) { (animDate, animCount) ->
                                                Column(modifier = Modifier.fillMaxWidth()) {
                                                    Text(
                                                        text = animDate.formatItalianFull(),
                                                        style = MaterialTheme.typography.titleLarge,
                                                        color = TextPrimary
                                                    )
                                                    Text(
                                                        text = if (animCount == 0) {
                                                            "Nessun evento in programma"
                                                        } else {
                                                            "$animCount ${if (animCount == 1) "impegno" else "impegni"} · Tieni premuto per selezionare"
                                                        },
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = if (animCount == 0) TextSecondary else appearance.skyHighlight
                                                    )
                                                }
                                            }
                                        }
                                        if (isSchoolSkipped) {
                                            SkipSchoolStatusBanner(
                                                onRestoreSchool = { viewModel.restoreSchoolForDate(selectedDate) }
                                            )
                                        }
                                    }
                                }

                                when (val state = eventsState) {
                                    UiState.Loading -> {
                                        item(key = "loading") {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(24.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                GlassPulseBarIndicator(
                                                    tint = LocalAppAppearance.current.primaryAccent,
                                                    reduceMotion = screenReduceMotion
                                                )
                                            }
                                        }
                                    }
                                    is UiState.Error -> {
                                        item(key = "error") {
                                            Text(
                                                text = state.message,
                                                color = GlassError,
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .liquidGlassSurface(
                                                        shape = RoundedCornerShape(18.dp),
                                                        cornerRadius = 18.dp,
                                                        tintColor = GlassError,
                                                        baseAlpha = 0f
                                                    )
                                                    .padding(16.dp)
                                            )
                                        }
                                    }
                                    is UiState.Success -> {
                                        if (selectedDayEvents.isEmpty()) {
                                            item(key = "empty_day") {
                                                EmptyDayGlassCard(selectedDate = selectedDate)
                                            }
                                        } else {
                                            items(
                                                items = selectedDayEvents,
                                                key = { it.id.ifBlank { "${it.title}_${it.startDate}_${it.startTime}" } }
                                            ) { event ->
                                                val isEventSelected = event.id in selectedEventIds
                                                DynamicEventGlassCard(
                                                    event = event,
                                                    selectedDate = selectedDate,
                                                    alertSummary = event.effectiveAlertSummary(schedule),
                                                    isSelected = isEventSelected,
                                                    isSelectionMode = isSelectionMode,
                                                    onClick = {
                                                        if (isSelectionMode) {
                                                            toggleEventSelection(event.id)
                                                        } else {
                                                            editorTargetEvent = event
                                                            showManualEditor = true
                                                        }
                                                    },
                                                    onLongClick = { toggleEventSelection(event.id) },
                                                    onToggleCompleted = { viewModel.toggleCompleted(event) },
                                                    onToggleChecklistItem = { itemId ->
                                                        viewModel.toggleEventChecklistItem(event, itemId)
                                                    },
                                                    onOpenStudyReview = {
                                                        viewModel.openStudyReviewSheet(
                                                            prefillTopic = event.title,
                                                            prefillSubject = event.effectiveSubject()
                                                        )
                                                    },
                                                    onOpenFocusTimer = {
                                                        viewModel.openFocusTimerSheet(
                                                            subject = event.effectiveSubject() ?: event.title,
                                                            linkedEvent = event
                                                        )
                                                    },
                                                    onOpenStudyPlanner = {
                                                        viewModel.openStudyPlannerSheet(event)
                                                    },
                                                    onPinToNowBar = {
                                                        val pinnedOk = LiveNowBarManager.pinEventToNowBar(context, event)
                                                        viewModel.showStatusMessage(
                                                            if (pinnedOk) "Fissato sulla Samsung Now Bar: ${event.title}"
                                                            else "Impossibile fissare questo evento su Now Bar"
                                                        )
                                                    },
                                                    onShare = { EventShareHelper.shareEvent(context, event) },
                                                    onQuickDelete = { viewModel.deleteEvent(event.id) },
                                                    modifier = if (screenReduceMotion) Modifier else Modifier.animateItem()
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        CalendarViewMode.DAY_TIMELINE -> {
                            val reduceMotion = LocalLiquidGlassState.current.reduceMotion
                            SwipeablePeriodContainer(
                                reduceMotion = reduceMotion,
                                onSwipeRightToPrevious = viewModel::previousPeriod,
                                onSwipeLeftToNext = viewModel::nextPeriod,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                AnimatedContent(
                                    targetState = selectedDate,
                                    transitionSpec = {
                                        if (reduceMotion) {
                                            EnterTransition.None togetherWith ExitTransition.None
                                        } else {
                                            val dir = periodNavDirection
                                            (slideInHorizontally(tween(175, easing = FastOutSlowInEasing)) { width ->
                                                if (dir >= 0) width / 3 else -width / 3
                                            } + fadeIn(tween(150)) + scaleIn(initialScale = 0.97f, animationSpec = tween(175))) togetherWith
                                                (slideOutHorizontally(tween(135)) { width ->
                                                    if (dir >= 0) -width / 3 else width / 3
                                                } + fadeOut(tween(125)) + scaleOut(targetScale = 0.97f, animationSpec = tween(125)))
                                        }
                                    },
                                    label = "day_timeline_transition"
                                ) { targetDay ->
                                    val targetEvents = remember(allEvents, targetDay) {
                                        allEvents
                                            .filter { it.occursOn(targetDay) }
                                            .sortedWith(
                                                compareByDescending<CalendarEvent> { it.allDay }
                                                    .thenBy { it.startTime ?: "00:00" }
                                            )
                                    }
                                    HourlyDayTimelineView(
                                        selectedDate = targetDay,
                                        isToday = targetDay == today,
                                        isSchoolSkipped = schedule.isSchoolSkippedOn(targetDay),
                                        dayEvents = targetEvents,
                                        selectedEventIds = selectedEventIds,
                                        isSelectionMode = isSelectionMode,
                                        onRestoreSchool = { viewModel.restoreSchoolForDate(targetDay) },
                                        onSelectEvent = { event ->
                                            if (isSelectionMode) {
                                                toggleEventSelection(event.id)
                                            } else {
                                                editorTargetEvent = event
                                                showManualEditor = true
                                            }
                                        },
                                        onLongClickEvent = { event -> toggleEventSelection(event.id) },
                                        onToggleCompleted = viewModel::toggleCompleted,
                                        onQuickDelete = { event -> viewModel.deleteEvent(event.id) }
                                    )
                                }
                            }
                        }

                        CalendarViewMode.UPCOMING -> {
                            UpcomingEventsView(
                                eventsState = eventsState,
                                today = today,
                                schedule = schedule,
                                selectedEventIds = selectedEventIds,
                                isSelectionMode = isSelectionMode,
                                onSelectEvent = { event ->
                                    if (isSelectionMode) {
                                        toggleEventSelection(event.id)
                                    } else {
                                        editorTargetEvent = event
                                        showManualEditor = true
                                    }
                                },
                                onLongClickEvent = { event -> toggleEventSelection(event.id) },
                                onToggleCompleted = viewModel::toggleCompleted,
                                onToggleChecklistItem = viewModel::toggleEventChecklistItem,
                                onOpenStudyReview = { event ->
                                    viewModel.openStudyReviewSheet(
                                        prefillTopic = event.title,
                                        prefillSubject = event.effectiveSubject()
                                    )
                                },
                                onOpenFocusTimer = { event ->
                                    viewModel.openFocusTimerSheet(
                                        subject = event.effectiveSubject() ?: event.title,
                                        linkedEvent = event
                                    )
                                },
                                onOpenStudyPlanner = { event ->
                                    viewModel.openStudyPlannerSheet(event)
                                },
                                onPinToNowBar = { event ->
                                    val pinnedOk = LiveNowBarManager.pinEventToNowBar(context, event)
                                    viewModel.showStatusMessage(
                                        if (pinnedOk) "Fissato sulla Samsung Now Bar: ${event.title}"
                                        else "Impossibile fissare questo evento su Now Bar"
                                    )
                                },
                                onShareEvent = { event -> EventShareHelper.shareEvent(context, event) },
                                onQuickDelete = { event -> viewModel.deleteEvent(event.id) },
                                onOpenDateInCalendar = { date ->
                                    viewModel.selectDate(date)
                                    viewModel.setCalendarViewMode(CalendarViewMode.MONTH)
                                }
                            )
                        }

                        CalendarViewMode.SEARCH_STATS -> {
                            SearchAndStatsView(
                                allEvents = allEvents,
                                today = today,
                                schedule = schedule,
                                selectedEventIds = selectedEventIds,
                                isSelectionMode = isSelectionMode,
                                onSelectEvent = { event ->
                                    if (isSelectionMode) {
                                        toggleEventSelection(event.id)
                                    } else {
                                        editorTargetEvent = event
                                        showManualEditor = true
                                    }
                                },
                                onLongClickEvent = { event -> toggleEventSelection(event.id) },
                                onToggleCompleted = viewModel::toggleCompleted,
                                onShareEvent = { event -> EventShareHelper.shareEvent(context, event) },
                                onQuickDelete = { event -> viewModel.deleteEvent(event.id) },
                                onOpenDateInCalendar = { date ->
                                    viewModel.selectDate(date)
                                    viewModel.setCalendarViewMode(CalendarViewMode.MONTH)
                                },
                                onOpenGrades = {
                                    guardSensitive { viewModel.setCalendarViewMode(CalendarViewMode.GRADES) }
                                },
                                focusSessions = focusSessions,
                                onOpenFocusTimer = { viewModel.openFocusTimerSheet() },
                                onApplyStressRebalance = viewModel::applyStressRebalance
                            )
                        }

                        CalendarViewMode.GRADES -> {
                            GradesDashboardView(
                                allEvents = allEvents,
                                schedule = schedule,
                                today = today,
                                onAddGradedExam = viewModel::addGradedExamRecord,
                                onUpdateExistingGrade = viewModel::updateEventGradeQuick,
                                onSaveSubjectTarget = viewModel::saveSubjectTarget,
                                onOpenEvent = { event ->
                                    editorTargetEvent = event
                                    showManualEditor = true
                                },
                                onOpenPdfExport = { viewModel.openPdfExportSheet() },
                                onScheduleRecoverySession = viewModel::scheduleRecoveryStudySession,
                                onOpenRegisterPhotoImport = {
                                    guardSensitive { viewModel.openRegisterPhotoImportSheet() }
                                },
                                onScheduleTermRecoveryPlan = viewModel::scheduleTermRecoveryPlan
                            )
                        }
                    }
                }

                // 3. Docked Floating Diamond Glass Smart Quick-Add Bar (scoped state so typing never recomposes month grid)
                SmartQuickAddBarSection(
                    viewModel = viewModel,
                    selectedDate = selectedDate,
                    schedule = schedule,
                    isCompactMultiWindow = isCompactMultiWindow || isNarrowMultiWindow,
                    onOpenManualEditor = {
                        editorTargetEvent = null
                        showManualEditor = true
                    },
                    onOpenDiaryScanner = viewModel::openDiaryScanner
                )
            }
        }
    }

    if (showManualEditor) {
        val knownSubjects = remember(schedule, allEvents) { schedule.knownSubjects(allEvents) }
        EventEditorSheet(
            initialDate = selectedDate,
            editingEvent = editorTargetEvent,
            schedule = schedule,
            knownSubjects = knownSubjects,
            existingEvents = allEvents,
            onDismiss = {
                showManualEditor = false
                editorTargetEvent = null
            },
            onOpenNotificationSettings = {
                showManualEditor = false
                editorTargetEvent = null
                viewModel.openSettings()
            },
            onSave = { eventId, title, cat, sDate, eDate, allDay, sTime, eTime, notes, completed, recType, recCount, recWeekdays, customAlerts, attachments, checklist, subject, grade ->
                viewModel.saveEventManual(
                    editingEventId = eventId,
                    title = title,
                    category = cat,
                    startDate = sDate,
                    endDate = eDate,
                    allDay = allDay,
                    startTime = sTime,
                    endTime = eTime,
                    notes = notes,
                    completed = completed,
                    recurrenceType = recType,
                    recurrenceCount = recCount,
                    recurrenceWeekdays = recWeekdays,
                    customAlerts = customAlerts,
                    attachments = attachments,
                    checklist = checklist,
                    subject = subject,
                    grade = grade
                )
            },
            onDelete = viewModel::deleteEvent
        )
    }

    if (showCheckIn) {
        val todaySched = schedule.effectiveDaySchedule(today)
        AfterSchoolCheckInSheet(
            todaySchoolEnd = if (todaySched.enabled) todaySched.endTime else null,
            schedule = schedule,
            onDismiss = viewModel::hideCheckInSheet,
            onNothingToday = viewModel::dismissCheckInForToday,
            onSubmitQuickEvent = { text, cat, date ->
                viewModel.submitCheckInQuickLine(text, cat, date)
            }
        )
    }

    importExportTab?.let { activeTab ->
        val importIsSaving by viewModel.isSaving.collectAsStateWithLifecycle()
        CalendarImportExportSheet(
            initialTab = activeTab,
            allEvents = allEvents,
            today = today,
            preselectedIds = exportPreselectedIds,
            isSaving = importIsSaving,
            onDismiss = viewModel::hideImportExportSheet,
            onConfirmImport = viewModel::importEventsBatch,
            onExportFinished = viewModel::showExportFeedback
        )
    }

    if (showDiaryScanner) {
        val scanSaving by viewModel.isSaving.collectAsStateWithLifecycle()
        DiaryScannerSheet(
            selectedDate = selectedDate,
            today = today,
            schedule = schedule,
            isOnline = viewModel.isCurrentlyOnline(),
            isSaving = scanSaving,
            onDismiss = viewModel::closeDiaryScanner,
            onConfirmImport = viewModel::importScannedEvents
        )
    }

    if (showTimetableSheet) {
        TimetableAndBackpackSheet(
            schedule = schedule,
            allEvents = allEvents,
            today = today,
            isOnline = viewModel.isCurrentlyOnline(),
            onDismiss = viewModel::closeTimetableSheet,
            onSaveLessons = viewModel::saveWeeklyLessons
        )
    }

    studyReviewPrefill?.let { (initialTopic, initialSubject) ->
        val knownSubjects = remember(schedule, allEvents) { schedule.knownSubjects(allEvents) }
        StudyReviewSheet(
            initialTopic = initialTopic,
            initialSubject = initialSubject,
            knownSubjects = knownSubjects,
            isOnline = viewModel.isCurrentlyOnline(),
            onDismiss = viewModel::closeStudyReviewSheet
        )
    }

    focusTimerPrefill?.let { (initialSubject, linkedEvent) ->
        val knownSubjects = remember(schedule, allEvents) { schedule.knownSubjects(allEvents) }
        FocusPomodoroSheet(
            initialSubject = initialSubject,
            linkedEvent = linkedEvent,
            knownSubjects = knownSubjects,
            focusSessions = focusSessions,
            today = today,
            onDismiss = viewModel::closeFocusTimerSheet,
            onSessionCompleted = viewModel::recordFocusSession
        )
    }

    if (showStudyPlannerSheet) {
        val plannerSaving by viewModel.isSaving.collectAsStateWithLifecycle()
        PreExamStudyPlannerSheet(
            prefillExam = studyPlannerPrefillEvent,
            allEvents = allEvents,
            schedule = schedule,
            today = today,
            isOnline = viewModel.isCurrentlyOnline(),
            isSaving = plannerSaving,
            onDismiss = viewModel::closeStudyPlannerSheet,
            onConfirmScheduleSessions = viewModel::saveStudyPlanSessions
        )
    }

    if (showQuickNotesSheet) {
        val knownSubjects = remember(schedule, allEvents) { schedule.knownSubjects(allEvents) }
        QuickNotesFlashcardsSheet(
            savedNotes = studyNotes,
            knownSubjects = knownSubjects,
            today = today,
            isOnline = viewModel.isCurrentlyOnline(),
            onDismiss = viewModel::closeQuickNotesSheet,
            onSaveNote = viewModel::saveStudyNote,
            onDeleteNote = viewModel::deleteStudyNote,
            onToggleFlashcardMastered = viewModel::toggleFlashcardMastered,
            onReviewFlashcardSm2 = viewModel::reviewFlashcardSm2,
            onLaunchQuizForNote = { topic, subject ->
                viewModel.closeQuickNotesSheet()
                viewModel.openStudyReviewSheet(prefillTopic = topic, prefillSubject = subject)
            }
        )
    }

    if (showPdfExportSheet) {
        PdfExportSheet(
            events = allEvents,
            schedule = schedule,
            focusSessions = focusSessions,
            today = today,
            onDismiss = viewModel::closePdfExportSheet,
            onFinished = { msg -> viewModel.showStatusMessage(msg) }
        )
    }

    if (showSubjectArchiveSheet) {
        val knownSubjects = remember(schedule, allEvents) { schedule.knownSubjects(allEvents) }
        SubjectArchiveSheet(
            knownSubjects = knownSubjects,
            materials = subjectMaterials,
            notes = studyNotes,
            events = allEvents,
            schedule = schedule,
            isOnline = viewModel.isCurrentlyOnline(),
            today = today,
            onDismiss = viewModel::closeSubjectArchiveSheet,
            onAddMaterial = viewModel::addSubjectMaterial,
            onDeleteMaterial = viewModel::deleteSubjectMaterial,
            onSaveBlackboardCapture = viewModel::saveBlackboardCapture,
            onOpenQuickNotes = { guardSensitive { viewModel.openQuickNotesSheet() } },
            onOpenFocusForSubject = { sub -> viewModel.openFocusTimerSheet(subject = sub) }
        )
    }

    if (showClassmateShareSheet) {
        ClassmateShareSheet(
            schedule = schedule,
            allEvents = allEvents,
            studyNotes = studyNotes,
            today = today,
            onDismiss = viewModel::closeClassmateShareSheet,
            onImportTimetable = viewModel::importSharedTimetable,
            onImportEvents = viewModel::importSharedEvents,
            onImportStudyNote = viewModel::importSharedStudyNote
        )
    }

    oralSimulatorPrefill?.let { (initialTopic, initialSubject) ->
        val knownSubjects = remember(schedule, allEvents) { schedule.knownSubjects(allEvents) }
        OralSimulatorSheet(
            initialTopic = initialTopic,
            initialSubject = initialSubject,
            knownSubjects = knownSubjects,
            isOnline = viewModel.isCurrentlyOnline(),
            onDismiss = viewModel::closeOralSimulatorSheet
        )
    }

    if (showBellSprintSheet) {
        BellSprintSheet(
            allEvents = allEvents,
            schedule = schedule,
            studyNotes = studyNotes,
            today = today,
            isOnline = viewModel.isCurrentlyOnline(),
            onDismiss = viewModel::closeBellSprintSheet,
            onSprintCompleted = { sub ->
                viewModel.showStatusMessage("Ripasso lampo 60s completato per $sub!")
            }
        )
    }

    if (showAttendanceSheet) {
        AttendanceSheet(
            records = attendanceRecords,
            annualSchoolHours = annualSchoolHours,
            today = today,
            onDismiss = viewModel::closeAttendanceSheet,
            onAddRecord = viewModel::addAttendanceRecord,
            onToggleJustified = viewModel::toggleAttendanceJustified,
            onDeleteRecord = viewModel::deleteAttendanceRecord,
            onSetAnnualHours = viewModel::setAnnualSchoolHours,
            onOpenRegisterPhotoScanner = { viewModel.openRegisterPhotoImportSheet() }
        )
    }

    if (showRegisterPhotoImportSheet) {
        val regSaving by viewModel.isSaving.collectAsStateWithLifecycle()
        val knownSubjects = remember(schedule, allEvents) { schedule.knownSubjects(allEvents) }
        RegisterPhotoImportSheet(
            knownSubjects = knownSubjects,
            today = today,
            isOnline = viewModel.isCurrentlyOnline(),
            isSaving = regSaving,
            onDismiss = viewModel::closeRegisterPhotoImportSheet,
            onConfirmImport = viewModel::importRegisterPhotoDocument
        )
    }
}

@Composable
private fun SwipeablePeriodContainer(
    reduceMotion: Boolean,
    onSwipeRightToPrevious: () -> Unit,
    onSwipeLeftToNext: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val dragOffsetPx = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    Box(
        modifier = modifier
            .pointerInput(reduceMotion) {
                val touchSlop = viewConfiguration.touchSlop
                val minSwipePx = 48.dp.toPx()
                val fastSwipePx = 18.dp.toPx()
                val maxDragVisualPx = 140.dp.toPx()
                val velocityTracker = VelocityTracker()

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    velocityTracker.resetTracking()
                    velocityTracker.addPointerInputChange(down)
                    var totalDx = 0f
                    var totalDy = 0f
                    var decidedHorizontal = false
                    var abortedVertical = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                            ?: event.changes.firstOrNull()
                            ?: break

                        if (!change.pressed) {
                            val velocityX = velocityTracker.calculateVelocity().x
                            val committed = decidedHorizontal && (
                                abs(totalDx) >= minSwipePx ||
                                    (abs(velocityX) >= 460f && abs(totalDx) >= fastSwipePx)
                                )
                            if (committed) {
                                runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                                if (totalDx > 0f) {
                                    onSwipeRightToPrevious()
                                } else {
                                    onSwipeLeftToNext()
                                }
                                scope.launch { dragOffsetPx.snapTo(0f) }
                            } else if (decidedHorizontal) {
                                scope.launch {
                                    dragOffsetPx.animateTo(
                                        targetValue = 0f,
                                        animationSpec = if (reduceMotion) {
                                            tween(0)
                                        } else {
                                            spring(dampingRatio = 0.44f, stiffness = 440f)
                                        }
                                    )
                                }
                            }
                            break
                        }

                        velocityTracker.addPointerInputChange(change)
                        val dx = change.position.x - change.previousPosition.x
                        val dy = change.position.y - change.previousPosition.y
                        totalDx += dx
                        totalDy += dy

                        if (!decidedHorizontal && !abortedVertical) {
                            if (abs(totalDx) > touchSlop && abs(totalDx) > abs(totalDy) * 1.12f) {
                                decidedHorizontal = true
                            } else if (abs(totalDy) > touchSlop && abs(totalDy) > abs(totalDx)) {
                                abortedVertical = true
                            }
                        }

                        if (decidedHorizontal) {
                            change.consume()
                            if (!reduceMotion) {
                                // Progressive elastic drag resistance so calendar card glides smoothly under the finger
                                val damped = (totalDx * 0.56f) / (1f + abs(totalDx) / (maxDragVisualPx * 2.2f))
                                scope.launch { dragOffsetPx.snapTo(damped) }
                            }
                        }
                    }
                }
            }
            .graphicsLayer {
                if (!reduceMotion) {
                    val ox = dragOffsetPx.value
                    if (abs(ox) > 0.5f) {
                        val widthPx = size.width.coerceAtLeast(with(density) { 300.dp.toPx() })
                        val progress = (abs(ox) / widthPx).coerceIn(0f, 0.45f)
                        translationX = ox
                        rotationY = -(ox / widthPx) * 8.5f
                        val scale = 1f - progress * 0.08f
                        scaleX = scale
                        scaleY = scale
                        alpha = 1f - progress * 0.35f
                        cameraDistance = 14f * density.density
                    }
                }
            }
    ) {
        content()
    }
}

@Composable
private fun SmartCalendarDrawerSheet(
    viewMode: CalendarViewMode,
    upcomingCount: Int,
    dueFlashcardsCount: Int = 0,
    attendancePendingCount: Int = 0,
    attendanceCritical: Boolean = false,
    onSelectViewMode: (CalendarViewMode) -> Unit,
    onOpenTimetable: () -> Unit,
    onOpenStudyReview: () -> Unit,
    onOpenFocusTimer: () -> Unit = {},
    onOpenStudyPlanner: () -> Unit = {},
    onOpenQuickNotes: () -> Unit = {},
    onOpenSubjectArchive: () -> Unit = {},
    onOpenClassmateShare: () -> Unit = {},
    onOpenOralSimulator: () -> Unit = {},
    onOpenBellSprint: () -> Unit = {},
    onOpenAttendance: () -> Unit = {},
    onOpenRegisterPhotoImport: () -> Unit = {},
    onOpenCheckIn: () -> Unit,
    onOpenDiaryScanner: () -> Unit,
    onOpenPdfExport: () -> Unit = {},
    onOpenImportExport: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val appearance = LocalAppAppearance.current
    val reduceMotion = LocalLiquidGlassState.current.reduceMotion
    ModalDrawerSheet(
        drawerContainerColor = Color.Transparent,
        drawerContentColor = TextPrimary,
        modifier = Modifier.widthIn(max = 310.dp)
    ) {
        val drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)
        LiquidGlassOverlayBox(
            accent = appearance.primaryAccent,
            shape = drawerShape,
            cornerRadius = 28.dp,
            borderWidth = 1.25.dp,
            modifier = Modifier.fillMaxSize()
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.045f)
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        cornerRadius = 20.dp,
                        tintColor = appearance.primaryAccent,
                        baseAlpha = 0f,
                        highlightAlpha = 0.56f
                    )
            ) {
                AuroraWaveGraphic(
                    primaryAccent = appearance.primaryAccent,
                    secondaryAccent = appearance.secondaryAccent,
                    tertiaryAccent = appearance.tertiaryAccent,
                    reduceMotion = reduceMotion,
                    modifier = Modifier.matchParentSize()
                )
                AnimatedShimmerSweep(
                    tint = appearance.tertiaryAccent,
                    reduceMotion = reduceMotion,
                    modifier = Modifier.matchParentSize()
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(14.dp),
                                    cornerRadius = 14.dp,
                                    tintColor = appearance.primaryAccent,
                                    baseAlpha = 0f,
                                    highlightAlpha = 0.62f
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            GlassBreathingAura(
                                primaryAccent = appearance.primaryAccent,
                                tertiaryAccent = appearance.tertiaryAccent,
                                isActive = true,
                                reduceMotion = reduceMotion,
                                modifier = Modifier.size(38.dp)
                            )
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = appearance.tertiaryAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            GlitchText(
                                text = if (appearance.isPixelGlitchTheme) "👾 SmartCalendar" else "SmartCalendar",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (appearance.isPixelGlitchTheme) Color(0xFF00FFCC) else TextPrimary,
                                isGlitchActive = appearance.isPixelGlitchTheme
                            )
                            Text(
                                text = if (appearance.isPixelGlitchTheme) "Pixel Liquid Glitch attivo" else "Calendario scolastico dinamico",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (appearance.isPixelGlitchTheme) Color(0xFF00E5FF) else TextSecondary
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                color = GlassWhite.copy(alpha = 0.09f),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            Text(
                text = "VISTE CALENDARIO",
                style = MaterialTheme.typography.labelSmall,
                color = appearance.tertiaryAccent,
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp)
            )

            val itemColors = NavigationDrawerItemDefaults.colors(
                selectedContainerColor = appearance.primaryAccent.copy(alpha = 0.16f),
                selectedIconColor = appearance.tertiaryAccent,
                selectedTextColor = TextPrimary,
                unselectedContainerColor = Color.Transparent,
                unselectedIconColor = TextSecondary,
                unselectedTextColor = TextPrimary
            )

            NavigationDrawerItem(
                label = { Text("Calendario Mese") },
                icon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null) },
                selected = viewMode == CalendarViewMode.MONTH,
                onClick = { onSelectViewMode(CalendarViewMode.MONTH) },
                colors = itemColors,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                    .testTag("view_mode_month")
            )

            NavigationDrawerItem(
                label = { Text("Orari Giorno") },
                icon = { Icon(Icons.Rounded.ViewDay, contentDescription = null) },
                selected = viewMode == CalendarViewMode.DAY_TIMELINE,
                onClick = { onSelectViewMode(CalendarViewMode.DAY_TIMELINE) },
                colors = itemColors,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                    .testTag("view_mode_day")
            )

            NavigationDrawerItem(
                label = { Text("Prossimi eventi") },
                icon = { Icon(Icons.AutoMirrored.Rounded.EventNote, contentDescription = null) },
                badge = {
                    if (upcomingCount > 0) {
                        Badge(
                            containerColor = Color.Transparent,
                            contentColor = appearance.skyHighlight,
                            modifier = Modifier.border(
                                0.75.dp,
                                appearance.primaryAccent.copy(alpha = 0.65f),
                                RoundedCornerShape(10.dp)
                            )
                        ) {
                            Text(upcomingCount.toString())
                        }
                    }
                },
                selected = viewMode == CalendarViewMode.UPCOMING,
                onClick = { onSelectViewMode(CalendarViewMode.UPCOMING) },
                colors = itemColors,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                    .testTag("view_mode_upcoming")
            )

            NavigationDrawerItem(
                label = { Text("Cerca e Statistiche") },
                icon = { Icon(Icons.Rounded.QueryStats, contentDescription = null) },
                selected = viewMode == CalendarViewMode.SEARCH_STATS,
                onClick = { onSelectViewMode(CalendarViewMode.SEARCH_STATS) },
                colors = itemColors,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                    .testTag("view_mode_search_stats")
            )

            NavigationDrawerItem(
                label = { Text("Voti e Medie") },
                icon = { Icon(Icons.Rounded.Grade, contentDescription = null) },
                selected = viewMode == CalendarViewMode.GRADES,
                onClick = { onSelectViewMode(CalendarViewMode.GRADES) },
                colors = itemColors,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                    .testTag("view_mode_grades")
            )

            HorizontalDivider(
                color = GlassWhite.copy(alpha = 0.09f),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            Text(
                text = "STRUMENTI",
                style = MaterialTheme.typography.labelSmall,
                color = appearance.skyHighlight,
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 6.dp)
            )

            NavigationDrawerItem(
                label = { Text("Lettore Foto Registro AI") },
                icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
                selected = false,
                onClick = onOpenRegisterPhotoImport,
                colors = itemColors,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                    .testTag("open_register_photo_import_button")
            )

            NavigationDrawerItem(
                label = { Text("Assenze e Soglia 25%") },
                icon = { Icon(Icons.Rounded.EventBusy, contentDescription = null) },
                badge = {
                    if (attendancePendingCount > 0 || attendanceCritical) {
                        val badgeTint = if (attendanceCritical) GlassError else Color(0xFFFFAA00)
                        Badge(
                            containerColor = Color.Transparent,
                            contentColor = badgeTint,
                            modifier = Modifier.border(0.75.dp, badgeTint.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                        ) {
                            Text(if (attendancePendingCount > 0) attendancePendingCount.toString() else "!")
                        }
                    }
                },
                selected = false,
                onClick = onOpenAttendance,
                colors = itemColors,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                    .testTag("open_attendance_button")
            )

            NavigationDrawerItem(
                label = { Text("Orario e Zaino") },
                icon = { Icon(Icons.Rounded.Schedule, contentDescription = null) },
                selected = false,
                onClick = onOpenTimetable,
                colors = itemColors,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                    .testTag("open_timetable_button")
            )

            NavigationDrawerItem(
                label = { Text("Ripasso e Quiz AI") },
                icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
                selected = false,
                onClick = onOpenStudyReview,
                colors = itemColors,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                    .testTag("open_study_review_button")
            )

            NavigationDrawerItem(
                label = { Text("Simulatore Interrogazione AI") },
                icon = { Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null) },
                selected = false,
                onClick = onOpenOralSimulator,
                colors = itemColors,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                    .testTag("open_oral_simulator_button")
            )

            NavigationDrawerItem(
                label = { Text("Ripasso Lampo (60s)") },
                icon = { Icon(Icons.Rounded.Bolt, contentDescription = null) },
                selected = false,
                onClick = onOpenBellSprint,
                colors = itemColors,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                    .testTag("open_bell_sprint_button")
            )

            NavigationDrawerItem(
                label = { Text("Timer Focus Pomodoro") },
                icon = { Icon(Icons.Rounded.Timer, contentDescription = null) },
                selected = false,
                onClick = onOpenFocusTimer,
                colors = itemColors,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                    .testTag("open_focus_timer_button")
            )

            NavigationDrawerItem(
                label = { Text("Piano di studio AI") },
                icon = { Icon(Icons.Rounded.EventAvailable, contentDescription = null) },
                selected = false,
                onClick = onOpenStudyPlanner,
                colors = itemColors,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                    .testTag("open_study_planner_button")
            )

            NavigationDrawerItem(
                label = { Text("Appunti e Flashcard") },
                icon = { Icon(Icons.Rounded.Style, contentDescription = null) },
                badge = {
                    if (dueFlashcardsCount > 0) {
                        Badge(
                            containerColor = Color.Transparent,
                            contentColor = appearance.tertiaryAccent,
                            modifier = Modifier.border(
                                0.75.dp,
                                appearance.tertiaryAccent.copy(alpha = 0.7f),
                                RoundedCornerShape(10.dp)
                            )
                        ) {
                            Text(dueFlashcardsCount.toString())
                        }
                    }
                },
                selected = false,
                onClick = onOpenQuickNotes,
                colors = itemColors,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                    .testTag("open_quick_notes_button")
            )

            NavigationDrawerItem(
                label = { Text("Cartelle per materia") },
                icon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
                selected = false,
                onClick = onOpenSubjectArchive,
                colors = itemColors,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                    .testTag("open_subject_archive_button")
            )

            NavigationDrawerItem(
                label = { Text("Scambio QR compagni") },
                icon = { Icon(Icons.Rounded.QrCode2, contentDescription = null) },
                selected = false,
                onClick = onOpenClassmateShare,
                colors = itemColors,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                    .testTag("open_classmate_share_button")
            )

            NavigationDrawerItem(
                label = { Text("Scansiona diario / foto") },
                icon = { Icon(Icons.Rounded.DocumentScanner, contentDescription = null) },
                selected = false,
                onClick = onOpenDiaryScanner,
                colors = itemColors,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                    .testTag("open_diary_scanner_button")
            )

            NavigationDrawerItem(
                label = { Text("Check-in fine lezioni") },
                icon = { Icon(Icons.Rounded.School, contentDescription = null) },
                selected = false,
                onClick = onOpenCheckIn,
                colors = itemColors,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                    .testTag("open_checkin_button")
            )

            NavigationDrawerItem(
                label = { Text("Esporta Report PDF") },
                icon = { Icon(Icons.Rounded.PictureAsPdf, contentDescription = null) },
                selected = false,
                onClick = onOpenPdfExport,
                colors = itemColors,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                    .testTag("open_pdf_export_button")
            )

            NavigationDrawerItem(
                label = { Text("Importa / Esporta") },
                icon = { Icon(Icons.Rounded.SwapVert, contentDescription = null) },
                selected = false,
                onClick = onOpenImportExport,
                colors = itemColors,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.06f)
                    .testTag("open_import_export_button")
            )

            NavigationDrawerItem(
                label = { Text("Impostazioni e notifiche") },
                icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                selected = false,
                onClick = onOpenSettings,
                colors = itemColors,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.08f)
                    .testTag("open_settings_button")
            )
        }
        }
    }
}

@Composable
private fun CalendarTopBar(
    year: Int,
    month: Int,
    selectedDate: AppDate,
    todayDay: Int,
    viewMode: CalendarViewMode,
    isAtToday: Boolean,
    periodNavDirection: Int,
    isCompactHeight: Boolean = false,
    isNarrowWidth: Boolean = false,
    onOpenMenu: () -> Unit,
    onToggleSearchStats: () -> Unit,
    onPreviousPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onJumpToday: () -> Unit
) {
    val appearance = LocalAppAppearance.current
    val reduceMotion = LocalLiquidGlassState.current.reduceMotion
    val animatedTodayTint by animateColorAsState(
        targetValue = if (isAtToday) appearance.tertiaryAccent else appearance.primaryAccent,
        animationSpec = tween(if (reduceMotion) 0 else 280),
        label = "today_pill_tint"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (isNarrowWidth) 8.dp else 14.dp,
                vertical = if (isCompactHeight) 2.dp else 6.dp
            )
            .liquidGlassSurface(
                shape = RoundedCornerShape(22.dp),
                cornerRadius = 22.dp,
                tintColor = appearance.secondaryAccent,
                baseAlpha = 0.06f,
                highlightAlpha = 0.44f,
                borderWidth = 1.0.dp
            )
            .padding(horizontal = 4.dp, vertical = if (isCompactHeight) 2.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left: Menu + Search/Stats orb
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onOpenMenu,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .liquidJelly(squishAmount = 0.105f)
                    .testTag("menu_drawer_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = "Apri menu",
                    tint = TextPrimary
                )
            }

            IconButton(
                onClick = onToggleSearchStats,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .liquidJelly(squishAmount = 0.105f)
                    .testTag("search_stats_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = if (viewMode == CalendarViewMode.SEARCH_STATS) "Torna al calendario" else "Cerca e statistiche studio",
                    tint = if (viewMode == CalendarViewMode.SEARCH_STATS) appearance.tertiaryAccent else TextPrimary
                )
            }
        }

        // Center: < Month Year > OR Prossimi eventi / Cerca & Statistiche / Voti e Medie title
        if (viewMode == CalendarViewMode.UPCOMING ||
            viewMode == CalendarViewMode.SEARCH_STATS ||
            viewMode == CalendarViewMode.GRADES
        ) {
            GlitchText(
                text = when (viewMode) {
                    CalendarViewMode.SEARCH_STATS -> "Cerca & Studio"
                    CalendarViewMode.GRADES -> "Voti e Medie"
                    else -> "Prossimi eventi"
                },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = if (appearance.isPixelGlitchTheme) Color(0xFF00FFCC) else TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
                isGlitchActive = appearance.isPixelGlitchTheme
            )
        } else {
            val titleLabel = if (viewMode == CalendarViewMode.MONTH) {
                "${AppDate.italianMonthName(month)} $year"
            } else {
                selectedDate.formatItalianDayMonth()
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(
                    onClick = onPreviousPeriod,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .liquidJelly(squishAmount = 0.105f)
                        .testTag("prev_month_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Periodo precedente",
                        tint = TextPrimary
                    )
                }

                AnimatedContent(
                    targetState = titleLabel,
                    transitionSpec = {
                        if (reduceMotion) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            val dir = if (periodNavDirection >= 0) 1 else -1
                            (slideInVertically(tween(220)) { dir * it / 2 } + fadeIn(tween(180)) + scaleIn(initialScale = 0.92f)) togetherWith
                                (slideOutVertically(tween(160)) { -dir * it / 2 } + fadeOut(tween(140)))
                        }
                    },
                    label = "topbar_period_title"
                ) { label ->
                    GlitchText(
                        text = label,
                        style = MaterialTheme.typography.titleLarge,
                        color = if (appearance.isPixelGlitchTheme) Color(0xFF00FFCC) else TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        isGlitchActive = appearance.isPixelGlitchTheme
                    )
                }

                IconButton(
                    onClick = onNextPeriod,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .liquidJelly(squishAmount = 0.105f)
                        .testTag("next_month_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Periodo successivo",
                        tint = TextPrimary
                    )
                }
            }
        }

        // Right: Today button with today's day number
        Row(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .liquidJelly(squishAmount = 0.105f)
                .liquidGlassSurface(
                    shape = RoundedCornerShape(14.dp),
                    cornerRadius = 14.dp,
                    tintColor = animatedTodayTint,
                    baseAlpha = 0.10f,
                    highlightAlpha = 0.62f,
                    borderWidth = if (isAtToday) 1.25.dp else 1.1.dp
                )
                .clickable(onClick = onJumpToday)
                .padding(horizontal = 10.dp, vertical = 7.dp)
                .testTag("today_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Today,
                contentDescription = "Vai alla data di oggi",
                tint = if (isAtToday) appearance.tertiaryAccent else appearance.skyHighlight,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (isNarrowWidth) "Oggi" else "Oggi · $todayDay",
                style = MaterialTheme.typography.labelLarge,
                color = if (isAtToday) appearance.tertiaryAccent else TextPrimary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun SelectionTopBar(
    selectedCount: Int,
    allSelected: Boolean,
    onClearSelection: () -> Unit,
    onSelectAllDay: () -> Unit,
    onShareSelected: () -> Unit,
    onExportSelected: () -> Unit,
    onMarkSelectedCompleted: () -> Unit,
    onDeleteSelected: () -> Unit
) {
    val appearance = LocalAppAppearance.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .liquidGlassSurface(
                shape = RoundedCornerShape(22.dp),
                cornerRadius = 22.dp,
                tintColor = appearance.tertiaryAccent,
                baseAlpha = 0f,
                highlightAlpha = 0.60f,
                borderWidth = 1.05.dp
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = onClearSelection,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .liquidJelly(squishAmount = 0.09f)
                    .testTag("clear_selection_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Annulla selezione",
                    tint = TextPrimary
                )
            }
            Text(
                text = "$selectedCount selezionati",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onSelectAllDay,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .liquidJelly(squishAmount = 0.09f)
                    .testTag("select_all_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SelectAll,
                    contentDescription = if (allSelected) "Deseleziona tutti" else "Seleziona tutti",
                    tint = if (allSelected) appearance.tertiaryAccent else TextPrimary
                )
            }
            IconButton(
                onClick = onShareSelected,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .liquidJelly(squishAmount = 0.09f)
                    .testTag("batch_share_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = "Condividi selezionati",
                    tint = appearance.skyHighlight
                )
            }
            IconButton(
                onClick = onExportSelected,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .liquidJelly(squishAmount = 0.09f)
                    .testTag("batch_export_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.EventAvailable,
                    contentDescription = "Esporta su Samsung Calendar",
                    tint = appearance.tertiaryAccent
                )
            }
            IconButton(
                onClick = onMarkSelectedCompleted,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .liquidJelly(squishAmount = 0.09f)
                    .testTag("batch_complete_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DoneAll,
                    contentDescription = "Segna selezionati completati",
                    tint = appearance.primaryAccent
                )
            }
            IconButton(
                onClick = onDeleteSelected,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .liquidJelly(squishAmount = 0.09f)
                    .testTag("batch_delete_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Elimina selezionati",
                    tint = GlassError
                )
            }
        }
    }
}

@Composable
private fun RealDiamondMonthGrid(
    year: Int,
    month: Int,
    today: AppDate,
    selectedDate: AppDate,
    events: List<CalendarEvent>,
    compactMultiWindow: Boolean = false,
    onSelectDate: (AppDate) -> Unit
) {
    val appearance = LocalAppAppearance.current
    val startOnSunday = appearance.startWeekOnSunday
    val cellHeight = if (compactMultiWindow) {
        appearance.calendarDensity.cellHeightDp.coerceAtMost(44.dp)
    } else {
        appearance.calendarDensity.cellHeightDp
    }
    val firstOfMonth = remember(year, month) { AppDate(year, month, 1) }
    val daysInMonth = remember(year, month) { AppDate.daysInMonth(year, month) }
    val leadingBlanks = remember(firstOfMonth, startOnSunday) {
        if (startOnSunday) firstOfMonth.dayOfWeek() % 7 else firstOfMonth.dayOfWeek() - 1
    }
    val totalCells = leadingBlanks + daysInMonth
    val rows = (totalCells + 6) / 7
    val weekdayLabels = if (startOnSunday) {
        listOf("DOM", "LUN", "MAR", "MER", "GIO", "VEN", "SAB")
    } else {
        listOf("LUN", "MAR", "MER", "GIO", "VEN", "SAB", "DOM")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = RoundedCornerShape(24.dp),
                cornerRadius = 24.dp,
                tintColor = appearance.primaryAccent,
                baseAlpha = 0.05f,
                highlightAlpha = 0.42f,
                borderWidth = 1.0.dp
            )
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Weekday header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            weekdayLabels.forEachIndexed { idx, label ->
                val isWeekend = if (startOnSunday) idx == 0 || idx == 6 else idx >= 5
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isWeekend) appearance.primaryAccent else TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        HorizontalDivider(
            color = GlassWhite.copy(alpha = 0.08f),
            thickness = 0.6.dp
        )

        val eventsByDay = remember(events, year, month, daysInMonth) {
            val grouped = HashMap<Int, MutableList<CalendarEvent>>(daysInMonth)
            val monthStart = AppDate(year, month, 1)
            val monthEnd = AppDate(year, month, daysInMonth)
            for (ev in events) {
                val s = ev.startAppDate
                val e = ev.endAppDate
                if (e < monthStart || s > monthEnd) continue
                val firstDay = if (s < monthStart) 1 else s.day
                val lastDay = if (e > monthEnd) daysInMonth else e.day
                for (d in firstDay..lastDay) {
                    grouped.getOrPut(d) { mutableListOf() }.add(ev)
                }
            }
            val frozen = HashMap<Int, DayCellEvents>(grouped.size)
            for ((day, list) in grouped) {
                frozen[day] = DayCellEvents(list)
            }
            frozen
        }

        for (row in 0 until rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                for (col in 0 until 7) {
                    val cellIndex = row * 7 + col
                    val dayNum = cellIndex - leadingBlanks + 1
                    if (dayNum !in 1..daysInMonth) {
                        Spacer(
                            modifier = Modifier
                                .weight(1f)
                                .height(cellHeight)
                        )
                    } else {
                        val date = AppDate(year, month, dayNum)
                        val isSelected = date == selectedDate
                        val isToday = date == today
                        val dayEvents = eventsByDay[dayNum] ?: DayCellEvents.Empty
                        val isWeekend = if (startOnSunday) col == 0 || col == 6 else col >= 5

                        RealCalendarDayCell(
                            date = date,
                            col = col,
                            isWeekend = isWeekend,
                            isSelected = isSelected,
                            isToday = isToday,
                            dayCellEvents = dayEvents,
                            compactMultiWindow = compactMultiWindow,
                            onSelectDate = onSelectDate,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            if (row < rows - 1) {
                HorizontalDivider(
                    color = GlassWhite.copy(alpha = 0.05f),
                    thickness = 0.5.dp
                )
            }
        }
    }
}

@Immutable
private data class DayCellEvents(val events: List<CalendarEvent>) {
    companion object {
        val Empty = DayCellEvents(emptyList())
    }
}

@Composable
private fun RealCalendarDayCell(
    date: AppDate,
    col: Int,
    isWeekend: Boolean,
    isSelected: Boolean,
    isToday: Boolean,
    dayCellEvents: DayCellEvents,
    compactMultiWindow: Boolean = false,
    onSelectDate: (AppDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val dayEvents = dayCellEvents.events
    val appearance = LocalAppAppearance.current
    val reduceMotion = LocalLiquidGlassState.current.reduceMotion
    val haptic = LocalHapticFeedback.current
    val primaryAccent = dayEvents.firstOrNull()?.categoryEnum?.luminousColor() ?: appearance.primaryAccent
    val cellShape = RoundedCornerShape(10.dp)
    val cellHeight = if (compactMultiWindow) {
        appearance.calendarDensity.cellHeightDp.coerceAtMost(44.dp)
    } else {
        appearance.calendarDensity.cellHeightDp
    }
    val maxPills = if (compactMultiWindow) 1 else appearance.calendarDensity.maxMonthPills
    val showTitles = appearance.showMonthEventTitles && !compactMultiWindow

    val cellScale by animateFloatAsState(
        targetValue = if (isSelected && !reduceMotion) 1.065f else 1f,
        animationSpec = spring(
            dampingRatio = 0.36f,
            stiffness = 640f
        ),
        label = "day_cell_scale"
    )

    val cellBg = when {
        isSelected -> Modifier.liquidGlassSurface(
            shape = cellShape,
            cornerRadius = 10.dp,
            tintColor = primaryAccent,
            baseAlpha = 0.18f,
            highlightAlpha = 0.46f,
            borderWidth = 1.15.dp
        )
        isToday -> Modifier
            .liquidGlassSurface(
                shape = cellShape,
                cornerRadius = 10.dp,
                tintColor = appearance.tertiaryAccent,
                baseAlpha = 0.10f,
                highlightAlpha = 0.40f,
                borderWidth = 1.0.dp
            )
        else -> Modifier
            .clip(cellShape)
    }

    Column(
        modifier = modifier
            .height(cellHeight)
            .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.11f)
            .graphicsLayer {
                if (cellScale != 1f) {
                    scaleX = cellScale
                    scaleY = cellScale
                }
            }
            .then(cellBg)
            .clickable {
                if (!reduceMotion) {
                    runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                }
                onSelectDate(date)
            }
            .padding(vertical = 3.dp, horizontal = 2.dp)
            .testTag("day_cell_${date.toIsoString()}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Day number badge
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(
                    when {
                        isToday -> appearance.tertiaryAccent
                        isSelected -> appearance.primaryAccent.copy(alpha = 0.28f)
                        else -> Color.Transparent
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = date.day.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium,
                color = when {
                    isToday -> appearance.backgroundDeep
                    isSelected -> TextPrimary
                    isWeekend -> appearance.skyHighlight.copy(alpha = 0.85f)
                    else -> TextPrimary.copy(alpha = 0.92f)
                }
            )
        }

        if (!showTitles) {
            // Minimalist glowing dots / bars mode
            if (dayEvents.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    dayEvents.take(4).forEach { ev ->
                        val evColor = ev.categoryEnum.luminousColor()
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(evColor.copy(alpha = if (ev.completed) 0.35f else 0.95f))
                        )
                    }
                }
            }
        } else {
            // Up to maxPills readable event pills inside the cell
            val visibleEvents = dayEvents.take(maxPills)
            visibleEvents.forEach { ev ->
                val evColor = ev.categoryEnum.luminousColor()
                if (ev.isMultiDay) {
                    val isStart = date == ev.startAppDate || col == 0
                    val isEnd = date == ev.endAppDate || col == 6
                    val ribbonShape = RoundedCornerShape(
                        topStart = if (isStart) 5.dp else 0.dp,
                        bottomStart = if (isStart) 5.dp else 0.dp,
                        topEnd = if (isEnd) 5.dp else 0.dp,
                        bottomEnd = if (isEnd) 5.dp else 0.dp
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(15.dp)
                            .clip(ribbonShape)
                            .background(evColor.copy(alpha = if (ev.completed) 0.16f else 0.34f))
                            .padding(horizontal = 3.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (isStart) {
                            Text(
                                text = ev.title,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(15.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(evColor.copy(alpha = if (ev.completed) 0.10f else 0.20f)),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.5.dp)
                                .fillMaxHeight()
                                .background(evColor.copy(alpha = if (ev.completed) 0.42f else 0.95f))
                        )
                        Text(
                            text = ev.title,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 8.5.sp,
                                textDecoration = if (ev.completed) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            color = if (ev.completed) TextMuted else TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier.padding(horizontal = 3.dp)
                        )
                    }
                }
            }

            if (dayEvents.size > maxPills) {
                Text(
                    text = "+${dayEvents.size - maxPills}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                    color = appearance.skyHighlight
                )
            }
        }
    }
}

@Composable
private fun SkipSchoolStatusBanner(
    onRestoreSchool: () -> Unit
) {
    val appearance = LocalAppAppearance.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = RoundedCornerShape(16.dp),
                cornerRadius = 16.dp,
                tintColor = appearance.secondaryAccent,
                baseAlpha = 0f
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = Icons.Rounded.School,
                contentDescription = "Orario scuola spento",
                tint = appearance.secondaryAccent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "A casa da scuola · Orario e notifica fine lezioni spenti",
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary
            )
        }
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .liquidJelly(squishAmount = 0.08f)
                .liquidGlassSurface(
                    shape = RoundedCornerShape(10.dp),
                    cornerRadius = 10.dp,
                    tintColor = appearance.tertiaryAccent,
                    baseAlpha = 0f
                )
                .clickable(onClick = onRestoreSchool)
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .testTag("restore_school_day_button"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Riattiva",
                style = MaterialTheme.typography.labelLarge,
                color = appearance.tertiaryAccent,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HourlyDayTimelineView(
    selectedDate: AppDate,
    isToday: Boolean,
    isSchoolSkipped: Boolean,
    dayEvents: List<CalendarEvent>,
    selectedEventIds: Set<String>,
    isSelectionMode: Boolean,
    onRestoreSchool: () -> Unit,
    onSelectEvent: (CalendarEvent) -> Unit,
    onLongClickEvent: (CalendarEvent) -> Unit,
    onToggleCompleted: (CalendarEvent) -> Unit,
    onQuickDelete: (CalendarEvent) -> Unit
) {
    val appearance = LocalAppAppearance.current
    val allDayEvents = remember(dayEvents) {
        dayEvents.filter { it.allDay || it.isMultiDay || it.startAppTime == null }
    }
    val timedEvents = remember(dayEvents) {
        dayEvents.filter { !it.allDay && !it.isMultiDay && it.startAppTime != null }
    }

    val startHour = 7
    val endHour = 23
    val hourHeight = 60.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
        ) {
            Text(
                text = selectedDate.formatItalianFull(),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Scorri a destra o sinistra per cambiare giorno",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
        if (isSchoolSkipped) {
            SkipSchoolStatusBanner(onRestoreSchool = onRestoreSchool)
        }
        // All-day & multi-day banner strip
        if (allDayEvents.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(18.dp),
                        cornerRadius = 18.dp,
                        tintColor = appearance.tertiaryAccent,
                        baseAlpha = 0f
                    )
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Tutto il giorno / Più giorni",
                    style = MaterialTheme.typography.labelMedium,
                    color = appearance.tertiaryAccent
                )
                allDayEvents.forEach { ev ->
                    val accent = ev.categoryEnum.luminousColor()
                    val isSelected = ev.id in selectedEventIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidJelly(squishAmount = 0.06f)
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(10.dp),
                                cornerRadius = 10.dp,
                                tintColor = if (isSelected) appearance.tertiaryAccent else accent,
                                baseAlpha = 0f,
                                borderWidth = if (isSelected) 1.5.dp else 0.9.dp
                            )
                            .combinedClickable(
                                onClick = { onSelectEvent(ev) },
                                onLongClick = { onLongClickEvent(ev) }
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ev.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary
                            )
                            if (ev.isMultiDay) {
                                val dayIdx = AppDate.daysBetween(ev.startAppDate, selectedDate) + 1
                                Text(
                                    text = "Giorno $dayIdx di ${ev.durationDays}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Selezionato",
                                tint = appearance.tertiaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        } else if (!isSelectionMode) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = ev.categoryEnum.labelItalian,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent
                                )
                                IconButton(
                                    onClick = { onQuickDelete(ev) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .liquidJelly(squishAmount = 0.105f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Elimina evento",
                                        tint = GlassError.copy(alpha = 0.85f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Scrollable 07:00..23:00 diamond grid
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .liquidGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    cornerRadius = 22.dp,
                    tintColor = appearance.secondaryAccent,
                    baseAlpha = 0f
                )
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 12.dp)
        ) {
            val totalHeight = hourHeight * (endHour - startHour + 1)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(totalHeight)
            ) {
                // Hour lines
                for (h in startHour..endHour) {
                    val yOffset = hourHeight * (h - startHour)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset(y = yOffset),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = String.format("%02d:00", h),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            modifier = Modifier.width(44.dp)
                        )
                        HorizontalDivider(
                            color = GlassWhite.copy(alpha = 0.10f),
                            thickness = 0.7.dp,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }

                // Live current time indicator line
                if (isToday) {
                    var nowTime by remember(isToday) { mutableStateOf(AppTime.now()) }
                    LaunchedEffect(isToday) {
                        while (true) {
                            nowTime = AppTime.now()
                            delay(60_000L)
                        }
                    }
                    val now = nowTime
                    if (now.hour in startHour..endHour) {
                        val minutesFromStart = (now.hour - startHour) * 60 + now.minute
                        val nowY = hourHeight * (minutesFromStart / 60f)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 40.dp)
                                .offset(y = nowY),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(appearance.tertiaryAccent)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.8.dp)
                                    .background(appearance.tertiaryAccent)
                            )
                        }
                    }
                }

                // Positioned timed events (fixed point-in-time or explicit range)
                timedEvents.forEach { ev ->
                    val sTime = ev.startAppTime ?: return@forEach
                    val eTime = ev.endAppTime
                    val clampedStartMins = ((sTime.toTotalMinutes() - startHour * 60).coerceAtLeast(0))
                    val durationMins = if (eTime != null) {
                        AppTime.durationMinutes(sTime, eTime).coerceAtLeast(30)
                    } else {
                        30
                    }
                    val topOffset = hourHeight * (clampedStartMins / 60f) + 6.dp
                    val blockHeight = if (eTime != null) {
                        (hourHeight * (durationMins / 60f)).coerceAtLeast(40.dp)
                    } else {
                        42.dp
                    }
                    val accent = ev.categoryEnum.luminousColor()
                    val isSelected = ev.id in selectedEventIds

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 48.dp, end = 4.dp)
                            .offset(y = topOffset)
                            .height(blockHeight)
                            .liquidJelly(squishAmount = 0.065f)
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(14.dp),
                                cornerRadius = 14.dp,
                                tintColor = if (isSelected) appearance.tertiaryAccent else accent,
                                baseAlpha = 0f,
                                highlightAlpha = if (isSelected) 0.68f else 0.54f,
                                borderWidth = if (isSelected) 1.6.dp else 1.1.dp
                            )
                            .combinedClickable(
                                onClick = { onSelectEvent(ev) },
                                onLongClick = { onLongClickEvent(ev) }
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ev.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (eTime != null) {
                                    "${sTime.formatHHmm()} – ${eTime.formatHHmm()} · ${ev.categoryEnum.labelItalian}"
                                } else {
                                    "Ore ${sTime.formatHHmm()} · ${ev.categoryEnum.labelItalian}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Selezionato",
                                tint = appearance.tertiaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        } else if (!isSelectionMode) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (ev.categoryEnum == EventCategory.HOMEWORK || ev.categoryEnum == EventCategory.EXAM) {
                                    IconButton(
                                        onClick = { onToggleCompleted(ev) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .liquidJelly(squishAmount = 0.105f)
                                    ) {
                                        Icon(
                                            imageVector = if (ev.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                            contentDescription = "Completa",
                                            tint = if (ev.completed) appearance.tertiaryAccent else TextSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onQuickDelete(ev) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .liquidJelly(squishAmount = 0.105f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Elimina evento",
                                        tint = GlassError.copy(alpha = 0.85f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UpcomingEventsView(
    eventsState: UiState<List<CalendarEvent>>,
    today: AppDate,
    schedule: SchoolScheduleSettings,
    selectedEventIds: Set<String>,
    isSelectionMode: Boolean,
    onSelectEvent: (CalendarEvent) -> Unit,
    onLongClickEvent: (CalendarEvent) -> Unit,
    onToggleCompleted: (CalendarEvent) -> Unit,
    onToggleChecklistItem: (CalendarEvent, String) -> Unit = { _, _ -> },
    onOpenStudyReview: (CalendarEvent) -> Unit = {},
    onOpenFocusTimer: (CalendarEvent) -> Unit = {},
    onOpenStudyPlanner: (CalendarEvent) -> Unit = {},
    onPinToNowBar: ((CalendarEvent) -> Unit)? = null,
    onShareEvent: (CalendarEvent) -> Unit,
    onQuickDelete: (CalendarEvent) -> Unit,
    onOpenDateInCalendar: (AppDate) -> Unit
) {
    val appearance = LocalAppAppearance.current
    val upcomingReduceMotion = LocalLiquidGlassState.current.reduceMotion
    var filterCategory by remember { mutableStateOf<EventCategory?>(null) }
    var showPastEvents by remember { mutableStateOf(false) }

    val allEvents = (eventsState as? UiState.Success)?.data ?: emptyList()
    val filteredSorted = remember(allEvents, today, filterCategory, showPastEvents) {
        allEvents
            .filter { ev ->
                val catOk = filterCategory == null || ev.categoryEnum == filterCategory
                val dateOk = showPastEvents || ev.endAppDate >= today
                catOk && dateOk
            }
            .sortedWith(
                compareBy<CalendarEvent> { it.startDate }
                    .thenByDescending { it.allDay }
                    .thenBy { it.startTime ?: "00:00" }
                    .thenBy { it.title }
            )
    }

    val groupedByDate = remember(filteredSorted) {
        filteredSorted.groupBy { it.startAppDate }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "upcoming_filters") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        cornerRadius = 20.dp,
                        tintColor = appearance.primaryAccent,
                        baseAlpha = 0f
                    )
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${filteredSorted.size} ${if (filteredSorted.size == 1) "evento" else "eventi"} in ordine cronologico",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    FilterChip(
                        selected = showPastEvents,
                        onClick = { showPastEvents = !showPastEvents },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Passati") },
                        colors = transparentGlassFilterChipColors(appearance.tertiaryAccent),
                        border = transparentGlassFilterChipBorder(showPastEvents, appearance.tertiaryAccent),
                        modifier = Modifier
                            .liquidJelly(reduceMotion = upcomingReduceMotion, squishAmount = 0.075f)
                            .testTag("upcoming_show_past_chip")
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = filterCategory == null,
                        onClick = { filterCategory = null },
                        label = { Text("Tutti") },
                        colors = transparentGlassFilterChipColors(appearance.primaryAccent),
                        border = transparentGlassFilterChipBorder(filterCategory == null, appearance.primaryAccent),
                        modifier = Modifier
                            .liquidJelly(reduceMotion = upcomingReduceMotion, squishAmount = 0.075f)
                            .testTag("upcoming_filter_all")
                    )
                    EventCategory.entries.forEach { cat ->
                        val catColor = cat.luminousColor()
                        FilterChip(
                            selected = filterCategory == cat,
                            onClick = { filterCategory = if (filterCategory == cat) null else cat },
                            label = { Text(cat.labelItalian) },
                            colors = transparentGlassFilterChipColors(catColor),
                            border = transparentGlassFilterChipBorder(filterCategory == cat, catColor),
                            modifier = Modifier
                                .liquidJelly(reduceMotion = upcomingReduceMotion, squishAmount = 0.075f)
                                .testTag("upcoming_filter_${cat.name}")
                        )
                    }
                }
            }
        }

        when (val state = eventsState) {
            UiState.Loading -> {
                item(key = "upcoming_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        GlassPulseBarIndicator(
                            tint = appearance.primaryAccent,
                            reduceMotion = upcomingReduceMotion
                        )
                    }
                }
            }
            is UiState.Error -> {
                item(key = "upcoming_error") {
                    Text(
                        text = state.message,
                        color = GlassError,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(18.dp),
                                cornerRadius = 18.dp,
                                tintColor = GlassError,
                                baseAlpha = 0f
                            )
                            .padding(16.dp)
                    )
                }
            }
            is UiState.Success -> {
                if (filteredSorted.isEmpty()) {
                    item(key = "upcoming_empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(22.dp),
                                    cornerRadius = 22.dp,
                                    tintColor = appearance.primaryAccent,
                                    baseAlpha = 0f
                                )
                        ) {
                            AnimatedShimmerSweep(
                                tint = appearance.tertiaryAccent,
                                reduceMotion = upcomingReduceMotion,
                                modifier = Modifier.matchParentSize()
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CrystalEmptyDayIllustration(
                                    primaryAccent = appearance.primaryAccent,
                                    secondaryAccent = appearance.secondaryAccent,
                                    tertiaryAccent = appearance.tertiaryAccent,
                                    isUpcoming = true,
                                    reduceMotion = upcomingReduceMotion
                                )
                                Text(
                                    text = "Nessun evento in programma",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Usa la barra in basso per aggiungere verifiche, compiti, compleanni o impegni.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    groupedByDate.forEach { (date, dayEvents) ->
                        item(key = "upcoming_hdr_${date.toIsoString()}") {
                            val diff = AppDate.daysBetween(today, date)
                            val relativeBadge = when {
                                diff == 0 -> "OGGI"
                                diff == 1 -> "DOMANI"
                                diff == -1 -> "IERI"
                                diff > 1 -> "TRA $diff GIORNI"
                                else -> "${-diff} GIORNI FA"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidJelly(reduceMotion = upcomingReduceMotion, squishAmount = 0.045f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onOpenDateInCalendar(date) }
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = date.formatItalianFull(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (diff == 0) appearance.tertiaryAccent else TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(
                                            width = 0.9.dp,
                                            color = when {
                                                diff == 0 -> appearance.tertiaryAccent.copy(alpha = 0.65f)
                                                diff > 0 -> appearance.primaryAccent.copy(alpha = 0.48f)
                                                else -> TextMuted.copy(alpha = 0.35f)
                                            },
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = relativeBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (diff == 0) appearance.tertiaryAccent else if (diff > 0) appearance.skyHighlight else TextMuted,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        items(
                            items = dayEvents,
                            key = { "upcoming_${it.id.ifBlank { "${it.title}_${it.startDate}_${it.startTime}" }}" }
                        ) { event ->
                            DynamicEventGlassCard(
                                event = event,
                                selectedDate = date,
                                alertSummary = event.effectiveAlertSummary(schedule),
                                isSelected = event.id in selectedEventIds,
                                isSelectionMode = isSelectionMode,
                                onClick = { onSelectEvent(event) },
                                onLongClick = { onLongClickEvent(event) },
                                onToggleCompleted = { onToggleCompleted(event) },
                                onToggleChecklistItem = { itemId -> onToggleChecklistItem(event, itemId) },
                                onOpenStudyReview = { onOpenStudyReview(event) },
                                onOpenFocusTimer = { onOpenFocusTimer(event) },
                                onOpenStudyPlanner = { onOpenStudyPlanner(event) },
                                onPinToNowBar = onPinToNowBar?.let { pin -> { pin(event) } },
                                onShare = { onShareEvent(event) },
                                onQuickDelete = { onQuickDelete(event) },
                                modifier = if (upcomingReduceMotion) Modifier else Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DynamicEventGlassCard(
    event: CalendarEvent,
    selectedDate: AppDate,
    alertSummary: String,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleCompleted: () -> Unit,
    onToggleChecklistItem: (String) -> Unit = {},
    onOpenStudyReview: (() -> Unit)? = null,
    onOpenFocusTimer: (() -> Unit)? = null,
    onOpenStudyPlanner: (() -> Unit)? = null,
    onPinToNowBar: (() -> Unit)? = null,
    onShare: () -> Unit,
    onQuickDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val appearance = LocalAppAppearance.current
    val reduceMotion = LocalLiquidGlassState.current.reduceMotion
    val cat = event.categoryEnum
    val accent = cat.luminousColor()
    val attachmentsCount = remember(event.attachments) { event.parsedAttachments().size }
    val checklistItems = remember(event.checklist) { event.parsedChecklist() }
    val subjectLabel = remember(event.subject) { event.effectiveSubject() }
    val gradeLabel = remember(event.grade) { event.formattedGrade() }
    val extraHeightDp = if (!event.allDay && !event.isMultiDay) {
        ((event.durationMinutes - 60).coerceIn(0, 300) / 15) * 6
    } else {
        0
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = (74 + extraHeightDp).dp)
            .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.075f)
            .liquidGlassSurface(
                shape = RoundedCornerShape(20.dp),
                cornerRadius = 20.dp,
                tintColor = if (isSelected) appearance.tertiaryAccent else accent,
                baseAlpha = if (isSelected) 0.16f else 0.06f,
                highlightAlpha = if (isSelected) 0.48f else 0.38f,
                borderWidth = if (isSelected) 1.25.dp else 0.95.dp
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(14.dp)
            .testTag("event_card_${event.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isSelected) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Selezionato",
                tint = appearance.tertiaryAccent,
                modifier = Modifier.size(24.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height((42 + extraHeightDp).dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(accent, appearance.tertiaryAccent.copy(alpha = 0.45f))
                        )
                    )
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = when (cat) {
                        EventCategory.BIRTHDAY -> Icons.Rounded.Cake
                        EventCategory.EXAM -> Icons.AutoMirrored.Rounded.Assignment
                        EventCategory.HOMEWORK -> Icons.Rounded.TaskAlt
                        EventCategory.GENERAL -> Icons.Rounded.Event
                    },
                    contentDescription = cat.labelItalian,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = cat.labelItalian.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
                Text(text = "•", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Text(
                    text = when {
                        event.isMultiDay -> {
                            val dayIdx = AppDate.daysBetween(event.startAppDate, selectedDate) + 1
                            "Giorno $dayIdx di ${event.durationDays} (${event.startAppDate.formatItalianShort()}–${event.endAppDate.formatItalianShort()})"
                        }
                        event.allDay -> "Tutto il giorno"
                        event.startTime != null && event.endTime != null -> "${event.startTime} – ${event.endTime}"
                        event.startTime != null -> "Ore ${event.startTime}"
                        else -> "Tutto il giorno"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = event.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    textDecoration = if (event.completed) TextDecoration.LineThrough else TextDecoration.None
                ),
                color = if (event.completed) TextMuted else TextPrimary,
                fontWeight = FontWeight.SemiBold
            )

            if (!event.recurrenceLabel.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Repeat,
                        contentDescription = null,
                        tint = appearance.skyHighlight,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = event.recurrenceLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = appearance.skyHighlight
                    )
                }
            }

            if (!event.notes.isNullOrBlank()) {
                Text(
                    text = event.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (subjectLabel != null || gradeLabel != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (subjectLabel != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .border(0.75.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = subjectLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (gradeLabel != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(appearance.tertiaryAccent.copy(alpha = 0.18f))
                                .border(0.8.dp, appearance.tertiaryAccent.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Voto $gradeLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = appearance.tertiaryAccent,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }

            if (checklistItems.isNotEmpty()) {
                val doneCount = checklistItems.count { it.done }
                val progress = (doneCount.toFloat() / checklistItems.size.toFloat()).coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Checklist ($doneCount/${checklistItems.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = appearance.skyHighlight,
                        fontWeight = FontWeight.SemiBold
                    )
                    LinearProgressIndicator(
                        progress = { progress },
                        color = appearance.tertiaryAccent,
                        trackColor = GlassWhite.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    checklistItems.take(3).forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = !isSelectionMode) {
                                    onToggleChecklistItem(item.id)
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (item.done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (item.done) appearance.tertiaryAccent else TextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = item.text,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                color = if (item.done) TextMuted else TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (checklistItems.size > 3) {
                        Text(
                            text = "+ altre ${checklistItems.size - 3} voci",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }
            }

            if (attachmentsCount > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AttachFile,
                        contentDescription = null,
                        tint = appearance.primaryAccent,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "$attachmentsCount ${if (attachmentsCount == 1) "allegato" else "allegati"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = appearance.primaryAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (event.customAlerts != null || cat == EventCategory.EXAM || cat == EventCategory.HOMEWORK || cat == EventCategory.BIRTHDAY) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = accent.copy(alpha = 0.85f),
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = alertSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            val showStudyActionChips = !event.completed && !isSelectionMode && (
                (cat == EventCategory.EXAM && (onOpenStudyReview != null || onOpenStudyPlanner != null || onOpenFocusTimer != null)) ||
                    (cat == EventCategory.HOMEWORK && onOpenFocusTimer != null) ||
                    onPinToNowBar != null
                )
            if (showStudyActionChips) {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (cat == EventCategory.EXAM && onOpenStudyReview != null) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.07f)
                                .border(0.85.dp, appearance.tertiaryAccent.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                .clickable(onClick = onOpenStudyReview)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = appearance.tertiaryAccent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Ripasso AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = appearance.tertiaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (cat == EventCategory.EXAM && onOpenStudyPlanner != null) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.07f)
                                .border(0.85.dp, appearance.primaryAccent.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                .clickable(onClick = onOpenStudyPlanner)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EventAvailable,
                                contentDescription = null,
                                tint = appearance.primaryAccent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Piano AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = appearance.primaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if ((cat == EventCategory.EXAM || cat == EventCategory.HOMEWORK) && onOpenFocusTimer != null) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.07f)
                                .border(0.85.dp, appearance.secondaryAccent.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                .clickable(onClick = onOpenFocusTimer)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = appearance.secondaryAccent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Focus",
                                style = MaterialTheme.typography.labelSmall,
                                color = appearance.secondaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (onPinToNowBar != null) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.07f)
                                .border(0.85.dp, appearance.skyHighlight.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                .clickable(onClick = onPinToNowBar)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("pin_now_bar_${event.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = appearance.skyHighlight,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Now Bar",
                                style = MaterialTheme.typography.labelSmall,
                                color = appearance.skyHighlight,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        if (!isSelectionMode) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (cat == EventCategory.HOMEWORK || cat == EventCategory.EXAM) {
                    IconButton(
                        onClick = onToggleCompleted,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.095f)
                            .testTag("toggle_complete_${event.id}")
                    ) {
                        Icon(
                            imageVector = if (event.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = if (event.completed) "Segna da fare" else "Segna completato",
                            tint = if (event.completed) appearance.tertiaryAccent else TextSecondary
                        )
                    }
                }
                IconButton(
                    onClick = onShare,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.095f)
                        .testTag("share_event_${event.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Condividi evento",
                        tint = appearance.skyHighlight.copy(alpha = 0.88f)
                    )
                }
                IconButton(
                    onClick = onQuickDelete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .liquidJelly(reduceMotion = reduceMotion, squishAmount = 0.095f)
                        .testTag("quick_delete_${event.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Elimina evento",
                        tint = GlassError.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyDayGlassCard(selectedDate: AppDate) {
    val appearance = LocalAppAppearance.current
    val reduceMotion = LocalLiquidGlassState.current.reduceMotion
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = RoundedCornerShape(22.dp),
                cornerRadius = 22.dp,
                tintColor = appearance.primaryAccent,
                baseAlpha = 0f,
                highlightAlpha = 0.48f,
                borderWidth = 0.95.dp
            )
    ) {
        AnimatedShimmerSweep(
            tint = appearance.tertiaryAccent,
            reduceMotion = reduceMotion,
            modifier = Modifier.matchParentSize()
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CrystalEmptyDayIllustration(
                primaryAccent = appearance.primaryAccent,
                secondaryAccent = appearance.secondaryAccent,
                tertiaryAccent = appearance.tertiaryAccent,
                isUpcoming = false,
                reduceMotion = reduceMotion
            )
            Text(
                text = "Giornata libera il ${selectedDate.formatItalianShort()}",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Text(
                text = "Prova: \"Ogni mercoledì palestra alle 18 per 3 volte\" o \"Verifica venerdì; Compiti domani\"",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun SmartQuickAddBarSection(
    viewModel: CalendarViewModel,
    selectedDate: AppDate,
    schedule: SchoolScheduleSettings,
    isCompactMultiWindow: Boolean = false,
    onOpenManualEditor: () -> Unit,
    onOpenDiaryScanner: () -> Unit
) {
    val quickInput by viewModel.quickInput.collectAsStateWithLifecycle()
    val parsedDrafts by viewModel.parsedDrafts.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val aiCheckEnabled by viewModel.aiCheckEnabled.collectAsStateWithLifecycle()
    val aiCheckState by viewModel.aiCheckState.collectAsStateWithLifecycle()

    val voiceController = rememberVoiceInputController(
        onTranscriptUpdate = { text, _ ->
            viewModel.updateQuickInput(text)
        },
        onListeningStarted = {
            viewModel.prewarmAiForVoice()
        }
    )

    SmartQuickAddBar(
        input = quickInput,
        drafts = parsedDrafts,
        selectedDate = selectedDate,
        schedule = schedule,
        isSaving = isSaving,
        aiCheckEnabled = aiCheckEnabled,
        aiCheckState = aiCheckState,
        isVoiceListening = voiceController.isListening,
        voiceRmsNormalized = voiceController.rmsNormalized,
        voiceError = voiceController.errorBanner,
        isCompactMultiWindow = isCompactMultiWindow,
        onToggleVoice = voiceController::toggle,
        onDismissVoiceError = voiceController::clearError,
        onInputChange = viewModel::updateQuickInput,
        onFocusChanged = viewModel::setQuickInputFocused,
        onToggleAiCheck = viewModel::toggleAiCheck,
        onVerifyWithAi = viewModel::verifyQuickInputWithAi,
        onSubmit = { viewModel.submitQuickEvent(bypassAi = false) },
        onSubmitWithoutAi = { viewModel.submitQuickEvent(bypassAi = true) },
        onConfirmPendingAi = viewModel::confirmPendingAiAction,
        onDismissAiPanel = viewModel::dismissAiPanel,
        onOpenManualEditor = onOpenManualEditor,
        onOpenDiaryScanner = onOpenDiaryScanner
    )
}

@Composable
private fun SmartQuickAddBar(
    input: String,
    drafts: List<ParsedEventDraft>,
    selectedDate: AppDate,
    schedule: SchoolScheduleSettings,
    isSaving: Boolean,
    aiCheckEnabled: Boolean,
    aiCheckState: AiCheckState,
    isVoiceListening: Boolean,
    voiceRmsNormalized: Float,
    voiceError: String?,
    isCompactMultiWindow: Boolean = false,
    onToggleVoice: () -> Unit,
    onDismissVoiceError: () -> Unit,
    onInputChange: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    onToggleAiCheck: () -> Unit,
    onVerifyWithAi: () -> Unit,
    onSubmit: () -> Unit,
    onSubmitWithoutAi: () -> Unit,
    onConfirmPendingAi: () -> Unit,
    onDismissAiPanel: () -> Unit,
    onOpenManualEditor: () -> Unit,
    onOpenDiaryScanner: () -> Unit
) {
    val appearance = LocalAppAppearance.current
    val quickReduceMotion = LocalLiquidGlassState.current.reduceMotion
    val firstDraft = drafts.firstOrNull()
    val rawActiveAccent = when {
        isVoiceListening -> appearance.tertiaryAccent
        firstDraft != null -> firstDraft.category.luminousColor()
        else -> appearance.primaryAccent
    }
    val activeAccent by animateColorAsState(
        targetValue = rawActiveAccent,
        animationSpec = tween(if (quickReduceMotion) 0 else 260),
        label = "quick_bar_accent"
    )
    val isAiChecking = aiCheckState is AiCheckState.Checking
    val verifiedAiState = aiCheckState as? AiCheckState.Verified
    val isAiVerified = verifiedAiState != null && verifiedAiState.input == input.trim()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(
                horizontal = if (isCompactMultiWindow) 8.dp else 14.dp,
                vertical = if (isCompactMultiWindow) 4.dp else 8.dp
            )
            .let {
                if (quickReduceMotion) it
                else it.animateContentSize(spring(dampingRatio = 0.72f, stiffness = 460f))
            },
        verticalArrangement = Arrangement.spacedBy(if (isCompactMultiWindow) 4.dp else 6.dp)
    ) {

        // Live Voice Listening / Voice Error Glass Pill
        AnimatedVisibility(
            visible = isVoiceListening || voiceError != null,
            enter = if (quickReduceMotion) EnterTransition.None else fadeIn() + expandVertically(),
            exit = if (quickReduceMotion) ExitTransition.None else fadeOut() + shrinkVertically()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(14.dp),
                        cornerRadius = 14.dp,
                        tintColor = if (isVoiceListening) appearance.tertiaryAccent else GlassError,
                        baseAlpha = 0f
                    )
                    .clickable {
                        if (isVoiceListening) onToggleVoice() else onDismissVoiceError()
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isVoiceListening) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = if (isVoiceListening) appearance.tertiaryAccent else GlassError,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (isVoiceListening) {
                        "In ascolto in italiano... parla ora (tocca per fermare)"
                    } else {
                        voiceError.orEmpty()
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        val looksNonCreate = remember(input) {
            input.isNotBlank() && SmartEventParser.looksLikeNonCreateCommandOrQuestion(input)
        }
        val showLocalDraftPreviews = drafts.isNotEmpty() &&
            !looksNonCreate &&
            aiCheckState !is AiCheckState.AssistantAnswer &&
            aiCheckState !is AiCheckState.PendingAction

        // AI Assistant direct answer card
        val answerState = aiCheckState as? AiCheckState.AssistantAnswer
        AnimatedVisibility(
            visible = answerState != null,
            enter = if (quickReduceMotion) EnterTransition.None else fadeIn() + expandVertically(),
            exit = if (quickReduceMotion) ExitTransition.None else fadeOut() + shrinkVertically()
        ) {
            if (answerState != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            cornerRadius = 18.dp,
                            tintColor = appearance.tertiaryAccent,
                            baseAlpha = 0.22f,
                            highlightAlpha = 0.56f,
                            borderWidth = 1.05.dp
                        )
                        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 10.dp)
                        .testTag("ai_answer_card"),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = appearance.tertiaryAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = answerState.note?.takeIf { it.isNotBlank() } ?: "Assistente AI",
                            style = MaterialTheme.typography.labelMedium,
                            color = appearance.tertiaryAccent,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismissAiPanel,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("ai_answer_dismiss_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Chiudi risposta AI",
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(end = 8.dp)
                    ) {
                        Text(
                            text = answerState.answerText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        // AI Pending Action confirmation card (deletions or inspected modifications)
        val pendingState = aiCheckState as? AiCheckState.PendingAction
        AnimatedVisibility(
            visible = pendingState != null,
            enter = if (quickReduceMotion) EnterTransition.None else fadeIn() + expandVertically(),
            exit = if (quickReduceMotion) ExitTransition.None else fadeOut() + shrinkVertically()
        ) {
            if (pendingState != null) {
                val actionAccent = if (pendingState.isDestructive) GlassError else appearance.tertiaryAccent
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            cornerRadius = 18.dp,
                            tintColor = actionAccent,
                            baseAlpha = 0.22f,
                            highlightAlpha = 0.56f,
                            borderWidth = 1.05.dp
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("ai_action_card"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (pendingState.isDestructive) Icons.Rounded.DeleteOutline else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = actionAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = pendingState.previewTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            val sub = pendingState.previewSubtitle
                            if (!sub.isNullOrBlank()) {
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .liquidJelly(reduceMotion = quickReduceMotion, squishAmount = 0.08f)
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(12.dp),
                                    cornerRadius = 12.dp,
                                    tintColor = GlassWhite,
                                    baseAlpha = 0f
                                )
                                .clickable(onClick = onDismissAiPanel)
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("ai_cancel_action_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Annulla",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .liquidJelly(reduceMotion = quickReduceMotion, squishAmount = 0.08f)
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(12.dp),
                                    cornerRadius = 12.dp,
                                    tintColor = actionAccent,
                                    baseAlpha = 0.24f
                                )
                                .clickable(enabled = !isSaving, onClick = onConfirmPendingAi)
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("ai_confirm_action_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Conferma",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // AI Error strip with manual fallback only when safe to save locally
        val errorState = aiCheckState as? AiCheckState.Error
        AnimatedVisibility(
            visible = errorState != null,
            enter = if (quickReduceMotion) EnterTransition.None else fadeIn() + expandVertically(),
            exit = if (quickReduceMotion) ExitTransition.None else fadeOut() + shrinkVertically()
        ) {
            if (errorState != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(14.dp),
                            cornerRadius = 14.dp,
                            tintColor = GlassError,
                            baseAlpha = 0.14f
                        )
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = errorState.message,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (errorState.canSaveLocally) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .liquidJelly(reduceMotion = quickReduceMotion, squishAmount = 0.08f)
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(10.dp),
                                    cornerRadius = 10.dp,
                                    tintColor = appearance.primaryAccent,
                                    baseAlpha = 0f
                                )
                                .clickable(onClick = onSubmitWithoutAi)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("ai_fallback_submit_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Salva locale",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismissAiPanel,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("ai_error_dismiss_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Chiudi errore AI",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Real-time NLP + AI verification preview chips
        val showPreviewChipsRow = (showLocalDraftPreviews || isAiChecking ||
            (aiCheckEnabled && input.isNotBlank() && aiCheckState !is AiCheckState.AssistantAnswer && aiCheckState !is AiCheckState.PendingAction))
        AnimatedVisibility(
            visible = showPreviewChipsRow,
            enter = if (quickReduceMotion) EnterTransition.None else fadeIn() + expandVertically(),
            exit = if (quickReduceMotion) ExitTransition.None else fadeOut() + shrinkVertically()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isAiChecking) {
                    PreviewChip(
                        text = "Controllo AI in corso...",
                        tint = appearance.tertiaryAccent
                    )
                } else if (isAiVerified) {
                    val note = verifiedAiState?.note
                    val isOffline = verifiedAiState?.isOffline == true
                    PreviewChip(
                        text = when {
                            isOffline && !note.isNullOrBlank() -> note
                            isOffline -> "Offline · Pronto"
                            !note.isNullOrBlank() -> "AI · $note"
                            else -> "Verificato da AI"
                        },
                        tint = if (isOffline) appearance.secondaryAccent else appearance.tertiaryAccent
                    )
                } else if (aiCheckEnabled && input.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .liquidJelly(reduceMotion = quickReduceMotion, squishAmount = 0.08f)
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(12.dp),
                                cornerRadius = 12.dp,
                                tintColor = appearance.tertiaryAccent,
                                baseAlpha = 0f
                            )
                            .clickable(enabled = !isSaving, onClick = onVerifyWithAi)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("verify_ai_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Controlla con AI",
                            tint = appearance.tertiaryAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (looksNonCreate) "Chiedi o esegui con AI" else "Controlla con AI",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (looksNonCreate) {
                        PreviewChip(
                            text = "Premi Invia per domanda o modifica AI",
                            tint = appearance.primaryAccent
                        )
                    }
                }

                if (showLocalDraftPreviews) {
                    if (drafts.size > 1) {
                        PreviewChip(
                            text = "${drafts.size} eventi pronti",
                            tint = appearance.tertiaryAccent
                        )
                        if (drafts.any { it.turnsOffSchoolForDay }) {
                            PreviewChip(
                                text = "Orario e notifica scuola SPENTI",
                                tint = appearance.secondaryAccent
                            )
                        }
                        drafts.take(4).forEach { d ->
                            PreviewChip(
                                text = "${d.title} · ${d.startDate.formatItalianShort()}",
                                tint = d.category.luminousColor()
                            )
                        }
                    } else if (firstDraft != null) {
                        PreviewChip(
                            text = "${firstDraft.title} · ${firstDraft.category.labelItalian}",
                            tint = activeAccent
                        )
                        PreviewChip(
                            text = when {
                                firstDraft.isMultiDay -> "${firstDraft.startDate.formatItalianShort()} → ${firstDraft.endDate.formatItalianShort()}"
                                firstDraft.allDay -> "Giornata intera · ${firstDraft.startDate.formatItalianShort()}"
                                firstDraft.startTime != null && firstDraft.endTime != null ->
                                    "${firstDraft.startDate.formatItalianShort()} · ${firstDraft.startTime.formatHHmm()}–${firstDraft.endTime.formatHHmm()}"
                                firstDraft.startTime != null ->
                                    "${firstDraft.startDate.formatItalianShort()} · Ore ${firstDraft.startTime.formatHHmm()}"
                                else -> firstDraft.startDate.formatItalianShort()
                            },
                            tint = appearance.primaryAccent
                        )
                        if (firstDraft.turnsOffSchoolForDay) {
                            PreviewChip(
                                text = "Orario e notifica scuola SPENTI",
                                tint = appearance.secondaryAccent
                            )
                        } else {
                            val activeRules = schedule.effectiveAlertRulesFor(firstDraft.category, firstDraft.allDay)
                            val shouldShowPreview = activeRules.isNotEmpty() && (
                                firstDraft.category == EventCategory.EXAM ||
                                    firstDraft.category == EventCategory.HOMEWORK ||
                                    firstDraft.category == EventCategory.BIRTHDAY ||
                                    !firstDraft.allDay
                                )
                            if (shouldShowPreview) {
                                PreviewChip(
                                    text = schedule.reminderSummaryFor(firstDraft.category, allDay = firstDraft.allDay),
                                    tint = activeAccent
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassSurface(
                    shape = RoundedCornerShape(26.dp),
                    cornerRadius = 26.dp,
                    tintColor = activeAccent,
                    baseAlpha = 0.09f,
                    highlightAlpha = 0.58f,
                    borderWidth = 1.15.dp
                )
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            IconButton(
                onClick = onOpenManualEditor,
                modifier = Modifier
                    .size(48.dp)
                    .liquidJelly(reduceMotion = quickReduceMotion, squishAmount = 0.125f)
                    .liquidGlassSurface(
                        shape = CircleShape,
                        cornerRadius = 24.dp,
                        tintColor = appearance.primaryAccent,
                        baseAlpha = 0.09f,
                        highlightAlpha = 0.58f,
                        borderWidth = 1.1.dp
                    )
                    .testTag("manual_add_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Aggiungi evento con editor",
                    tint = TextPrimary
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (input.isEmpty()) {
                    Text(
                        text = if (isVoiceListening) {
                            "Sto ascoltando..."
                        } else if (aiCheckEnabled) {
                            "Scrivi o detta (AI + offline)..."
                        } else {
                            "Es. Tra 3 giorni..."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isVoiceListening) appearance.tertiaryAccent else TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = input,
                    onValueChange = onInputChange,
                    singleLine = true,
                    cursorBrush = SolidColor(activeAccent),
                    textStyle = TextStyle(
                        fontFamily = PlusJakartaSansFamily,
                        fontSize = 15.sp,
                        color = TextPrimary
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSubmit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { onFocusChanged(it.isFocused) }
                        .testTag("quick_add_input")
                )
            }

            // Voice Dictation Orb
            val micPulseScale by animateFloatAsState(
                targetValue = if (isVoiceListening && !quickReduceMotion) 1.06f + voiceRmsNormalized * 0.14f else 1f,
                animationSpec = spring(dampingRatio = 0.45f, stiffness = 520f),
                label = "mic_pulse_scale"
            )
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .graphicsLayer {
                        if (micPulseScale != 1f) {
                            scaleX = micPulseScale
                            scaleY = micPulseScale
                        }
                    }
                    .liquidJelly(reduceMotion = quickReduceMotion, squishAmount = 0.11f),
                contentAlignment = Alignment.Center
            ) {
                if (isVoiceListening) {
                    GlassBreathingAura(
                        primaryAccent = appearance.tertiaryAccent,
                        tertiaryAccent = appearance.primaryAccent,
                        isActive = true,
                        reduceMotion = quickReduceMotion,
                        modifier = Modifier.size(46.dp)
                    )
                }
                IconButton(
                    onClick = onToggleVoice,
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlassSurface(
                            shape = CircleShape,
                            cornerRadius = 24.dp,
                            tintColor = if (isVoiceListening) appearance.tertiaryAccent else appearance.secondaryAccent,
                            baseAlpha = if (isVoiceListening) 0.24f else 0f,
                            highlightAlpha = if (isVoiceListening) 0.78f else 0.48f,
                            borderWidth = if (isVoiceListening) 1.25.dp else 0.85.dp
                        )
                        .testTag("voice_input_button")
                ) {
                    Icon(
                        imageVector = if (isVoiceListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = if (isVoiceListening) "Ferma dettatura vocale" else "Detta evento con voce",
                        tint = if (isVoiceListening) appearance.tertiaryAccent else TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // AI Toggle Orb
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .liquidJelly(reduceMotion = quickReduceMotion, squishAmount = 0.10f),
                contentAlignment = Alignment.Center
            ) {
                if (aiCheckEnabled || isAiChecking) {
                    GlassBreathingAura(
                        primaryAccent = appearance.primaryAccent,
                        tertiaryAccent = appearance.tertiaryAccent,
                        isActive = isAiChecking,
                        reduceMotion = quickReduceMotion,
                        modifier = Modifier.size(46.dp)
                    )
                }
                IconButton(
                    onClick = onToggleAiCheck,
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlassSurface(
                            shape = CircleShape,
                            cornerRadius = 24.dp,
                            tintColor = if (aiCheckEnabled) appearance.tertiaryAccent else appearance.secondaryAccent,
                            baseAlpha = 0f,
                            highlightAlpha = if (aiCheckEnabled) 0.54f else 0.36f,
                            borderWidth = if (aiCheckEnabled) 1.0.dp else 0.8.dp
                        )
                        .testTag("ai_check_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = if (aiCheckEnabled) "Controllo AI attivo, tocca per disattivare" else "Controllo AI disattivato, tocca per attivare",
                        tint = if (aiCheckEnabled) appearance.tertiaryAccent else TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Right-most Orb: Scanner (when input empty) <-> Send (when text ready)
            val showScannerOrb = input.isBlank() && !isSaving && !isAiChecking
            if (showScannerOrb) {
                IconButton(
                    onClick = onOpenDiaryScanner,
                    modifier = Modifier
                        .size(48.dp)
                        .liquidJelly(reduceMotion = quickReduceMotion, squishAmount = 0.115f)
                        .liquidGlassSurface(
                            shape = CircleShape,
                            cornerRadius = 24.dp,
                            tintColor = appearance.primaryAccent,
                            baseAlpha = 0f,
                            highlightAlpha = 0.56f,
                            borderWidth = 1.0.dp
                        )
                        .testTag("diary_scanner_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DocumentScanner,
                        contentDescription = "Scansiona diario o foto",
                        tint = appearance.skyHighlight,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                val readyToSend = input.isNotBlank() && !isSaving && !isAiChecking
                val sendScale by animateFloatAsState(
                    targetValue = if (readyToSend && !quickReduceMotion) 1.05f else 1f,
                    animationSpec = spring(dampingRatio = 0.42f, stiffness = 480f),
                    label = "send_orb_scale"
                )
                IconButton(
                    onClick = onSubmit,
                    enabled = readyToSend,
                    modifier = Modifier
                        .size(48.dp)
                        .graphicsLayer {
                            if (sendScale != 1f) {
                                scaleX = sendScale
                                scaleY = sendScale
                            }
                        }
                        .liquidJelly(reduceMotion = quickReduceMotion, squishAmount = 0.115f)
                        .liquidGlassSurface(
                            shape = CircleShape,
                            cornerRadius = 24.dp,
                            tintColor = if (input.isNotBlank()) activeAccent else appearance.primaryAccent,
                            baseAlpha = 0f,
                            highlightAlpha = if (input.isNotBlank()) 0.60f else 0.34f,
                            borderWidth = if (input.isNotBlank()) 1.1.dp else 0.8.dp
                        )
                        .testTag("quick_add_submit")
                ) {
                    if (isSaving || isAiChecking) {
                        GlassWaveBarsIndicator(
                            tint = activeAccent,
                            reduceMotion = quickReduceMotion,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Invia evento",
                            tint = if (input.isNotBlank()) activeAccent else TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewChip(text: String, tint: Color) {
    Box(
        modifier = Modifier
            .liquidJelly(squishAmount = 0.085f)
            .liquidGlassSurface(
                shape = RoundedCornerShape(12.dp),
                cornerRadius = 12.dp,
                tintColor = tint,
                baseAlpha = 0.08f,
                highlightAlpha = 0.70f
            )
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold
        )
    }
}
