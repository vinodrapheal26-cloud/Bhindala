package com.example

import android.content.Context
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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
import com.example.data.local.BhindlaDatabase
import com.example.data.repository.BhindlaRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.performSecureSignOut
import com.example.ui.components.BhindlaMoodBackdrop
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.ProvideAppStrings
import com.example.ui.screens.AlarmScreen
import com.example.ui.screens.BhindlaSplashScreen
import com.example.ui.screens.DailyScheduleScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EmotionTrackerScreen
import com.example.ui.screens.FoodTrackerScreen
import com.example.ui.screens.MilkProteinWaterScreen
import com.example.ui.screens.MonitorDashboardScreen
import com.example.ui.screens.PeriodTrackerScreen
import com.example.ui.screens.ProgressReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SleepTrackerScreen
import com.example.ui.screens.TodoListScreen
import com.example.ui.screens.WatchTogetherScreen
import com.example.ui.theme.BhindlaTheme
import com.example.ui.theme.mergeMoodOptionsFromJson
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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { enableEdgeToEdge() }
            .onFailure { Log.w(TAG_MAIN, "enableEdgeToEdge skipped: ${it.message}") }
        runCatching {
            if (FirebaseApp.getApps(applicationContext).isEmpty()) {
                FirebaseApp.initializeApp(applicationContext)
            }
        }.onFailure { Log.e(TAG_MAIN, "FirebaseApp early init failed", it) }

        setContent {
            AppRoot()
        }
    }
}

private data class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

@Composable
fun AppRoot() {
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

    if (user == null || isRegisteringProfile) {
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
                    onAuthSuccess = {
                        isRegisteringProfile = false
                        currentUser = firebaseAuth.currentUser
                    }
                )
            }
        }
    } else {
        val uid = user.uid
        // Key composition AND ViewModel by uid for clean account isolation & teardown
        key(uid) {
            AuthenticatedBhindlaApp(
                currentUserId = uid,
                preferredConnectionMode = preferredConnectionMode,
                onSignedOut = {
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
                val databaseId = runCatching { app.getString(R.string.firestore_database_id) }
                    .getOrDefault("")
                val db = runCatching {
                    if (databaseId.isNotBlank()) FirebaseFirestore.getInstance(databaseId)
                    else FirebaseFirestore.getInstance()
                }.getOrElse {
                    Log.w(TAG_MAIN, "Falling back to default Firestore instance: ${it.message}")
                    FirebaseFirestore.getInstance()
                }.apply {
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
                    appContext = app
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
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

            LaunchedEffect(uiState.snackbarMessage, uiState.errorMessage) {
                val msg = uiState.snackbarMessage ?: uiState.errorMessage
                if (!msg.isNullOrBlank()) {
                    snackbarHostState.showSnackbar(msg)
                    viewModel.clearSnackbar()
                }
            }

            val topLevelItems = listOf(
                BottomNavItem("home", strings.navHome, Icons.Default.Home, "nav_home"),
                BottomNavItem("schedule", strings.navSchedule, Icons.Default.Schedule, "nav_schedule"),
                BottomNavItem("monitor", strings.navMonitor, Icons.Default.Group, "nav_monitor"),
                BottomNavItem("reports", strings.navReports, Icons.Default.BarChart, "nav_reports"),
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
                                        onBack = null
                                    )
                                }
                                composable("todo") {
                                    TodoListScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() }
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
                                    MilkProteinWaterScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        initialTab = 0,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable("hydration_nutrition/{tab}") { entry ->
                                    val tab = entry.arguments?.getString("tab")?.toIntOrNull() ?: 0
                                    MilkProteinWaterScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        initialTab = tab,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable("protein") {
                                    MilkProteinWaterScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        initialTab = 2,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable("milk") {
                                    MilkProteinWaterScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        initialTab = 1,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable("water") {
                                    MilkProteinWaterScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        initialTab = 0,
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
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable("monitor") {
                                    MonitorDashboardScreen(
                                        uiState = uiState,
                                        currentUserId = currentUserId,
                                        onOpenSettings = { navigateTab("settings") }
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
                                            performSecureSignOut(
                                                credentialManager = credentialManager,
                                                scope = scope,
                                                onSignOutComplete = onSignedOut
                                            )
                                        }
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
