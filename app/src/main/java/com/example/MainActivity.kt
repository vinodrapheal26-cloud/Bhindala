package com.example

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.alarm.RemoteRingGuardPrefs
import com.example.alarm.RemoteRingListenerService
import com.example.alarm.RemoteRingPushRegistrar
import com.example.music.YouTubeMusicBackgroundAudioHost
import com.example.data.local.BhindlaDatabase
import com.example.data.repository.BhindlaRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.performSecureSignOut
import com.example.ui.components.AppUpdateAvailableDialog
import com.example.ui.components.BhindlaMoodBackdrop
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.ProvideAppStrings
import com.example.ui.screens.AlarmScreen
import com.example.ui.screens.BhindlaSplashScreen
import com.example.ui.screens.DailyScheduleScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EmotionTrackerScreen
import com.example.ui.screens.FoodTrackerScreen
import com.example.ui.screens.GlobalMusicMiniPlayerBar
import com.example.ui.screens.GoalPlanningScreen
import com.example.ui.screens.MilkProteinWaterScreen
import com.example.ui.screens.MonitorDashboardScreen
import com.example.ui.screens.PeriodTrackerScreen
import com.example.ui.screens.ProgressReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SleepTrackerScreen
import com.example.ui.screens.TodoListScreen
import com.example.ui.screens.WatchTogetherScreen
import com.example.ui.screens.WaterTrackerScreen
import com.example.ui.theme.BhindlaTheme
import com.example.ui.theme.mergeMoodOptionsFromJson
import com.example.util.AppUpdateCheckResult
import com.example.util.AppUpdateChecker
import com.example.util.AppUpdateInfo
import com.example.viewmodel.BhindlaViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings

private const val TAG_MAIN = "BhindlaMain"

private fun ensureFirebaseAuthSafe(context: Context): Result<FirebaseAuth> {
    return runCatching {
        val appCtx = context.applicationContext
        if (FirebaseApp.getApps(appCtx).isEmpty()) {
            FirebaseApp.initializeApp(appCtx)
        }
        if (FirebaseApp.getApps(appCtx).isEmpty()) {
            throw IllegalStateException(
                "Firebase is not configured in this APK build (google-services.json missing or not processed)."
            )
        }
        Firebase.auth
    }
}

class MainActivity : ComponentActivity() {
    private val pendingOpenRouteState = mutableStateOf<String?>(null)
    private val pendingSharedYouTubeTextState = mutableStateOf<String?>(null)

