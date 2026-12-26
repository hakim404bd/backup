package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.security.FormatUtils
import com.example.data.local.VaultItemEntity
import com.example.ui.MainViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InfoBannerCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.VaultAccent
import com.example.vault.BiometricAuthHelper
import com.example.vault.VaultLockState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivateVaultScreen(
    viewModel: MainViewModel,
    onNavigateBack: () -> Unit,
    onOpenMediaPlayer: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val lockState by viewModel.vaultLockState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val vaultItems by viewModel.vaultItems.collectAsStateWithLifecycle()
    val generatedRecoveryKey by viewModel.generatedRecoveryKey.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var showRestoreDialog by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var deleteConfirmItem by remember { mutableStateOf<VaultItemEntity?>(null) }

    val vaultMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.encryptUrisIntoVault(uris, uploadToTelegram = true)
    }

    val vaultDocPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.encryptUrisIntoVault(uris, uploadToTelegram = true)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Private Vault") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (lockState is VaultLockState.Unlocked) {
                        IconButton(
                            onClick = { viewModel.exportRecoveryKey() },
                            modifier = Modifier.testTag("vault_export_key_button")
                        ) {
                            Icon(Icons.Default.Key, contentDescription = "View Recovery Key", tint = VaultAccent)
                        }
                        IconButton(
                            onClick = { viewModel.lockVaultNow() },
                            modifier = Modifier.testTag("vault_lock_now_button")
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = "Lock Vault now", tint = StatusWarning)
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            when (val state = lockState) {
                is VaultLockState.NotConfigured -> {
                    VaultSetupSection(
                        isBusy = isBusy,
                        onCreateVault = { pin -> viewModel.setupVault(pin) },
                        onOpenRestore = { showRestoreDialog = true }
                    )
                }

                is VaultLockState.Locked -> {
                    VaultLockedSection(
                        biometricEnabled = settings.vaultBiometricEnabled && BiometricAuthHelper.isBiometricAvailable(context),
                        onUnlockPin = { pin -> viewModel.unlockVaultWithPin(pin) },
                        onBiometricRequest = {
                            val activity = context as? FragmentActivity
                            if (activity != null) {
                                BiometricAuthHelper.authenticate(
                                    activity = activity,
                                    title = "Unlock Private Vault",
                                    subtitle = "Authenticate with fingerprint to unwrap your AES-256-GCM key",
                                    onSuccess = { viewModel.unlockVaultViaBiometric() },
                                    onError = { msg -> viewModel.postMessage(msg) }
                                )
                            } else {
                                viewModel.postMessage("Biometric prompt requires FragmentActivity host.")
                            }
                        },
                        onOpenRestore = { showRestoreDialog = true }
                    )
                }

                is VaultLockState.Unlocked -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            InfoBannerCard(
                                icon = Icons.Default.Security,
                                title = "AES-256-GCM Active • Key ${state.keyFingerprint}",
                                message = "Vault files are encrypted locally in 64 KB authenticated GCM chunks before Telegram upload. Plaintext is never uploaded and Vault files are excluded from ordinary Auto Backup.",
                                accent = VaultAccent
                            )
                        }

                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = {
                                        vaultMediaPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("vault_add_media_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Encrypt Media")
                                }
                                OutlinedButton(
                                    onClick = { vaultDocPicker.launch(arrayOf("*/*")) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("vault_add_file_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Encrypt Files")
                                }
                            }
                        }

                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { viewModel.exportRecoveryKey() },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Recovery Key")
                                }
                                OutlinedButton(
                                    onClick = { showChangePinDialog = true },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Change PIN")
                                }
                            }
                        }

                        if (vaultItems.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.LockOpen,
                                    title = "Private Vault is empty",
                                    subtitle = "Select photos, videos, audio, or documents above to encrypt locally with AES-256-GCM before uploading."
                                )
                            }
                        } else {
                            items(vaultItems, key = { it.id }) { item ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                    border = BorderStroke(1.dp, VaultAccent.copy(alpha = 0.4f))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(Icons.Default.Lock, contentDescription = null, tint = VaultAccent)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    item.originalFilename,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    "${FormatUtils.formatBytes(item.originalSizeBytes)} • Key ${item.keyFingerprint}",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            StatusPill(
                                                label = if (item.telegramMessageId > 0L) "Cloud Synced" else "Local Only",
                                                dotColor = if (item.telegramMessageId > 0L) StatusSuccess else StatusWarning
                                            )
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    viewModel.openVaultItemForPlaybackOrPreview(item) { decrypted ->
                                                        if (item.mimeType.startsWith("video/") || item.mimeType.startsWith("audio/")) {
                                                            viewModel.playLocalDecryptedMedia(
                                                                item.originalFilename,
                                                                decrypted,
                                                                item.mimeType,
                                                                onOpenMediaPlayer
                                                            )
                                                        } else {
                                                            val intent = viewModel.mediaCacheManager.buildShareIntent(decrypted, item.mimeType)
                                                            context.startActivity(Intent.createChooser(intent, "Open decrypted file"))
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.weight(1f),
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Decrypt & Open")
                                            }
                                            if (item.telegramMessageId == 0L) {
                                                IconButton(onClick = { viewModel.syncVaultItemToTelegram(item) }) {
                                                    Icon(Icons.Default.CloudUpload, contentDescription = "Upload ciphertext to Telegram")
                                                }
                                            }
                                            IconButton(onClick = { deleteConfirmItem = item }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete vault item", tint = StatusDanger)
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
    }

    // One-time / Exported Recovery Key Dialog
    generatedRecoveryKey?.let { key ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissRecoveryKeyDisplay() },
            title = { Text("Vault Recovery Key") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    InfoBannerCard(
                        icon = Icons.Default.Warning,
                        title = "Store Safely Offline",
                        message = "Android Keystore keys do NOT survive uninstall or factory reset. Losing this Recovery Key makes encrypted Vault backups permanently unrecoverable.",
                        accent = StatusDanger
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, VaultAccent)
                    ) {
                        Text(
                            text = key,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    clipboard.setText(AnnotatedString(key))
                    viewModel.postMessage("Recovery Key copied. Store it in an offline password manager or paper backup.")
                }) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy Key")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissRecoveryKeyDisplay() }) { Text("Done") }
            }
        )
    }

    // Restore Vault from Recovery Key Dialog (for reinstalls)
    if (showRestoreDialog) {
        var recoveryInput by remember { mutableStateOf("") }
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            title = { Text("Restore Vault with Recovery Key") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Enter your checksummed Recovery Key (XXXX-XXXX-...) to restore your AES-256-GCM key and set a new local PIN.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = recoveryInput,
                        onValueChange = { recoveryInput = it },
                        label = { Text("Recovery Key") },
                        minLines = 2
                    )
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 12 && it.all(Char::isDigit)) newPin = it },
                        label = { Text("New Vault PIN (4–12 digits)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.restoreVaultFromRecoveryKey(recoveryInput, newPin)
                    showRestoreDialog = false
                }) { Text("Restore Key") }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Change PIN Dialog
    if (showChangePinDialog) {
        var currentPin by remember { mutableStateOf("") }
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showChangePinDialog = false },
            title = { Text("Change Vault PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = currentPin,
                        onValueChange = { if (it.length <= 12 && it.all(Char::isDigit)) currentPin = it },
                        label = { Text("Current PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 12 && it.all(Char::isDigit)) newPin = it },
                        label = { Text("New PIN (4–12 digits)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.changeVaultPin(currentPin, newPin)
                    showChangePinDialog = false
                }) { Text("Update PIN") }
            },
            dismissButton = {
                TextButton(onClick = { showChangePinDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Delete Vault Item Confirmation
    deleteConfirmItem?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmItem = null },
            title = { Text("Delete Encrypted Vault File?") },
            text = { Text("Permanently remove '${target.originalFilename}' from Private Vault and its Telegram ciphertext message?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteVaultItem(target)
                        deleteConfirmItem = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDanger)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmItem = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun VaultSetupSection(
    isBusy: Boolean,
    onCreateVault: (String) -> Unit,
    onOpenRestore: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            InfoBannerCard(
                icon = Icons.Default.Security,
                title = "Client-Side AES-256-GCM Encryption",
                message = "A private Telegram channel is NOT Secret Chat E2EE. Private Vault encrypts files locally with a 256-bit key protected by Android Keystore before uploading.",
                accent = VaultAccent
            )
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Initialize Private Vault", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { if (it.length <= 12 && it.all(Char::isDigit)) pin = it },
                        label = { Text("Create PIN (4–12 digits)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_setup_pin_input")
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { if (it.length <= 12 && it.all(Char::isDigit)) confirmPin = it },
                        label = { Text("Confirm PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_setup_confirm_pin_input")
                    )
                    validationError?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = StatusDanger)
                    }
                    Button(
                        onClick = {
                            when {
                                pin.length < 4 -> validationError = "PIN must be at least 4 digits."
                                pin != confirmPin -> validationError = "PIN entries do not match."
                                else -> {
                                    validationError = null
                                    onCreateVault(pin)
                                }
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_create_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Create AES-256-GCM Vault")
                    }
                    OutlinedButton(
                        onClick = onOpenRestore,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_restore_from_key_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Reinstalled? Restore with Recovery Key")
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultLockedSection(
    biometricEnabled: Boolean,
    onUnlockPin: (String) -> Unit,
    onBiometricRequest: () -> Unit,
    onOpenRestore: () -> Unit
) {
    var pin by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .background(VaultAccent.copy(alpha = 0.16f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Lock, contentDescription = "Locked", tint = VaultAccent, modifier = Modifier.size(36.dp))
        }
        Text("Private Vault Locked", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Enter your PIN or use Android BiometricPrompt to unwrap the Vault encryption key.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = pin,
            onValueChange = { if (it.length <= 12 && it.all(Char::isDigit)) pin = it },
            label = { Text("Vault PIN") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("vault_unlock_pin_input")
        )
        Button(
            onClick = { onUnlockPin(pin) },
            enabled = pin.length >= 4,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("vault_unlock_button"),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Unlock Vault")
        }
        if (biometricEnabled) {
            OutlinedButton(
                onClick = onBiometricRequest,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vault_biometric_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Unlock with Fingerprint")
            }
        }
        TextButton(onClick = onOpenRestore) {
            Text("Restore Vault using Recovery Key")
        }
    }
}
