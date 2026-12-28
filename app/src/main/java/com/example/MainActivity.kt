package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.Child
import com.example.data.CoachRepository
import com.example.data.PinLockStore
import com.example.data.UpdatePrefsStore
import com.example.domain.AppUpdateChecker
import com.example.domain.CoachIntents
import com.example.domain.MessageComposer
import com.example.domain.ReleaseInfo
import com.example.ui.AddEditChildScreen
import com.example.ui.AthletesScreen
import com.example.ui.AuthScreen
import com.example.ui.ChildDetailScreen
import com.example.ui.CoachViewModel
import com.example.ui.HomeScreen
import com.example.ui.LogSessionScreen
import com.example.ui.MessageDraftRequest
import com.example.ui.MessagesScreen
import com.example.ui.PaymentsScreen
import com.example.ui.PinLockScreen
import com.example.ui.PlansScreen
import com.example.ui.SettingsScreen
import com.example.ui.signOutCoach
import com.example.ui.theme.CoachBackground
import com.example.ui.theme.CoachDonTheme
import com.example.ui.theme.CoachTeal
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private sealed interface CoachRoute {
    data object Home : CoachRoute
    data object Athletes : CoachRoute
    data class ChildDetail(val childId: String) : CoachRoute
    data class AddEditChild(val childId: String?) : CoachRoute
    data object LogSession : CoachRoute
    data object Plans : CoachRoute
    data object Messages : CoachRoute
    data object Payments : CoachRoute
    data object Settings : CoachRoute
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CoachDonTheme {
                CoachDonRoot()
            }
        }
    }
}

@Composable
private fun CoachDonRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedCoachApp(
                currentUserId = user.uid,
                userEmail = user.email.orEmpty(),
            )
        }
    }
}