    private fun handleIncomingIntent(incoming: Intent?) {
        if (incoming == null) return
        val explicitRoute = incoming.getStringExtra("open_route")
        if (!explicitRoute.isNullOrBlank()) {
            pendingOpenRouteState.value = explicitRoute
        }
        if (incoming.action == Intent.ACTION_SEND && incoming.type?.startsWith("text/") == true) {
            val shared = incoming.getStringExtra(Intent.EXTRA_TEXT)
            if (!shared.isNullOrBlank() && com.example.music.extractSharedYouTubeUrl(shared) != null) {
                pendingSharedYouTubeTextState.value = shared
                pendingOpenRouteState.value = "watch_together_music"
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { enableEdgeToEdge() }
            .onFailure { Log.w(TAG_MAIN, "enableEdgeToEdge skipped: ${it.message}") }
        runCatching {
            com.example.data.firebase.configureAppCheck(this, intent)
        }.onFailure { Log.e(TAG_MAIN, "FirebaseApp / AppCheck early init failed", it) }

        handleIncomingIntent(intent)

        setContent {
            AppRoot(
                pendingOpenRoute = pendingOpenRouteState.value,
                onConsumePendingRoute = { pendingOpenRouteState.value = null },
                pendingSharedYouTubeText = pendingSharedYouTubeTextState.value,
                onConsumePendingSharedYouTube = { pendingSharedYouTubeTextState.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }
}

private data class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

@Composable
fun AppRoot(
    pendingOpenRoute: String? = null,
    onConsumePendingRoute: () -> Unit = {},
    pendingSharedYouTubeText: String? = null,
    onConsumePendingSharedYouTube: () -> Unit = {}
) {
    val context = LocalContext.current
    val initialMood = remember(context) {
        runCatching {
            context.getSharedPreferences("bhindla_mood_prefs", Context.MODE_PRIVATE)
                .getString("active_mood", "DEFAULT") ?: "DEFAULT"
        }.getOrDefault("DEFAULT")
    }
    val initialMoodOptions = remember(context) {
        runCatching {
            val json = context.getSharedPreferences("bhindla_mood_prefs", Context.MODE_PRIVATE)
                .getString("custom_emotions_json", "")
            mergeMoodOptionsFromJson(json)
        }.getOrElse { mergeMoodOptionsFromJson(null) }
    }
    var showSplash by remember { mutableStateOf(true) }
    var firebaseRetryTick by remember { mutableIntStateOf(0) }
    val firebaseAuthResult = remember(context, firebaseRetryTick) {
        ensureFirebaseAuthSafe(context)
    }
    val firebaseAuth = firebaseAuthResult.getOrNull()
    val firebaseInitError = firebaseAuthResult.exceptionOrNull()?.message

    var currentUser by remember(firebaseAuth) { mutableStateOf(firebaseAuth?.currentUser) }
    var isRegisteringProfile by remember { mutableStateOf(false) }
    var isPreviewSession by remember { mutableStateOf(false) }
    var preferredConnectionMode by remember { mutableStateOf("separate") }
    var preAuthLanguage by remember { mutableStateOf("en") }

    DisposableEffect(firebaseAuth) {
        if (firebaseAuth == null) {
            onDispose { }
        } else {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
            }
            firebaseAuth.addAuthStateListener(listener)
            onDispose {
                runCatching { firebaseAuth.removeAuthStateListener(listener) }
            }
        }
    }

    if (showSplash) {
        BhindlaTheme(
            themeMode = "light",
            activeEmotion = initialMood,
            moodOptions = initialMoodOptions,
            language = preAuthLanguage
        ) {
            BhindlaSplashScreen(onFinished = { showSplash = false })
        }
        return
    }

    if (firebaseAuth == null) {
        BhindlaTheme(
            themeMode = "light",
            activeEmotion = initialMood,
            moodOptions = initialMoodOptions,
            language = preAuthLanguage
        ) {
            StartupRecoveryScreen(
                title = "भिंडला शुरू नहीं हो सका / App Setup Issue",
                message = "Firebase इस APK में सही से कॉन्फ़िगर नहीं है। कृपया google-services.json के साथ नया APK बिल्ड करके इंस्टॉल करें।\n\nDetails: ${firebaseInitError ?: "FirebaseApp not initialized"}",
                onRetry = { firebaseRetryTick++ }
            )
        }
        return
    }

    val user = currentUser

    if ((user == null || isRegisteringProfile) && !(BuildConfig.DEBUG && isPreviewSession)) {
        BhindlaTheme(
            themeMode = "system",
            activeEmotion = initialMood,
            moodOptions = initialMoodOptions,
            language = preAuthLanguage
        ) {
            ProvideAppStrings(preAuthLanguage) {
                AuthScreen(
                    selectedConnectionMode = preferredConnectionMode,
                    onConnectionModeChanged = { preferredConnectionMode = it },
                    language = preAuthLanguage,
                    onLanguageToggle = { preAuthLanguage = if (preAuthLanguage == "en") "hi" else "en" },
                    onRegistrationInProgressChanged = { isRegisteringProfile = it },
                    onEnterPreviewMode = if (BuildConfig.DEBUG) {
                        {
                            isRegisteringProfile = false
                            isPreviewSession = true
                        }
                    } else null,
                    onAuthSuccess = { signedInUser ->
                        isPreviewSession = false
                        isRegisteringProfile = false
                        currentUser = signedInUser
                    }
                )
            }
        }
    } else if (user == null && BuildConfig.DEBUG && isPreviewSession) {
        key("preview_local_user") {
            AuthenticatedBhindlaApp(
                currentUserId = "preview_local_user",
                preferredConnectionMode = preferredConnectionMode,
                isPreviewMode = true,
                pendingOpenRoute = pendingOpenRoute,
                onConsumePendingRoute = onConsumePendingRoute,
                pendingSharedYouTubeText = pendingSharedYouTubeText,
                onConsumePendingSharedYouTube = onConsumePendingSharedYouTube,
                onSignedOut = {
                    isPreviewSession = false
                    isRegisteringProfile = false
                    currentUser = null
                }
            )
        }
    } else {
        val uid = user!!.uid
        // Key composition AND ViewModel by uid for clean account isolation & teardown
        key(uid) {
            AuthenticatedBhindlaApp(
                currentUserId = uid,
                preferredConnectionMode = preferredConnectionMode,
                isPreviewMode = false,
                pendingOpenRoute = pendingOpenRoute,
                onConsumePendingRoute = onConsumePendingRoute,
                pendingSharedYouTubeText = pendingSharedYouTubeText,
                onConsumePendingSharedYouTube = onConsumePendingSharedYouTube,
                onSignedOut = {
                    isPreviewSession = false
                    isRegisteringProfile = false
                    currentUser = null
                }
            )
        }
    }
}

@Composable
private fun StartupRecoveryScreen(
    title: String,
    message: String,
    onRetry: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onRetry,
                modifier = Modifier.testTag("startup_retry_button")
            ) {
                Text("Retry / फिर से कोशिश करें")
            }
        }
    }
}

@Composable
private fun AuthenticatedBhindlaApp(
    currentUserId: String,
    preferredConnectionMode: String,
    isPreviewMode: Boolean = false,
    pendingOpenRoute: String? = null,
    onConsumePendingRoute: () -> Unit = {},
    pendingSharedYouTubeText: String? = null,
    onConsumePendingSharedYouTube: () -> Unit = {},
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        runCatching { CredentialManager.create(context) }.getOrNull()
    }

