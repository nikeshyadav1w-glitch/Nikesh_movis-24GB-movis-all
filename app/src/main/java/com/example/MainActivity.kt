package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.PreferencesManager
import com.example.data.model.Movie
import com.example.data.model.UiState
import com.example.data.remote.AuthManager
import com.example.data.remote.CloudStorageUploader
import com.example.data.remote.VaultRepository
import com.example.localization.AppLanguage
import com.example.localization.LocalStrings
import com.example.localization.stringsFor
import com.example.ui.components.CopyrightReportDialog
import com.example.ui.components.EditMovieDialog
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.SharePermissionsSheet
import com.example.ui.components.VaultLogoBadge
import com.example.ui.screens.AccountAndComplianceScreen
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.SharedScreen
import com.example.ui.screens.UploadScreen
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.DeepRoyalBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.Vault24GBTheme
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.VaultViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class VaultTab {
    LIBRARY, UPLOAD, SHARED, ADMIN, ACCOUNT
}

class MainActivity : ComponentActivity() {

    private val incomingShareLink = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        incomingShareLink.value = extractShareTarget(intent)

        setContent {
            Vault24GBTheme {
                AppRoot(
                    deepLinkTarget = incomingShareLink.value,
                    onConsumeDeepLink = { incomingShareLink.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingShareLink.value = extractShareTarget(intent)
    }

    private fun extractShareTarget(intent: Intent?): String? {
        val data = intent?.data ?: return null
        return data.toString().takeIf { it.contains("watch") }
    }
}

@Composable
fun AppRoot(
    deepLinkTarget: String?,
    onConsumeDeepLink: () -> Unit
) {
    val context = LocalContext.current
    val preferences = remember(context) { PreferencesManager(context.applicationContext) }
    val persistedLanguage by preferences.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.ENGLISH)
    val scope = rememberCoroutineScope()

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var showSplash by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(950L)
        showSplash = false
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    CompositionLocalProvider(LocalStrings provides stringsFor(persistedLanguage)) {
        Box(modifier = Modifier.fillMaxSize()) {
            val user = currentUser
            if (user == null) {
                AuthScreen(
                    currentLanguage = persistedLanguage,
                    onLanguageChange = { lang ->
                        scope.launch { preferences.setLanguage(lang) }
                    },
                    onAuthSuccess = {
                        currentUser = Firebase.auth.currentUser
                    }
                )
            } else {
                key(user.uid) {
                    AuthenticatedVaultShell(
                        currentUserId = user.uid,
                        deepLinkTarget = deepLinkTarget,
                        onConsumeDeepLink = onConsumeDeepLink
                    )
                }
            }

            AnimatedVisibility(
                visible = showSplash,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                BrandedSplashOverlay()
            }
        }
    }
}

@Composable
private fun BrandedSplashOverlay() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(DeepRoyalBlue.copy(alpha = 0.55f), ObsidianBlack)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_app_icon),
                contentDescription = "24GB Splash Logo",
                modifier = Modifier
                    .size(116.dp)
                    .clip(RoundedCornerShape(28.dp))
            )
            Text(
                text = "24GB",
                style = MaterialTheme.typography.displayLarge,
                color = TextPrimary
            )
            Text(
                text = LocalStrings.current.tagline,
                style = MaterialTheme.typography.bodyLarge,
                color = ElectricCyan
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedVaultShell(
    currentUserId: String,
    deepLinkTarget: String?,
    onConsumeDeepLink: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vaultViewModel: VaultViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                VaultViewModel(
                    repository = VaultRepository(db),
                    uploader = CloudStorageUploader(app),
                    preferences = PreferencesManager(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val adminViewModel: AdminViewModel = viewModel(
        key = "admin_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AdminViewModel(
                    repository = VaultRepository(db),
                    uploader = CloudStorageUploader(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val strings = LocalStrings.current
    val snackbarHostState = remember { SnackbarHostState() }

    val preferredLanguage by vaultViewModel.preferredLanguage.collectAsStateWithLifecycle()
    val preferredQuality by vaultViewModel.preferredQuality.collectAsStateWithLifecycle()
    val profileState by vaultViewModel.userProfileState.collectAsStateWithLifecycle()
    val myMoviesState by vaultViewModel.myMoviesState.collectAsStateWithLifecycle()
    val publicSharedState by vaultViewModel.publicSharedMoviesState.collectAsStateWithLifecycle()
    val privateSharedState by vaultViewModel.privateSharedMoviesState.collectAsStateWithLifecycle()
    val uploadSessionsState by vaultViewModel.uploadSessionsState.collectAsStateWithLifecycle()
    val categoriesState by vaultViewModel.categoriesState.collectAsStateWithLifecycle()
    val systemConfigState by vaultViewModel.systemConfigState.collectAsStateWithLifecycle()
    val liveTransferStats by vaultViewModel.liveTransferStats.collectAsStateWithLifecycle()
    val snackbarMessage by vaultViewModel.snackbarMessage.collectAsStateWithLifecycle()

    val allUsersState by adminViewModel.allUsersState.collectAsStateWithLifecycle()
    val allMoviesState by adminViewModel.allMoviesState.collectAsStateWithLifecycle()
    val reportsState by adminViewModel.reportsState.collectAsStateWithLifecycle()
    val adminNotice by adminViewModel.adminNotice.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(VaultTab.LIBRARY) }
    var activePlayerMovie by remember { mutableStateOf<Movie?>(null) }
    var shareTargetMovie by remember { mutableStateOf<Movie?>(null) }
    var editTargetMovie by remember { mutableStateOf<Movie?>(null) }
    var deleteTargetMovie by remember { mutableStateOf<Movie?>(null) }
    var reportTargetMovie by remember { mutableStateOf<Movie?>(null) }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vaultViewModel.clearSnackbar()
        }
    }

    LaunchedEffect(adminNotice) {
        adminNotice?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            adminViewModel.clearNotice()
        }
    }

    LaunchedEffect(deepLinkTarget) {
        val link = deepLinkTarget ?: return@LaunchedEffect
        vaultViewModel.resolveMovieByIdOrLink(link)
            .onSuccess { movie ->
                if (movie != null) {
                    activePlayerMovie = movie
                } else {
                    vaultViewModel.showMessage("Shared video unavailable or link disabled.")
                }
            }
            .onFailure {
                vaultViewModel.showMessage("Unable to open shared link: access restricted or disabled.")
            }
        onConsumeDeepLink()
    }

    val playerMovie = activePlayerMovie
    if (playerMovie != null) {
        PlayerScreen(
            movie = playerMovie,
            preferredQuality = preferredQuality,
            onQualitySelected = vaultViewModel::setPreferredQuality,
            onSavePlaybackPosition = vaultViewModel::savePlaybackPosition,
            onRecordView = vaultViewModel::recordMovieView,
            onRecordDownload = vaultViewModel::recordMovieDownload,
            onShareMovie = { shareTargetMovie = it },
            onReportMovie = { reportTargetMovie = it },
            onBack = { activePlayerMovie = null }
        )
    } else {
        if (currentTab != VaultTab.LIBRARY) {
            BackHandler { currentTab = VaultTab.LIBRARY }
        }

        val navItems = listOf(
            NavItem(VaultTab.LIBRARY, strings.navLibrary, Icons.Filled.VideoLibrary, Icons.Outlined.VideoLibrary),
            NavItem(VaultTab.UPLOAD, strings.navUpload, Icons.Filled.CloudUpload, Icons.Outlined.CloudUpload),
            NavItem(VaultTab.SHARED, strings.navShared, Icons.Filled.Share, Icons.Outlined.Share),
            NavItem(VaultTab.ADMIN, strings.navAdmin, Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings),
            NavItem(VaultTab.ACCOUNT, strings.navAccount, Icons.Filled.AccountCircle, Icons.Outlined.AccountCircle)
        )

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 680.dp

            Scaffold(
                containerColor = ObsidianBlack,
                contentWindowInsets = WindowInsets.navigationBars,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = { VaultLogoBadge(compact = true) },
                        actions = {
                            LanguageTogglePill(
                                currentLanguage = preferredLanguage,
                                onToggle = vaultViewModel::setLanguage,
                                modifier = Modifier.padding(end = 12.dp)
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MidnightNavy,
                            titleContentColor = TextPrimary
                        )
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MidnightNavy,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            navItems.forEach { item ->
                                val selected = currentTab == item.tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = item.tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label
                                        )
                                    },
                                    label = { Text(item.label, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = ElectricCyan,
                                        selectedTextColor = ElectricCyan,
                                        indicatorColor = CobaltBlue.copy(alpha = 0.25f),
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary
                                    ),
                                    modifier = Modifier.testTag("nav_${item.tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MidnightNavy,
                            modifier = Modifier.statusBarsPadding()
                        ) {
                            navItems.forEach { item ->
                                val selected = currentTab == item.tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = item.tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label
                                        )
                                    },
                                    label = { Text(item.label, maxLines = 1) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = ElectricCyan,
                                        selectedTextColor = ElectricCyan,
                                        indicatorColor = CobaltBlue.copy(alpha = 0.25f),
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary
                                    )
                                )
                            }
                        }
                    }

                    when (currentTab) {
                        VaultTab.LIBRARY -> LibraryScreen(
                            profileState = profileState,
                            moviesState = myMoviesState,
                            categoriesState = categoriesState,
                            currentUserId = currentUserId,
                            onNavigateToUpload = { currentTab = VaultTab.UPLOAD },
                            onPlayMovie = { activePlayerMovie = it },
                            onShareMovie = { shareTargetMovie = it },
                            onEditMovie = { editTargetMovie = it },
                            onDeleteMovie = { deleteTargetMovie = it },
                            onReportMovie = { reportTargetMovie = it }
                        )

                        VaultTab.UPLOAD -> UploadScreen(
                            profileState = profileState,
                            categoriesState = categoriesState,
                            uploadSessionsState = uploadSessionsState,
                            liveStats = liveTransferStats,
                            inspectVideoFile = vaultViewModel::inspectVideoFile,
                            onStartUpload = vaultViewModel::startCloudUpload,
                            onPauseUpload = vaultViewModel::pauseUpload,
                            onResumeOrRetryUpload = vaultViewModel::resumeOrRetryUpload,
                            onCancelUpload = vaultViewModel::cancelUpload
                        )

                        VaultTab.SHARED -> SharedScreen(
                            myMoviesState = myMoviesState,
                            publicSharedState = publicSharedState,
                            privateSharedState = privateSharedState,
                            currentUserId = currentUserId,
                            onResolveShareLink = vaultViewModel::resolveMovieByIdOrLink,
                            onPlayMovie = { activePlayerMovie = it },
                            onShareMovie = { shareTargetMovie = it },
                            onEditMovie = { editTargetMovie = it },
                            onDeleteMovie = { deleteTargetMovie = it },
                            onReportMovie = { reportTargetMovie = it }
                        )

                        VaultTab.ADMIN -> AdminDashboardScreen(
                            isAdmin = vaultViewModel.hasAdminPrivileges(),
                            allUsersState = allUsersState,
                            allMoviesState = allMoviesState,
                            categoriesState = categoriesState,
                            reportsState = reportsState,
                            systemConfigState = systemConfigState,
                            onNavigateToUpload = { currentTab = VaultTab.UPLOAD },
                            onPlayMovie = { activePlayerMovie = it },
                            onIncreaseUserQuota24Gb = adminViewModel::increaseUserQuotaBy24Gb,
                            onToggleSuspendUser = adminViewModel::toggleSuspendUser,
                            onToggleAdminRole = adminViewModel::toggleAdminRole,
                            onAdminDeleteMovie = adminViewModel::adminDeleteMovie,
                            onAdminSetMovieSharing = adminViewModel::adminSetMovieSharing,
                            onCreateCategory = adminViewModel::createCategory,
                            onDeleteCategory = adminViewModel::deleteCategory,
                            onResolveReport = adminViewModel::resolveCopyrightReport,
                            onSaveCloudConfig = adminViewModel::updateCloudConfig
                        )

                        VaultTab.ACCOUNT -> AccountAndComplianceScreen(
                            profileState = profileState,
                            currentLanguage = preferredLanguage,
                            onLanguageChange = vaultViewModel::setLanguage,
                            onSignOut = {
                                AuthManager.signOut(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    shareTargetMovie?.let { movie ->
        SharePermissionsSheet(
            movie = movie,
            onDismiss = { shareTargetMovie = null },
            onSave = { visibility, emails, regenerate ->
                vaultViewModel.updateSharingSettings(movie.id, visibility, emails, regenerate)
            }
        )
    }

    editTargetMovie?.let { movie ->
        val cats = (categoriesState as? UiState.Success)?.data.orEmpty()
        EditMovieDialog(
            movie = movie,
            categories = cats,
            onDismiss = { editTargetMovie = null },
            onSave = { title, desc, cat ->
                vaultViewModel.updateMovieMetadata(movie.id, title, desc, cat)
            }
        )
    }

    deleteTargetMovie?.let { movie ->
        AlertDialog(
            onDismissRequest = { deleteTargetMovie = null },
            containerColor = MidnightNavy,
            title = { Text(strings.confirmDeleteTitle, color = TextPrimary) },
            text = { Text(strings.confirmDeleteBody, color = TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        vaultViewModel.deleteMovie(movie)
                        deleteTargetMovie = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert)
                ) {
                    Text(strings.confirmBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTargetMovie = null }) {
                    Text(strings.cancelBtn, color = TextSecondary)
                }
            }
        )
    }

    reportTargetMovie?.let { movie ->
        CopyrightReportDialog(
            movie = movie,
            onDismiss = { reportTargetMovie = null },
            onSubmit = { reason, holder, details ->
                vaultViewModel.submitCopyrightReport(movie, reason, holder, details)
            }
        )
    }
}

private data class NavItem(
    val tab: VaultTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)