@Composable
private fun AuthenticatedCoachApp(
    currentUserId: String,
    userEmail: String,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pinStore = remember(context) { PinLockStore(context.applicationContext) }
    val pinState by pinStore.state.collectAsStateWithLifecycle(initialValue = com.example.data.PinState())
    val updateStore = remember(context) { UpdatePrefsStore(context.applicationContext) }
    val updatePrefsOrNull by updateStore.state.collectAsStateWithLifecycle(initialValue = null)
    val updatePrefs = updatePrefsOrNull ?: com.example.data.UpdatePrefsState()
    val installedVersionName = remember(context) {
        try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            pInfo.versionName?.takeIf { it.isNotBlank() } ?: BuildConfig.VERSION_NAME
        } catch (_: Exception) {
            BuildConfig.VERSION_NAME
        }
    }
    var availableUpdate by remember { mutableStateOf<ReleaseInfo?>(null) }
    var isCheckingUpdates by remember { mutableStateOf(false) }
    var updateStatusText by remember { mutableStateOf("") }
    var isPinLocked by remember { mutableStateOf(false) }
    var pinError by remember { mutableStateOf<String?>(null) }
    var isSettingPin by remember { mutableStateOf(false) }

    fun runUpdateCheck(manual: Boolean) {
        if (isCheckingUpdates) return
        scope.launch {
            if (manual) {
                isCheckingUpdates = true
                updateStatusText = "Checking for updates…"
            }
            val nowMs = System.currentTimeMillis()
            val result = AppUpdateChecker.fetchLatestRelease()
            if (manual) isCheckingUpdates = false
            result.onSuccess { release ->
                updateStore.recordCheck(nowMs)
                if (release != null && AppUpdateChecker.isNewerVersion(installedVersionName, release.version)) {
                    if (manual || updatePrefs.dismissedVersion != release.version) {
                        availableUpdate = release
                    }
                    updateStatusText = "A new version is ready (v${release.version})."
                } else {
                    availableUpdate = null
                    if (manual) updateStatusText = "You are on the latest version ($installedVersionName)."
                }
            }.onFailure {
                // Stay silent when offline on automatic checks
                if (manual) updateStatusText = "Could not check right now. Check your internet connection."
            }
        }
    }

    LaunchedEffect(updatePrefsOrNull != null) {
        val loaded = updatePrefsOrNull ?: return@LaunchedEffect
        if (AppUpdateChecker.shouldCheckAutomatically(loaded.lastCheckMs, System.currentTimeMillis())) {
            runUpdateCheck(manual = false)
        }
    }

    // 5-minute idle lock check across background/foreground transitions
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, pinState.pinEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                scope.launch { pinStore.recordActivity() }
            } else if (event == Lifecycle.Event.ON_START) {
                if (pinStore.shouldLock(pinState)) {
                    isPinLocked = true
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val viewModel: CoachViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CoachViewModel(CoachRepository(db), currentUserId)
            }
        },
    )

    val data by viewModel.state.collectAsStateWithLifecycle()
    val sessionDraft by viewModel.sessionDraft.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var savedRouteKeys by rememberSaveable { mutableStateOf(arrayListOf("home")) }
    val backStack = remember {
        mutableStateListOf<CoachRoute>().apply {
            savedRouteKeys.forEach { keyStr ->
                val route = when {
                    keyStr == "home" -> CoachRoute.Home
                    keyStr == "athletes" -> CoachRoute.Athletes
                    keyStr.startsWith("child:") -> CoachRoute.ChildDetail(keyStr.removePrefix("child:"))
                    keyStr.startsWith("addchild:") -> CoachRoute.AddEditChild(keyStr.removePrefix("addchild:").ifBlank { null })
                    keyStr == "logsession" -> CoachRoute.LogSession
                    keyStr == "plans" -> CoachRoute.Plans
                    keyStr == "messages" -> CoachRoute.Messages
                    keyStr == "payments" -> CoachRoute.Payments
                    keyStr == "settings" -> CoachRoute.Settings
                    else -> CoachRoute.Home
                }
                add(route)
            }
            if (isEmpty()) add(CoachRoute.Home)
        }
    }
    val currentRoute = backStack.lastOrNull() ?: CoachRoute.Home
    val credentialManager = remember(context) { CredentialManager.create(context) }

    fun syncRouteKeys() {
        savedRouteKeys = ArrayList(
            backStack.map { r ->
                when (r) {
                    CoachRoute.Home -> "home"
                    CoachRoute.Athletes -> "athletes"
                    is CoachRoute.ChildDetail -> "child:${r.childId}"
                    is CoachRoute.AddEditChild -> "addchild:${r.childId.orEmpty()}"
                    CoachRoute.LogSession -> "logsession"
                    CoachRoute.Plans -> "plans"
                    CoachRoute.Messages -> "messages"
                    CoachRoute.Payments -> "payments"
                    CoachRoute.Settings -> "settings"
                }
            }
        )
    }

    LaunchedEffect(viewModel) {
        viewModel.notices.collect { notice ->
            val result = snackbarHostState.showSnackbar(
                message = notice.message,
                actionLabel = notice.undoLabel,
                duration = if (notice.undoLabel != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) {
                notice.onUndo?.invoke()
            }
        }
    }

    fun push(route: CoachRoute) {
        backStack.add(route)
        syncRouteKeys()
    }

    fun pop() {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
            syncRouteKeys()
        }
    }

    fun sendTermsForChild(child: Child) {
        val version = data.currentTermsVersion
        val text = MessageComposer.termsRequest(
            child = child,
            termsText = version?.text.orEmpty().ifBlank { com.example.data.SeedData.STARTER_TERMS_TEXT },
            versionNumber = version?.versionNumber ?: 1L,
        )
        viewModel.markTermsWaiting(child.id)
        viewModel.logMessage(
            type = MessageComposer.TYPE_TERMS_REQUEST,
            recipients = child.primaryParent?.name?.ifBlank { "${child.firstName}'s parent" } ?: "${child.firstName}'s parent",
            namesShown = false,
            channel = "WhatsApp",
            preview = text.take(180),
        )
        CoachIntents.openWhatsApp(context, child.primaryParent?.phone.orEmpty(), text)
    }

    if (isSettingPin) {
        PinLockScreen(
            title = "Set a 4-digit PIN",
            subtitle = "You'll enter this after 5 minutes idle.",
            onCancel = { isSettingPin = false },
            onPinComplete = { pin ->
                scope.launch {
                    pinStore.setPin(pin)
                    isSettingPin = false
                }
            },
        )
        return
    }

    if (isPinLocked && pinState.pinEnabled) {
        PinLockScreen(
            errorText = pinError,
            onPinComplete = { pin ->
                scope.launch {
                    if (pinStore.verifyPin(pin)) {
                        pinError = null
                        isPinLocked = false
                    } else {
                        pinError = "Wrong PIN — try again."
                    }
                }
            },
        )
        return
    }

    BackHandler(enabled = backStack.size > 1) { pop() }

    Scaffold(
        containerColor = CoachBackground,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { outerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(outerPadding),
        ) {
            if (data.isLoading) {
                CircularProgressIndicator(
                    color = CoachTeal,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                when (val route = currentRoute) {
                    CoachRoute.Home -> HomeScreen(
                        data = data,
                        availableUpdate = availableUpdate?.takeIf { updatePrefs.dismissedVersion != it.version },
                        onUpdateNow = { info ->
                            CoachIntents.openHttpsUrl(context, info.apkDownloadUrl)
                        },
                        onDismissUpdate = { info ->
                            scope.launch { updateStore.dismissVersion(info.version) }
                        },
                        onOpenAthletes = { push(CoachRoute.Athletes) },
                        onOpenLogSession = { push(CoachRoute.LogSession) },
                        onOpenPlans = { push(CoachRoute.Plans) },
                        onOpenMessages = { push(CoachRoute.Messages) },
                        onOpenPayments = { push(CoachRoute.Payments) },
                        onOpenSettings = { push(CoachRoute.Settings) },
                        onStartPlannedSession = { prefill ->
                            viewModel.requestSessionPrefill(prefill)
                            push(CoachRoute.LogSession)
                        },
                    )
                    CoachRoute.Athletes -> AthletesScreen(
                        data = data,
                        onBack = { pop() },
                        onOpenChild = { id -> push(CoachRoute.ChildDetail(id)) },
                        onAddChild = { push(CoachRoute.AddEditChild(null)) },
                        onSaveSquad = { id, name, desc, active ->
                            viewModel.saveSquad(id, name, desc, null, null, active)
                        },
                        onRestoreChild = { viewModel.restoreChild(it) },
                    )
                    is CoachRoute.ChildDetail -> ChildDetailScreen(
                        childId = route.childId,
                        data = data,
                        onBack = { pop() },
                        onEditChild = { id -> push(CoachRoute.AddEditChild(id)) },
                        onArchiveChild = { child ->
                            viewModel.archiveChildWithUndo(child)
                            pop()
                        },
                        onSendTerms = { sendTermsForChild(it) },
                        onRecordAcceptance = { cid, pName, allow, notes ->
                            viewModel.recordTermsAcceptance(cid, pName, allow, notes)
                        },
                        onOpenMessageDraft = { req ->
                            viewModel.requestMessageDraft(req)
                            push(CoachRoute.Messages)
                        },
                        onSaveResult = { viewModel.saveResult(it) },
                    )
                    is CoachRoute.AddEditChild -> AddEditChildScreen(
                        existingChildId = route.childId,
                        data = data,
                        onBack = { pop() },
                        onSaveSchool = { name, cb -> viewModel.saveSchool(name, cb) },
                        onSaveChild = { child, cb -> viewModel.saveChild(child, cb) },
                        onSendTermsNow = { sendTermsForChild(it) },
                    )
                    CoachRoute.LogSession -> {
                        val prefill = remember { viewModel.consumeSessionPrefill() }
                        LogSessionScreen(
                            data = data,
                            draft = sessionDraft,
                            prefill = prefill,
                            onUpdateDraft = { transform -> viewModel.updateSessionDraft(transform) },
                            onResetDraft = {
                                val defaultLoc = data.activeLocations.firstOrNull()
                                viewModel.resetSessionDraft(
                                    defaultLocationId = defaultLoc?.id.orEmpty(),
                                    defaultLoopMeters = defaultLoc?.loopLengthMeters?.toString().orEmpty(),
                                )
                            },
                            onBack = { pop() },
                            onSaveLocation = { name, loopLen, cb -> viewModel.saveLocation(name, "", loopLen, cb) },
                            onSaveTemplate = { viewModel.saveTemplate(it) },
                            onSaveSession = { session, pId, pIdx, cb ->
                                viewModel.saveSession(session, pId, pIdx, cb)
                            },
                            onMakeParentMessage = { sessionId ->
                                viewModel.requestMessageDraft(
                                    MessageDraftRequest(
                                        type = MessageComposer.TYPE_SESSION_UPDATE,
                                        sessionId = sessionId,
                                    )
                                )
                                backStack.removeAt(backStack.lastIndex)
                                syncRouteKeys()
                                push(CoachRoute.Messages)
                            },
                            onAddCustomWarmupItem = { viewModel.addCustomWarmupItem(it) },
                            onAddCustomActivityItem = { viewModel.addCustomActivityItem(it) },
                            onAddCustomCooldownItem = { viewModel.addCustomCooldownItem(it) },
                        )
                    }
                    CoachRoute.Plans -> PlansScreen(
                        data = data,
                        onBack = { pop() },
                        onSavePlan = { plan, msg -> viewModel.savePlan(plan, msg) },
                        onDeletePlanDay = { plan, idx -> viewModel.deletePlanDay(plan, idx) },
                        onSaveTemplate = { viewModel.saveTemplate(it) },
                        onDeleteTemplate = { viewModel.deleteTemplate(it) },
                        onStartSession = { prefill ->
                            viewModel.requestSessionPrefill(prefill)
                            push(CoachRoute.LogSession)
                        },
                        onSharePlanMessage = { req ->
                            viewModel.requestMessageDraft(req)
                            push(CoachRoute.Messages)
                        },
                        onAddCustomWarmupItem = { viewModel.addCustomWarmupItem(it) },
                        onAddCustomActivityItem = { viewModel.addCustomActivityItem(it) },
                        onAddCustomCooldownItem = { viewModel.addCustomCooldownItem(it) },
                    )
                    CoachRoute.Messages -> {
                        val draft = remember { viewModel.consumeMessageDraft() }
                        MessagesScreen(
                            data = data,
                            initialDraft = draft,
                            onBack = { pop() },
                            onLogMessage = { type, rec, names, ch, prev ->
                                viewModel.logMessage(type, rec, names, ch, prev)
                            },
                        )
                    }
                    CoachRoute.Payments -> PaymentsScreen(
                        data = data,
                        onBack = { pop() },
                        onRecordPayment = { viewModel.recordPayment(it) },
                        onReversePayment = { viewModel.reversePayment(it) },
                        onOpenReminderMessage = { req ->
                            viewModel.requestMessageDraft(req)
                            push(CoachRoute.Messages)
                        },
                    )
                    CoachRoute.Settings -> SettingsScreen(
                        data = data,
                        pinState = pinState,
                        userEmail = userEmail,
                        onBack = { pop() },
                        onUpdateProfile = { viewModel.updateProfile(it) },
                        onSaveTermsVersion = { viewModel.saveNewTermsVersion(it) },
                        onSaveSchool = { viewModel.saveSchool(it) },
                        onSaveLocation = { name, loopLen -> viewModel.saveLocation(name, "", loopLen) },
                        onUpdateLocation = { id, name, notes, loopLen -> viewModel.updateLocation(id, name, notes, loopLen) },
                        onAddCustomWarmupItem = { viewModel.addCustomWarmupItem(it) },
                        onRemoveCustomWarmupItem = { viewModel.removeCustomWarmupItem(it) },
                        onAddCustomCooldownItem = { viewModel.addCustomCooldownItem(it) },
                        onRemoveCustomCooldownItem = { viewModel.removeCustomCooldownItem(it) },
                        onAddCustomActivityItem = { viewModel.addCustomActivityItem(it) },
                        onRemoveCustomActivityItem = { viewModel.removeCustomActivityItem(it) },
                        onSaveRoutine = { kind, name, steps -> viewModel.saveRoutine(kind, name, steps) },
                        onSetupPin = { isSettingPin = true },
                        onDisablePin = { scope.launch { pinStore.disablePin() } },
                        onClearTestData = { viewModel.clearTestData() },
                        onReloadTestData = { viewModel.reloadTestData() },
                        onSignOut = { signOutCoach(credentialManager, scope) },
                        installedVersionName = installedVersionName,
                        updateStatusText = updateStatusText,
                        isCheckingUpdates = isCheckingUpdates,
                        availableUpdate = availableUpdate,
                        onCheckForUpdates = { runUpdateCheck(manual = true) },
                        onUpdateNow = { info -> CoachIntents.openHttpsUrl(context, info.apkDownloadUrl) },
                    )
                }
            }
        }
    }
}
