package com.example

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOut
import com.example.data.RoomTab
import com.example.data.SecretRoom
import com.example.data.SecretRoomRepository
import com.example.data.UiState
import com.example.ui.SecretRoomViewModel
import com.example.ui.components.FloatingHeartsOverlay
import com.example.ui.components.NightSkyBackdrop
import com.example.ui.components.ThinkingToastBanner
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DoodleScreen
import com.example.ui.screens.MomentsScreen
import com.example.ui.screens.PasscodeLockScreen
import com.example.ui.screens.RoomSettingsSheet
import com.example.ui.theme.RosePrimary
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.SecretRoomTheme
import com.example.ui.theme.StarDustMuted
import com.example.ui.theme.TwilightGlass
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SecretRoomTheme {
                AppRoot()
            }
        }
    }
}

@Composable
private fun AppRoot() {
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
            SecretRoomAuthenticatedHost(
                currentUserId = user.uid,
                googleDisplayName = user.displayName.orEmpty(),
            )
        }
    }
}

@Composable
private fun SecretRoomAuthenticatedHost(
    currentUserId: String,
    googleDisplayName: String,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: SecretRoomViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                SecretRoomViewModel(
                    repository = SecretRoomRepository(db),
                    currentUserId = currentUserId,
                    googleDisplayName = googleDisplayName,
                )
            }
        },
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val roomState by viewModel.roomState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val lettersState by viewModel.lettersState.collectAsStateWithLifecycle()
    val isUnlocked by viewModel.isUnlocked.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val actionError by viewModel.actionError.collectAsStateWithLifecycle()

    var heartBurstTrigger by remember { mutableIntStateOf(0) }
    var thinkingBanner by remember { mutableStateOf<String?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            if (event.heartBurst) {
                heartBurstTrigger++
                triggerGentleHeartbeatVibration(context)
            }
            if (!event.thinkingBanner.isNullOrBlank()) {
                thinkingBanner = event.thinkingBanner
            }
            if (!event.toastMessage.isNullOrBlank()) {
                snackbarHostState.showSnackbar(event.toastMessage)
            }
        }
    }

    LaunchedEffect(thinkingBanner) {
        if (thinkingBanner != null) {
            delay(3200L)
            thinkingBanner = null
        }
    }

    LaunchedEffect(actionError) {
        if (!actionError.isNullOrBlank() && isUnlocked) {
            snackbarHostState.showSnackbar(actionError.orEmpty())
            viewModel.clearError()
        }
    }

    val performSignOut: () -> Unit = {
        signOut(credentialManager, scope)
    }

    val activeRoom: SecretRoom? = (roomState as? UiState.Success)?.data
    val hasExistingRoom = !(profileState as? UiState.Success)?.data?.activeRoomId.isNullOrBlank()

    Box(modifier = Modifier.fillMaxSize()) {
        if (profileState is UiState.Loading && !isUnlocked) {
            NightSkyBackdrop {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = RosePrimary)
                }
            }
        } else if (!isUnlocked || activeRoom == null) {
            val defaultName = googleDisplayName.trim().substringBefore(" ").ifEmpty { "Dreamer" }
            PasscodeLockScreen(
                hasExistingRoom = hasExistingRoom,
                defaultName = defaultName,
                isBusy = isBusy,
                errorMessage = actionError,
                onClearError = viewModel::clearError,
                onUnlock = { code, cb -> viewModel.unlockWithPasscode(code, cb) },
                onCreateRoom = { code, myName, roomName, cb ->
                    viewModel.createNewRoom(code, myName, roomName, cb)
                },
                onJoinRoom = { invite, code, myName, cb ->
                    viewModel.joinExistingRoom(invite, code, myName, cb)
                },
                onSignOut = performSignOut,
            )
        } else {
            val density = LocalDensity.current
            val isImeVisible = WindowInsets.ime.getBottom(density) >
                WindowInsets.navigationBars.getBottom(density)
            NightSkyBackdrop(scrimAlpha = 0.68f) {
                Scaffold(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding(),
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing
                        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        if (!isImeVisible) {
                            SecretRoomBottomBar(
                                activeTab = activeTab,
                                onSelectTab = viewModel::selectTab,
                            )
                        }
                    },
                ) { innerPadding ->
                    Crossfade(
                        targetState = activeTab,
                        animationSpec = tween(220),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding),
                        label = "tab_crossfade",
                    ) { tab ->
                        when (tab) {
                            RoomTab.CHAT -> ChatScreen(
                                room = activeRoom,
                                currentUserId = currentUserId,
                                myName = viewModel.myDisplayName(activeRoom),
                                partnerName = viewModel.partnerDisplayName(activeRoom),
                                myMood = viewModel.myMood(activeRoom),
                                partnerMood = viewModel.partnerMood(activeRoom),
                                messages = (messagesState as? UiState.Success)?.data.orEmpty(),
                                isImeVisible = isImeVisible,
                                onSendMessage = { text, type ->
                                    viewModel.sendChatMessage(activeRoom, text, type)
                                },
                                onMoodChange = { mood -> viewModel.updateMood(activeRoom, mood) },
                                onThinkingOfYou = { viewModel.sendThinkingOfYou(activeRoom) },
                                onTypingChanged = { text -> viewModel.onTypingChanged(activeRoom, text) },
                                onLockRoom = viewModel::lockRoom,
                                onOpenSettings = { showSettings = true },
                            )
                            RoomTab.DOODLE -> DoodleScreen(
                                isBusy = isBusy,
                                onSendDoodle = { base64, caption, onDone ->
                                    viewModel.sendDoodleToChat(activeRoom, base64, caption, onDone)
                                },
                            )
                            RoomTab.MOMENTS -> MomentsScreen(
                                room = activeRoom,
                                letters = (lettersState as? UiState.Success)?.data.orEmpty(),
                                onUpdateSong = { title, artist, url ->
                                    viewModel.updateSong(activeRoom, title, artist, url)
                                },
                                onUpdateLetterNote = { letterId, note ->
                                    viewModel.updateLetterNote(activeRoom, letterId, note)
                                },
                            )
                        }
                    }
                }
            }

            if (showSettings) {
                RoomSettingsSheet(
                    room = activeRoom,
                    myName = viewModel.myDisplayName(activeRoom),
                    onDismiss = { showSettings = false },
                    onSave = { roomName, myName, newPasscode ->
                        viewModel.updateRoomSettings(activeRoom, roomName, myName, newPasscode)
                    },
                    onCopiedCode = {
                        scope.launch {
                            snackbarHostState.showSnackbar("Invite code copied!")
                        }
                    },
                    onLockRoom = viewModel::lockRoom,
                    onSignOut = performSignOut,
                )
            }
        }

        // Global full-screen floating hearts & sparkles overlay
        FloatingHeartsOverlay(
            burstTrigger = heartBurstTrigger,
            modifier = Modifier.fillMaxSize(),
        )

        // Live Thinking of You banner toast at top
        ThinkingToastBanner(
            message = thinkingBanner,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 14.dp, start = 20.dp, end = 20.dp),
        )
    }
}

