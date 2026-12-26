package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.telegram.TelegramAuthState
import com.example.telegram.TelegramConfigProvider
import com.example.ui.MainViewModel
import com.example.ui.components.InfoBannerCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

private val countryCodes = listOf(
    "+880" to "BD +880",
    "+971" to "AE +971",
    "+966" to "SA +966",
    "+91" to "IN +91",
    "+1" to "US +1",
    "+44" to "UK +44",
    "+60" to "MY +60",
    "+65" to "SG +65"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelegramAuthAndChannelScreen(
    viewModel: MainViewModel,
    onNavigateBack: () -> Unit
) {
    val authState by viewModel.telegramAuthState.collectAsStateWithLifecycle()
    val connStatus by viewModel.telegramConnectionStatus.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val channels by viewModel.availableChannels.collectAsStateWithLifecycle()
    val restoreReport by viewModel.lastRestoreReport.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var selectedCountryCode by remember { mutableStateOf("+880") }
    var countryDropdownOpen by remember { mutableStateOf(false) }
    var phoneInput by remember { mutableStateOf("") }
    var codeInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var channelManualInput by remember { mutableStateOf("") }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Telegram MTProto & Channel") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("TDLib MTProto Engine", style = MaterialTheme.typography.titleSmall)
                            Text(
                                TelegramConfigProvider.maskedSummary(),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            label = connStatus.label,
                            dotColor = if (authState is TelegramAuthState.Ready) StatusSuccess else StatusWarning
                        )
                    }
                }
            }

            // Auth State Machine Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        when (val state = authState) {
                            is TelegramAuthState.MissingCredentials -> {
                                InfoBannerCard(
                                    icon = Icons.Default.ErrorOutline,
                                    title = "Configure Telegram API Credentials",
                                    message = "${state.message}\n\nSet TELEGRAM_API_ID and TELEGRAM_API_HASH in the AI Studio Secrets panel (or local gitignored .env file) and rebuild. Credentials are never hardcoded in public source code.",
                                    accent = StatusDanger
                                )
                            }

                            is TelegramAuthState.NativeLibraryUnavailable -> {
                                InfoBannerCard(
                                    icon = Icons.Default.ErrorOutline,
                                    title = "TDLib Native Runtime Diagnostic",
                                    message = state.reason,
                                    accent = StatusWarning
                                )
                                Button(
                                    onClick = { viewModel.reconnectTelegram() },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                ) { Text("Retry TDLib Initialization") }
                            }

                            is TelegramAuthState.Initializing -> {
                                Text("Initializing TDLib MTProto session...", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Starting native client and checking for persisted owner session in app-private storage.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            is TelegramAuthState.WaitingForPhone -> {
                                Text("Connect Your Telegram Account", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "Sign in with your personal Telegram phone number via official MTProto (never Bot API). Telegram will send a verification code.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box {
                                        OutlinedButton(
                                            onClick = { countryDropdownOpen = true },
                                            shape = RoundedCornerShape(14.dp)
                                        ) {
                                            Text(selectedCountryCode)
                                        }
                                        DropdownMenu(
                                            expanded = countryDropdownOpen,
                                            onDismissRequest = { countryDropdownOpen = false }
                                        ) {
                                            countryCodes.forEach { (code, label) ->
                                                DropdownMenuItem(
                                                    text = { Text(label) },
                                                    onClick = {
                                                        selectedCountryCode = code
                                                        countryDropdownOpen = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    OutlinedTextField(
                                        value = phoneInput,
                                        onValueChange = { phoneInput = it },
                                        label = { Text("Phone number") },
                                        placeholder = { Text("17XXXXXXXX") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("telegram_phone_input")
                                    )
                                }
                                Button(
                                    onClick = {
                                        val trimmed = phoneInput.trim()
                                        val full = if (trimmed.startsWith("+")) trimmed else "$selectedCountryCode$trimmed"
                                        viewModel.submitPhone(full)
                                    },
                                    enabled = !isBusy && phoneInput.trim().length >= 6,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("telegram_send_code_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Send Code")
                                }
                            }

                            is TelegramAuthState.WaitingForCode -> {
                                Text("Enter Verification Code", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "Enter the ${state.codeLength}-digit code sent to your Telegram app.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = codeInput,
                                    onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) codeInput = it },
                                    label = { Text("Telegram Code") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("telegram_code_input")
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = { viewModel.submitCode(codeInput) },
                                        enabled = !isBusy && codeInput.length >= 4,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("telegram_verify_code_button"),
                                        shape = RoundedCornerShape(14.dp)
                                    ) { Text("Verify Code") }
                                    OutlinedButton(
                                        onClick = { viewModel.resendCode() },
                                        shape = RoundedCornerShape(14.dp)
                                    ) { Text("Resend") }
                                }
                            }

                            is TelegramAuthState.WaitingForPassword -> {
                                Text("Two-Step Verification", style = MaterialTheme.typography.titleLarge)
                                if (state.passwordHint.isNotBlank()) {
                                    Text(
                                        "Password hint: ${state.passwordHint}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                OutlinedTextField(
                                    value = passwordInput,
                                    onValueChange = { passwordInput = it },
                                    label = { Text("Telegram 2FA Password") },
                                    visualTransformation = PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("telegram_password_input")
                                )
                                Button(
                                    onClick = { viewModel.submitPassword(passwordInput) },
                                    enabled = !isBusy && passwordInput.isNotEmpty(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("telegram_verify_password_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Unlock Session")
                                }
                            }

                            is TelegramAuthState.Ready -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(state.displayName, style = MaterialTheme.typography.titleLarge)
                                        Text(
                                            buildString {
                                                if (state.username.isNotBlank()) append("@${state.username} • ")
                                                append("ID ${state.userId} • ${state.phoneMasked}")
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusPill(label = "Authenticated", dotColor = StatusSuccess)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = { viewModel.reconnectTelegram() },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Reconnect")
                                    }
                                    OutlinedButton(
                                        onClick = { showLogoutConfirm = true },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("telegram_logout_button"),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusDanger),
                                        border = BorderStroke(1.dp, StatusDanger.copy(alpha = 0.5f))
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Logout")
                                    }
                                }
                            }

                            is TelegramAuthState.LoggingOut -> {
                                Text("Closing Telegram session...", style = MaterialTheme.typography.titleMedium)
                            }

                            is TelegramAuthState.Closed -> {
                                Text("Session Closed", style = MaterialTheme.typography.titleMedium)
                                Button(
                                    onClick = { viewModel.reconnectTelegram() },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                ) { Text("Start New Session") }
                            }

                            is TelegramAuthState.Error -> {
                                InfoBannerCard(
                                    icon = Icons.Default.ErrorOutline,
                                    title = "Authentication Error",
                                    message = state.message,
                                    accent = StatusDanger
                                )
                                Button(
                                    onClick = { viewModel.reconnectTelegram() },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                ) { Text("Retry") }
                            }
                        }
                    }
                }
            }

            // Private Channel Storage Section
            item {
                SectionHeader(
                    title = "Private Channel Storage",
                    subtitle = "Connect an existing private Telegram channel you own or admin",
                    trailing = {
                        if (authState is TelegramAuthState.Ready) {
                            OutlinedButton(
                                onClick = { viewModel.refreshChannels() },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("telegram_load_channels_button")
                            ) { Text("Load Channels") }
                        }
                    }
                )
            }

            if (settings.connectedChannelId != 0L) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        border = BorderStroke(1.dp, StatusSuccess.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.CloudDone, contentDescription = null, tint = StatusSuccess)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(settings.connectedChannelTitle, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Chat ID: ${settings.connectedChannelId} • Post permission verified",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Button(
                                onClick = { viewModel.rebuildLibraryFromChannel() },
                                enabled = !isBusy && authState is TelegramAuthState.Ready,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("telegram_rebuild_index_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Scan Channel & Rebuild File Library")
                            }
                            restoreReport?.let { rep ->
                                Text(
                                    "Last scan: ${rep.scannedMessages} messages • +${rep.restoredRegularFiles} files • +${rep.restoredVaultItems} Vault • ${rep.skippedAlreadyIndexed} already indexed",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = StatusSuccess
                                )
                            }
                        }
                    }
                }
            }

            if (authState is TelegramAuthState.Ready) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = channelManualInput,
                            onValueChange = { channelManualInput = it },
                            label = { Text("Channel ID (-100...) or invite link") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { viewModel.connectChannelByInput(channelManualInput) },
                            enabled = !isBusy && channelManualInput.isNotBlank(),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text("Connect") }
                    }
                }

                items(channels, key = { it.chatId }) { ch ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.connectChannel(ch.chatId) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            1.dp,
                            if (settings.connectedChannelId == ch.chatId) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.CloudSync, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ch.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "ID ${ch.chatId} • ${if (ch.isPrivate) "Private" else "@${ch.username}"} • ${if (ch.canPostMessages) "Can Post" else "Read-Only"}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (settings.connectedChannelId == ch.chatId) {
                                StatusPill(label = "Active", dotColor = StatusSuccess)
                            }
                        }
                    }
                }
            }

            item {
                InfoBannerCard(
                    icon = Icons.Default.Security,
                    title = "Important Privacy & Recovery Note",
                    message = "A private Telegram channel is NOT end-to-end encrypted Secret Chat storage. Use Private Vault for local AES-256-GCM encryption before upload.\n\nAfter reinstall: Sign in with your Telegram account -> Reconnect the same private channel -> Tap 'Scan Channel & Rebuild File Library' -> Restore Vault using your Recovery Key.",
                    accent = MaterialTheme.colorScheme.primary
                )
            }
        }
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text("Log Out of Telegram?") },
            text = { Text("This terminates the TDLib session on this device. Your files remain safely stored in your private Telegram channel.") },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutConfirm = false
                        viewModel.logoutTelegram()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDanger)
                ) { Text("Log Out") }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
