package com.example

import android.Manifest
import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.SoundscapeType
import com.example.system.AntiBypassGuard
import com.example.system.SpotifyAuthAndApiClient
import com.example.system.StudyLockService
import com.example.system.StudyOverlayLockService
import com.example.system.StudyVaultRuntimeBus
import com.example.ui.MainTab
import com.example.ui.MonolithUiState
import com.example.ui.MonolithViewModel
import com.example.ui.components.AmbientEnvironmentBackdrop
import com.example.ui.components.SessionCompleteDialog
import com.example.ui.screens.CallsAndShieldScreen
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.LockVaultScreen
import com.example.ui.screens.SetupScreen
import com.example.ui.screens.WhitelistManagementScreen
import com.example.ui.theme.MonolithTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MonolithViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
        }

        handleIncomingIntent(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val activeEnvironment = if (uiState.ambientNoiseEnabled) {
                uiState.activeSoundscape
            } else {
                SoundscapeType.OFF
            }

            MonolithTheme(
                environment = activeEnvironment,
                customTheme = uiState.customTheme
            ) {

                val postNotifLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) {
                    viewModel.refreshSystemStatus()
                }

                // Sync window flags, immersive mode, and Screen Pinning with active lock state
                val isLocked = uiState.activeLock.isLocked
                val keepScreenOn = uiState.activeLock.keepScreenOn && isLocked
                val pinEnabled = uiState.activeLock.pinScreenEnabled && isLocked

                LaunchedEffect(isLocked, keepScreenOn, pinEnabled) {
                    applyWindowLockFlags(isLocked = isLocked, keepScreenOn = keepScreenOn)
                    if (isLocked && pinEnabled) {
                        engageScreenPinning()
                    } else if (!isLocked) {
                        releaseScreenPinning()
                    }
                    viewModel.refreshSystemStatus()
                }

                MonolithAppShell(
                    uiState = uiState,
                    viewModel = viewModel,
                    onRequestPinScreen = {
                        engageScreenPinning()
                        viewModel.refreshSystemStatus()
                    },
                    onDialFromVault = { phoneNumber ->
                        viewModel.dialNumberFromVault(
                            phoneNumber = phoneNumber,
                            onBeforeLaunchDialer = {
                                // Temporarily release Screen Pinning & minimize overlay into Call Mode
                                // so the Phone Dialer opens cleanly; watchdog & onResume() re-seal automatically.
                                releaseScreenPinning()
                                StudyOverlayLockService.minimizeForCall(this)
                            },
                            onLaunchFailed = {
                                val lock = viewModel.uiState.value.activeLock
                                if (lock.isLocked && lock.pinScreenEnabled) {
                                    engageScreenPinning()
                                }
                                if (lock.isLocked && lock.overlayLockEnabled) {
                                    StudyOverlayLockService.restoreFullOverlay(this)
                                }
                            }
                        )
                    },
                    onRequestPostNotifications = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            postNotifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onConnectSpotify = {
                        val authIntent = viewModel.startSpotifyAuth()
                        if (authIntent != null) {
                            val launched = runCatching {
                                startActivity(authIntent)
                                true
                            }.getOrDefault(false)
                            if (!launched) {
                                viewModel.showTransientBanner("No browser found to complete Spotify sign-in.")
                            }
                        }
                    },
                    onCopySpotifyRedirectUri = {
                        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(
                            ClipData.newPlainText(
                                "Monolith Spotify Redirect URI",
                                SpotifyAuthAndApiClient.REDIRECT_URI
                            )
                        )
                        viewModel.showTransientBanner("Copied ${SpotifyAuthAndApiClient.REDIRECT_URI}")
                    },
                    onOpenSpotifyDashboard = {
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse(SpotifyAuthAndApiClient.SPOTIFY_DASHBOARD_URL)
                        ).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        val opened = runCatching {
                            startActivity(intent)
                            true
                        }.getOrDefault(false)
                        if (!opened) {
                            viewModel.showTransientBanner("Open ${SpotifyAuthAndApiClient.SPOTIFY_DASHBOARD_URL} in your browser.")
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == StudyOverlayLockService.ACTION_RETURN_TO_VAULT) {
            val activeLock = viewModel.uiState.value.activeLock
            if (AntiBypassGuard.remainingMillisStrict(this, activeLock) > 0L) {
                applyWindowLockFlags(isLocked = true, keepScreenOn = activeLock.keepScreenOn)
                if (activeLock.pinScreenEnabled) {
                    engageScreenPinning()
                }
                if (activeLock.overlayLockEnabled) {
                    if (StudyVaultRuntimeBus.isOverlayActive.value) {
                        StudyOverlayLockService.restoreFullOverlay(this)
                    } else {
                        StudyOverlayLockService.start(this)
                    }
                }
            }
            return
        }

        val data = intent?.data ?: return
        if (data.scheme.equals("monolith", ignoreCase = true) &&
            data.host.equals("spotify-callback", ignoreCase = true)
        ) {
            viewModel.handleSpotifyCallback(data)
        }
    }

    override fun onResume() {
        super.onResume()
        StudyLockService.clearReturnAlert(this)
        val wasInPermittedCall = StudyVaultRuntimeBus.isPermittedCallActive.get()
        StudyVaultRuntimeBus.clearCallModeState()
        viewModel.refreshSystemStatus()

        val activeLock = viewModel.uiState.value.activeLock
        if (AntiBypassGuard.remainingMillisStrict(this, activeLock) > 0L) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInMultiWindowMode) {
                viewModel.onMultiWindowBypassAttempt()
            }
            applyWindowLockFlags(isLocked = true, keepScreenOn = activeLock.keepScreenOn)
            if (activeLock.pinScreenEnabled) {
                engageScreenPinning()
            }
            if (activeLock.overlayLockEnabled) {
                if (StudyVaultRuntimeBus.isOverlayActive.value) {
                    StudyOverlayLockService.restoreFullOverlay(this)
                } else {
                    StudyOverlayLockService.start(this)
                }
            }
            if (wasInPermittedCall) {
                viewModel.showTransientBanner("Call finished — Study Vault re-sealed.")
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Fires immediately when pressing Home, Recents, or tapping a notification to jump to another app
        viewModel.onActivityBackgroundedWhileLocked()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        val activeLock = viewModel.uiState.value.activeLock
        if (hasFocus && AntiBypassGuard.remainingMillisStrict(this, activeLock) > 0L) {
            applyWindowLockFlags(isLocked = true, keepScreenOn = activeLock.keepScreenOn)
        }
    }

    override fun onMultiWindowModeChanged(isInMultiWindowMode: Boolean, newConfig: Configuration) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig)
        if (isInMultiWindowMode) {
            viewModel.onMultiWindowBypassAttempt()
        }
    }

    override fun onStop() {
        super.onStop()
        viewModel.onActivityBackgroundedWhileLocked()
    }

    private fun applyWindowLockFlags(isLocked: Boolean, keepScreenOn: Boolean) {
        if (keepScreenOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (isLocked) {
            // Hide both status bar (notification shade) and navigation bar while locked
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun engageScreenPinning() {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        if (am.lockTaskModeState == ActivityManager.LOCK_TASK_MODE_NONE) {
            runCatching { startLockTask() }
        }
    }

    private fun releaseScreenPinning() {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        if (am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE) {
            runCatching { stopLockTask() }
        }
    }
}

@Composable
private fun MonolithAppShell(
    uiState: MonolithUiState,
    viewModel: MonolithViewModel,
    onRequestPinScreen: () -> Unit,
    onDialFromVault: (String) -> Unit,
    onRequestPostNotifications: () -> Unit,
    onConnectSpotify: () -> Unit,
    onCopySpotifyRedirectUri: () -> Unit,
    onOpenSpotifyDashboard: () -> Unit
) {
    if (uiState.activeLock.isLocked) {
        LockVaultScreen(
            uiState = uiState,
            onBackBlocked = {
                val active = uiState.activeLock
                val exceptionsNote = when {
                    active.allowCallsDuringLock && active.allowMusicDuringLock ->
                        "Calls & music remain open."
                    active.allowCallsDuringLock ->
                        "Phone calls remain open."
                    active.allowMusicDuringLock ->
                        "Music controls remain open."
                    else ->
                        "Total silence until timer reaches 00:00."
                }
                viewModel.showTransientBanner("Locked until session finishes. $exceptionsNote")
            },
            onRequestPinScreen = onRequestPinScreen,
            onLaunchOverlayLock = viewModel::launchOverlayLockNow,
            onToggleDeskDimMode = viewModel::toggleDeskDimMode,
            onToggleTask = viewModel::toggleActiveTask,
            onTogglePlayPause = viewModel::toggleMusicPlayPause,
            onSkipNext = viewModel::skipNextTrack,
            onSkipPrevious = viewModel::skipPreviousTrack,
            onSeekTo = viewModel::seekMusicTo,
            onSeekBy = viewModel::seekMusicBy,
            onToggleShuffle = viewModel::toggleMusicShuffle,
            onCycleRepeat = viewModel::cycleMusicRepeat,
            onUpdateMediaVolume = viewModel::updateMediaVolume,
            onSearchSpotify = viewModel::searchSpotify,
            onPlaySpotifyUri = viewModel::playSpotifyUri,
            onToggleAmbientNoise = viewModel::setAmbientNoiseEnabled,
            onSelectSoundscape = viewModel::selectSoundscape,
            onUpdateSoundscapeGain = viewModel::updateSoundscapeGain,
            onDialNumber = onDialFromVault,
            onRefreshQuote = viewModel::refreshActiveLockQuote,
            onVerifyPartnerPin = viewModel::verifyPartnerPinAndUnlock,
            onEmergencyUnlock = viewModel::emergencyUnlockConfirmed
        )
        return
    }

    // Return to primary Vault tab when pressing Back on secondary tabs (unless Whitelist screen handles back)
    BackHandler(enabled = !uiState.isWhitelistScreenOpen && uiState.selectedTab != MainTab.VAULT) {
        viewModel.selectTab(MainTab.VAULT)
    }

    val activeEnvironment = if (uiState.ambientNoiseEnabled) {
        uiState.activeSoundscape
    } else {
        SoundscapeType.OFF
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        AmbientEnvironmentBackdrop(
            environment = activeEnvironment,
            intensity = 0.65f,
            batterySaverEnabled = uiState.batterySaverEnabled
        )

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 840.dp

            if (useNavRail) {
                Row(modifier = Modifier.fillMaxSize()) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = uiState.selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = { TabIcon(tab = tab, selected = selected) },
                                label = { Text(tabLabel(tab)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                    Scaffold(
                        containerColor = androidx.compose.ui.graphics.Color.Transparent,
                        modifier = Modifier.weight(1f)
                    ) { innerPadding ->
                        UnlockedTabContent(
                            uiState = uiState,
                            viewModel = viewModel,
                            onRequestPostNotifications = onRequestPostNotifications,
                            onConnectSpotify = onConnectSpotify,
                            onCopySpotifyRedirectUri = onCopySpotifyRedirectUri,
                            onOpenSpotifyDashboard = onOpenSpotifyDashboard,
                            modifier = Modifier.padding(innerPadding)
                        )
                    }
                }
            } else {
                Scaffold(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    bottomBar = {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            tonalElevation = 0.dp
                        ) {
                            MainTab.entries.forEach { tab ->
                                val selected = uiState.selectedTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = { TabIcon(tab = tab, selected = selected) },
                                    label = {
                                        Text(
                                            text = tabLabel(tab),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primary,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    UnlockedTabContent(
                        uiState = uiState,
                        viewModel = viewModel,
                        onRequestPostNotifications = onRequestPostNotifications,
                        onConnectSpotify = onConnectSpotify,
                        onCopySpotifyRedirectUri = onCopySpotifyRedirectUri,
                        onOpenSpotifyDashboard = onOpenSpotifyDashboard,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }

    uiState.completedSummary?.let { summary ->
        SessionCompleteDialog(
            summary = summary,
            onClaimMysterySpark = viewModel::claimMysteryFocusSpark,
            onStartBreak = { viewModel.dismissCompletedSummary(startBreakTimer = true) },
            onDone = { viewModel.dismissCompletedSummary(startBreakTimer = false) }
        )
    }
}

@Composable
private fun UnlockedTabContent(
    uiState: MonolithUiState,
    viewModel: MonolithViewModel,
    onRequestPostNotifications: () -> Unit,
    onConnectSpotify: () -> Unit,
    onCopySpotifyRedirectUri: () -> Unit,
    onOpenSpotifyDashboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (uiState.isWhitelistScreenOpen) {
        WhitelistManagementScreen(
            uiState = uiState,
            onNavigateBack = viewModel::closeWhitelistManager,
            onActivateWhitelistPolicy = viewModel::activateWhitelistOnlyBypass,
            onAddContact = viewModel::addTrustedContact,
            onUpdateContact = viewModel::updateTrustedContact,
            onToggleContactBypass = viewModel::toggleTrustedContactBypass,
            onDeleteContact = viewModel::deleteTrustedContact,
            onTestDialNumber = { phone ->
                viewModel.dialNumberFromVault(phoneNumber = phone, onBeforeLaunchDialer = {})
            },
            onShowMessage = viewModel::showTransientBanner,
            modifier = modifier.fillMaxSize()
        )
        return
    }

    Crossfade(
        targetState = uiState.selectedTab,
        label = "main_tab_crossfade",
        modifier = modifier.fillMaxSize()
    ) { tab ->
        when (tab) {
            MainTab.VAULT -> SetupScreen(
                uiState = uiState,
                onSelectPreset = viewModel::selectPreset,
                onUpdateDuration = viewModel::updateDurationMinutes,
                onUpdateDailyTarget = viewModel::setDailyTargetMinutes,
                onOpenInsights = { viewModel.selectTab(MainTab.INSIGHTS) },
                onToggleStudyReminders = viewModel::setStudyRemindersEnabled,
                onUpdateReminderSchedule = viewModel::updateStudyReminderSchedule,
                onRequestPostNotifications = onRequestPostNotifications,
                onSendTestReminder = viewModel::sendTestStudyReminder,
                onUpdateIntention = viewModel::updateDraftIntention,
                onAddTask = viewModel::addDraftTask,
                onRemoveTask = viewModel::removeDraftTask,
                onSelectStrictness = viewModel::selectStrictnessMode,
                onToggleNoEmergencyEnd = viewModel::setNoEmergencyEnd,
                onToggleAllowMusic = viewModel::setAllowMusicDuringLock,
                onToggleAllowCalls = viewModel::setAllowCallsDuringLock,
                onOpenWhitelistManager = viewModel::openWhitelistManager,
                onToggleAmbientNoise = viewModel::setAmbientNoiseEnabled,
                onSelectSoundscape = viewModel::selectSoundscape,
                onUpdateSoundscapeGain = viewModel::updateSoundscapeGain,
                onOpenOverlaySettings = viewModel::openOverlayPermissionSettings,
                onToggleOverlayLock = viewModel::setOverlayLockEnabled,
                onOpenDndSettings = viewModel::openDndSettings,
                onTogglePinScreen = viewModel::setPinScreenEnabled,
                onCancelBreak = viewModel::cancelBreakTimer,
                onConfirmStartLock = { partnerPin ->
                    viewModel.startStudyLock(partnerPin = partnerPin)
                }
            )

            MainTab.SHIELD -> CallsAndShieldScreen(
                uiState = uiState,
                onSetCallPolicy = viewModel::setCallAllowPolicy,
                onToggleOverlayLock = viewModel::setOverlayLockEnabled,
                onTogglePinScreen = viewModel::setPinScreenEnabled,
                onToggleKeepScreenOn = viewModel::setKeepScreenOn,
                onToggleBatterySaver = viewModel::setBatterySaverEnabled,
                onUpdateCustomTheme = viewModel::updateCustomTheme,
                onSaveSpotifyClientId = viewModel::saveSpotifyClientId,
                onClearSpotifyClientId = viewModel::clearSpotifyClientId,
                onCopySpotifyRedirectUri = onCopySpotifyRedirectUri,
                onOpenSpotifyDashboard = onOpenSpotifyDashboard,
                onConnectSpotify = onConnectSpotify,
                onDisconnectSpotify = viewModel::disconnectSpotify,
                onRefreshSpotifyPlaylists = viewModel::refreshSpotifyLibraryAndPlayback,
                onSetSpotifyGuardMode = viewModel::setSpotifyGuardMode,
                onTogglePinSpotifyPlaylist = viewModel::togglePinSpotifyPlaylist,
                onPlaySpotifyPreview = viewModel::playSpotifyUri,
                onOpenWhitelistManager = viewModel::openWhitelistManager,
                onAddContact = { name, phone, rel ->
                    viewModel.addTrustedContact(name, phone, rel, bypassEnabled = true)
                },
                onDeleteContact = viewModel::deleteTrustedContact,
                onOpenOverlaySettings = viewModel::openOverlayPermissionSettings,
                onOpenDndSettings = viewModel::openDndSettings,
                onRequestPostNotifications = onRequestPostNotifications
            )

            MainTab.INSIGHTS -> InsightsScreen(
                uiState = uiState,
                onPreviousWeek = { viewModel.shiftWeeklySummaryWeek(-1) },
                onNextWeek = { viewModel.shiftWeeklySummaryWeek(1) },
                onResetCurrentWeek = viewModel::jumpToCurrentWeek
            )
        }
    }
}

@Composable
private fun TabIcon(tab: MainTab, selected: Boolean) {
    val icon = when (tab) {
        MainTab.VAULT -> if (selected) Icons.Filled.Lock else Icons.Outlined.Lock
        MainTab.SHIELD -> if (selected) Icons.Filled.Shield else Icons.Outlined.Shield
        MainTab.INSIGHTS -> if (selected) Icons.Filled.BarChart else Icons.Outlined.BarChart
    }
    Icon(imageVector = icon, contentDescription = tabLabel(tab))
}

@Composable
private fun tabLabel(tab: MainTab): String = when (tab) {
    MainTab.VAULT -> stringResource(R.string.nav_vault)
    MainTab.SHIELD -> stringResource(R.string.nav_shield)
    MainTab.INSIGHTS -> stringResource(R.string.nav_insights)
}
