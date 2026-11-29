package com.example

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.view.Display
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.AiEventParser
import com.example.ai.configureAppCheck
import com.example.data.AppLockManager
import com.example.data.AppLockMode
import com.example.data.CalendarRepository
import com.example.data.StudyToolsStore
import com.example.data.UiPreferences
import com.example.data.local.LocalCalendarDatabase
import com.example.data.local.LocalCalendarRepository
import com.example.notifications.FocusTimerController
import com.example.notifications.LiveNowBarManager
import com.example.notifications.NotificationHelper
import com.example.notifications.SchoolReminderScheduler
import com.example.ui.CalendarViewModel
import com.example.ui.components.LiquidAuroraContainer
import com.example.ui.components.rememberPowerMotionStatusState
import com.example.ui.screens.AppLockOverlay
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.onGoogleSignInClicked
import com.example.ui.screens.performSignOut
import com.example.ui.theme.ScuolaGlassTheme
import com.example.widget.ExamCountdownWidgetProvider
import com.example.widget.SmartCalendarWidgetProvider
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : FragmentActivity() {

    private var openCheckInFromIntent by mutableStateOf(false)
    private var targetDateFromIntent by mutableStateOf<String?>(null)
    private var openEditorFromWidgetIntent by mutableStateOf(false)
    private var openUpcomingFromWidgetIntent by mutableStateOf(false)
    private var widgetSelectDateFromIntent by mutableStateOf<String?>(null)
    private var shortcutActionFromIntent by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        enableHighRefreshRate()
        handleLaunchIntent(intent)

        setContent {
            val appContext = applicationContext
            val uiPreferences = remember(appContext) { UiPreferences(appContext) }
            val appLockManager = remember(appContext) { AppLockManager(appContext) }
            val lockMode by appLockManager.lockModeFlow.collectAsStateWithLifecycle()
            val biometricEnabled by appLockManager.biometricEnabledFlow.collectAsStateWithLifecycle()
            val hasPin by appLockManager.hasPinFlow.collectAsStateWithLifecycle()
            var isAppUnlocked by rememberSaveable {
                mutableStateOf(appLockManager.lockModeFlow.value != AppLockMode.FULL_APP)
            }
            val appearance by uiPreferences.appearanceFlow.collectAsStateWithLifecycle()
            var hasInitializedThemeWidgetSync by remember { mutableStateOf(false) }

            LaunchedEffect(
                appearance.themePreset,
                appearance.customPrimaryHex,
                appearance.customSecondaryHex,
                appearance.examColorHex,
                appearance.homeworkColorHex,
                appearance.birthdayColorHex,
                appearance.generalColorHex,
                appearance.amoledBlackEnabled
            ) {
                if (!hasInitializedThemeWidgetSync) {
                    hasInitializedThemeWidgetSync = true
                    return@LaunchedEffect
                }
                withContext(Dispatchers.IO) {
                    SmartCalendarWidgetProvider.requestUpdate(appContext)
                    ExamCountdownWidgetProvider.requestUpdate(appContext)
                }
            }

            ScuolaGlassTheme(appearance = appearance) {
                val requiresFullUnlock = lockMode == AppLockMode.FULL_APP &&
                    !isAppUnlocked &&
                    (hasPin || (biometricEnabled && AppLockManager.canUseBiometricOrDeviceCredential(appContext)))

                Box(modifier = Modifier.fillMaxSize()) {
                    AppNavigation(
                        uiPreferences = uiPreferences,
                        appLockManager = appLockManager,
                        openCheckInSignal = openCheckInFromIntent,
                        targetDateSignal = targetDateFromIntent,
                        openEditorFromWidgetSignal = openEditorFromWidgetIntent,
                        openUpcomingFromWidgetSignal = openUpcomingFromWidgetIntent,
                        widgetSelectDateSignal = widgetSelectDateFromIntent,
                        shortcutActionSignal = shortcutActionFromIntent,
                        onConsumeIntentSignal = {
                            openCheckInFromIntent = false
                            targetDateFromIntent = null
                            openEditorFromWidgetIntent = false
                            openUpcomingFromWidgetIntent = false
                            widgetSelectDateFromIntent = null
                            shortcutActionFromIntent = null
                        }
                    )

                    if (requiresFullUnlock) {
                        AppLockOverlay(
                            title = "SmartCalendar protetto",
                            subtitle = "Verifica con impronta digitale o PIN per aprire il calendario",
                            appLockManager = appLockManager,
                            biometricEnabled = biometricEnabled,
                            hasPin = hasPin,
                            onUnlocked = { isAppUnlocked = true }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasExtra("FIREBASE_APPCHECK_DEBUG_TOKEN")) {
            configureAppCheck(this, intent)
        }
        handleLaunchIntent(intent)
    }

    private fun enableHighRefreshRate() {
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) return
        runCatching {
            val displayManager = getSystemService(DisplayManager::class.java)
            val activeDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display ?: displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
            } else {
                displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
            } ?: return
            val currentMode = activeDisplay.mode
            val bestMode = activeDisplay.supportedModes
                .filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight
                }
                .maxByOrNull { it.refreshRate }
            if (bestMode != null && bestMode.modeId != currentMode.modeId) {
                window.attributes = window.attributes.apply {
                    preferredDisplayModeId = bestMode.modeId
                }
            }
        }
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent == null) return
        val tappedNotifId = intent.getIntExtra(NotificationHelper.EXTRA_NOTIFICATION_ID, -1)
        if (tappedNotifId >= 0) {
            SchoolReminderScheduler(applicationContext).removeActiveNotification(tappedNotifId)
        }
        if (intent.getBooleanExtra(NotificationHelper.EXTRA_OPEN_CHECKIN, false)) {
            openCheckInFromIntent = true
            targetDateFromIntent = intent.getStringExtra(NotificationHelper.EXTRA_TARGET_DATE)
        }
        val widgetEditor = intent.getBooleanExtra(SmartCalendarWidgetProvider.EXTRA_WIDGET_OPEN_EDITOR, false)
        val widgetUpcoming = intent.getBooleanExtra(SmartCalendarWidgetProvider.EXTRA_WIDGET_OPEN_UPCOMING, false)
        val widgetDate = intent.getStringExtra(SmartCalendarWidgetProvider.EXTRA_WIDGET_SELECT_DATE)
        if (widgetEditor || widgetUpcoming || !widgetDate.isNullOrBlank()) {
            openEditorFromWidgetIntent = widgetEditor
            openUpcomingFromWidgetIntent = widgetUpcoming
            widgetSelectDateFromIntent = widgetDate
        }
        val act = intent.action
        if (act != null && act.startsWith("com.example.action.SHORTCUT_")) {
            shortcutActionFromIntent = act
        }
    }
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun AppNavigation(
    uiPreferences: UiPreferences,
    appLockManager: AppLockManager,
    openCheckInSignal: Boolean,
    targetDateSignal: String?,
    openEditorFromWidgetSignal: Boolean = false,
    openUpcomingFromWidgetSignal: Boolean = false,
    widgetSelectDateSignal: String? = null,
    shortcutActionSignal: String? = null,
    onConsumeIntentSignal: () -> Unit,
    auth: FirebaseAuth = Firebase.auth
) {
    val context = LocalContext.current
    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val isGuestMode by uiPreferences.guestModeFlow.collectAsStateWithLifecycle()

    val user = currentUser
    if (user != null) {
        LaunchedEffect(user.uid) {
            val appCtx = context.applicationContext
            if (appCtx.getDatabasePath("smartcalendar_local.db").exists()) {
                withContext(Dispatchers.IO) {
                    runCatching {
                        val dao = LocalCalendarDatabase.getInstance(appCtx).calendarDao()
                        val localRepo = LocalCalendarRepository(dao)
                        val db = FirebaseFirestore.getInstance(appCtx.getString(R.string.firestore_database_id))
                        localRepo.migrateLocalGuestDataToCloud(CalendarRepository(db), user.uid)
                    }
                }
            }
            if (isGuestMode) {
                uiPreferences.setGuestMode(false)
            }
        }
        key(user.uid) {
            AuthenticatedCalendarApp(
                currentUserId = user.uid,
                userEmail = user.email,
                isGuestMode = false,
                uiPreferences = uiPreferences,
                appLockManager = appLockManager,
                openCheckInSignal = openCheckInSignal,
                targetDateSignal = targetDateSignal,
                openEditorFromWidgetSignal = openEditorFromWidgetSignal,
                openUpcomingFromWidgetSignal = openUpcomingFromWidgetSignal,
                widgetSelectDateSignal = widgetSelectDateSignal,
                shortcutActionSignal = shortcutActionSignal,
                onConsumeIntentSignal = onConsumeIntentSignal
            )
        }
    } else if (isGuestMode) {
        key(LocalCalendarRepository.LOCAL_GUEST_USER_ID) {
            AuthenticatedCalendarApp(
                currentUserId = LocalCalendarRepository.LOCAL_GUEST_USER_ID,
                userEmail = null,
                isGuestMode = true,
                uiPreferences = uiPreferences,
                appLockManager = appLockManager,
                openCheckInSignal = openCheckInSignal,
                targetDateSignal = targetDateSignal,
                openEditorFromWidgetSignal = openEditorFromWidgetSignal,
                openUpcomingFromWidgetSignal = openUpcomingFromWidgetSignal,
                widgetSelectDateSignal = widgetSelectDateSignal,
                shortcutActionSignal = shortcutActionSignal,
                onConsumeIntentSignal = onConsumeIntentSignal
            )
        }
    } else {
        AuthScreen(
            onAuthSuccess = { uiPreferences.setGuestMode(false) },
            onContinueWithoutAccount = { uiPreferences.setGuestMode(true) }
        )
    }
}

