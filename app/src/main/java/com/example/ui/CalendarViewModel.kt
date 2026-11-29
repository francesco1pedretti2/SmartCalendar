package com.example.ui

import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiAssistantResult
import com.example.ai.AiCommandAction
import com.example.ai.AiEventParser
import com.example.ai.BlackboardAnalysisResult
import com.example.ai.ExtractedAttendanceItem
import com.example.ai.ExtractedGradeItem
import com.example.ai.StudyPlanSessionDraft
import com.example.data.AttendanceRecord
import com.example.data.AttendanceType
import com.example.data.CalendarDataSource
import com.example.data.FlashcardItem
import com.example.data.StudyFocusSession
import com.example.data.StudyNoteItem
import com.example.data.StudyToolsStore
import com.example.data.SubjectMaterialItem
import com.example.data.UiPreferences
import com.example.domain.ParsedEventDraft
import com.example.domain.ProfessionalToolsEngine
import com.example.domain.RecurrenceType
import com.example.domain.RescheduleMove
import com.example.domain.SharePackage
import com.example.domain.SmartEventParser
import com.example.domain.TermRecoveryPlan
import com.example.model.AppDate
import com.example.model.AppTime
import com.example.model.CalendarEvent
import com.example.model.ChecklistItem
import com.example.model.EventCategory
import com.example.model.SchoolLesson
import com.example.model.SchoolScheduleSettings
import com.example.model.UiState
import com.example.notifications.SchoolReminderScheduler
import com.example.ui.components.GlassFocusMode
import com.example.ui.theme.AppAppearance
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.CalendarDensity
import com.example.ui.theme.GlassIntensity
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.UUID

enum class CalendarViewMode {
    MONTH,
    DAY_TIMELINE,
    UPCOMING,
    SEARCH_STATS,
    GRADES
}

enum class ImportExportTab {
    IMPORT,
    EXPORT
}

@Immutable
sealed interface AiCheckState {
    data object Idle : AiCheckState
    data class Checking(val input: String) : AiCheckState
    data class Verified(
        val input: String,
        val drafts: List<ParsedEventDraft>,
        val note: String?,
        val isOffline: Boolean = false
    ) : AiCheckState
    data class AssistantAnswer(
        val input: String,
        val answerText: String,
        val note: String?
    ) : AiCheckState
    data class PendingAction(
        val input: String,
        val result: AiAssistantResult,
        val previewTitle: String,
        val previewSubtitle: String?,
        val resolvedIdsCount: Int,
        val isDestructive: Boolean
    ) : AiCheckState
    data class Error(
        val input: String,
        val message: String,
        val canSaveLocally: Boolean = true
    ) : AiCheckState
}

