package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.CalculationRecord
import com.example.data.CalculatorRepository
import com.example.data.LocalOfflineStore
import com.example.domain.AppStrings
import com.example.domain.NotificationAndShareHelper
import com.example.ui.AnalyticsDashboardScreen
import com.example.ui.AuthGateScreen
import com.example.ui.CalculatorScreen
import com.example.ui.CloudCalculatorViewModel
import com.example.ui.FloatingEmojiOverlay
import com.example.ui.HistoryLogScreen
import com.example.ui.MainCalculatorViewModel
import com.example.ui.OnboardingTutorialDialog
import com.example.ui.ProSubscriptionAndSettingsScreen
import com.example.ui.UiState
import com.example.ui.UnitConverterScreen
import com.example.ui.theme.MyApplicationTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationAndShareHelper.ensureNotificationChannels(this)
        setContent {
            val context = LocalContext.current
            val mainViewModel: MainCalculatorViewModel = viewModel(
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        MainCalculatorViewModel(LocalOfflineStore(app))
                    }
                }
            )
            val calcState by mainViewModel.state.collectAsStateWithLifecycle()

            MyApplicationTheme(darkTheme = calcState.darkMode) {
                OmniCalcRootApp(mainViewModel = mainViewModel)
            }
        }
    }
}

