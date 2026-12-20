package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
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
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOut
import com.example.data.PreferencesManager
import com.example.data.SquadRepository
import com.example.data.UiState
import com.example.ui.SquadViewModel
import com.example.ui.components.OnboardingProfileScreen
import com.example.ui.components.ProfileSetupContent
import com.example.ui.components.SnowOverlay
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.GamesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ReelsScreen
import com.example.ui.theme.SquadTripTheme
import com.example.util.NotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class SquadTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME(R.string.nav_home, Icons.Rounded.Landscape, Icons.Outlined.Landscape, "nav_tab_home"),
    CHAT(R.string.nav_chat, Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_tab_chat"),
    REELS(R.string.nav_reels, Icons.Rounded.VideoLibrary, Icons.Outlined.VideoLibrary, "nav_tab_reels"),
    GAMES(R.string.nav_games, Icons.Rounded.SportsEsports, Icons.Outlined.SportsEsports, "nav_tab_games"),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationHelper.ensureChannel(this)
        setContent {
            SquadTripTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    SquadTripAppRoot()
                }
            }
        }
    }
}

@Composable
private fun SquadTripAppRoot() {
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
            AuthenticatedSquadApp(
                currentUserId = user.uid,
                suggestedDisplayName = user.displayName.orEmpty(),
                onSignedOut = { currentUser = Firebase.auth.currentUser },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedSquadApp(
    currentUserId: String,
    suggestedDisplayName: String,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: SquadViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                SquadViewModel(
                    repository = SquadRepository(db),
                    prefs = PreferencesManager(app),
                    currentUserId = currentUserId,
                    suggestedDisplayName = suggestedDisplayName,
                )
            }
        },
    )

    val currentMemberState by viewModel.currentMemberState.collectAsStateWithLifecycle()
    val membersState by viewModel.membersState.collectAsStateWithLifecycle()
    val tripState by viewModel.tripState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val reelsState by viewModel.reelsState.collectAsStateWithLifecycle()
    val snowEnabled by viewModel.snowEnabled.collectAsStateWithLifecycle()
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
    val tapBestScore by viewModel.tapBestScore.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by rememberSaveable { mutableStateOf(SquadTab.HOME) }
    var showEditProfileSheet by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.setNotificationsEnabled(true)
            NotificationHelper.sendNotification(
                context = context,
                id = 1001,
                title = context.getString(R.string.notif_enabled_title),
                body = context.getString(R.string.notif_enabled_body),
            )
            viewModel.showMessage(context.getString(R.string.notif_enabled_body))
        } else {
            viewModel.setNotificationsEnabled(false)
            viewModel.showMessage(context.getString(R.string.home_alerts_denied))
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(viewModel, notificationsEnabled) {
        viewModel.milestoneEvents.collect { event ->
            val title = if (event.daysLeft == 0) {
                context.getString(R.string.notif_today_title)
            } else {
                context.getString(R.string.notif_countdown_title, event.daysLeft)
            }
            val body = if (event.daysLeft == 0) {
                context.getString(R.string.notif_today_body)
            } else {
                context.getString(R.string.notif_countdown_body)
            }
            if (notificationsEnabled && NotificationHelper.hasNotificationPermission(context)) {
                NotificationHelper.sendNotification(
                    context = context,
                    id = 2000 + event.daysLeft,
                    title = title,
                    body = body,
                )
            } else {
                snackbarHostState.showSnackbar("$title $body")
            }
        }
    }

    val performSignOut: () -> Unit = {
        signOut(
            credentialManager = credentialManager,
            scope = scope,
            onSignOutComplete = onSignedOut,
        )
    }

    val requestNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !NotificationHelper.hasNotificationPermission(context)) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.setNotificationsEnabled(true)
            NotificationHelper.sendNotification(
                context = context,
                id = 1001,
                title = context.getString(R.string.notif_enabled_title),
                body = context.getString(R.string.notif_enabled_body),
            )
            viewModel.showMessage(context.getString(R.string.notif_enabled_body))
        }
    }

    when (val profile = currentMemberState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            OnboardingProfileScreen(
                suggestedName = suggestedDisplayName,
                isSaving = isSaving,
                onSave = { name, avatar -> viewModel.saveProfile(name, avatar, isNew = true) },
                onSignOut = performSignOut,
            )
        }
        is UiState.Success -> {
            val member = profile.data
            if (member == null) {
                OnboardingProfileScreen(
                    suggestedName = suggestedDisplayName,
                    isSaving = isSaving,
                    onSave = { name, avatar -> viewModel.saveProfile(name, avatar, isNew = true) },
                    onSignOut = performSignOut,
                )
            } else {
                if (currentTab != SquadTab.HOME) {
                    BackHandler { currentTab = SquadTab.HOME }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useNavRail = maxWidth >= 600.dp

                    Scaffold(
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                        bottomBar = {
                            if (!useNavRail) {
                                NavigationBar {
                                    SquadTab.entries.forEach { tab ->
                                        val selected = currentTab == tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = stringResource(tab.labelRes),
                                                )
                                            },
                                            label = { Text(stringResource(tab.labelRes)) },
                                            modifier = Modifier.testTag(tab.testTag),
                                        )
                                    }
                                }
                            }
                        },
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                        ) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                if (useNavRail) {
                                    NavigationRail {
                                        SquadTab.entries.forEach { tab ->
                                            val selected = currentTab == tab
                                            NavigationRailItem(
                                                selected = selected,
                                                onClick = { currentTab = tab },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = stringResource(tab.labelRes),
                                                    )
                                                },
                                                label = { Text(stringResource(tab.labelRes)) },
                                                modifier = Modifier.testTag(tab.testTag),
                                            )
                                        }
                                    }
                                }

                                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                    when (currentTab) {
                                        SquadTab.HOME -> HomeScreen(
                                            currentMember = member,
                                            membersState = membersState,
                                            tripState = tripState,
                                            snowEnabled = snowEnabled,
                                            notificationsEnabled = notificationsEnabled,
                                            onSetTripDate = { viewModel.saveTripDate(it) },
                                            onToggleSnow = { viewModel.setSnowEnabled(it) },
                                            onRequestNotifications = requestNotifications,
                                            onEditProfile = { showEditProfileSheet = true },
                                            onSignOut = performSignOut,
                                            onMilestoneReached = { date, days -> viewModel.checkMilestone(date, days) },
                                        )
                                        SquadTab.CHAT -> ChatScreen(
                                            currentMember = member,
                                            messagesState = messagesState,
                                            onSendMessage = { text -> viewModel.sendMessage(member, text) },
                                            onReact = { msg, emoji -> viewModel.reactToMessage(msg, emoji) },
                                            onDeleteMessage = { id -> viewModel.deleteMessage(id) },
                                        )
                                        SquadTab.REELS -> ReelsScreen(
                                            currentMember = member,
                                            reelsState = reelsState,
                                            isSaving = isSaving,
                                            onAddReel = { title, link, onDone ->
                                                viewModel.addReel(member, title, link, onDone)
                                            },
                                            onDeleteReel = { id -> viewModel.deleteReel(id) },
                                            onNotify = { viewModel.showMessage(it) },
                                        )
                                        SquadTab.GAMES -> GamesScreen(
                                            tapBestScore = tapBestScore,
                                            onRecordTapScore = { viewModel.recordTapScore(it) },
                                        )
                                    }
                                }
                            }

                            // Subtle drifting snowfall across the app when enabled
                            SnowOverlay(
                                enabled = snowEnabled,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                flakeCount = 30,
                            )
                        }
                    }
                }

                if (showEditProfileSheet) {
                    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                    ModalBottomSheet(
                        onDismissRequest = { showEditProfileSheet = false },
                        sheetState = sheetState,
                    ) {
                        ProfileSetupContent(
                            initialName = member.name,
                            initialAvatar = member.avatar,
                            isEditing = true,
                            isSaving = isSaving,
                            onSave = { name, avatar ->
                                viewModel.saveProfile(name, avatar, isNew = false) {
                                    showEditProfileSheet = false
                                }
                            },
                            onCancel = { showEditProfileSheet = false },
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                        )
                    }
                }
            }
        }
    }
}