class CalendarViewModel(
    private val repository: CalendarDataSource,
    private val scheduler: SchoolReminderScheduler,
    private val currentUserId: String,
    private val uiPreferences: UiPreferences? = null,
    private val todayProvider: () -> AppDate = { AppDate.today() },
    private val enableMidnightTicker: Boolean = true,
    private val isOnlineProvider: () -> Boolean = { true },
    private val onPrewarmAi: () -> Unit = {},
    private val studyToolsStore: StudyToolsStore? = null,
    private val onSyncExternalLive: (List<CalendarEvent>, SchoolScheduleSettings) -> Unit = { _, _ -> }
) : ViewModel() {

    init {
        studyToolsStore?.bindUser(currentUserId)
    }

    private val initialToday = todayProvider()

    private val _currentToday = MutableStateFlow(initialToday)
    val currentToday: StateFlow<AppDate> = _currentToday.asStateFlow()

    private val _selectedDate = MutableStateFlow(initialToday)
    val selectedDate: StateFlow<AppDate> = _selectedDate.asStateFlow()

    private val _visibleMonth = MutableStateFlow(initialToday.year to initialToday.month)
    val visibleMonth: StateFlow<Pair<Int, Int>> = _visibleMonth.asStateFlow()

    private val _periodNavDirection = MutableStateFlow(1)
    val periodNavDirection: StateFlow<Int> = _periodNavDirection.asStateFlow()

    private val _calendarViewMode = MutableStateFlow(
        uiPreferences?.appearanceFlow?.value?.defaultViewMode ?: CalendarViewMode.MONTH
    )
    val calendarViewMode: StateFlow<CalendarViewMode> = _calendarViewMode.asStateFlow()

    private val _quickInput = MutableStateFlow("")
    val quickInput: StateFlow<String> = _quickInput.asStateFlow()

    private val _isQuickInputFocused = MutableStateFlow(false)
    val isQuickInputFocused: StateFlow<Boolean> = _isQuickInputFocused.asStateFlow()

    private val _showCheckInSheet = MutableStateFlow(false)
    val showCheckInSheet: StateFlow<Boolean> = _showCheckInSheet.asStateFlow()

    private val _showSettings = MutableStateFlow(false)
    val showSettings: StateFlow<Boolean> = _showSettings.asStateFlow()

    private val _showDiaryScanner = MutableStateFlow(false)
    val showDiaryScanner: StateFlow<Boolean> = _showDiaryScanner.asStateFlow()

    private val _showTimetableSheet = MutableStateFlow(false)
    val showTimetableSheet: StateFlow<Boolean> = _showTimetableSheet.asStateFlow()

    private val _studyReviewPrefill = MutableStateFlow<Pair<String, String?>?>(null)
    val studyReviewPrefill: StateFlow<Pair<String, String?>?> = _studyReviewPrefill.asStateFlow()

    private val _focusTimerPrefill = MutableStateFlow<Pair<String, CalendarEvent?>?>(null)
    val focusTimerPrefill: StateFlow<Pair<String, CalendarEvent?>?> = _focusTimerPrefill.asStateFlow()

    private val _showStudyPlannerSheet = MutableStateFlow(false)
    val showStudyPlannerSheet: StateFlow<Boolean> = _showStudyPlannerSheet.asStateFlow()

    private val _studyPlannerPrefillEvent = MutableStateFlow<CalendarEvent?>(null)
    val studyPlannerPrefillEvent: StateFlow<CalendarEvent?> = _studyPlannerPrefillEvent.asStateFlow()

    private val _showQuickNotesSheet = MutableStateFlow(false)
    val showQuickNotesSheet: StateFlow<Boolean> = _showQuickNotesSheet.asStateFlow()

    private val _showPdfExportSheet = MutableStateFlow(false)
    val showPdfExportSheet: StateFlow<Boolean> = _showPdfExportSheet.asStateFlow()

    private val _showSubjectArchiveSheet = MutableStateFlow(false)
    val showSubjectArchiveSheet: StateFlow<Boolean> = _showSubjectArchiveSheet.asStateFlow()

    private val _showClassmateShareSheet = MutableStateFlow(false)
    val showClassmateShareSheet: StateFlow<Boolean> = _showClassmateShareSheet.asStateFlow()

    private val _oralSimulatorPrefill = MutableStateFlow<Pair<String, String?>?>(null)
    val oralSimulatorPrefill: StateFlow<Pair<String, String?>?> = _oralSimulatorPrefill.asStateFlow()

    private val _showBellSprintSheet = MutableStateFlow(false)
    val showBellSprintSheet: StateFlow<Boolean> = _showBellSprintSheet.asStateFlow()

    private val _showAttendanceSheet = MutableStateFlow(false)
    val showAttendanceSheet: StateFlow<Boolean> = _showAttendanceSheet.asStateFlow()

    private val _showRegisterPhotoImportSheet = MutableStateFlow(false)
    val showRegisterPhotoImportSheet: StateFlow<Boolean> = _showRegisterPhotoImportSheet.asStateFlow()

    private val _importExportTab = MutableStateFlow<ImportExportTab?>(null)
    val importExportTab: StateFlow<ImportExportTab?> = _importExportTab.asStateFlow()

    private val _exportPreselectedIds = MutableStateFlow<Set<String>?>(null)
    val exportPreselectedIds: StateFlow<Set<String>?> = _exportPreselectedIds.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _openEditorFromWidgetSignal = MutableStateFlow(false)
    val openEditorFromWidgetSignal: StateFlow<Boolean> = _openEditorFromWidgetSignal.asStateFlow()

    private val fallbackReduceAnimations = MutableStateFlow(false)
    val reduceAnimationsSetting: StateFlow<Boolean> =
        uiPreferences?.reduceAnimationsFlow ?: fallbackReduceAnimations.asStateFlow()

    private val fallbackAiCheckEnabled = MutableStateFlow(true)
    val aiCheckEnabled: StateFlow<Boolean> =
        uiPreferences?.aiCheckEnabledFlow ?: fallbackAiCheckEnabled.asStateFlow()

    private val fallbackSchoolMenuExpanded = MutableStateFlow(false)
    val schoolMenuExpanded: StateFlow<Boolean> =
        uiPreferences?.schoolMenuExpandedFlow ?: fallbackSchoolMenuExpanded.asStateFlow()

    private val fallbackLiveNowBarEnabled = MutableStateFlow(true)
    val liveNowBarEnabled: StateFlow<Boolean> =
        uiPreferences?.liveNowBarEnabledFlow ?: fallbackLiveNowBarEnabled.asStateFlow()

    private val fallbackAutoLiveLessons = MutableStateFlow(false)
    val autoLiveLessonsEnabled: StateFlow<Boolean> =
        uiPreferences?.autoLiveLessonsFlow ?: fallbackAutoLiveLessons.asStateFlow()

    private val fallbackClassQuietMode = MutableStateFlow(false)
    val classQuietModeEnabled: StateFlow<Boolean> =
        uiPreferences?.classQuietModeEnabledFlow ?: fallbackClassQuietMode.asStateFlow()

    private val fallbackAppearance = MutableStateFlow(AppAppearance.Default)
    val appearanceState: StateFlow<AppAppearance> =
        uiPreferences?.appearanceFlow ?: fallbackAppearance.asStateFlow()

    private val fallbackFocusSessions = MutableStateFlow<List<StudyFocusSession>>(emptyList())
    val focusSessionsState: StateFlow<List<StudyFocusSession>> =
        studyToolsStore?.focusSessionsFlow ?: fallbackFocusSessions.asStateFlow()

    private val fallbackStudyNotes = MutableStateFlow<List<StudyNoteItem>>(emptyList())
    val studyNotesState: StateFlow<List<StudyNoteItem>> =
        studyToolsStore?.studyNotesFlow ?: fallbackStudyNotes.asStateFlow()

    private val fallbackSubjectMaterials = MutableStateFlow<List<SubjectMaterialItem>>(emptyList())
    val subjectMaterialsState: StateFlow<List<SubjectMaterialItem>> =
        studyToolsStore?.subjectMaterialsFlow ?: fallbackSubjectMaterials.asStateFlow()

    private val fallbackAttendanceRecords = MutableStateFlow<List<AttendanceRecord>>(emptyList())
    val attendanceRecordsState: StateFlow<List<AttendanceRecord>> =
        studyToolsStore?.attendanceRecordsFlow ?: fallbackAttendanceRecords.asStateFlow()

    private val fallbackAnnualSchoolHours = MutableStateFlow(StudyToolsStore.DEFAULT_ANNUAL_SCHOOL_HOURS)
    val annualSchoolHoursState: StateFlow<Int> =
        studyToolsStore?.annualSchoolHoursFlow ?: fallbackAnnualSchoolHours.asStateFlow()

    private val _aiCheckState = MutableStateFlow<AiCheckState>(AiCheckState.Idle)
    val aiCheckState: StateFlow<AiCheckState> = _aiCheckState.asStateFlow()
    private var aiCheckJob: Job? = null

    val eventsState: StateFlow<UiState<List<CalendarEvent>>> = repository.observeEvents(currentUserId)
        .map<List<CalendarEvent>, UiState<List<CalendarEvent>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing calendar events", rootError)
            emit(UiState.Error(rootError.message ?: "Impossibile caricare gli eventi."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val scheduleState: StateFlow<SchoolScheduleSettings> = repository.observeScheduleSettings(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing school schedule", firestoreError ?: error)
            emit(SchoolScheduleSettings.defaultForUser(currentUserId))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = SchoolScheduleSettings.defaultForUser(currentUserId)
        )

    val parsedDrafts: StateFlow<List<ParsedEventDraft>> = combine(
        _quickInput,
        _selectedDate,
        _currentToday,
        _aiCheckState,
        scheduleState
    ) { text, date, today, aiState, sched ->
        val trimmed = text.trim()
        if (aiState is AiCheckState.Verified && aiState.input == trimmed) {
            aiState.drafts
        } else {
            SmartEventParser.parseMany(text, date, today, schedule = sched)
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    val glassFocusMode: StateFlow<GlassFocusMode> = combine(
        _showSettings,
        _showCheckInSheet,
        _isQuickInputFocused,
        parsedDrafts
    ) { inSettings, inCheckIn, inputFocused, drafts ->
        val first = drafts.firstOrNull()
        when {
            inSettings -> GlassFocusMode.SETTINGS
            inCheckIn -> GlassFocusMode.CHECK_IN
            first?.category == EventCategory.EXAM -> GlassFocusMode.EXAM_ALERT
            first?.category == EventCategory.BIRTHDAY -> GlassFocusMode.BIRTHDAY_GLOW
            inputFocused || first != null -> GlassFocusMode.COMPOSER
            else -> GlassFocusMode.CALENDAR
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = GlassFocusMode.CALENDAR
    )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureDefaultSchedule(currentUserId)
        }
        viewModelScope.launch {
            combine(eventsState, scheduleState, _currentToday) { evState, sched, _ ->
                if (evState is UiState.Success) {
                    evState.data to sched
                } else {
                    null
                }
            }
                .filterNotNull()
                .collect { (events, sched) ->
                    withContext(Dispatchers.IO) {
                        scheduler.syncReminders(events, sched)
                        onSyncExternalLive(events, sched)
                    }
                }
        }
        if (enableMidnightTicker) {
            viewModelScope.launch {
                while (isActive) {
                    delay(millisUntilNextMidnight())
                    refreshTodayIfNeeded()
                }
            }
        }
    }

    fun refreshTodayIfNeeded(newToday: AppDate = todayProvider()): Boolean {
        val previousToday = _currentToday.value
        if (newToday == previousToday) return false
        _currentToday.value = newToday
        if (_selectedDate.value == previousToday) {
            _selectedDate.value = newToday
        }
        if (_visibleMonth.value == (previousToday.year to previousToday.month)) {
            _visibleMonth.value = newToday.year to newToday.month
        }
        return true
    }

    private fun millisUntilNextMidnight(): Long {
        val now = Calendar.getInstance()
        val nextMidnight = (now.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 1)
            set(Calendar.MILLISECOND, 0)
        }
        return (nextMidnight.timeInMillis - now.timeInMillis).coerceAtLeast(1_000L)
    }

    fun onExternalOpenCheckIn(targetDateIso: String? = null) {
        if (!targetDateIso.isNullOrBlank()) {
            AppDate.parseIso(targetDateIso)?.let { date ->
                _selectedDate.value = date
                _visibleMonth.value = date.year to date.month
            }
        }
        _showCheckInSheet.value = true
    }

    fun onExternalWidgetAction(
        openEditor: Boolean,
        openUpcoming: Boolean,
        selectDateIso: String?
    ) {
        _showSettings.value = false
        if (!selectDateIso.isNullOrBlank()) {
            AppDate.parseIso(selectDateIso)?.let { date ->
                _selectedDate.value = date
                _visibleMonth.value = date.year to date.month
                _calendarViewMode.value = CalendarViewMode.MONTH
            }
        } else if (openUpcoming) {
            _calendarViewMode.value = CalendarViewMode.UPCOMING
        }
        if (openEditor) {
            _openEditorFromWidgetSignal.value = true
        }
    }

    fun consumeWidgetEditorSignal() {
        _openEditorFromWidgetSignal.value = false
    }

    fun onExternalShortcutAction(action: String, pinNowBarAction: () -> String) {
        _showSettings.value = false
        when (action) {
            "com.example.action.SHORTCUT_NEW_EVENT" -> {
                _openEditorFromWidgetSignal.value = true
            }
            "com.example.action.SHORTCUT_START_FOCUS" -> {
                _focusTimerPrefill.value = "Studio Generale" to null
            }
            "com.example.action.SHORTCUT_PIN_NOW_BAR" -> {
                _statusBanner.value = pinNowBarAction()
            }
            "com.example.action.SHORTCUT_TIMETABLE" -> {
                _showTimetableSheet.value = true
            }
        }
    }

    fun setCalendarViewMode(mode: CalendarViewMode) {
        _calendarViewMode.value = mode
    }

    fun selectDate(date: AppDate) {
        val prevSelected = _selectedDate.value
        val targetYm = date.year * 12 + date.month
        val currentYm = _visibleMonth.value.first * 12 + _visibleMonth.value.second
        if (targetYm != currentYm) {
            _periodNavDirection.value = if (targetYm > currentYm) 1 else -1
            _visibleMonth.value = date.year to date.month
        } else if (date != prevSelected) {
            _periodNavDirection.value = if (date > prevSelected) 1 else -1
        }
        _selectedDate.value = date
    }

    fun previousPeriod() {
        _periodNavDirection.value = -1
        when (_calendarViewMode.value) {
            CalendarViewMode.MONTH -> {
                val (y, m) = _visibleMonth.value
                _visibleMonth.value = AppDate.previousMonth(y, m)
            }
            CalendarViewMode.DAY_TIMELINE -> {
                _selectedDate.value = _selectedDate.value.minusDays(1).also { next ->
                    if (next.year != _visibleMonth.value.first || next.month != _visibleMonth.value.second) {
                        _visibleMonth.value = next.year to next.month
                    }
                }
            }
            CalendarViewMode.UPCOMING,
            CalendarViewMode.SEARCH_STATS,
            CalendarViewMode.GRADES -> Unit
        }
    }

    fun nextPeriod() {
        _periodNavDirection.value = 1
        when (_calendarViewMode.value) {
            CalendarViewMode.MONTH -> {
                val (y, m) = _visibleMonth.value
                _visibleMonth.value = AppDate.nextMonth(y, m)
            }
            CalendarViewMode.DAY_TIMELINE -> {
                _selectedDate.value = _selectedDate.value.plusDays(1).also { next ->
                    if (next.year != _visibleMonth.value.first || next.month != _visibleMonth.value.second) {
                        _visibleMonth.value = next.year to next.month
                    }
                }
            }
            CalendarViewMode.UPCOMING,
            CalendarViewMode.SEARCH_STATS,
            CalendarViewMode.GRADES -> Unit
        }
    }

    fun jumpToToday() {
        val today = todayProvider()
        val currentYm = _visibleMonth.value.first * 12 + _visibleMonth.value.second
        val targetYm = today.year * 12 + today.month
        _periodNavDirection.value = when {
            targetYm != currentYm -> if (targetYm > currentYm) 1 else -1
            today != _selectedDate.value -> if (today > _selectedDate.value) 1 else -1
            else -> _periodNavDirection.value
        }
        _currentToday.value = today
        _selectedDate.value = today
        _visibleMonth.value = today.year to today.month
    }

    fun updateQuickInput(value: String) {
        _quickInput.value = value
        val trimmed = value.trim()
        val currentAi = _aiCheckState.value
        val stale = when (currentAi) {
            is AiCheckState.Idle -> false
            is AiCheckState.Checking -> currentAi.input != trimmed
            is AiCheckState.Verified -> currentAi.input != trimmed
            is AiCheckState.AssistantAnswer -> currentAi.input != trimmed
            is AiCheckState.PendingAction -> currentAi.input != trimmed
            is AiCheckState.Error -> currentAi.input != trimmed
        }
        if (stale) {
            _aiCheckState.value = AiCheckState.Idle
        }
    }

    fun setQuickInputFocused(focused: Boolean) {
        _isQuickInputFocused.value = focused
        if (focused && aiCheckEnabled.value && isOnlineProvider()) {
            onPrewarmAi()
        }
    }

    fun prewarmAiForVoice() {
        if (aiCheckEnabled.value && isOnlineProvider()) {
            onPrewarmAi()
        }
    }

    fun isCurrentlyOnline(): Boolean = isOnlineProvider()

    fun toggleAiCheck() {
        val next = !aiCheckEnabled.value
        if (uiPreferences != null) {
            uiPreferences.setAiCheckEnabled(next)
        } else {
            fallbackAiCheckEnabled.value = next
        }
        if (!next) {
            _aiCheckState.value = AiCheckState.Idle
        } else if (isOnlineProvider()) {
            onPrewarmAi()
        }
        _statusBanner.value = if (next) {
            "Controllo AI attivo (veloce + offline)"
        } else {
            "Controllo AI disattivato (solo parser locale)"
        }
    }

    fun verifyQuickInputWithAi() {
        val raw = _quickInput.value.trim()
        if (raw.isBlank()) return
        aiCheckJob?.cancel()
        val online = isOnlineProvider()
        val currentEvents = (eventsState.value as? UiState.Success)?.data ?: emptyList()

        if (!online) {
            if (SmartEventParser.looksLikeNonCreateCommandOrQuestion(raw)) {
                val msg = "Offline: connettiti a Internet per usare l'assistente AI su modifiche o domande."
                _aiCheckState.value = AiCheckState.Error(raw, msg, canSaveLocally = false)
                _statusBanner.value = msg
                return
            }
            val offline = AiEventParser.parseOffline(
                rawInput = raw,
                selectedDate = _selectedDate.value,
                today = _currentToday.value,
                nowTime = AppTime.now(),
                schedule = scheduleState.value,
                note = "Offline · Analisi locale istantanea"
            )
            if (offline.drafts.isNotEmpty()) {
                _aiCheckState.value = AiCheckState.Verified(
                    input = raw,
                    drafts = offline.drafts,
                    note = offline.note,
                    isOffline = true
                )
            } else {
                val msg = "Offline: aggiungi almeno un titolo o una data chiara."
                _aiCheckState.value = AiCheckState.Error(raw, msg, canSaveLocally = true)
                _statusBanner.value = msg
            }
            return
        }

        aiCheckJob = viewModelScope.launch {
            _aiCheckState.value = AiCheckState.Checking(raw)
            val result = AiEventParser.analyzeCommandWithAi(
                rawInput = raw,
                selectedDate = _selectedDate.value,
                today = _currentToday.value,
                nowTime = AppTime.now(),
                schedule = scheduleState.value,
                existingEvents = currentEvents,
                isOnline = true,
                allowOfflineFallback = false
            )
            if (_quickInput.value.trim() != raw) return@launch
            result.onSuccess { assistant ->
                when (assistant.action) {
                    AiCommandAction.CREATE_EVENTS -> {
                        _aiCheckState.value = AiCheckState.Verified(
                            input = raw,
                            drafts = assistant.drafts,
                            note = assistant.note,
                            isOffline = assistant.isOffline
                        )
                    }
                    AiCommandAction.ANSWER_QUESTION -> {
                        _aiCheckState.value = AiCheckState.AssistantAnswer(
                            input = raw,
                            answerText = assistant.answerText ?: assistant.note ?: "Nessuna informazione trovata.",
                            note = assistant.note
                        )
                    }
                    AiCommandAction.UPDATE_EVENTS,
                    AiCommandAction.DELETE_EVENTS,
                    AiCommandAction.SET_COMPLETED,
                    AiCommandAction.SKIP_SCHOOL,
                    AiCommandAction.RESTORE_SCHOOL -> {
                        val pending = buildPendingActionState(raw, assistant, currentEvents)
                        if (pending == null) {
                            val msg = "Nessun evento corrispondente trovato nel calendario."
                            _aiCheckState.value = AiCheckState.Error(raw, msg, canSaveLocally = false)
                            _statusBanner.value = msg
                        } else {
                            _aiCheckState.value = pending
                        }
                    }
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Errore durante il controllo AI."
                val canLocal = !SmartEventParser.looksLikeNonCreateCommandOrQuestion(raw)
                _aiCheckState.value = AiCheckState.Error(raw, msg, canSaveLocally = canLocal)
                _statusBanner.value = msg
            }
        }
    }

    fun dismissAiPanel() {
        _aiCheckState.value = AiCheckState.Idle
    }

    fun confirmPendingAiAction() {
        val pending = _aiCheckState.value as? AiCheckState.PendingAction ?: return
        viewModelScope.launch {
            executeAssistantAction(pending.result, sourcePrefix = "AI")
        }
    }

    fun submitQuickEvent(bypassAi: Boolean = false) {
        val raw = _quickInput.value.trim()
        if (raw.isBlank()) return

        viewModelScope.launch {
            val useAi = aiCheckEnabled.value && !bypassAi
            val currentAi = _aiCheckState.value
            val sched = scheduleState.value
            val now = AppTime.now()
            val currentEvents = (eventsState.value as? UiState.Success)?.data ?: emptyList()

            if (useAi && currentAi is AiCheckState.PendingAction && currentAi.input == raw) {
                executeAssistantAction(currentAi.result, sourcePrefix = "AI")
                return@launch
            }

            if (useAi && currentAi is AiCheckState.Verified && currentAi.input == raw) {
                saveDraftsFromQuickBar(
                    draftsToSave = currentAi.drafts,
                    sourcePrefix = if (currentAi.isOffline) "Offline" else "AI"
                )
                return@launch
            }

            if (useAi) {
                val online = isOnlineProvider()
                val localDrafts = SmartEventParser.parseMany(
                    rawInput = raw,
                    selectedDate = _selectedDate.value,
                    today = _currentToday.value,
                    nowTime = now,
                    schedule = sched
                )
                val looksNonCreate = SmartEventParser.looksLikeNonCreateCommandOrQuestion(raw)

                when {
                    !online && looksNonCreate -> {
                        val msg = "Connettiti a Internet per usare l'assistente AI su domande o modifiche."
                        _aiCheckState.value = AiCheckState.Error(raw, msg, canSaveLocally = false)
                        _statusBanner.value = msg
                        return@launch
                    }
                    !online -> {
                        saveDraftsFromQuickBar(localDrafts, sourcePrefix = "Offline")
                        return@launch
                    }
                    !looksNonCreate && localDrafts.isNotEmpty() && !SmartEventParser.needsCloudAiRefinement(raw, localDrafts) -> {
                        // Clear syntax fast-path: <2ms local execution with zero cloud latency
                        saveDraftsFromQuickBar(localDrafts, sourcePrefix = "AI Rapida")
                        return@launch
                    }
                    else -> {
                        aiCheckJob?.cancel()
                        _isSaving.value = true
                        _aiCheckState.value = AiCheckState.Checking(raw)
                        val aiResult = AiEventParser.analyzeCommandWithAi(
                            rawInput = raw,
                            selectedDate = _selectedDate.value,
                            today = _currentToday.value,
                            nowTime = now,
                            schedule = sched,
                            existingEvents = currentEvents,
                            isOnline = true,
                            allowOfflineFallback = !looksNonCreate
                        )
                        val assistant = aiResult.getOrElse { err ->
                            _isSaving.value = false
                            val msg = err.localizedMessage ?: "Errore durante il controllo AI."
                            _aiCheckState.value = AiCheckState.Error(raw, msg, canSaveLocally = !looksNonCreate)
                            _statusBanner.value = msg
                            return@launch
                        }
                        val prefix = if (assistant.isOffline) "Offline" else "AI"
                        when (assistant.action) {
                            AiCommandAction.CREATE_EVENTS -> {
                                saveDraftsFromQuickBar(assistant.drafts, sourcePrefix = prefix)
                            }
                            AiCommandAction.ANSWER_QUESTION -> {
                                _isSaving.value = false
                                _aiCheckState.value = AiCheckState.AssistantAnswer(
                                    input = raw,
                                    answerText = assistant.answerText ?: assistant.note ?: "Nessuna informazione trovata.",
                                    note = assistant.note
                                )
                            }
                            AiCommandAction.DELETE_EVENTS -> {
                                _isSaving.value = false
                                val pending = buildPendingActionState(raw, assistant, currentEvents)
                                if (pending == null) {
                                    val msg = "Nessun evento corrispondente trovato da eliminare."
                                    _aiCheckState.value = AiCheckState.Error(raw, msg, canSaveLocally = false)
                                    _statusBanner.value = msg
                                } else {
                                    _aiCheckState.value = pending
                                }
                            }
                            AiCommandAction.UPDATE_EVENTS,
                            AiCommandAction.SET_COMPLETED,
                            AiCommandAction.SKIP_SCHOOL,
                            AiCommandAction.RESTORE_SCHOOL -> {
                                executeAssistantAction(assistant, sourcePrefix = prefix)
                            }
                        }
                        return@launch
                    }
                }
            } else {
                val localDrafts = SmartEventParser.parseMany(raw, _selectedDate.value, _currentToday.value, now, sched)
                saveDraftsFromQuickBar(localDrafts, sourcePrefix = null)
            }
        }
    }

    private suspend fun saveDraftsFromQuickBar(
        draftsToSave: List<ParsedEventDraft>,
        sourcePrefix: String?
    ) {
        if (draftsToSave.isEmpty()) {
            _isSaving.value = false
            _aiCheckState.value = AiCheckState.Idle
            _statusBanner.value = "Scrivi almeno un titolo o una data per creare l'evento"
            return
        }

        _isSaving.value = true
        val result = repository.addEventsBatch(currentUserId, draftsToSave)
        if (result.isSuccess) {
            val skippedDrafts = draftsToSave.filter { it.turnsOffSchoolForDay }
            if (skippedDrafts.isNotEmpty()) {
                var updatedSchedule = scheduleState.value
                val todayNow = _currentToday.value
                skippedDrafts.forEach { d ->
                    updatedSchedule = updatedSchedule.addSkippedSchoolRange(d.startDate, d.endDate, todayNow)
                }
                repository.saveScheduleSettings(currentUserId, updatedSchedule)
            }
        }
        _isSaving.value = false
        result.onSuccess {
            _quickInput.value = ""
            _aiCheckState.value = AiCheckState.Idle
            val first = draftsToSave.first()
            _selectedDate.value = first.startDate
            _visibleMonth.value = first.startDate.year to first.startDate.month
            val skippedCount = draftsToSave.count { it.turnsOffSchoolForDay }
            val baseMsg = when {
                skippedCount > 0 && draftsToSave.size == 1 ->
                    "A casa da scuola (${first.startDate.formatItalianShort()}): orario e notifica fine lezioni spenti per quel giorno"
                skippedCount > 0 ->
                    "Aggiunti ${draftsToSave.size} eventi · Orario e notifica scuola spenti per i giorni a casa"
                draftsToSave.size == 1 ->
                    buildSavedMessage(first.category, first.title)
                else ->
                    "Aggiunti ${draftsToSave.size} eventi al calendario!"
            }
            _statusBanner.value = if (sourcePrefix != null) "$sourcePrefix · $baseMsg" else baseMsg
        }.onFailure { err ->
            _statusBanner.value = err.localizedMessage ?: "Errore durante il salvataggio"
        }
    }

    private fun buildPendingActionState(
        raw: String,
        result: AiAssistantResult,
        currentEvents: List<CalendarEvent>
    ): AiCheckState.PendingAction? {
        val byId = currentEvents.associateBy { it.id }
        return when (result.action) {
            AiCommandAction.DELETE_EVENTS -> {
                val ids = AiEventParser.resolveMatchingEventIds(result, currentEvents)
                if (ids.isEmpty()) return null
                val firstTitle = ids.firstNotNullOfOrNull { byId[it]?.title } ?: "Evento"
                val preview = if (ids.size == 1) {
                    "Eliminare \"$firstTitle\"?"
                } else {
                    "Eliminare ${ids.size} eventi (es. \"$firstTitle\")?"
                }
                AiCheckState.PendingAction(
                    input = raw,
                    result = result,
                    previewTitle = preview,
                    previewSubtitle = result.note ?: "Tocca Conferma per rimuoverli dal calendario",
                    resolvedIdsCount = ids.size,
                    isDestructive = true
                )
            }
            AiCommandAction.SET_COMPLETED -> {
                val ids = AiEventParser.resolveMatchingEventIds(result, currentEvents)
                if (ids.isEmpty()) return null
                val verb = if (result.completedValue) "Segnare completati" else "Riaprire"
                val firstTitle = ids.firstNotNullOfOrNull { byId[it]?.title } ?: "Evento"
                val preview = if (ids.size == 1) {
                    "$verb \"$firstTitle\""
                } else {
                    "$verb ${ids.size} eventi"
                }
                AiCheckState.PendingAction(
                    input = raw,
                    result = result,
                    previewTitle = preview,
                    previewSubtitle = result.note,
                    resolvedIdsCount = ids.size,
                    isDestructive = false
                )
            }
            AiCommandAction.UPDATE_EVENTS -> {
                val validMuts = result.mutations.filter { it.targetEventId in byId }
                if (validMuts.isEmpty()) return null
                val first = validMuts.first()
                val existing = byId[first.targetEventId]
                val preview = if (validMuts.size == 1) {
                    val targetDateStr = first.newStartDate?.formatItalianShort()
                    val targetTimeStr = first.newStartTime?.formatHHmm()
                    val detail = listOfNotNull(targetDateStr, targetTimeStr).joinToString(" · ")
                    val name = first.newTitle ?: existing?.title ?: first.targetTitlePreview ?: "Evento"
                    if (detail.isNotBlank()) "Modifica \"$name\" → $detail" else "Modifica \"$name\""
                } else {
                    "Aggiornare ${validMuts.size} eventi nel calendario"
                }
                AiCheckState.PendingAction(
                    input = raw,
                    result = result,
                    previewTitle = preview,
                    previewSubtitle = result.note,
                    resolvedIdsCount = validMuts.size,
                    isDestructive = false
                )
            }
            AiCommandAction.SKIP_SCHOOL, AiCommandAction.RESTORE_SCHOOL -> {
                val count = maxOf(result.schoolDates.size, result.drafts.size)
                if (count == 0) return null
                val preview = if (result.action == AiCommandAction.SKIP_SCHOOL) {
                    "Disattivare scuola per $count ${if (count == 1) "giorno" else "giorni"}"
                } else {
                    "Riattivare scuola per $count ${if (count == 1) "giorno" else "giorni"}"
                }
                AiCheckState.PendingAction(
                    input = raw,
                    result = result,
                    previewTitle = preview,
                    previewSubtitle = result.note,
                    resolvedIdsCount = count,
                    isDestructive = false
                )
            }
            else -> null
        }
    }

    private suspend fun executeAssistantAction(
        result: AiAssistantResult,
        sourcePrefix: String
    ) {
        val currentEvents = (eventsState.value as? UiState.Success)?.data ?: emptyList()
        val byId = currentEvents.associateBy { it.id }

        when (result.action) {
            AiCommandAction.CREATE_EVENTS -> {
                saveDraftsFromQuickBar(result.drafts, sourcePrefix)
            }
            AiCommandAction.ANSWER_QUESTION -> {
                _aiCheckState.value = AiCheckState.AssistantAnswer(
                    input = _quickInput.value.trim(),
                    answerText = result.answerText ?: result.note ?: "Nessuna informazione trovata.",
                    note = result.note
                )
            }
            AiCommandAction.UPDATE_EVENTS -> {
                val validMuts = result.mutations.filter { it.targetEventId in byId }
                if (validMuts.isEmpty()) {
                    _isSaving.value = false
                    _statusBanner.value = "Nessun evento corrispondente trovato da modificare."
                    return
                }
                _isSaving.value = true
                var successCount = 0
                var lastErr: Throwable? = null
                var focusDate: AppDate? = null

                for (m in validMuts) {
                    val ev = byId[m.targetEventId] ?: continue
                    val nextCategory = m.newCategory ?: ev.categoryEnum
                    val origSpanDays = AppDate.daysBetween(ev.startAppDate, ev.endAppDate).coerceAtLeast(0)
                    val nextStartDate = m.newStartDate ?: ev.startAppDate
                    val nextEndDate = when {
                        m.newEndDate != null && m.newEndDate >= nextStartDate -> m.newEndDate
                        m.newStartDate != null -> nextStartDate.plusDays(origSpanDays)
                        ev.endAppDate >= nextStartDate -> ev.endAppDate
                        else -> nextStartDate
                    }
                    val nextAllDay = when {
                        nextCategory == EventCategory.BIRTHDAY -> true
                        m.clearTime -> true
                        m.newAllDay != null -> m.newAllDay
                        m.newStartTime != null -> false
                        else -> ev.allDay
                    }
                    val nextStartTime = if (nextAllDay) null else (m.newStartTime ?: ev.startAppTime)?.formatHHmm()
                    val origEndTime = ev.endAppTime
                    val nextEndTime = when {
                        nextAllDay || m.clearTime -> null
                        m.newEndTime != null -> m.newEndTime.formatHHmm()
                        m.newStartTime != null && origEndTime != null && origEndTime > m.newStartTime -> origEndTime.formatHHmm()
                        m.newStartTime == null -> ev.endTime
                        else -> null
                    }
                    val nextChecklist = if (m.checklistItems != null) {
                        val existingByText = ChecklistItem.decodeList(ev.checklist)
                            .associateBy { it.text.trim().lowercase() }
                        val items = m.checklistItems.mapIndexed { idx, txt ->
                            val clean = txt.trim().take(120)
                            val prev = existingByText[clean.lowercase()]
                            ChecklistItem(
                                id = prev?.id ?: "ai_mut_${idx}_${clean.hashCode()}",
                                text = clean,
                                done = prev?.done ?: false
                            )
                        }
                        ChecklistItem.encodeList(items)
                    } else {
                        ev.checklist
                    }
                    val res = repository.updateEvent(
                        userId = currentUserId,
                        eventId = ev.id,
                        title = m.newTitle ?: ev.title,
                        category = nextCategory,
                        startDate = nextStartDate.toIsoString(),
                        endDate = nextEndDate.toIsoString(),
                        allDay = nextAllDay,
                        startTime = nextStartTime,
                        endTime = nextEndTime,
                        notes = m.notes ?: ev.notes,
                        completed = m.completed ?: ev.completed,
                        recurrenceLabel = ev.recurrenceLabel,
                        customAlerts = ev.customAlerts,
                        attachments = ev.attachments,
                        checklist = nextChecklist,
                        subject = m.subject ?: ev.subject,
                        grade = m.grade ?: ev.grade
                    )
                    if (res.isSuccess) {
                        successCount++
                        if (focusDate == null) focusDate = nextStartDate
                    } else {
                        lastErr = res.exceptionOrNull()
                    }
                }
                _isSaving.value = false
                if (successCount > 0) {
                    _quickInput.value = ""
                    _aiCheckState.value = AiCheckState.Idle
                    focusDate?.let { d ->
                        _selectedDate.value = d
                        _visibleMonth.value = d.year to d.month
                    }
                    val summary = result.note ?: if (successCount == 1) {
                        "Evento aggiornato"
                    } else {
                        "Aggiornati $successCount eventi"
                    }
                    _statusBanner.value = "$sourcePrefix · $summary"
                } else {
                    _statusBanner.value = lastErr?.localizedMessage ?: "Impossibile aggiornare gli eventi"
                }
            }
            AiCommandAction.DELETE_EVENTS -> {
                val ids = AiEventParser.resolveMatchingEventIds(result, currentEvents)
                if (ids.isEmpty()) {
                    _isSaving.value = false
                    _statusBanner.value = "Nessun evento corrispondente trovato da eliminare."
                    return
                }
                _isSaving.value = true
                val idSet = ids.toSet()
                val res = repository.deleteEventsBatch(currentUserId, idSet)
                var restoredSchool = false
                if (res.isSuccess) {
                    restoredSchool = restoreSchoolDatesForDeletedEvents(idSet)
                }
                _isSaving.value = false
                res.onSuccess {
                    _quickInput.value = ""
                    _aiCheckState.value = AiCheckState.Idle
                    val base = if (ids.size == 1) {
                        "Evento eliminato"
                    } else {
                        "Eliminati ${ids.size} eventi"
                    }
                    val suffix = if (restoredSchool) " · Orario scuola riattivato" else ""
                    _statusBanner.value = "$sourcePrefix · $base$suffix"
                }.onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Impossibile eliminare gli eventi"
                }
            }
            AiCommandAction.SET_COMPLETED -> {
                val ids = AiEventParser.resolveMatchingEventIds(result, currentEvents)
                if (ids.isEmpty()) {
                    _isSaving.value = false
                    _statusBanner.value = "Nessun evento corrispondente trovato."
                    return
                }
                _isSaving.value = true
                val res = repository.markEventsCompletedBatch(currentUserId, ids.toSet(), result.completedValue)
                _isSaving.value = false
                res.onSuccess {
                    _quickInput.value = ""
                    _aiCheckState.value = AiCheckState.Idle
                    val stateLabel = if (result.completedValue) {
                        if (ids.size == 1) "evento completato" else "eventi completati"
                    } else {
                        if (ids.size == 1) "evento riaperto" else "eventi riaperti"
                    }
                    _statusBanner.value = "$sourcePrefix · ${ids.size} $stateLabel"
                }.onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Impossibile aggiornare lo stato"
                }
            }
            AiCommandAction.SKIP_SCHOOL -> {
                _isSaving.value = true
                val todayNow = _currentToday.value
                var updated = scheduleState.value
                val dates = (result.schoolDates + result.drafts.map { it.startDate }).distinct()
                dates.forEach { d ->
                    updated = updated.addSkippedSchoolRange(d, d, todayNow)
                }
                if (result.drafts.isNotEmpty()) {
                    repository.addEventsBatch(currentUserId, result.drafts)
                }
                val res = repository.saveScheduleSettings(currentUserId, updated)
                _isSaving.value = false
                res.onSuccess {
                    _quickInput.value = ""
                    _aiCheckState.value = AiCheckState.Idle
                    dates.firstOrNull()?.let { d ->
                        _selectedDate.value = d
                        _visibleMonth.value = d.year to d.month
                    }
                    _statusBanner.value = "$sourcePrefix · Scuola spenta per ${dates.size} ${if (dates.size == 1) "giorno" else "giorni"}"
                }.onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Errore aggiornamento orario scuola"
                }
            }
            AiCommandAction.RESTORE_SCHOOL -> {
                _isSaving.value = true
                val todayNow = _currentToday.value
                var updated = scheduleState.value
                result.schoolDates.forEach { d ->
                    updated = updated.removeSkippedSchoolDate(d, todayNow)
                }
                val res = repository.saveScheduleSettings(currentUserId, updated)
                _isSaving.value = false
                res.onSuccess {
                    _quickInput.value = ""
                    _aiCheckState.value = AiCheckState.Idle
                    _statusBanner.value = "$sourcePrefix · Orario scuola riattivato"
                }.onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Errore riattivazione orario scuola"
                }
            }
        }
    }

    fun saveEventManual(
        editingEventId: String?,
        title: String,
        category: EventCategory,
        startDate: AppDate,
        endDate: AppDate,
        allDay: Boolean,
        startTime: AppTime?,
        endTime: AppTime?,
        notes: String?,
        completed: Boolean,
        recurrenceType: RecurrenceType = RecurrenceType.NONE,
        recurrenceCount: Int = 1,
        recurrenceWeekdays: List<Int> = emptyList(),
        customAlerts: String? = null,
        attachments: String? = null,
        checklist: String? = null,
        subject: String? = null,
        grade: Double? = null,
        fromCheckIn: Boolean = false
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val finalAllDay = if (category == EventCategory.BIRTHDAY) true else allDay
            val isSkipSchool = SmartEventParser.detectTurnsOffSchool(title)
            val effectiveCustomAlerts = customAlerts ?: if (isSkipSchool) "NONE" else null
            val resolvedSubject = subject?.trim()?.take(50)?.takeIf { it.isNotEmpty() }
                ?: SmartEventParser.detectSubject(title, category)
            val cleanGrade = grade?.coerceIn(1.0, 10.0)
            val effectiveWeekdays = if (recurrenceType == RecurrenceType.WEEKLY) {
                recurrenceWeekdays.filter { it in 1..7 }.distinct().sorted()
            } else {
                emptyList()
            }
            val result = if (editingEventId.isNullOrBlank()) {
                if (recurrenceType != RecurrenceType.NONE && recurrenceCount > 1) {
                    val spanDays = AppDate.daysBetween(startDate, endDate).coerceAtLeast(0)
                    val dates = SmartEventParser.generateRecurrenceDates(
                        startDate = startDate,
                        recurrenceType = recurrenceType,
                        weekdays = effectiveWeekdays,
                        count = recurrenceCount
                    )
                    val baseRecurrenceLabel = if (recurrenceType == RecurrenceType.WEEKLY && effectiveWeekdays.isNotEmpty()) {
                        val dayNames = effectiveWeekdays.joinToString(", ") { day ->
                            when (day) {
                                1 -> "Lun"
                                2 -> "Mar"
                                3 -> "Mer"
                                4 -> "Gio"
                                5 -> "Ven"
                                6 -> "Sab"
                                7 -> "Dom"
                                else -> ""
                            }
                        }
                        "Ogni $dayNames"
                    } else {
                        recurrenceType.labelItalian
                    }
                    val drafts = dates.mapIndexed { idx, occDate ->
                        ParsedEventDraft(
                            title = title.trim(),
                            category = category,
                            startDate = occDate,
                            endDate = occDate.plusDays(spanDays),
                            allDay = finalAllDay,
                            startTime = if (finalAllDay) null else startTime,
                            endTime = if (finalAllDay) null else endTime,
                            notes = notes.orEmpty(),
                            recurrenceLabel = "$baseRecurrenceLabel (${idx + 1}/${dates.size})",
                            turnsOffSchoolForDay = isSkipSchool,
                            subject = resolvedSubject,
                            checklist = checklist,
                            attachments = attachments
                        )
                    }
                    repository.addEventsBatch(currentUserId, drafts, customAlerts = effectiveCustomAlerts)
                } else {
                    repository.addEvent(
                        userId = currentUserId,
                        title = title,
                        category = category,
                        startDate = startDate.toIsoString(),
                        endDate = endDate.toIsoString(),
                        allDay = finalAllDay,
                        startTime = if (finalAllDay) null else startTime?.formatHHmm(),
                        endTime = if (finalAllDay) null else endTime?.formatHHmm(),
                        notes = notes,
                        customAlerts = effectiveCustomAlerts,
                        attachments = attachments,
                        checklist = checklist,
                        subject = resolvedSubject,
                        grade = cleanGrade
                    )
                }
            } else {
                repository.updateEvent(
                    userId = currentUserId,
                    eventId = editingEventId,
                    title = title,
                    category = category,
                    startDate = startDate.toIsoString(),
                    endDate = endDate.toIsoString(),
                    allDay = finalAllDay,
                    startTime = if (finalAllDay) null else startTime?.formatHHmm(),
                    endTime = if (finalAllDay) null else endTime?.formatHHmm(),
                    notes = notes,
                    completed = completed,
                    customAlerts = effectiveCustomAlerts,
                    attachments = attachments,
                    checklist = checklist,
                    subject = resolvedSubject,
                    grade = cleanGrade
                )
            }
            if (result.isSuccess && isSkipSchool) {
                var updatedSchedule = scheduleState.value
                val todayNow = _currentToday.value
                if (editingEventId.isNullOrBlank() && recurrenceType != RecurrenceType.NONE && recurrenceCount > 1) {
                    val spanDays = AppDate.daysBetween(startDate, endDate).coerceAtLeast(0)
                    SmartEventParser.generateRecurrenceDates(
                        startDate = startDate,
                        recurrenceType = recurrenceType,
                        weekdays = effectiveWeekdays,
                        count = recurrenceCount
                    ).forEach { occ ->
                        updatedSchedule = updatedSchedule.addSkippedSchoolRange(occ, occ.plusDays(spanDays), todayNow)
                    }
                } else {
                    updatedSchedule = updatedSchedule.addSkippedSchoolRange(startDate, endDate, todayNow)
                }
                repository.saveScheduleSettings(currentUserId, updatedSchedule)
            }
            _isSaving.value = false
            result.onSuccess {
                if (fromCheckIn) {
                    repository.markCheckInDone(currentUserId, AppDate.today().toIsoString())
                }
                _selectedDate.value = startDate
                _visibleMonth.value = startDate.year to startDate.month
                _statusBanner.value = when {
                    isSkipSchool ->
                        "A casa da scuola (${startDate.formatItalianShort()}): orario e notifica fine lezioni spenti"
                    editingEventId.isNullOrBlank() && recurrenceType != RecurrenceType.NONE && recurrenceCount > 1 ->
                        "Creati $recurrenceCount eventi (${recurrenceType.labelItalian})"
                    else ->
                        buildSavedMessage(category, title.trim(), effectiveCustomAlerts)
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Impossibile salvare l'evento"
            }
        }
    }

    fun submitCheckInQuickLine(rawText: String, forcedCategory: EventCategory?, forcedDate: AppDate?) {
        val baseDate = forcedDate ?: _selectedDate.value
        val parsed = SmartEventParser.parseMany(
            rawInput = rawText,
            selectedDate = baseDate,
            today = _currentToday.value,
            nowTime = AppTime.now(),
            schedule = scheduleState.value
        )
        if (parsed.isEmpty()) return
        val adjusted = parsed.map { draft ->
            val cat = forcedCategory ?: draft.category
            val allDay = if (cat == EventCategory.BIRTHDAY) true else draft.allDay
            draft.copy(
                category = cat,
                allDay = allDay,
                startDate = forcedDate ?: draft.startDate,
                endDate = forcedDate ?: draft.endDate,
                startTime = if (allDay) null else draft.startTime,
                endTime = if (allDay) null else draft.endTime
            )
        }
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.addEventsBatch(currentUserId, adjusted)
            if (res.isSuccess) {
                val skipped = adjusted.filter { it.turnsOffSchoolForDay }
                if (skipped.isNotEmpty()) {
                    var updatedSchedule = scheduleState.value
                    val todayNow = _currentToday.value
                    skipped.forEach { d ->
                        updatedSchedule = updatedSchedule.addSkippedSchoolRange(d.startDate, d.endDate, todayNow)
                    }
                    repository.saveScheduleSettings(currentUserId, updatedSchedule)
                }
            }
            _isSaving.value = false
            res.onSuccess {
                repository.markCheckInDone(currentUserId, AppDate.today().toIsoString())
                val first = adjusted.first()
                _selectedDate.value = first.startDate
                _visibleMonth.value = first.startDate.year to first.startDate.month
                _statusBanner.value = when {
                    adjusted.any { it.turnsOffSchoolForDay } ->
                        "A casa da scuola (${first.startDate.formatItalianShort()}): orario e notifica spenti"
                    adjusted.size == 1 ->
                        buildSavedMessage(first.category, first.title)
                    else ->
                        "Aggiunti ${adjusted.size} eventi!"
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Impossibile salvare"
            }
        }
    }

    fun dismissCheckInForToday() {
        _showCheckInSheet.value = false
        viewModelScope.launch {
            repository.markCheckInDone(currentUserId, AppDate.today().toIsoString())
        }
    }

    fun openCheckInSheet() {
        _showCheckInSheet.value = true
    }

    fun hideCheckInSheet() {
        _showCheckInSheet.value = false
    }

    fun toggleCompleted(event: CalendarEvent) {
        viewModelScope.launch {
            repository.toggleEventCompleted(currentUserId, event.id, !event.completed)
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Errore aggiornamento"
                }
        }
    }

    fun toggleEventChecklistItem(event: CalendarEvent, itemId: String) {
        val current = event.parsedChecklist()
        if (current.isEmpty()) return
        val updated = current.map { item ->
            if (item.id == itemId) item.copy(done = !item.done) else item
        }
        val encoded = ChecklistItem.encodeList(updated)
        viewModelScope.launch {
            repository.updateEventChecklist(currentUserId, event.id, encoded)
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Errore aggiornamento checklist"
                }
        }
    }

    fun updateEventGradeQuick(eventId: String, subject: String?, grade: Double?) {
        viewModelScope.launch {
            _isSaving.value = true
            repository.updateEventGrade(currentUserId, eventId, subject, grade)
                .onSuccess {
                    _statusBanner.value = if (grade != null) {
                        "Voto ${CalendarEvent.formatItalianGrade(grade)} salvato"
                    } else {
                        "Voto rimosso"
                    }
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Impossibile salvare il voto"
                }
            _isSaving.value = false
        }
    }

    fun addGradedExamRecord(
        subject: String,
        title: String,
        grade: Double,
        date: AppDate = _currentToday.value
    ) {
        val cleanSubject = subject.trim().take(50)
        val cleanTitle = title.trim().ifBlank { "Verifica di $cleanSubject" }.take(120)
        if (cleanSubject.isBlank()) return
        viewModelScope.launch {
            _isSaving.value = true
            repository.addEvent(
                userId = currentUserId,
                title = cleanTitle,
                category = EventCategory.EXAM,
                startDate = date.toIsoString(),
                endDate = date.toIsoString(),
                allDay = true,
                startTime = null,
                endTime = null,
                notes = null,
                customAlerts = "NONE",
                subject = cleanSubject,
                grade = grade.coerceIn(1.0, 10.0)
            ).onSuccess {
                _statusBanner.value = "Voto ${CalendarEvent.formatItalianGrade(grade)} registrato in $cleanSubject"
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Errore registrazione voto"
            }
            _isSaving.value = false
        }
    }

    fun deleteEvent(eventId: String) {
        viewModelScope.launch {
            repository.deleteEvent(currentUserId, eventId)
                .onSuccess {
                    val restored = restoreSchoolDatesForDeletedEvents(setOf(eventId))
                    _statusBanner.value = if (restored) {
                        "Evento eliminato · Orario scuola riattivato"
                    } else {
                        "Evento eliminato"
                    }
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Impossibile eliminare"
                }
        }
    }

    fun deleteEventsBatch(eventIds: Set<String>) {
        if (eventIds.isEmpty()) return
        viewModelScope.launch {
            _isSaving.value = true
            repository.deleteEventsBatch(currentUserId, eventIds)
                .onSuccess {
                    val restored = restoreSchoolDatesForDeletedEvents(eventIds)
                    val base = if (eventIds.size == 1) {
                        "Evento eliminato"
                    } else {
                        "Eliminati ${eventIds.size} eventi"
                    }
                    _statusBanner.value = if (restored) "$base · Orario scuola riattivato" else base
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Impossibile eliminare gli eventi"
                }
            _isSaving.value = false
        }
    }

    private suspend fun restoreSchoolDatesForDeletedEvents(deletedIds: Set<String>): Boolean {
        val currentEvents = (eventsState.value as? UiState.Success)?.data ?: return false
        val deletedSkipEvents = currentEvents.filter {
            it.id in deletedIds && SmartEventParser.detectTurnsOffSchool(it.title)
        }
        if (deletedSkipEvents.isEmpty()) return false

        val remainingSkipEvents = currentEvents.filter {
            it.id !in deletedIds && SmartEventParser.detectTurnsOffSchool(it.title)
        }
        val skippedDates = scheduleState.value.skippedSchoolDatesList()
        if (skippedDates.isEmpty()) return false

        val datesToRestore = skippedDates.filter { date ->
            deletedSkipEvents.any { it.occursOn(date) } &&
                remainingSkipEvents.none { it.occursOn(date) }
        }
        if (datesToRestore.isEmpty()) return false

        var updated = scheduleState.value
        val todayNow = _currentToday.value
        datesToRestore.forEach { d ->
            updated = updated.removeSkippedSchoolDate(d, todayNow)
        }
        repository.saveScheduleSettings(currentUserId, updated)
        return true
    }

    fun markEventsCompletedBatch(eventIds: Set<String>, completed: Boolean) {
        if (eventIds.isEmpty()) return
        viewModelScope.launch {
            repository.markEventsCompletedBatch(currentUserId, eventIds, completed)
                .onSuccess {
                    _statusBanner.value = if (completed) {
                        "${eventIds.size} ${if (eventIds.size == 1) "evento completato" else "eventi completati"}"
                    } else {
                        "${eventIds.size} ${if (eventIds.size == 1) "evento riaperto" else "eventi riaperti"}"
                    }
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Errore aggiornamento multiplo"
                }
        }
    }

    fun openSettings() {
        _showSettings.value = true
    }

    fun closeSettings() {
        _showSettings.value = false
    }

    fun openImportExportSheet(
        tab: ImportExportTab = ImportExportTab.IMPORT,
        preselectedIds: Set<String>? = null
    ) {
        _exportPreselectedIds.value = preselectedIds
        _importExportTab.value = tab
    }

    fun hideImportExportSheet() {
        _importExportTab.value = null
        _exportPreselectedIds.value = null
    }

    fun openImportSheet() {
        openImportExportSheet(ImportExportTab.IMPORT, null)
    }

    fun hideImportSheet() {
        hideImportExportSheet()
    }

    fun openExportSheet(preselectedIds: Set<String>? = null) {
        openImportExportSheet(ImportExportTab.EXPORT, preselectedIds)
    }

    fun hideExportSheet() {
        hideImportExportSheet()
    }

    fun showExportFeedback(message: String) {
        _importExportTab.value = null
        _exportPreselectedIds.value = null
        _statusBanner.value = message
    }

    fun openDiaryScanner() {
        _showDiaryScanner.value = true
        if (isOnlineProvider()) {
            onPrewarmAi()
        }
    }

    fun closeDiaryScanner() {
        _showDiaryScanner.value = false
    }

    fun openTimetableSheet() {
        _showTimetableSheet.value = true
        if (isOnlineProvider()) {
            onPrewarmAi()
        }
    }

    fun closeTimetableSheet() {
        _showTimetableSheet.value = false
    }

    fun openStudyReviewSheet(prefillTopic: String = "", prefillSubject: String? = null) {
        _studyReviewPrefill.value = prefillTopic to prefillSubject
        if (isOnlineProvider()) {
            onPrewarmAi()
        }
    }

    fun closeStudyReviewSheet() {
        _studyReviewPrefill.value = null
    }

    fun openFocusTimerSheet(subject: String = "Studio Generale", linkedEvent: CalendarEvent? = null) {
        val resolvedSub = subject.trim().ifBlank {
            linkedEvent?.effectiveSubject() ?: "Studio Generale"
        }
        _focusTimerPrefill.value = resolvedSub to linkedEvent
    }

    fun closeFocusTimerSheet() {
        _focusTimerPrefill.value = null
    }

    fun recordFocusSession(
        subject: String,
        durationMinutes: Int,
        linkedEvent: CalendarEvent?
    ) {
        val cleanMinutes = durationMinutes.coerceIn(1, 600)
        val cleanSubject = subject.trim().ifBlank {
            linkedEvent?.effectiveSubject() ?: "Studio Generale"
        }
        val session = StudyFocusSession(
            id = "focus_${System.currentTimeMillis()}",
            subject = cleanSubject,
            eventId = linkedEvent?.id,
            eventTitle = linkedEvent?.title,
            durationMinutes = cleanMinutes,
            dateIso = _currentToday.value.toIsoString(),
            completedAtMillis = System.currentTimeMillis()
        )
        if (studyToolsStore != null) {
            studyToolsStore.addFocusSession(currentUserId, session)
        } else {
            fallbackFocusSessions.value = listOf(session) + fallbackFocusSessions.value
        }
        _statusBanner.value = "Sessione Focus salvata: +$cleanMinutes min ($cleanSubject)"
    }

    fun openStudyPlannerSheet(examEvent: CalendarEvent? = null) {
        _studyPlannerPrefillEvent.value = examEvent
        _showStudyPlannerSheet.value = true
        if (isOnlineProvider()) {
            onPrewarmAi()
        }
    }

    fun closeStudyPlannerSheet() {
        _showStudyPlannerSheet.value = false
        _studyPlannerPrefillEvent.value = null
    }

    fun saveStudyPlanSessions(sessions: List<StudyPlanSessionDraft>) {
        val selected = sessions.filter { it.selected }
        if (selected.isEmpty()) return
        val drafts = selected.map { s ->
            val checklistEncoded = ChecklistItem.encodeList(
                s.checklist.mapIndexed { idx, txt ->
                    ChecklistItem(id = "spchk_${idx}_${txt.hashCode()}", text = txt, done = false)
                }
            )
            ParsedEventDraft(
                title = s.title,
                category = EventCategory.HOMEWORK,
                startDate = s.date,
                endDate = s.date,
                allDay = false,
                startTime = s.startTime,
                endTime = s.startTime.plusMinutes(s.durationMinutes),
                notes = s.topicFocus,
                subject = s.subject,
                checklist = checklistEncoded
            )
        }
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.addEventsBatch(currentUserId, drafts)
            _isSaving.value = false
            res.onSuccess {
                _showStudyPlannerSheet.value = false
                _studyPlannerPrefillEvent.value = null
                val firstDate = drafts.first().startDate
                _selectedDate.value = firstDate
                _visibleMonth.value = firstDate.year to firstDate.month
                _statusBanner.value = if (drafts.size == 1) {
                    "Sessione di studio aggiunta al calendario!"
                } else {
                    "Piano salvato: ${drafts.size} sessioni aggiunte al calendario!"
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Impossibile salvare il piano di studio"
            }
        }
    }

    fun openQuickNotesSheet() {
        _showQuickNotesSheet.value = true
        if (isOnlineProvider()) {
            onPrewarmAi()
        }
    }

    fun closeQuickNotesSheet() {
        _showQuickNotesSheet.value = false
    }

    fun saveStudyNote(note: StudyNoteItem) {
        if (studyToolsStore != null) {
            studyToolsStore.upsertStudyNote(currentUserId, note)
        } else {
            fallbackStudyNotes.value = (listOf(note) + fallbackStudyNotes.value.filterNot { it.id == note.id })
        }
        _statusBanner.value = "Appunto e flashcard salvati (${note.flashcards.size} carte)"
    }

    fun deleteStudyNote(noteId: String) {
        if (studyToolsStore != null) {
            studyToolsStore.deleteStudyNote(currentUserId, noteId)
        } else {
            fallbackStudyNotes.value = fallbackStudyNotes.value.filterNot { it.id == noteId }
        }
        _statusBanner.value = "Appunto eliminato"
    }

    fun toggleFlashcardMastered(noteId: String, cardId: String) {
        if (studyToolsStore != null) {
            studyToolsStore.toggleFlashcardMastered(currentUserId, noteId, cardId)
        } else {
            fallbackStudyNotes.value = fallbackStudyNotes.value.map { n ->
                if (n.id != noteId) n
                else n.copy(flashcards = n.flashcards.map { c -> if (c.id == cardId) c.copy(mastered = !c.mastered) else c })
            }
        }
    }

    fun reviewFlashcardSm2(noteId: String, cardId: String, quality: Int) {
        val currentNotes = studyNotesState.value
        val targetNote = currentNotes.firstOrNull { it.id == noteId } ?: return
        val targetCard = targetNote.flashcards.firstOrNull { it.id == cardId } ?: return
        val updatedCard = ProfessionalToolsEngine.reviewFlashcardSm2(
            card = targetCard,
            quality = quality,
            today = _currentToday.value
        )
        if (studyToolsStore != null) {
            studyToolsStore.updateFlashcardItem(currentUserId, noteId, updatedCard)
        } else {
            fallbackStudyNotes.value = fallbackStudyNotes.value.map { n ->
                if (n.id != noteId) n
                else n.copy(flashcards = n.flashcards.map { c -> if (c.id == cardId) updatedCard else c })
            }
        }
    }

    fun openPdfExportSheet() {
        _showPdfExportSheet.value = true
    }

    fun closePdfExportSheet() {
        _showPdfExportSheet.value = false
    }

    fun openSubjectArchiveSheet() {
        _showSubjectArchiveSheet.value = true
    }

    fun closeSubjectArchiveSheet() {
        _showSubjectArchiveSheet.value = false
    }

    fun addSubjectMaterial(item: SubjectMaterialItem) {
        if (studyToolsStore != null) {
            studyToolsStore.addSubjectMaterial(currentUserId, item)
        } else {
            fallbackSubjectMaterials.value = listOf(item) + fallbackSubjectMaterials.value.filterNot { it.id == item.id }
        }
        _statusBanner.value = "Salvato nella cartella ${item.subject}"
    }

    fun deleteSubjectMaterial(itemId: String) {
        if (studyToolsStore != null) {
            studyToolsStore.deleteSubjectMaterial(currentUserId, itemId)
        } else {
            fallbackSubjectMaterials.value = fallbackSubjectMaterials.value.filterNot { it.id == itemId }
        }
        _statusBanner.value = "Materiale rimosso dalla cartella"
    }

    fun openClassmateShareSheet() {
        _showClassmateShareSheet.value = true
    }

    fun closeClassmateShareSheet() {
        _showClassmateShareSheet.value = false
    }

    fun openOralSimulatorSheet(subject: String? = null, topic: String = "") {
        _oralSimulatorPrefill.value = topic to subject
        if (isOnlineProvider()) {
            onPrewarmAi()
        }
    }

    fun closeOralSimulatorSheet() {
        _oralSimulatorPrefill.value = null
    }

    fun openBellSprintSheet() {
        _showBellSprintSheet.value = true
        if (isOnlineProvider()) {
            onPrewarmAi()
        }
    }

    fun closeBellSprintSheet() {
        _showBellSprintSheet.value = false
    }

    fun applyStressRebalance(moves: List<RescheduleMove>) {
        if (moves.isEmpty()) return
        val currentEvents = (eventsState.value as? UiState.Success)?.data ?: return
        val eventMap = currentEvents.associateBy { it.id }
        viewModelScope.launch {
            _isSaving.value = true
            var movedCount = 0
            var lastError: String? = null
            for (move in moves) {
                val ev = eventMap[move.eventId] ?: continue
                val res = repository.updateEvent(
                    userId = currentUserId,
                    eventId = ev.id,
                    title = ev.title,
                    category = ev.categoryEnum,
                    startDate = move.toDate.toIsoString(),
                    endDate = move.toDate.toIsoString(),
                    allDay = move.suggestedStartTime == null,
                    startTime = move.suggestedStartTime?.formatHHmm() ?: ev.startTime,
                    endTime = move.suggestedEndTime?.formatHHmm() ?: ev.endTime,
                    notes = ev.notes,
                    completed = ev.completed,
                    recurrenceLabel = ev.recurrenceLabel,
                    customAlerts = ev.customAlerts,
                    attachments = ev.attachments,
                    checklist = ev.checklist,
                    subject = ev.subject,
                    grade = ev.grade
                )
                if (res.isSuccess) {
                    movedCount++
                } else {
                    lastError = res.exceptionOrNull()?.localizedMessage
                }
            }
            _isSaving.value = false
            _statusBanner.value = when {
                movedCount > 0 ->
                    "Settimana alleggerita: $movedCount ${if (movedCount == 1) "impegno spostato" else "impegni spostati"} nei pomeriggi più liberi!"
                lastError != null -> lastError
                else -> "Nessun impegno spostabile trovato"
            }
        }
    }

    fun scheduleRecoveryStudySession(subject: String, targetGrade: Double) {
        val currentEvents = (eventsState.value as? UiState.Success)?.data ?: emptyList()
        val sched = scheduleState.value
        val todayNow = _currentToday.value
        val slot = ProfessionalToolsEngine.findLightestRecoverySlot(
            today = todayNow,
            events = currentEvents,
            schedule = sched,
            durationMinutes = 45
        )
        if (slot == null) {
            _statusBanner.value = "Nessuno slot pomeridiano libero trovato nei prossimi 7 giorni"
            return
        }
        val cleanSubject = subject.trim().take(50).ifBlank { "Studio Generale" }
        val targetLabel = CalendarEvent.formatItalianGrade(targetGrade)
        val draft = ParsedEventDraft(
            title = "Recupero $cleanSubject (Obiettivo $targetLabel)",
            category = EventCategory.HOMEWORK,
            startDate = slot.date,
            endDate = slot.date,
            allDay = false,
            startTime = slot.startTime,
            endTime = slot.endTime,
            notes = "Sessione mirata Salva-Media per portare $cleanSubject verso il $targetLabel.",
            subject = cleanSubject,
            checklist = ChecklistItem.encodeList(
                listOf(
                    ChecklistItem("rec_1", "Ripassa gli errori dell'ultima verifica", false),
                    ChecklistItem("rec_2", "Svolgi 3 esercizi o simulazione orale", false)
                )
            )
        )
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.addEventsBatch(currentUserId, listOf(draft))
            _isSaving.value = false
            res.onSuccess {
                _selectedDate.value = slot.date
                _visibleMonth.value = slot.date.year to slot.date.month
                _statusBanner.value = "Recupero $cleanSubject fissato: ${slot.date.formatItalianShort()} alle ${slot.startTime.formatHHmm()}"
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Impossibile pianificare la sessione di recupero"
            }
        }
    }

    fun openAttendanceSheet() {
        _showAttendanceSheet.value = true
    }

    fun closeAttendanceSheet() {
        _showAttendanceSheet.value = false
    }

    fun addAttendanceRecord(record: AttendanceRecord) {
        if (studyToolsStore != null) {
            studyToolsStore.addAttendanceRecord(currentUserId, record)
        } else {
            fallbackAttendanceRecords.value = listOf(record) + fallbackAttendanceRecords.value
        }
        _statusBanner.value = "${record.type.labelItalian} registrata (${AppDate.parseIso(record.dateIso)?.formatItalianShort() ?: record.dateIso})"
    }

    fun toggleAttendanceJustified(recordId: String) {
        if (studyToolsStore != null) {
            studyToolsStore.toggleAttendanceJustified(currentUserId, recordId)
        } else {
            fallbackAttendanceRecords.value = fallbackAttendanceRecords.value.map { r ->
                if (r.id == recordId) r.copy(justified = !r.justified) else r
            }
        }
    }

    fun deleteAttendanceRecord(recordId: String) {
        if (studyToolsStore != null) {
            studyToolsStore.deleteAttendanceRecord(currentUserId, recordId)
        } else {
            fallbackAttendanceRecords.value = fallbackAttendanceRecords.value.filterNot { it.id == recordId }
        }
        _statusBanner.value = "Voce presenza eliminata"
    }

    fun setAnnualSchoolHours(hours: Int) {
        val clean = hours.coerceIn(500, 1400)
        if (studyToolsStore != null) {
            studyToolsStore.setAnnualSchoolHours(currentUserId, clean)
        } else {
            fallbackAnnualSchoolHours.value = clean
        }
        _statusBanner.value = "Monte ore annuale aggiornato a $clean ore"
    }

    fun openRegisterPhotoImportSheet() {
        _showRegisterPhotoImportSheet.value = true
        if (isOnlineProvider()) {
            onPrewarmAi()
        }
    }

    fun closeRegisterPhotoImportSheet() {
        _showRegisterPhotoImportSheet.value = false
    }

    fun saveBlackboardCapture(
        material: SubjectMaterialItem,
        analysis: BlackboardAnalysisResult?
    ) {
        addSubjectMaterial(material)
        if (analysis != null && (analysis.summaryPoints.isNotEmpty() || analysis.flashcards.isNotEmpty())) {
            val note = StudyNoteItem(
                id = "bbnote_${UUID.randomUUID().toString().take(8)}",
                subject = material.subject,
                title = analysis.title,
                rawContent = analysis.summaryPoints.joinToString("\n• ", prefix = "• "),
                summaryPoints = analysis.summaryPoints,
                flashcards = analysis.flashcards,
                updatedAtMillis = System.currentTimeMillis()
            )
            saveStudyNote(note)
            _statusBanner.value = "Lavagna salvata in ${material.subject} (+${analysis.flashcards.size} flashcard AI)!"
        } else {
            _statusBanner.value = "Foto lavagna archiviata nella cartella ${material.subject}"
        }
    }

    fun importRegisterPhotoDocument(
        grades: List<ExtractedGradeItem>,
        attendance: List<ExtractedAttendanceItem>,
        events: List<ParsedEventDraft>
    ) {
        if (grades.isEmpty() && attendance.isEmpty() && events.isEmpty()) return
        viewModelScope.launch {
            _isSaving.value = true
            val knownSubjects = scheduleState.value.knownSubjects(
                (eventsState.value as? UiState.Success)?.data ?: emptyList()
            )
            var savedGrades = 0
            grades.forEach { item ->
                val canonicalSub = ProfessionalToolsEngine.matchCanonicalSubject(item.subject, knownSubjects)
                val res = repository.addEvent(
                    userId = currentUserId,
                    title = item.title.ifBlank { "Verifica di $canonicalSub" },
                    category = EventCategory.EXAM,
                    startDate = item.date.toIsoString(),
                    endDate = item.date.toIsoString(),
                    allDay = true,
                    startTime = null,
                    endTime = null,
                    notes = item.notes.takeIf { it.isNotBlank() },
                    customAlerts = "NONE",
                    subject = canonicalSub,
                    grade = item.grade.coerceIn(1.0, 10.0)
                )
                if (res.isSuccess) savedGrades++
            }

            if (attendance.isNotEmpty()) {
                val mappedAtt = attendance.map { item ->
                    AttendanceRecord(
                        id = item.id,
                        type = item.type,
                        dateIso = item.date.toIsoString(),
                        minutesMissed = item.minutesMissed,
                        justified = item.justified,
                        note = item.note,
                        subject = item.subject
                    )
                }
                if (studyToolsStore != null) {
                    studyToolsStore.addAttendanceRecordsBatch(currentUserId, mappedAtt)
                } else {
                    fallbackAttendanceRecords.value = (mappedAtt + fallbackAttendanceRecords.value)
                        .distinctBy { it.id }
                }
            }

            var savedEvents = 0
            if (events.isNotEmpty()) {
                val res = repository.addEventsBatch(currentUserId, events)
                if (res.isSuccess) savedEvents = events.size
            }

            _isSaving.value = false
            _showRegisterPhotoImportSheet.value = false

            val summaryParts = buildList {
                if (savedGrades > 0) add("$savedGrades ${if (savedGrades == 1) "voto" else "voti"}")
                if (attendance.isNotEmpty()) add("${attendance.size} ${if (attendance.size == 1) "assenza/ritardo" else "assenze/ritardi"}")
                if (savedEvents > 0) add("$savedEvents ${if (savedEvents == 1) "impegno" else "impegni"}")
            }
            _statusBanner.value = if (summaryParts.isNotEmpty()) {
                "Inserimento AI completato: ${summaryParts.joinToString(", ")}!"
            } else {
                "Nessun elemento importato."
            }
            if (savedGrades > 0 && attendance.isEmpty() && savedEvents == 0) {
                _calendarViewMode.value = CalendarViewMode.GRADES
            }
        }
    }

    fun scheduleTermRecoveryPlan(plan: TermRecoveryPlan) {
        val priorityItems = plan.items.take(3)
        if (priorityItems.isEmpty()) return
        val workingEvents = ((eventsState.value as? UiState.Success)?.data ?: emptyList()).toMutableList()
        val sched = scheduleState.value
        val todayNow = _currentToday.value
        val drafts = mutableListOf<ParsedEventDraft>()

        priorityItems.forEachIndexed { idx, item ->
            val slot = ProfessionalToolsEngine.findLightestRecoverySlot(
                today = todayNow.plusDays(idx % 2),
                events = workingEvents,
                schedule = sched,
                durationMinutes = 45
            )
            if (slot != null) {
                val targetLabel = CalendarEvent.formatItalianGrade(item.targetGrade)
                val draft = ParsedEventDraft(
                    title = "Recupero ${item.subject} (Media ${String.format(java.util.Locale.ITALIAN, "%.2f", item.currentAverage)})",
                    category = EventCategory.HOMEWORK,
                    startDate = slot.date,
                    endDate = slot.date,
                    allDay = false,
                    startTime = slot.startTime,
                    endTime = slot.endTime,
                    notes = "Piano fine quadrimestre (${plan.termEndDate.formatItalianShort()}): punta al $targetLabel (${item.recommendedWeeklyHours}h/sett).",
                    subject = item.subject,
                    checklist = ChecklistItem.encodeList(
                        listOf(
                            ChecklistItem("termrec_1_$idx", "Rivedi appunti ed errori chiave", false),
                            ChecklistItem("termrec_2_$idx", "Ripeti concetti per arrivare a $targetLabel", false)
                        )
                    )
                )
                drafts.add(draft)
                workingEvents.add(
                    CalendarEvent(
                        id = "tmp_rec_$idx",
                        title = draft.title,
                        category = EventCategory.HOMEWORK.name,
                        startDate = slot.date.toIsoString(),
                        endDate = slot.date.toIsoString(),
                        allDay = false,
                        startTime = slot.startTime.formatHHmm(),
                        endTime = slot.endTime.formatHHmm()
                    )
                )
            }
        }

        if (drafts.isEmpty()) {
            _statusBanner.value = "Nessuno slot pomeridiano libero nei prossimi giorni per il piano di recupero."
            return
        }

        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.addEventsBatch(currentUserId, drafts)
            _isSaving.value = false
            res.onSuccess {
                val firstDate = drafts.first().startDate
                _selectedDate.value = firstDate
                _visibleMonth.value = firstDate.year to firstDate.month
                _statusBanner.value = "Piano recupero quadrimestre fissato: ${drafts.size} sessioni nei pomeriggi più liberi!"
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Errore pianificazione recupero"
            }
        }
    }

    fun setClassQuietModeEnabled(enabled: Boolean) {
        if (uiPreferences != null) {
            uiPreferences.setClassQuietModeEnabled(enabled)
        } else {
            fallbackClassQuietMode.value = enabled
        }
        _statusBanner.value = if (enabled) {
            "Modalità Classe attiva: notifiche silenziose durante le ore di lezione"
        } else {
            "Modalità Classe disattivata"
        }
    }

    fun importSharedTimetable(lessons: List<SchoolLesson>) {
        if (lessons.isEmpty()) return
        saveWeeklyLessons(lessons, syncSchoolHoursFromLessons = false)
        _showClassmateShareSheet.value = false
    }

    fun importSharedEvents(drafts: List<ParsedEventDraft>) {
        if (drafts.isEmpty()) return
        _showClassmateShareSheet.value = false
        importEventsBatch(drafts)
    }

    fun importSharedStudyNote(pkg: SharePackage.StudyNote) {
        val note = StudyNoteItem(
            id = "qrnote_${UUID.randomUUID().toString().take(8)}",
            subject = pkg.subject,
            title = pkg.title,
            rawContent = pkg.rawContent,
            summaryPoints = pkg.summaryPoints,
            flashcards = pkg.flashcards,
            updatedAtMillis = System.currentTimeMillis()
        )
        saveStudyNote(note)
        _showClassmateShareSheet.value = false
        _statusBanner.value = "Appunto e ${pkg.flashcards.size} flashcard importati in ${pkg.subject}!"
    }

    fun setLiveNowBarEnabled(enabled: Boolean) {
        if (uiPreferences != null) {
            uiPreferences.setLiveNowBarEnabled(enabled)
        } else {
            fallbackLiveNowBarEnabled.value = enabled
        }
        syncExternalLiveNow()
        _statusBanner.value = if (enabled) {
            "Notifiche Live (Samsung Now Bar) attivate"
        } else {
            "Notifiche Live (Samsung Now Bar) disattivate"
        }
    }

    fun setAutoLiveLessonsEnabled(enabled: Boolean) {
        if (uiPreferences != null) {
            uiPreferences.setAutoLiveLessons(enabled)
        } else {
            fallbackAutoLiveLessons.value = enabled
        }
        syncExternalLiveNow()
        _statusBanner.value = if (enabled) {
            "Lezioni e impegni in corso automatici su Now Bar"
        } else {
            "Now Bar automatica disattivata (resta il fissaggio manuale e Focus)"
        }
    }

    fun syncExternalLiveNow() {
        val currentEvents = (eventsState.value as? UiState.Success)?.data ?: return
        val sched = scheduleState.value
        viewModelScope.launch(Dispatchers.IO) {
            onSyncExternalLive(currentEvents, sched)
        }
    }

    fun showStatusMessage(message: String) {
        _statusBanner.value = message
    }

    fun saveWeeklyLessons(
        lessons: List<SchoolLesson>,
        syncSchoolHoursFromLessons: Boolean = false
    ) {
        val updated = scheduleState.value.withWeeklyLessons(
            lessons = lessons,
            syncSchoolHoursFromLessons = syncSchoolHoursFromLessons
        )
        saveScheduleSettings(
            settings = updated,
            feedbackMessage = "Orario settimanale salvato (${updated.parsedLessons().size} lezioni)"
        )
    }

    fun saveSubjectTarget(subject: String, target: Double) {
        val updated = scheduleState.value.withSubjectTarget(subject, target)
        saveScheduleSettings(
            settings = updated,
            feedbackMessage = "Obiettivo $subject aggiornato a ${CalendarEvent.formatItalianGrade(target)}"
        )
    }

    fun importScannedEvents(drafts: List<ParsedEventDraft>) {
        if (drafts.isEmpty()) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addEventsBatch(currentUserId, drafts)
            if (result.isSuccess) {
                val skipped = drafts.filter { it.turnsOffSchoolForDay }
                if (skipped.isNotEmpty()) {
                    var updatedSchedule = scheduleState.value
                    val todayNow = _currentToday.value
                    skipped.forEach { d ->
                        updatedSchedule = updatedSchedule.addSkippedSchoolRange(d.startDate, d.endDate, todayNow)
                    }
                    repository.saveScheduleSettings(currentUserId, updatedSchedule)
                }
            }
            _isSaving.value = false
            result.onSuccess {
                _showDiaryScanner.value = false
                val today = todayProvider()
                val focusDraft = drafts.firstOrNull { it.endDate >= today } ?: drafts.first()
                _selectedDate.value = focusDraft.startDate
                _visibleMonth.value = focusDraft.startDate.year to focusDraft.startDate.month
                _statusBanner.value = if (drafts.size == 1) {
                    "Aggiunto dalla scansione: ${focusDraft.title}"
                } else {
                    "Aggiunti ${drafts.size} impegni dalla scansione!"
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Errore salvataggio scansione"
            }
        }
    }

    fun importEventsBatch(drafts: List<ParsedEventDraft>) {
        if (drafts.isEmpty()) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addEventsBatch(currentUserId, drafts)
            _isSaving.value = false
            result.onSuccess {
                _importExportTab.value = null
                _exportPreselectedIds.value = null
                val today = todayProvider()
                val focusDraft = drafts.firstOrNull { it.endDate >= today } ?: drafts.first()
                _selectedDate.value = focusDraft.startDate
                _visibleMonth.value = focusDraft.startDate.year to focusDraft.startDate.month
                _statusBanner.value = if (drafts.size == 1) {
                    "Importato 1 evento: ${focusDraft.title}"
                } else {
                    "Importati ${drafts.size} eventi in SmartCalendar!"
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Errore durante l'importazione"
            }
        }
    }

    fun saveScheduleSettings(
        settings: SchoolScheduleSettings,
        feedbackMessage: String = "Impostazioni salvate"
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            repository.saveScheduleSettings(currentUserId, settings)
                .onSuccess { _statusBanner.value = feedbackMessage }
                .onFailure { err ->
                    val raw = err.localizedMessage.orEmpty()
                    _statusBanner.value = when {
                        raw.contains("PERMISSION_DENIED", ignoreCase = true) ||
                            raw.contains("insufficient permissions", ignoreCase = true) ->
                            "Permessi cloud insufficienti per salvare i preavvisi. Verifica l'accesso Google o usa la modalità locale."
                        raw.isNotBlank() -> raw
                        else -> "Errore salvataggio impostazioni"
                    }
                }
            _isSaving.value = false
        }
    }

    fun restoreSchoolForDate(date: AppDate) {
        val updated = scheduleState.value.removeSkippedSchoolDate(date, _currentToday.value)
        saveScheduleSettings(updated, "Orario scuola riattivato per ${date.formatItalianShort()}")
    }

    fun toggleSkipSchoolForDate(date: AppDate) {
        val current = scheduleState.value
        val todayNow = _currentToday.value
        if (current.isSchoolSkippedOn(date)) {
            restoreSchoolForDate(date)
        } else {
            val updated = current.addSkippedSchoolRange(date, date, todayNow)
            saveScheduleSettings(updated, "Orario e notifica scuola spenti per ${date.formatItalianShort()}")
        }
    }

    fun resetDefaultSchedule() {
        val current = scheduleState.value
        val defaults = SchoolScheduleSettings.defaultForUser(currentUserId).copy(
            lastCheckInDate = current.lastCheckInDate,
            dailyCheckInEnabled = current.dailyCheckInEnabled,
            reminderHour = current.reminderHour,
            reminderMinute = current.reminderMinute,
            examNotifyDays = current.examNotifyDays,
            examNotifyHour = current.examNotifyHour,
            examNotifyMinute = current.examNotifyMinute,
            homeworkNotifyDays = current.homeworkNotifyDays,
            homeworkNotifyHour = current.homeworkNotifyHour,
            homeworkNotifyMinute = current.homeworkNotifyMinute,
            birthdayNotifyDays = current.birthdayNotifyDays,
            birthdayNotifyHour = current.birthdayNotifyHour,
            birthdayNotifyMinute = current.birthdayNotifyMinute,
            generalNotifyDays = current.generalNotifyDays,
            generalNotifyHour = current.generalNotifyHour,
            generalNotifyMinute = current.generalNotifyMinute,
            generalTimedMinutesBefore = current.generalTimedMinutesBefore,
            examAlertRules = current.examAlertRules,
            homeworkAlertRules = current.homeworkAlertRules,
            birthdayAlertRules = current.birthdayAlertRules,
            generalDateAlertRules = current.generalDateAlertRules,
            generalTimedAlertRules = current.generalTimedAlertRules,
            skippedSchoolDates = current.skippedSchoolDates,
            weeklyTimetable = current.weeklyTimetable,
            subjectTargets = current.subjectTargets,
            eveningDigestEnabled = current.eveningDigestEnabled,
            eveningDigestHour = current.eveningDigestHour,
            eveningDigestMinute = current.eveningDigestMinute
        )
        saveScheduleSettings(defaults, "Orario scolastico ripristinato")
    }

    fun resetNotificationDefaults() {
        val updated = scheduleState.value.resetNotificationDefaults()
        saveScheduleSettings(updated, "Default notifiche ripristinati")
    }

    fun sendTestCheckInNotification() {
        scheduler.sendTestCheckInNotification()
        _statusBanner.value = "Notifica check-in di prova inviata"
    }

    fun sendTestExamNotification() {
        scheduler.sendTestExamNotification()
        _statusBanner.value = "Notifica verifica di prova inviata"
    }

    fun sendTestEveningDigestNotification() {
        val currentEvents = (eventsState.value as? UiState.Success)?.data ?: emptyList()
        scheduler.sendTestEveningDigestNotification(currentEvents, scheduleState.value)
        _statusBanner.value = "Riepilogo serale di prova inviato"
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun setReduceAnimations(enabled: Boolean) {
        if (uiPreferences != null) {
            uiPreferences.setReduceAnimations(enabled)
        } else {
            fallbackReduceAnimations.value = enabled
        }
        _statusBanner.value = if (enabled) {
            "Animazioni ed effetti ridotti"
        } else {
            "Effetti dinamici riattivati"
        }
    }

    fun setSchoolMenuExpanded(expanded: Boolean) {
        if (uiPreferences != null) {
            uiPreferences.setSchoolMenuExpanded(expanded)
        } else {
            fallbackSchoolMenuExpanded.value = expanded
        }
    }

    fun setThemePreset(preset: AppThemePreset) {
        if (uiPreferences != null) {
            uiPreferences.setThemePreset(preset)
        } else {
            fallbackAppearance.value = fallbackAppearance.value.copy(themePreset = preset)
        }
        _statusBanner.value = "Tema applicato: ${preset.displayName}"
    }

    fun setCustomPrimaryColor(hex: String?) {
        if (uiPreferences != null) {
            uiPreferences.setCustomPrimaryHex(hex)
        } else {
            fallbackAppearance.value = fallbackAppearance.value.copy(customPrimaryHex = hex)
        }
    }

    fun setCustomSecondaryColor(hex: String?) {
        if (uiPreferences != null) {
            uiPreferences.setCustomSecondaryHex(hex)
        } else {
            fallbackAppearance.value = fallbackAppearance.value.copy(customSecondaryHex = hex)
        }
    }

    fun setCategoryColor(category: EventCategory, hex: String?) {
        if (uiPreferences != null) {
            uiPreferences.setCategoryColorHex(category, hex)
        } else {
            fallbackAppearance.value = fallbackAppearance.value.withCategoryColor(category, hex)
        }
    }

    fun setGlassIntensity(intensity: GlassIntensity) {
        if (uiPreferences != null) {
            uiPreferences.setGlassIntensity(intensity)
        } else {
            fallbackAppearance.value = fallbackAppearance.value.copy(glassIntensity = intensity)
        }
    }

    fun setCalendarDensity(density: CalendarDensity) {
        if (uiPreferences != null) {
            uiPreferences.setCalendarDensity(density)
        } else {
            fallbackAppearance.value = fallbackAppearance.value.copy(calendarDensity = density)
        }
    }

    fun setShowMonthEventTitles(show: Boolean) {
        if (uiPreferences != null) {
            uiPreferences.setShowMonthEventTitles(show)
        } else {
            fallbackAppearance.value = fallbackAppearance.value.copy(showMonthEventTitles = show)
        }
    }

    fun setStartWeekOnSunday(onSunday: Boolean) {
        if (uiPreferences != null) {
            uiPreferences.setStartWeekOnSunday(onSunday)
        } else {
            fallbackAppearance.value = fallbackAppearance.value.copy(startWeekOnSunday = onSunday)
        }
    }

    fun setDefaultViewMode(mode: CalendarViewMode) {
        if (uiPreferences != null) {
            uiPreferences.setDefaultViewMode(mode)
        } else {
            fallbackAppearance.value = fallbackAppearance.value.copy(defaultViewMode = mode)
        }
    }

    fun setAmoledBlackEnabled(enabled: Boolean) {
        if (uiPreferences != null) {
            uiPreferences.setAmoledBlackEnabled(enabled)
        } else {
            fallbackAppearance.value = fallbackAppearance.value.copy(amoledBlackEnabled = enabled)
        }
        _statusBanner.value = if (enabled) {
            "Nero puro Super AMOLED attivo"
        } else {
            "Sfondo Aurora classico ripristinato"
        }
    }

    fun resetColors() {
        if (uiPreferences != null) {
            uiPreferences.resetColors()
        } else {
            fallbackAppearance.value = fallbackAppearance.value.resetColors()
        }
        _statusBanner.value = "Colori dell'app ed eventi ripristinati"
    }

    fun resetPersonalization() {
        if (uiPreferences != null) {
            uiPreferences.resetPersonalization()
        } else {
            fallbackAppearance.value = fallbackAppearance.value.copy(
                glassIntensity = GlassIntensity.BALANCED,
                calendarDensity = CalendarDensity.STANDARD,
                showMonthEventTitles = true,
                startWeekOnSunday = false,
                defaultViewMode = CalendarViewMode.MONTH,
                amoledBlackEnabled = false
            )
        }
        _statusBanner.value = "Opzioni di personalizzazione ripristinate"
    }

    private fun buildSavedMessage(
        category: EventCategory,
        title: String,
        customAlerts: String? = null
    ): String {
        val summary = when {
            customAlerts == "NONE" -> "Avvisi disattivati"
            !customAlerts.isNullOrBlank() -> "Avvisi personalizzati salvati"
            else -> scheduleState.value.reminderSummaryFor(category)
        }
        return when (category) {
            EventCategory.BIRTHDAY -> "Compleanno aggiunto: $title · $summary"
            EventCategory.EXAM -> "Verifica salvata · $summary"
            EventCategory.HOMEWORK -> "Compito salvato · $summary"
            EventCategory.GENERAL -> "Evento salvato: $title · $summary"
        }
    }

    companion object {
        private const val TAG = "CalendarViewModel"
        private const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
