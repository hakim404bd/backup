package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.telegram.TelegramAuthState
import com.example.ui.MainViewModel
import com.example.ui.screens.ActivityAndTransfersScreen
import com.example.ui.screens.FilesManagerScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.MediaPlayerScreen
import com.example.ui.screens.PrivateVaultScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TelegramAuthAndChannelScreen
import com.example.ui.screens.UploadAndBackupScreen
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.BackupsMastersTheme
import com.example.ui.theme.StatusSuccess
import com.example.vault.BiometricAuthHelper
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data object FilesRoute
@Serializable data object UploadRoute
@Serializable data object ActivityRoute
@Serializable data object SettingsRoute
@Serializable data object VaultRoute
@Serializable data object TelegramRoute
@Serializable data object MediaPlayerRoute

private data class TopLevelDestination(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val topLevelDestinations = listOf(
    TopLevelDestination(HomeRoute, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    TopLevelDestination(FilesRoute, "Files", Icons.Filled.Folder, Icons.Outlined.Folder, "nav_files"),
    TopLevelDestination(UploadRoute, "Upload", Icons.Filled.CloudUpload, Icons.Outlined.CloudUpload, "nav_upload"),
    TopLevelDestination(ActivityRoute, "Activity", Icons.Filled.SwapVert, Icons.Outlined.SwapVert, "nav_activity"),
    TopLevelDestination(SettingsRoute, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
)

class MainActivity : FragmentActivity() {

    private lateinit var viewModel: MainViewModel

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                viewModel.lockForBackground()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as BackupsMastersApplication
        viewModel = ViewModelProvider(this, MainViewModel.Factory(app.container))[MainViewModel::class.java]

        // Lock Vault automatically when app enters background
        lifecycle.addObserver(LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.lockForBackground()
            }
        })

        // Lock Vault immediately on screen-off
        registerReceiver(screenOffReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val appUnlocked by viewModel.appUnlocked.collectAsStateWithLifecycle()
            val accent = remember(settings.accentPresetKey) { AccentPreset.fromKey(settings.accentPresetKey) }

            // Auto-lock timeout ticker for Private Vault
            LaunchedEffect(Unit) {
                while (true) {
                    delay(10_000L)
                    viewModel.vaultManager.checkAutoLockTimeout()
                }
            }

            BackupsMastersTheme(
                darkTheme = settings.darkTheme,
                accentPreset = accent
            ) {
                if (settings.appLockEnabled && !appUnlocked) {
                    AppLockOverlay(
                        onRequestBiometric = {
                            if (BiometricAuthHelper.isBiometricAvailable(this)) {
                                BiometricAuthHelper.authenticate(
                                    activity = this,
                                    title = "Unlock Backups Masters",
                                    subtitle = "Verify your identity to access Backups Masters",
                                    negativeButtonText = "Cancel",
                                    onSuccess = { viewModel.markAppUnlocked() },
                                    onError = { viewModel.postMessage(it) }
                                )
                            } else {
                                viewModel.markAppUnlocked()
                            }
                        }
                    )
                } else {
                    BackupsMastersAppShell(viewModel = viewModel)
                }
            }
        }
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        if (::viewModel.isInitialized) {
            viewModel.vaultManager.recordUserInteraction()
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(screenOffReceiver) }
        super.onDestroy()
    }
}

@Composable
private fun AppLockOverlay(onRequestBiometric: () -> Unit) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Lock, contentDescription = "App Locked", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text("BACKUPS MASTERS", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                "App Lock is enabled. Authenticate to continue.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = onRequestBiometric,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("app_lock_unlock_button")
            ) {
                Icon(Icons.Default.Fingerprint, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Unlock with Fingerprint")
            }
        }
    }
}

