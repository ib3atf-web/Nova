package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.core.NovaPreferences
import com.example.core.configureAppCheck
import com.example.core.ensureFirebaseInitialized
import com.example.data.authStateFlow
import com.example.data.local.NovaDatabase
import com.example.data.remote.FirestoreRepository
import com.example.domain.Dialect
import com.example.domain.NovaAdminConfig
import com.example.domain.NovaSettingsState
import com.example.domain.ThemeMode
import com.example.notifications.NotificationChannels
import com.example.screen_analysis.ScreenCaptureHolder
import com.example.ui.NovaViewModel
import com.example.ui.components.NovaBrandLogo
import com.example.ui.components.NovaWordmark
import com.example.ui.screens.AboutNovaScreen
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AfterDarkScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.CodingWorkspaceScreen
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.DocumentStudioScreen
import com.example.ui.screens.FeatureVerificationScreen
import com.example.ui.screens.HistoryMemoryScreen
import com.example.ui.screens.ImageStudioScreen
import com.example.ui.screens.LogoStudioScreen
import com.example.ui.screens.NovaWorkspaceScreen
import com.example.ui.screens.PersonalityScreen
import com.example.ui.screens.PrivateVoiceCallScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.SearchResearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SupportScreen
import com.example.ui.screens.UsageDashboardScreen
import com.example.ui.screens.VoiceStudioScreen
import com.example.ui.screens.WebsiteBuilderScreen
import com.example.ui.theme.LocalNovaColors
import com.example.ui.theme.NovaTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object NovaRoutes {
    const val HOME = "home"
    const val CHAT = "chat"
    const val VOICE_STUDIO = "voice_studio"
    const val PERSONALITY = "personality"
    const val HISTORY = "history"
    const val MEMORY = "memory"
    const val SETTINGS = "settings"
    const val AFTER_DARK = "after_dark"
    const val PRIVATE_VOICE_CALL = "private_voice_call"
    const val DIAGNOSTICS = "diagnostics"
    const val ABOUT = "about"
    const val IMAGE_STUDIO = "image_studio"
    const val LOGO_STUDIO = "logo_studio"
    const val GALLERY = "gallery"
    const val WEBSITE_BUILDER = "website_builder"
    const val CODING_WORKSPACE = "coding_workspace"
    const val PROJECTS = "projects"
    const val SEARCH_RESEARCH = "search_research"
    const val DOCUMENT_STUDIO = "document_studio"
    const val FILE_ANALYZER = "file_analyzer"
    const val USAGE_DASHBOARD = "usage_dashboard"
    const val VERIFICATION_LAB = "verification_lab"
    const val ADMIN_DASHBOARD = "admin_dashboard"
    const val SUPPORT = "support"
}

class MainActivity : ComponentActivity() {

    private var pendingVoiceStart by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Mandatory App Check initialization before Firebase / ViewModel / Compose usage.
        // Without a bundled google-services.json this installs a placeholder
        // Firebase app and reports false, so startup never crashes and the UI
        // below runs in local (guest) mode instead of the Google sign-in gate.
        val firebaseConfigured = ensureFirebaseInitialized(this)
        configureAppCheck(this, intent)
        NotificationChannels.ensureCreated(this)
        enableEdgeToEdge()

        pendingVoiceStart = intent?.getBooleanExtra(NotificationChannels.EXTRA_START_VOICE, false) == true

        val preferences = NovaPreferences(applicationContext)
        val database = NovaDatabase.getInstance(applicationContext)