@Composable
private fun AuthenticatedCalendarApp(
    currentUserId: String,
    userEmail: String?,
    isGuestMode: Boolean,
    uiPreferences: UiPreferences,
    appLockManager: AppLockManager,
    openCheckInSignal: Boolean,
    targetDateSignal: String?,
    openEditorFromWidgetSignal: Boolean,
    openUpcomingFromWidgetSignal: Boolean,
    widgetSelectDateSignal: String?,
    shortcutActionSignal: String?,
    onConsumeIntentSignal: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManagerLazy = remember(context) {
        lazy(LazyThreadSafetyMode.NONE) { CredentialManager.create(context) }
    }

    var hasNotificationPermission by remember {
        mutableStateOf(NotificationHelper.hasNotificationPermission(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
            delay(350)
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(currentUserId, isGuestMode) {
        withContext(Dispatchers.IO) {
            SmartCalendarWidgetProvider.syncUserContext(
                context.applicationContext,
                userId = currentUserId,
                isGuestMode = isGuestMode
            )
        }
    }

    val vmKey = "${currentUserId}_${if (isGuestMode) "local" else "cloud"}"
    val viewModel: CalendarViewModel = viewModel(
        key = vmKey,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val dataSource = if (isGuestMode) {
                    LocalCalendarRepository(LocalCalendarDatabase.getInstance(app).calendarDao())
                } else {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    CalendarRepository(FirebaseFirestore.getInstance(databaseId))
                }
                CalendarViewModel(
                    repository = dataSource,
                    scheduler = SchoolReminderScheduler(app),
                    currentUserId = currentUserId,
                    uiPreferences = uiPreferences,
                    isOnlineProvider = { AiEventParser.isNetworkAvailable(app) },
                    onPrewarmAi = { AiEventParser.prewarm(app) },
                    studyToolsStore = StudyToolsStore(app),
                    onSyncExternalLive = { events, sched ->
                        ExamCountdownWidgetProvider.syncSchedule(app, sched)
                        LiveNowBarManager.syncAutoLiveIfEnabled(app, events, sched)
                    }
                )
            }
        }
    )

    LaunchedEffect(
        openCheckInSignal,
        targetDateSignal,
        openEditorFromWidgetSignal,
        openUpcomingFromWidgetSignal,
        widgetSelectDateSignal,
        shortcutActionSignal
    ) {
        var handled = false
        if (openCheckInSignal) {
            viewModel.onExternalOpenCheckIn(targetDateSignal)
            handled = true
        }
        if (openEditorFromWidgetSignal || openUpcomingFromWidgetSignal || !widgetSelectDateSignal.isNullOrBlank()) {
            viewModel.onExternalWidgetAction(
                openEditor = openEditorFromWidgetSignal,
                openUpcoming = openUpcomingFromWidgetSignal,
                selectDateIso = widgetSelectDateSignal
            )
            handled = true
        }
        if (!shortcutActionSignal.isNullOrBlank()) {
            if (shortcutActionSignal == "com.example.action.SHORTCUT_START_FOCUS") {
                FocusTimerController.startOrResume(context)
            }
            viewModel.onExternalShortcutAction(shortcutActionSignal) {
                val evs = (viewModel.eventsState.value as? com.example.model.UiState.Success)?.data ?: emptyList()
                val sched = viewModel.scheduleState.value
                val pinned = LiveNowBarManager.pinCurrentOrNextToNowBar(context, evs, sched)
                if (pinned != null) "Now Bar attiva: ${pinned.title}"
                else "Nessuna lezione o verifica imminente da fissare."
            }
            handled = true
        }
        if (handled) {
            onConsumeIntentSignal()
        }
    }

    val showSettings by viewModel.showSettings.collectAsStateWithLifecycle()
    val focusMode by viewModel.glassFocusMode.collectAsStateWithLifecycle()
    val reduceAnimationsSetting by viewModel.reduceAnimationsSetting.collectAsStateWithLifecycle()
    val powerStatusState = rememberPowerMotionStatusState()
    val effectiveReduceMotion by remember(reduceAnimationsSetting) {
        derivedStateOf { reduceAnimationsSetting || powerStatusState.value.isAutoReduced }
    }

    val lockMode by appLockManager.lockModeFlow.collectAsStateWithLifecycle()
    val biometricEnabled by appLockManager.biometricEnabledFlow.collectAsStateWithLifecycle()
    val hasPin by appLockManager.hasPinFlow.collectAsStateWithLifecycle()
    var isSensitiveUnlocked by rememberSaveable { mutableStateOf(false) }
    var pendingSensitiveAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                FocusTimerController.refreshLiveNotificationIfActive(context)
                if (viewModel.refreshTodayIfNeeded()) {
                    scope.launch(Dispatchers.IO) {
                        SmartCalendarWidgetProvider.requestUpdate(context)
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        val dateReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                viewModel.refreshTodayIfNeeded()
                scope.launch(Dispatchers.IO) {
                    SmartCalendarWidgetProvider.requestUpdate(context)
                }
            }
        }
        val dateFilter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(
            context,
            dateReceiver,
            dateFilter,
            ContextCompat.RECEIVER_EXPORTED
        )

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { context.unregisterReceiver(dateReceiver) }
        }
    }

    LiquidAuroraContainer(
        focusMode = focusMode,
        reduceMotion = effectiveReduceMotion
    ) {
        AnimatedContent(
            targetState = showSettings,
            transitionSpec = {
                if (effectiveReduceMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else if (targetState) {
                    (slideInHorizontally(tween(195, easing = FastOutSlowInEasing)) { it / 5 } +
                        fadeIn(tween(160)) +
                        scaleIn(initialScale = 0.97f, animationSpec = tween(195))) togetherWith
                        (slideOutHorizontally(tween(160, easing = FastOutSlowInEasing)) { -it / 7 } +
                            fadeOut(tween(130)) +
                            scaleOut(targetScale = 0.975f, animationSpec = tween(160)))
                } else {
                    (slideInHorizontally(tween(185, easing = FastOutSlowInEasing)) { -it / 7 } +
                        fadeIn(tween(155)) +
                        scaleIn(initialScale = 0.975f, animationSpec = tween(185))) togetherWith
                        (slideOutHorizontally(tween(160, easing = FastOutSlowInEasing)) { it / 5 } +
                            fadeOut(tween(130)) +
                            scaleOut(targetScale = 0.97f, animationSpec = tween(160)))
                }
            },
            label = "calendar_settings_transition"
        ) { inSettings ->
            if (inSettings) {
                SettingsScreen(
                    viewModel = viewModel,
                    userEmail = userEmail,
                    isGuestMode = isGuestMode,
                    hasNotificationPermission = hasNotificationPermission,
                    powerStatus = powerStatusState.value,
                    appLockManager = appLockManager,
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onLinkGoogleAccount = { onError, onFinished ->
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManagerLazy.value,
                            scope = scope,
                            onAuthSuccess = {
                                uiPreferences.setGuestMode(false)
                                onFinished()
                            },
                            onAuthCancelled = { onFinished() },
                            onAuthError = { msg ->
                                onFinished()
                                onError(msg)
                            }
                        )
                    },
                    onSignOut = {
                        if (isGuestMode) {
                            uiPreferences.setGuestMode(false)
                        } else {
                            performSignOut(
                                credentialManager = credentialManagerLazy.value,
                                scope = scope
                            )
                        }
                    }
                )
            } else {
                CalendarScreen(
                    viewModel = viewModel,
                    hasNotificationPermission = hasNotificationPermission,
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    appLockMode = lockMode,
                    isSensitiveUnlocked = isSensitiveUnlocked,
                    onRequireSensitiveUnlock = { action ->
                        val canUnlockWithAnyMethod =
                            hasPin || (biometricEnabled && AppLockManager.canUseBiometricOrDeviceCredential(context))
                        if (!canUnlockWithAnyMethod) {
                            isSensitiveUnlocked = true
                            action()
                        } else {
                            pendingSensitiveAction = action
                        }
                    }
                )
            }
        }

        if (pendingSensitiveAction != null) {
            AppLockOverlay(
                title = "Area protetta",
                subtitle = "Sblocca Voti, Cartelle e Appunti con impronta o PIN",
                appLockManager = appLockManager,
                biometricEnabled = biometricEnabled,
                hasPin = hasPin,
                onUnlocked = {
                    isSensitiveUnlocked = true
                    val act = pendingSensitiveAction
                    pendingSensitiveAction = null
                    act?.invoke()
                },
                onCancel = { pendingSensitiveAction = null }
            )
        }
    }
}