    val viewModel: BhindlaViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val databaseId = app.getString(R.string.firestore_database_id).trim()
                val db = FirebaseFirestore.getInstance(databaseId).apply {
                    runCatching {
                        firestoreSettings = FirebaseFirestoreSettings.Builder()
                            .setLocalCacheSettings(
                                PersistentCacheSettings.newBuilder()
                                    .setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                                    .build()
                            )
                            .build()
                    }
                }
                val localDb = BhindlaDatabase.getInstance(app)
                val repo = BhindlaRepository(db = db, localDb = localDb, appContext = app)
                BhindlaViewModel(
                    repository = repo,
                    currentUserId = currentUserId,
                    preferredConnectionMode = preferredConnectionMode,
                    appContext = app,
                    isPreviewMode = isPreviewMode
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.onAppForegroundChanged(true)
                Lifecycle.Event.ON_STOP -> viewModel.onAppForegroundChanged(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    val language = uiState.profile?.language ?: "en"
    val themeMode = uiState.profile?.themeMode ?: "system"
    val activeEmotion = uiState.activeEmotion

    BhindlaTheme(
        themeMode = themeMode,
        activeEmotion = activeEmotion,
        overrideMoodHex = uiState.activeMoodOverrideHex,
        moodOptions = uiState.moodOptions,
        language = language
    ) {
        ProvideAppStrings(language) {
            val strings = LocalAppStrings.current
            val navController = rememberNavController()
            val snackbarHostState = remember { SnackbarHostState() }
            val backStack by navController.currentBackStackEntryAsState()
            val currentRoute = backStack?.destination?.route ?: "home"
            var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }

            // Clean up any previously installed cached APK and auto-check for updates
            LaunchedEffect(Unit) {
                AppUpdateChecker.cleanupCachedApks(context)
                val res = AppUpdateChecker.checkForUpdate()
                if (res is AppUpdateCheckResult.UpdateAvailable) {
                    availableUpdate = res.info
                }
            }

            LaunchedEffect(uiState.snackbarMessage, uiState.errorMessage) {
                val msg = uiState.snackbarMessage ?: uiState.errorMessage
                if (!msg.isNullOrBlank()) {
                    snackbarHostState.showSnackbar(msg)
                    viewModel.clearSnackbar()
                }
            }

            LaunchedEffect(pendingOpenRoute) {
                if (!pendingOpenRoute.isNullOrBlank()) {
                    navController.navigate(pendingOpenRoute) {
                        launchSingleTop = true
                    }
                    onConsumePendingRoute()
                }
            }

            LaunchedEffect(pendingSharedYouTubeText) {
                if (!pendingSharedYouTubeText.isNullOrBlank()) {
                    viewModel.musicCoordinator.openSharedYouTubeText(pendingSharedYouTubeText)
                    onConsumePendingSharedYouTube()
                }
            }

            val topLevelItems = listOf(
                BottomNavItem("home", strings.navHome, Icons.Default.Home, "nav_home"),
                BottomNavItem("calendar", if (language == "hi") "कैलेंडर" else "Calendar", Icons.Default.CalendarMonth, "nav_calendar"),
                BottomNavItem("settings", strings.navSettings, Icons.Default.Settings, "nav_settings")
            )
            val topLevelRoutes = topLevelItems.map { it.route }.toSet()

            fun navigateTab(route: String) {
                navController.navigate(route) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }

            BhindlaMoodBackdrop(showBottomLeaves = currentRoute == "home") {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp

                    Scaffold(
                        containerColor = Color.Transparent,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!useRail && currentRoute in topLevelRoutes) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    tonalElevation = 4.dp,
                                    windowInsets = WindowInsets.navigationBars
                                ) {
                                    topLevelItems.forEach { item ->
                                        NavigationBarItem(
                                            selected = currentRoute == item.route,
                                            onClick = { navigateTab(item.route) },
                                            icon = { Icon(item.icon, contentDescription = item.label) },
                                            label = { Text(item.label, maxLines = 1) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                indicatorColor = MaterialTheme.colorScheme.primary,
                                                unselectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                                                unselectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                                            ),
                                            modifier = Modifier.testTag(item.testTag)
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                            if (useRail && currentRoute in topLevelRoutes) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                                ) {
                                    topLevelItems.forEach { item ->
                                        NavigationRailItem(
                                            selected = currentRoute == item.route,
                                            onClick = { navigateTab(item.route) },
                                            icon = { Icon(item.icon, contentDescription = item.label) },
                                            label = { Text(item.label, maxLines = 1) },
                                            modifier = Modifier.testTag(item.testTag)
                                        )
                                    }
                                }
                            }

                        Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                            if (isPreviewMode) {
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    modifier = Modifier.fillMaxWidth().testTag("preview_mode_banner")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (language == "hi") "Preview Mode (लोकल — क्लाउड सिंक बंद)" else "Preview Mode (Local only — no cloud sync)",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.weight(1f)
                                        )
                                        androidx.compose.material3.TextButton(
                                            onClick = onSignedOut,
                                            modifier = Modifier.testTag("preview_mode_exit_button")
                                        ) {
                                            Text(
                                                text = if (language == "hi") "बाहर निकलें" else "Exit",
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            NavHost(
                                navController = navController,
                                startDestination = "home"
                            ) {
                                composable("home") {
                                    DashboardScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onNavigate = { route ->
                                            if (route in topLevelRoutes) navigateTab(route)
                                            else navController.navigate(route)
                                        }
                                    )
                                }
                                composable("period") {
                                    PeriodTrackerScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable("schedule") {
                                    DailyScheduleScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() },
                                        onOpenPlanning = { tab -> navController.navigate("goal_planning/$tab") },
                                        onOpenTodo = { navController.navigate("todo") { launchSingleTop = true } }
                                    )
                                }
                                composable("todo") {
                                    TodoListScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() },
                                        onOpenPlanning = { tab -> navController.navigate("goal_planning/$tab") },
                                        onOpenSchedule = { navController.navigate("schedule") { launchSingleTop = true } }
                                    )
                                }
                                composable("calendar") {
                                    GoalPlanningScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        initialTab = 3,
                                        onBack = { navigateTab("home") },
                                        onOpenTodo = { navController.navigate("todo") { launchSingleTop = true } },
                                        onOpenSchedule = { navController.navigate("schedule") { launchSingleTop = true } },
                                        onOpenFriendDetails = { navController.navigate("monitor/FRIEND") }
                                    )
                                }
                                composable("goal_planning") {
                                    GoalPlanningScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        initialTab = 0,
                                        onBack = { navController.popBackStack() },
                                        onOpenTodo = { navController.navigate("todo") },
                                        onOpenSchedule = { navController.navigate("schedule") { launchSingleTop = true } },
                                        onOpenFriendDetails = { navController.navigate("monitor/FRIEND") }
                                    )
                                }
                                composable("goal_planning/{tab}") { entry ->
                                    val tab = entry.arguments?.getString("tab")?.toIntOrNull() ?: 0
                                    GoalPlanningScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        initialTab = tab,
                                        onBack = { navController.popBackStack() },
                                        onOpenTodo = { navController.navigate("todo") },
                                        onOpenSchedule = { navController.navigate("schedule") { launchSingleTop = true } },
                                        onOpenFriendDetails = { navController.navigate("monitor/FRIEND") }
                                    )
                                }
                                composable("food") {
                                    FoodTrackerScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable("hydration_nutrition") {
                                    WaterTrackerScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable("hydration_nutrition/{tab}") { entry ->
                                    val tab = entry.arguments?.getString("tab")?.toIntOrNull() ?: 0
                                    if (tab == 0) {
                                        WaterTrackerScreen(
                                            uiState = uiState,
                                            viewModel = viewModel,
                                            onBack = { navController.popBackStack() }
                                        )
                                    } else {
                                        FoodTrackerScreen(
                                            uiState = uiState,
                                            viewModel = viewModel,
                                            onBack = { navController.popBackStack() }
                                        )
                                    }
                                }
                                composable("protein") {
                                    FoodTrackerScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable("milk") {
                                    FoodTrackerScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable("water") {
                                    WaterTrackerScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable("sleep") {
                                    SleepTrackerScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable("alarm") {
                                    AlarmScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable("emotion") {
                                    EmotionTrackerScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable("watch_together") {
                                    WatchTogetherScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() },
                                        onOpenSettings = { navigateTab("settings") },
                                        openMusicInitially = false
                                    )
                                }
                                composable("watch_together_music") {
                                    WatchTogetherScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() },
                                        onOpenSettings = { navigateTab("settings") },
                                        openMusicInitially = true
                                    )
                                }
                                composable("monitor") {
                                    MonitorDashboardScreen(
                                        uiState = uiState,
                                        currentUserId = currentUserId,
                                        onOpenSettings = { navigateTab("settings") },
                                        initialMode = "COMPARE"
                                    )
                                }
                                composable("monitor/{initialMode}") { entry ->
                                    val modeArg = entry.arguments?.getString("initialMode") ?: "COMPARE"
                                    MonitorDashboardScreen(
                                        uiState = uiState,
                                        currentUserId = currentUserId,
                                        onOpenSettings = { navigateTab("settings") },
                                        initialMode = modeArg,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable("reports") {
                                    ProgressReportsScreen(
                                        uiState = uiState,
                                        onBack = null
                                    )
                                }
                                composable("settings") {
                                    SettingsScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onBack = null,
                                        onSignOut = {
                                            if (isPreviewMode) {
                                                onSignedOut()
                                            } else {
                                                RemoteRingPushRegistrar.clearOnSignOut(context)
                                                RemoteRingListenerService.stop(context)
                                                RemoteRingGuardPrefs.clearSession(context)
                                                performSecureSignOut(
                                                    credentialManager = credentialManager,
                                                    scope = scope,
                                                    onSignOutComplete = onSignedOut
                                                )
                                            }
                                        }
                                    )
                                }
                            }

                            // Global Incoming Divyadrishti Call Banner (visible from ANY screen when friend calls!)
                            val incomingRoom = uiState.watchTogether.activeRoom
                            if (uiState.watchTogether.isIncomingCallFromOther && incomingRoom != null && currentRoute != "watch_together") {
                                val callerName = incomingRoom.hostName.ifBlank { uiState.friendDisplayName }
                                Card(
                                    shape = RoundedCornerShape(20.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                                    border = BorderStroke(1.5.dp, Color(0xFF22C55E)),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .statusBarsPadding()
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                        .fillMaxWidth()
                                        .testTag("global_incoming_call_banner")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "📞 Divyadrishti Call • $callerName",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = when {
                                                    uiState.watchTogether.isRingingIncoming && !uiState.watchTogether.ringMuted -> "Ringing… Tap Answer to join"
                                                    uiState.watchTogether.ringMuted -> "Ring muted — tap Answer"
                                                    else -> "Incoming call — tap Answer"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF86EFAC)
                                            )
                                        }
                                        if (uiState.watchTogether.isRingingIncoming && !uiState.watchTogether.ringMuted) {
                                            IconButton(
                                                onClick = { viewModel.watchCoordinator.muteCurrentRing() },
                                                modifier = Modifier.testTag("global_call_mute_ring_btn")
                                            ) {
                                                Icon(
                                                    Icons.Default.NotificationsOff,
                                                    contentDescription = "Mute ring",
                                                    tint = Color(0xFFFDE047)
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { viewModel.watchCoordinator.declineIncomingCall(incomingRoom) },
                                            modifier = Modifier.testTag("global_call_decline_btn")
                                        ) {
                                            Icon(
                                                Icons.Default.CallEnd,
                                                contentDescription = "Decline call",
                                                tint = Color(0xFFF87171)
                                            )
                                        }
                                        Button(
                                            onClick = {
                                                navController.navigate("watch_together") { launchSingleTop = true }
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Color(0xFF22C55E),
                                                contentColor = Color(0xFF052E16)
                                            ),
                                            modifier = Modifier.testTag("global_call_answer_btn")
                                        ) {
                                            Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.size(4.dp))
                                            Text("Answer", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            if ((uiState.musicTogether.isPlaying || uiState.musicTogether.isWebPlayerMode || uiState.musicTogether.isBackgroundServiceActive) &&
                                currentRoute != "watch_together" &&
                                currentRoute != "watch_together_music"
                            ) {
                                YouTubeMusicBackgroundAudioHost(
                                    modifier = Modifier.align(Alignment.BottomStart)
                                )
                                if (uiState.musicTogether.currentTrack != null) {
                                    GlobalMusicMiniPlayerBar(
                                        music = uiState.musicTogether,
                                        isHindi = language == "hi",
                                        onOpenMusicTogether = {
                                            navController.navigate("watch_together_music") { launchSingleTop = true }
                                        },
                                        onTogglePlayPause = { viewModel.musicCoordinator.togglePlayPause() },
                                        onSkipNext = { viewModel.musicCoordinator.skipNext() },
                                        onStop = { viewModel.musicCoordinator.stopSession() },
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
                                }
                            }
                            availableUpdate?.let { updateInfo ->
                                AppUpdateAvailableDialog(
                                    info = updateInfo,
                                    isHindi = language == "hi",
                                    onDismiss = { availableUpdate = null }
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
}
