package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.SystemBarStyle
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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
import com.example.ui.screens.ToolsHubScreen
import com.example.ui.screens.UploadAndBackupScreen
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.BackupsMastersTheme
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.TelegramBlue
import com.example.vault.BiometricAuthHelper
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data object FilesRoute
@Serializable data object UploadRoute
@Serializable data object ActivityRoute
@Serializable data object ToolsRoute
@Serializable data object SettingsRoute
@Serializable data object VaultRoute
@Serializable data object TelegramRoute
@Serializable data object MediaPlayerRoute

private data class TopLevelDestination(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
    val isCenterCloud: Boolean = false
)

private val topLevelDestinations = listOf(
    TopLevelDestination(HomeRoute, "Home", Icons.Outlined.Home, Icons.Outlined.Home, "nav_home"),
    TopLevelDestination(FilesRoute, "Files", Icons.Outlined.Folder, Icons.Outlined.Folder, "nav_files"),
    TopLevelDestination(
        route = UploadRoute,
        label = "Cloud",
        selectedIcon = Icons.AutoMirrored.Filled.Send,
        unselectedIcon = Icons.AutoMirrored.Filled.Send,
        testTag = "nav_upload",
        isCenterCloud = true
    ),
    TopLevelDestination(ActivityRoute, "Search", Icons.Outlined.Search, Icons.Outlined.Search, "nav_activity"),
    TopLevelDestination(ToolsRoute, "Tools", Icons.Outlined.GridView, Icons.Outlined.GridView, "nav_tools")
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

        lifecycle.addObserver(LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.lockForBackground()
            }
        })

        registerReceiver(screenOffReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val appUnlocked by viewModel.appUnlocked.collectAsStateWithLifecycle()
            val accent = remember(settings.accentPresetKey) { AccentPreset.fromKey(settings.accentPresetKey) }

            LaunchedEffect(settings.darkTheme) {
                val barStyle = if (settings.darkTheme) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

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
                Icon(Icons.Default.Lock, contentDescription = "App Locked", tint = TelegramBlue, modifier = Modifier.size(34.dp))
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
                shape = RoundedCornerShape(24.dp),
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
    val settings by viewModel.settings.collectAsStateWithLifecycle()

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
            dest.hasRoute(ToolsRoute::class)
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
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = {
                Box(modifier = Modifier.padding(bottom = if (showMainNav && !useRail) 84.dp else 0.dp)) {
                    SnackbarHost(snackbarHostState)
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding())
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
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
                                onOpenTelegramSetup = {
                                    if (authState is TelegramAuthState.Ready) {
                                        navController.navigate(TelegramRoute)
                                    } else {
                                        navigateTopLevel(UploadRoute)
                                    }
                                },
                                onOpenVault = { navController.navigate(VaultRoute) },
                                onOpenUpload = { navigateTopLevel(UploadRoute) },
                                onOpenFiles = { category ->
                                    viewModel.setFilesCategoryFilter(category)
                                    navigateTopLevel(FilesRoute)
                                },
                                onOpenActivity = { navigateTopLevel(ActivityRoute) },
                                onOpenSettings = { navController.navigate(SettingsRoute) }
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
                                onOpenTelegramSetup = { navController.navigate(TelegramRoute) },
                                onOpenFiles = { navigateTopLevel(FilesRoute) }
                            )
                        }
                        composable<ActivityRoute> {
                            ActivityAndTransfersScreen(viewModel = viewModel)
                        }
                        composable<ToolsRoute> {
                            ToolsHubScreen(
                                viewModel = viewModel,
                                onOpenTransfers = { navigateTopLevel(ActivityRoute) },
                                onOpenUploadBackup = { navigateTopLevel(UploadRoute) },
                                onOpenTelegramSetup = { navController.navigate(TelegramRoute) },
                                onOpenSettings = { navController.navigate(SettingsRoute) },
                                onOpenFiles = { category ->
                                    viewModel.setFilesCategoryFilter(category)
                                    navigateTopLevel(FilesRoute)
                                }
                            )
                        }
                        composable<SettingsRoute> {
                            SettingsScreen(
                                viewModel = viewModel,
                                onNavigateBack = { navController.popBackStack() },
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

                // Floating Pill Bottom Navigation Bar overlaying content cleanly above system nav bar
                // Automatically hides while the software keyboard is open so form buttons (e.g. Send code) are never covered.
                val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
                if (showMainNav && !useRail && !isImeVisible) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                    ) {
                        FloatingPillBottomBar(
                            currentRouteMatches = { route ->
                                currentDestination?.hasRoute(route::class) == true
                            },
                            isTelegramReady = authState is TelegramAuthState.Ready,
                            isDark = settings.darkTheme,
                            onSelect = navigateTopLevel
                        )
                    }
                }
            }
        }
    }
}

/**
 * 5-slot minimalist floating capsule navigation bar matching the reference design:
 * - Pure white capsule in Paper Light (dark charcoal in Obsidian Navy)
 * - Active non-center tab expands into a stark black capsule with icon + label
 * - Center Telegram paper-plane tab shows Telegram Blue + green online dot when idle,
 *   and transforms into a solid stark black circular badge when active!
 * - Strictly enforces WindowInsets.navigationBars padding and 48.dp touch targets.
 */
@Composable
private fun FloatingPillBottomBar(
    currentRouteMatches: (Any) -> Boolean,
    isTelegramReady: Boolean,
    isDark: Boolean,
    onSelect: (Any) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(36.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = if (isDark) 4.dp else 0.dp,
            shadowElevation = 10.dp,
            border = if (isDark) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                topLevelDestinations.forEach { dest ->
                    val selected = currentRouteMatches(dest.route)

                    if (dest.isCenterCloud) {
                        // Center Telegram Paper-Plane Slot matching reference screenshots:
                        // Idle: stark black tilted paper-plane + status dot; Active: 50dp black circle + white paper-plane
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .clickable { onSelect(dest.route) }
                                .testTag(dest.testTag),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = dest.selectedIcon,
                                    contentDescription = "Telegram Cloud",
                                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .size(21.dp)
                                        .rotate(-30f)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .align(Alignment.TopEnd)
                                        .background(
                                            color = if (isTelegramReady) OnlineGreen else Color(0xFF7B8494),
                                            shape = CircleShape
                                        )
                                )
                            }
                        }
                    } else {
                        val pillBg = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                        val contentColor = if (selected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
                        }

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(28.dp))
                                .background(pillBg)
                                .clickable { onSelect(dest.route) }
                                .padding(
                                    horizontal = if (selected) 18.dp else 13.dp,
                                    vertical = 12.dp
                                )
                                .testTag(dest.testTag),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = dest.label,
                                tint = contentColor,
                                modifier = Modifier.size(21.dp)
                            )
                            if (selected) {
                                Text(
                                    text = dest.label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = contentColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