@Composable
private fun BackupsMastersAppShell(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val authState by viewModel.telegramAuthState.collectAsStateWithLifecycle()

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeMessage()
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val showMainNav = currentDestination?.let { dest ->
        dest.hasRoute(HomeRoute::class) ||
            dest.hasRoute(FilesRoute::class) ||
            dest.hasRoute(UploadRoute::class) ||
            dest.hasRoute(ActivityRoute::class) ||
            dest.hasRoute(SettingsRoute::class)
    } ?: true

    val navigateTopLevel: (Any) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showMainNav && !useRail) {
                    FloatingPillBottomBar(
                        currentRouteMatches = { route ->
                            currentDestination?.hasRoute(route::class) == true
                        },
                        isTelegramReady = authState is TelegramAuthState.Ready,
                        onSelect = navigateTopLevel
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showMainNav && useRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Spacer(Modifier.height(12.dp))
                        topLevelDestinations.forEach { dest ->
                            val selected = currentDestination?.hasRoute(dest.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = HomeRoute,
                    modifier = Modifier.weight(1f)
                ) {
                    composable<HomeRoute> {
                        HomeDashboardScreen(
                            viewModel = viewModel,
                            onOpenTelegramSetup = { navController.navigate(TelegramRoute) },
                            onOpenVault = { navController.navigate(VaultRoute) },
                            onOpenUpload = { navigateTopLevel(UploadRoute) },
                            onOpenFiles = { navigateTopLevel(FilesRoute) },
                            onOpenActivity = { navigateTopLevel(ActivityRoute) }
                        )
                    }
                    composable<FilesRoute> {
                        FilesManagerScreen(
                            viewModel = viewModel,
                            onOpenPlayer = { navController.navigate(MediaPlayerRoute) },
                            onOpenUpload = { navigateTopLevel(UploadRoute) }
                        )
                    }
                    composable<UploadRoute> {
                        UploadAndBackupScreen(
                            viewModel = viewModel,
                            onOpenTelegramSetup = { navController.navigate(TelegramRoute) }
                        )
                    }
                    composable<ActivityRoute> {
                        ActivityAndTransfersScreen(viewModel = viewModel)
                    }
                    composable<SettingsRoute> {
                        SettingsScreen(
                            viewModel = viewModel,
                            onOpenTelegramSetup = { navController.navigate(TelegramRoute) },
                            onOpenVault = { navController.navigate(VaultRoute) },
                            onOpenUploadBackup = { navigateTopLevel(UploadRoute) }
                        )
                    }
                    composable<VaultRoute> {
                        PrivateVaultScreen(
                            viewModel = viewModel,
                            onNavigateBack = { navController.popBackStack() },
                            onOpenMediaPlayer = { navController.navigate(MediaPlayerRoute) }
                        )
                    }
                    composable<TelegramRoute> {
                        TelegramAuthAndChannelScreen(
                            viewModel = viewModel,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }
                    composable<MediaPlayerRoute> {
                        MediaPlayerScreen(
                            viewModel = viewModel,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Floating pill navigation bar inspired by sleek minimalist capsule chrome,
 * strictly enforcing WindowInsets.navigationBars padding and 48.dp touch targets.
 */
@Composable
private fun FloatingPillBottomBar(
    currentRouteMatches: (Any) -> Boolean,
    isTelegramReady: Boolean,
    onSelect: (Any) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 6.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                topLevelDestinations.forEach { dest ->
                    val selected = currentRouteMatches(dest.route)
                    val pillBg = if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent
                    val contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(24.dp))
                            .background(pillBg)
                            .clickable { onSelect(dest.route) }
                            .padding(horizontal = if (selected) 14.dp else 13.dp, vertical = 13.dp)
                            .testTag(dest.testTag),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box {
                            Icon(
                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = dest.label,
                                tint = contentColor,
                                modifier = Modifier.size(22.dp)
                            )
                            if (dest.route == UploadRoute && isTelegramReady && !selected) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .align(Alignment.TopEnd)
                                        .background(StatusSuccess, CircleShape)
                                )
                            }
                        }
                        if (selected) {
                            Text(
                                text = dest.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = contentColor
                            )
                        }
                    }
                }
            }
        }
    }
}