        setContent {
            val currentUser by remember {
                runCatching { Firebase.auth.authStateFlow() }
                    .getOrElse { kotlinx.coroutines.flow.flowOf(null) }
            }.collectAsStateWithLifecycle(
                initialValue = runCatching { Firebase.auth.currentUser }.getOrNull()
            )
            val savedAccounts by preferences.savedAccountsFlow
                .collectAsStateWithLifecycle(initialValue = emptyList())
            val settings by preferences.settingsFlow
                .collectAsStateWithLifecycle(initialValue = NovaSettingsState())
            val scope = rememberCoroutineScope()

            val systemIsDark = isSystemInDarkTheme()
            val isDarkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> systemIsDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            val layoutDirection = if (settings.dialect == Dialect.ENGLISH) {
                LayoutDirection.Ltr
            } else {
                LayoutDirection.Rtl
            }

            LaunchedEffect(isDarkTheme) {
                val barStyle = if (isDarkTheme) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }

            var showSplash by rememberSaveable { mutableStateOf(true) }
            LaunchedEffect(Unit) {
                delay(550L)
                showSplash = false
            }

            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                NovaTheme(
                    palette = settings.themePalette,
                    darkMode = isDarkTheme
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        val signedInUser = currentUser
                        // Local mode: no real Firebase config bundled, so Google
                        // sign-in cannot work; enter as a local guest instead of
                        // trapping the user on the auth screen (or crashing).
                        val localGuestMode = !firebaseConfigured && signedInUser == null
                        if (signedInUser == null && !localGuestMode) {
                            AuthScreen(
                                savedAccounts = savedAccounts,
                                onRemoveSavedAccount = { uid ->
                                    scope.launch { preferences.removeSavedAccount(uid) }
                                },
                                onAuthSuccess = {
                                    scope.launch { preferences.setGuestMode(false) }
                                }
                            )
                        } else {
                            val sessionKey = signedInUser?.uid ?: "guest_local"
                            val isCloudAuth = signedInUser != null
                            val userEmail = signedInUser?.email

                            key(sessionKey) {
                                val appContext = LocalContext.current.applicationContext
                                val novaViewModel: NovaViewModel = viewModel(
                                    key = sessionKey,
                                    factory = viewModelFactory {
                                        initializer {
                                            NovaViewModel(
                                                appContext = appContext,
                                                dao = database.novaDao(),
                                                firestore = if (isCloudAuth) FirestoreRepository(appContext) else null,
                                                preferences = preferences,
                                                userId = sessionKey,
                                                isCloudAuthenticated = isCloudAuth,
                                                userEmail = userEmail
                                            )
                                        }
                                    }
                                )

                                // Keep screen awake ONLY during active Live Voice or Screen Share sessions
                                val isLiveSessionActive by novaViewModel.isLiveSessionActive.collectAsStateWithLifecycle()
                                val isScreenSharing by ScreenCaptureHolder.isSharing.collectAsStateWithLifecycle()
                                val shouldKeepScreenOn = isLiveSessionActive || isScreenSharing

                                LaunchedEffect(shouldKeepScreenOn) {
                                    if (shouldKeepScreenOn) {
                                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                                    } else {
                                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                                    }
                                }

                                val lifecycleOwner = LocalLifecycleOwner.current
                                DisposableEffect(lifecycleOwner, novaViewModel) {
                                    val observer = LifecycleEventObserver { _, event ->
                                        when (event) {
                                            Lifecycle.Event.ON_START -> novaViewModel.onAppForegrounded()
                                            Lifecycle.Event.ON_STOP -> {
                                                if (!this@MainActivity.isChangingConfigurations) {
                                                    novaViewModel.onAppBackgrounded()
                                                }
                                            }
                                            else -> Unit
                                        }
                                    }
                                    lifecycleOwner.lifecycle.addObserver(observer)
                                    onDispose {
                                        lifecycleOwner.lifecycle.removeObserver(observer)
                                    }
                                }

                                LaunchedEffect(pendingVoiceStart) {
                                    if (pendingVoiceStart) {
                                        pendingVoiceStart = false
                                        val hasMic = ContextCompat.checkSelfPermission(
                                            appContext,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasMic) {
                                            novaViewModel.openVoiceOverlay()
                                            if (!novaViewModel.isLiveSessionActive.value) {
                                                novaViewModel.toggleLiveVoiceSession()
                                            }
                                        }
                                    }
                                }

                                NovaAppNavHost(
                                    viewModel = novaViewModel,
                                    onSwitchToGoogleSignIn = {
                                        scope.launch { preferences.setGuestMode(false) }
                                    },
                                    onSwitchToGuestMode = {
                                        scope.launch { preferences.setGuestMode(false) }
                                        runCatching { Firebase.auth.signOut() }
                                    },
                                    onSignedOutOrDeleted = {
                                        scope.launch { preferences.setGuestMode(false) }
                                    }
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = showSplash,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            NovaBrandedSplashOverlay()
                        }
                    }
                }
            }
        }
    }

    override fun onPause() {
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        super.onPause()
    }

    override fun onDestroy() {
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(NotificationChannels.EXTRA_START_VOICE, false)) {
            pendingVoiceStart = true
        }
    }
}