@Composable
fun OmniCalcRootApp(
    mainViewModel: MainCalculatorViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val currentUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    var allowOfflineSession by rememberSaveable { mutableStateOf(false) }
    val state by mainViewModel.state.collectAsStateWithLifecycle()
    val labels = remember(state.languageCode) { AppStrings.forCode(state.languageCode) }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user != null) {
        // Authenticated with Google Sign-In: instantiate CloudCalculatorViewModel keyed by UID
        val cloudViewModel: CloudCalculatorViewModel = viewModel(
            key = user.uid,
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY]) {
                        "APPLICATION_KEY missing from CreationExtras"
                    }
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    CloudCalculatorViewModel(CalculatorRepository(db), user.uid)
                }
            }
        )

        val cloudCalcsState by cloudViewModel.cloudCalculations.collectAsStateWithLifecycle()
        val cloudProfileState by cloudViewModel.cloudProfile.collectAsStateWithLifecycle()

        val displayName = user.displayName ?: user.email?.substringBefore("@") ?: "Math Explorer"

        LaunchedEffect(user.uid) {
            cloudViewModel.ensureCloudProfile(displayName, state)
        }

        LaunchedEffect(cloudProfileState) {
            val profileSuccess = cloudProfileState as? UiState.Success
            profileSuccess?.data?.let { profile ->
                mainViewModel.syncFromCloudProfile(profile)
            }
        }

        val cloudRecords = (cloudCalcsState as? UiState.Success)?.data ?: emptyList()

        OmniCalcMainScaffold(
            mainViewModel = mainViewModel,
            currentUser = user,
            cloudRecords = cloudRecords,
            onPersistToCloud = { expr, res, cat ->
                cloudViewModel.recordCloudCalculation(
                    expression = expr,
                    result = res,
                    category = cat,
                    displayName = displayName,
                    localState = mainViewModel.state.value
                )
            },
            onToggleCloudFav = { id, currentFav ->
                cloudViewModel.toggleCloudFavorite(id, currentFav)
            },
            onDeleteCloudItem = { id ->
                cloudViewModel.deleteCloudCalculation(id)
            },
            onSyncNow = {
                cloudViewModel.syncPreferencesToCloud(displayName, mainViewModel.state.value)
            },
            onSignOut = {
                signOut(
                    context = context,
                    credentialManager = credentialManager,
                    onSignOutComplete = { allowOfflineSession = false },
                    scope = scope
                )
            }
        )
    } else if (!allowOfflineSession) {
        // Root Auth Gate: offers "Sign in with Google" or "Continue Without Account (Offline Mode)"
        AuthGateScreen(
            labels = labels,
            onAuthSuccess = {},
            onContinueOffline = { allowOfflineSession = true }
        )
    } else {
        // Offline-First Local Mode (Zero Firestore calls while unauthenticated)
        OmniCalcMainScaffold(
            mainViewModel = mainViewModel,
            currentUser = null,
            cloudRecords = emptyList(),
            onPersistToCloud = null,
            onToggleCloudFav = null,
            onDeleteCloudItem = null,
            onSyncNow = {},
            onSignOut = { allowOfflineSession = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OmniCalcMainScaffold(
    mainViewModel: MainCalculatorViewModel,
    currentUser: FirebaseUser?,
    cloudRecords: List<CalculationRecord>,
    onPersistToCloud: ((String, String, String) -> Unit)?,
    onToggleCloudFav: ((String, Boolean) -> Unit)?,
    onDeleteCloudItem: ((String) -> Unit)?,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by mainViewModel.state.collectAsStateWithLifecycle()
    val labels = remember(state.languageCode) { AppStrings.forCode(state.languageCode) }
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    // Handle Back navigation on secondary tabs
    if (selectedTab != 0) {
        BackHandler {
            selectedTab = 0
        }
    }

    // TextToSpeech for hands-free spoken answers
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.US
            }
        }
        tts = instance
        onDispose {
            instance?.stop()
            instance?.shutdown()
        }
    }

    // SpeechRecognizer Intent Launcher
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                mainViewModel.handleVoiceSpokenText(
                    spokenText = spoken,
                    onPersistToCloud = onPersistToCloud,
                    onSpeakResult = { spokenReply ->
                        tts?.speak(spokenReply, TextToSpeech.QUEUE_FLUSH, null, "voice_calc_id")
                    }
                )
            }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchSpeechIntent(
                onLaunch = { speechLauncher.launch(it) },
                onUnavailable = {
                    scope.launch {
                        snackbarHostState.showSnackbar("Voice input drawer opened — tap any sample command or speak.")
                    }
                }
            )
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Microphone permission declined. Using quick voice command drawer.")
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            NotificationAndShareHelper.sendNotification(
                context = context,
                title = "🔔 OmniCalc Pro Reminder Active!",
                message = "Keep your ${state.streakDays}-day calculation streak going strong!",
                isAchievement = false
            )
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Notification permission not granted.")
            }
        }
    }

    LaunchedEffect(state.statusBannerMessage) {
        val msg = state.statusBannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            mainViewModel.clearBannerMessage()
        }
    }

    val displayName = currentUser?.displayName
        ?: currentUser?.email?.substringBefore("@")
        ?: "Math Explorer"

    val navItems = listOf(
        Triple(0, labels.calcTab, Icons.Default.Calculate),
        Triple(1, labels.converterTab, Icons.Default.SwapHoriz),
        Triple(2, labels.historyTab, Icons.Default.History),
        Triple(3, labels.dashboardTab, Icons.Default.Analytics),
        Triple(4, labels.proTab, Icons.Default.WorkspacePremium)
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = labels.appTitle,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    },
                    actions = {
                        // Language quick indicator button (cycles or jumps to settings)
                        TextButton(
                            onClick = {
                                val list = AppStrings.supportedLanguages
                                val idx = list.indexOfFirst { it.code == state.languageCode }
                                val next = list[(idx + 1) % list.size]
                                mainViewModel.setLanguage(next.code)
                                onSyncNow()
                            },
                            modifier = Modifier.testTag("top_language_button")
                        ) {
                            Text("${labels.flagEmoji} ${labels.code.uppercase(Locale.US)}")
                        }

                        // Random Emoji Burst quick button
                        IconButton(
                            onClick = { mainViewModel.triggerRandomEmoji() },
                            modifier = Modifier.testTag("top_emoji_button")
                        ) {
                            Icon(
                                Icons.Default.EmojiEmotions,
                                contentDescription = labels.randomEmoji,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }

                        // Dark Mode Toggle
                        IconButton(
                            onClick = {
                                mainViewModel.toggleDarkMode()
                                onSyncNow()
                            },
                            modifier = Modifier.testTag("top_dark_mode_toggle")
                        ) {
                            Icon(
                                imageVector = if (state.darkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = if (state.darkMode) labels.lightMode else labels.darkMode,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        // Cloud Sync Status Button
                        IconButton(
                            onClick = { selectedTab = 4 },
                            modifier = Modifier.testTag("top_cloud_status_button")
                        ) {
                            Icon(
                                imageVector = if (currentUser != null) Icons.Default.CloudDone else Icons.Default.CloudOff,
                                contentDescription = if (currentUser != null) labels.cloudSynced else labels.offlineMode,
                                tint = if (currentUser != null) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar {
                        navItems.forEach { (index, title, icon) ->
                            NavigationBarItem(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                icon = { Icon(icon, contentDescription = title) },
                                label = { Text(title, maxLines = 1) },
                                modifier = Modifier.testTag("nav_tab_$index")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavRail) {
                        NavigationRail {
                            navItems.forEach { (index, title, icon) ->
                                NavigationRailItem(
                                    selected = selectedTab == index,
                                    onClick = { selectedTab = index },
                                    icon = { Icon(icon, contentDescription = title) },
                                    label = { Text(title) },
                                    modifier = Modifier.testTag("nav_rail_tab_$index")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (selectedTab) {
                            0 -> CalculatorScreen(
                                state = state,
                                labels = labels,
                                onTokenClick = { mainViewModel.appendToken(it) },
                                onClear = { mainViewModel.clearExpression() },
                                onBackspace = { mainViewModel.backspace() },
                                onEquals = {
                                    mainViewModel.evaluateAndRecord(
                                        isVoice = false,
                                        onPersistToCloud = onPersistToCloud,
                                        onMilestoneReached = { title, body ->
                                            if (state.achievementAlertsEnabled) {
                                                NotificationAndShareHelper.sendNotification(
                                                    context = context,
                                                    title = title,
                                                    message = body,
                                                    isAchievement = true
                                                )
                                            }
                                            scope.launch { snackbarHostState.showSnackbar(title) }
                                        }
                                    )
                                },
                                onToggleScientific = { mainViewModel.toggleScientificExpanded() },
                                onToggleSciNotation = { mainViewModel.toggleScientificNotation() },
                                onToggleDegRad = { mainViewModel.toggleDegreesRadians() },
                                onMemoryOp = { mainViewModel.memoryOperation(it) },
                                onTriggerEmoji = { mainViewModel.triggerRandomEmoji() },
                                onStartVoiceInput = {
                                    val hasPerm = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasPerm) {
                                        launchSpeechIntent(
                                            onLaunch = { speechLauncher.launch(it) },
                                            onUnavailable = {}
                                        )
                                    } else {
                                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                onQuickVoiceSample = { phrase ->
                                    mainViewModel.handleVoiceSpokenText(
                                        spokenText = phrase,
                                        onPersistToCloud = onPersistToCloud,
                                        onSpeakResult = { reply ->
                                            tts?.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "voice_sample_id")
                                        }
                                    )
                                }
                            )

                            1 -> UnitConverterScreen(
                                state = state,
                                labels = labels,
                                onSelectCategory = { mainViewModel.selectUnitCategory(it) },
                                onSelectFromUnit = { mainViewModel.setFromUnit(it) },
                                onSelectToUnit = { mainViewModel.setToUnit(it) },
                                onSwapUnits = { mainViewModel.swapUnits() },
                                onUpdateInput = { mainViewModel.updateUnitInput(it) },
                                onToggleSciNotation = { mainViewModel.toggleScientificNotation() },
                                onSaveConversion = {
                                    mainViewModel.saveUnitConversionToHistory(onPersistToCloud = onPersistToCloud)
                                }
                            )

                            2 -> HistoryLogScreen(
                                state = state,
                                cloudRecords = cloudRecords,
                                isSignedIn = currentUser != null,
                                labels = labels,
                                onQueryChange = { mainViewModel.updateHistoryQuery(it) },
                                onCategorySelect = { mainViewModel.selectHistoryCategory(it) },
                                onToggleFavorite = { entry ->
                                    if (entry.isCloudBacked && onToggleCloudFav != null) {
                                        onToggleCloudFav(entry.id, entry.isFavorite)
                                    } else {
                                        mainViewModel.toggleLocalFavorite(entry.id)
                                    }
                                },
                                onDeleteEntry = { entry ->
                                    if (entry.isCloudBacked && onDeleteCloudItem != null) {
                                        onDeleteCloudItem(entry.id)
                                    } else {
                                        mainViewModel.deleteLocalHistoryItem(entry.id)
                                    }
                                },
                                onClearAllLocal = {
                                    mainViewModel.clearLocalHistory()
                                    if (currentUser != null && onDeleteCloudItem != null) {
                                        cloudRecords.forEach { onDeleteCloudItem(it.id) }
                                    }
                                },
                                onSelectExpression = { expr ->
                                    mainViewModel.loadExpressionFromHistory(expr)
                                    selectedTab = 0
                                }
                            )

                            3 -> AnalyticsDashboardScreen(
                                state = state,
                                displayName = displayName,
                                isSignedIn = currentUser != null,
                                labels = labels,
                                onShareStats = {
                                    NotificationAndShareHelper.shareUserStatistics(
                                        context = context,
                                        displayName = displayName,
                                        totalCalculations = state.totalCalculations,
                                        scientificCount = state.scientificCount,
                                        conversionCount = state.conversionCount,
                                        voiceCount = state.voiceCommandCount,
                                        streakDays = state.streakDays,
                                        tierName = if (state.isProSubscriber) "OmniCalc Pro+" else "Standard"
                                    )
                                },
                                onOpenProUpgrade = { selectedTab = 4 }
                            )

                            4 -> ProSubscriptionAndSettingsScreen(
                                state = state,
                                labels = labels,
                                isSignedIn = currentUser != null,
                                userEmailOrName = currentUser?.email ?: displayName,
                                onSignInSuccess = {},
                                onSignOutClick = onSignOut,
                                onSyncNowClick = {
                                    onSyncNow()
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Synced profile & calculations with Cloud Firestore!")
                                    }
                                },
                                onSelectTier = { tier ->
                                    mainViewModel.activateSubscription(tier)
                                    onSyncNow()
                                },
                                onSelectLanguage = { code ->
                                    mainViewModel.setLanguage(code)
                                    onSyncNow()
                                },
                                onToggleDarkMode = {
                                    mainViewModel.toggleDarkMode()
                                    onSyncNow()
                                },
                                onToggleDailyReminders = { mainViewModel.setDailyRemindersEnabled(it) },
                                onToggleAchievementAlerts = { mainViewModel.setAchievementAlertsEnabled(it) },
                                onTriggerSampleNotification = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        !NotificationAndShareHelper.hasNotificationPermission(context)
                                    ) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        val sent = NotificationAndShareHelper.sendNotification(
                                            context = context,
                                            title = "🔥 OmniCalc Pro Daily Streak (${state.streakDays} Days)!",
                                            message = "You've completed ${state.totalCalculations} calculations and ${state.conversionCount} conversions. Keep exploring!",
                                            isAchievement = true
                                        )
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                if (sent) "Notification sent! Check your status bar."
                                                else "Notification alert triggered: ${state.streakDays}-day streak!"
                                            )
                                        }
                                    }
                                },
                                onOpenTutorial = { mainViewModel.setOnboardingVisible(true) }
                            )
                        }
                    }
                }

                // Floating Random Emojis Overlay (auto-clears after 5 seconds of inactivity)
                FloatingEmojiOverlay(emojis = state.floatingEmojis)
            }
        }

        if (state.showOnboarding) {
            OnboardingTutorialDialog(
                onDismiss = { mainViewModel.setOnboardingVisible(false) }
            )
        }
    }
}

private fun launchSpeechIntent(
    onLaunch: (Intent) -> Unit,
    onUnavailable: () -> Unit
) {
    try {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak calculation (e.g., '25 times 4' or 'sine of 30')")
        }
        onLaunch(intent)
    } catch (e: Exception) {
        onUnavailable()
    }
}