@Composable
private fun SecretRoomBottomBar(
    activeTab: RoomTab,
    onSelectTab: (RoomTab) -> Unit,
) {
    NavigationBar(
        containerColor = TwilightGlass,
        tonalElevation = 0.dp,
    ) {
        RoomTab.entries.forEach { tab ->
            val selected = tab == activeTab
            val icon = when (tab) {
                RoomTab.CHAT -> if (selected) Icons.Filled.ChatBubble else Icons.Outlined.ChatBubbleOutline
                RoomTab.DOODLE -> if (selected) Icons.Filled.Brush else Icons.Outlined.Brush
                RoomTab.MOMENTS -> if (selected) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome
            }
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = { Icon(imageVector = icon, contentDescription = tab.label) },
                label = { Text(text = tab.label, style = MaterialTheme.typography.labelSmall) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = RoseSoft,
                    selectedTextColor = RoseSoft,
                    indicatorColor = RosePrimary.copy(alpha = 0.24f),
                    unselectedIconColor = StarDustMuted,
                    unselectedTextColor = StarDustMuted,
                ),
                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
            )
        }
    }
}

@Suppress("DEPRECATION")
private fun triggerGentleHeartbeatVibration(context: Context) {
    runCatching {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        val pattern = longArrayOf(0, 60, 70, 90)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } else {
            vibrator?.vibrate(pattern, -1)
        }
    }
}