@Composable
private fun NovaBrandedSplashOverlay() {
    val novaColors = LocalNovaColors.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(novaColors.backgroundPrimary)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            NovaBrandLogo(size = 88.dp, animated = true)
            Spacer(modifier = Modifier.height(14.dp))
            NovaWordmark(fontSizeSp = 32f)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "مساعد ذكاء اصطناعي متكامل",
                style = MaterialTheme.typography.bodyMedium,
                color = novaColors.textSecondary
            )
            Spacer(modifier = Modifier.height(22.dp))
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.2.dp,
                color = novaColors.purplePrimary
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = NovaAdminConfig.CREATOR_SIGNATURE,
                style = MaterialTheme.typography.labelSmall,
                color = novaColors.textTertiary
            )
        }
    }
}

@Composable
private fun NovaAppNavHost(
    viewModel: NovaViewModel,
    onSwitchToGoogleSignIn: () -> Unit,
    onSwitchToGuestMode: () -> Unit,
    onSignedOutOrDeleted: () -> Unit
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = NovaRoutes.HOME
    ) {
        composable(NovaRoutes.HOME) {
            NovaWorkspaceScreen(
                viewModel = viewModel,
                onNavigateToVoiceStudio = { navController.navigate(NovaRoutes.VOICE_STUDIO) },
                onNavigateToPersonality = { navController.navigate(NovaRoutes.PERSONALITY) },
                onNavigateToHistory = { navController.navigate(NovaRoutes.HISTORY) },
                onNavigateToMemory = { navController.navigate(NovaRoutes.MEMORY) },
                onNavigateToImageStudio = { navController.navigate(NovaRoutes.IMAGE_STUDIO) },
                onNavigateToLogoStudio = { navController.navigate(NovaRoutes.LOGO_STUDIO) },
                onNavigateToGallery = { navController.navigate(NovaRoutes.GALLERY) },
                onNavigateToWebsiteBuilder = { navController.navigate(NovaRoutes.WEBSITE_BUILDER) },
                onNavigateToCodingWorkspace = { navController.navigate(NovaRoutes.CODING_WORKSPACE) },
                onNavigateToProjects = { navController.navigate(NovaRoutes.PROJECTS) },
                onNavigateToSearchResearch = { navController.navigate(NovaRoutes.SEARCH_RESEARCH) },
                onNavigateToDocumentStudio = { navController.navigate(NovaRoutes.DOCUMENT_STUDIO) },
                onNavigateToFileAnalyzer = { navController.navigate(NovaRoutes.FILE_ANALYZER) },
                onNavigateToUsageDashboard = { navController.navigate(NovaRoutes.USAGE_DASHBOARD) },
                onNavigateToVerificationLab = { navController.navigate(NovaRoutes.VERIFICATION_LAB) },
                onNavigateToSettings = { navController.navigate(NovaRoutes.SETTINGS) },
                onNavigateToAfterDark = { navController.navigate(NovaRoutes.AFTER_DARK) },
                onNavigateToDiagnostics = { navController.navigate(NovaRoutes.DIAGNOSTICS) },
                onNavigateToAbout = { navController.navigate(NovaRoutes.ABOUT) },
                onNavigateToAdminDashboard = { navController.navigate(NovaRoutes.ADMIN_DASHBOARD) },
                onNavigateToSupport = { navController.navigate(NovaRoutes.SUPPORT) },
                onSwitchToGuestMode = onSwitchToGuestMode,
                onSignedOut = onSignedOutOrDeleted
            )
        }

        composable(NovaRoutes.CHAT) {
            ChatScreen(
                viewModel = viewModel,
                onNavigateToVoiceStudio = { navController.navigate(NovaRoutes.VOICE_STUDIO) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(NovaRoutes.VOICE_STUDIO) {
            VoiceStudioScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(NovaRoutes.PERSONALITY) {
            PersonalityScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(NovaRoutes.HISTORY) {
            HistoryMemoryScreen(
                viewModel = viewModel,
                initialTab = 0,
                onOpenConversation = { convId ->
                    viewModel.selectConversation(convId)
                    navController.popBackStack(NovaRoutes.HOME, inclusive = false)
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(NovaRoutes.MEMORY) {
            HistoryMemoryScreen(
                viewModel = viewModel,
                initialTab = 1,
                onOpenConversation = { convId ->
                    viewModel.selectConversation(convId)
                    navController.popBackStack(NovaRoutes.HOME, inclusive = false)
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(NovaRoutes.SETTINGS) {
            SettingsScreen(
                viewModel = viewModel,
                onNavigateToVoiceStudio = { navController.navigate(NovaRoutes.VOICE_STUDIO) },
                onNavigateToPersonality = { navController.navigate(NovaRoutes.PERSONALITY) },
                onNavigateToMemory = { navController.navigate(NovaRoutes.MEMORY) },
                onNavigateToAfterDark = { navController.navigate(NovaRoutes.AFTER_DARK) },
                onNavigateToDiagnostics = { navController.navigate(NovaRoutes.DIAGNOSTICS) },
                onNavigateToAbout = { navController.navigate(NovaRoutes.ABOUT) },
                onNavigateToAdminDashboard = { navController.navigate(NovaRoutes.ADMIN_DASHBOARD) },
                onNavigateToSupport = { navController.navigate(NovaRoutes.SUPPORT) },
                onSwitchToGoogleSignIn = onSwitchToGoogleSignIn,
                onSignedOutOrDeleted = onSignedOutOrDeleted,
                onSwitchToGuestMode = onSwitchToGuestMode,
                onBack = { navController.popBackStack() }
            )
        }

        composable(NovaRoutes.AFTER_DARK) {
            AfterDarkScreen(
                viewModel = viewModel,
                onStartPrivateVoiceCall = { navController.navigate(NovaRoutes.PRIVATE_VOICE_CALL) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(NovaRoutes.PRIVATE_VOICE_CALL) {
            PrivateVoiceCallScreen(
                viewModel = viewModel,
                onSwitchToTextChat = {
                    navController.popBackStack(NovaRoutes.HOME, inclusive = false)
                },
                onEndCall = { navController.popBackStack() },
                onBack = { navController.popBackStack() }
            )
        }

        composable(NovaRoutes.DIAGNOSTICS) {
            DiagnosticsScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(NovaRoutes.ABOUT) {
            AboutNovaScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(NovaRoutes.IMAGE_STUDIO) {
            ImageStudioScreen(
                viewModel = viewModel,
                initialTab = 0,
                onOpenInChat = { navController.popBackStack(NovaRoutes.HOME, inclusive = false) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(NovaRoutes.GALLERY) {
            ImageStudioScreen(
                viewModel = viewModel,
                initialTab = 1,
                onOpenInChat = { navController.popBackStack(NovaRoutes.HOME, inclusive = false) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(NovaRoutes.LOGO_STUDIO) {
            LogoStudioScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(NovaRoutes.WEBSITE_BUILDER) {
            WebsiteBuilderScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(NovaRoutes.CODING_WORKSPACE) {
            CodingWorkspaceScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(NovaRoutes.PROJECTS) {
            ProjectsScreen(
                viewModel = viewModel,
                onOpenWebsiteBuilder = { navController.navigate(NovaRoutes.WEBSITE_BUILDER) },
                onOpenCodingWorkspace = { navController.navigate(NovaRoutes.CODING_WORKSPACE) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(NovaRoutes.SEARCH_RESEARCH) {
            SearchResearchScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(NovaRoutes.DOCUMENT_STUDIO) {
            DocumentStudioScreen(
                viewModel = viewModel,
                initialTab = 0,
                onBack = { navController.popBackStack() }
            )
        }

        composable(NovaRoutes.FILE_ANALYZER) {
            DocumentStudioScreen(
                viewModel = viewModel,
                initialTab = 1,
                onBack = { navController.popBackStack() }
            )
        }

        composable(NovaRoutes.USAGE_DASHBOARD) {
            UsageDashboardScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(NovaRoutes.VERIFICATION_LAB) {
            FeatureVerificationScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(NovaRoutes.ADMIN_DASHBOARD) {
            AdminDashboardScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(NovaRoutes.SUPPORT) {
            SupportScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
    }

    val upgradePromptMessage by viewModel.platformController.upgradePromptMessage.collectAsStateWithLifecycle()
    upgradePromptMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { viewModel.platformController.dismissUpgradePrompt() },
            title = { Text("الاشتراك وحد الاستخدام") },
            text = { Text(message) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.platformController.dismissUpgradePrompt()
                        navController.navigate(NovaRoutes.SUPPORT)
                    }
                ) {
                    Text("التواصل مع الدعم")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.platformController.dismissUpgradePrompt() }
                ) {
                    Text("إغلاق")
                }
            }
        )
    }
}
