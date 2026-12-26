package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.telegram.TelegramAuthState
import com.example.telegram.TelegramConfigProvider
import com.example.ui.MainViewModel
import com.example.ui.components.InfoBannerCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.HeroCharcoalTile
import com.example.ui.theme.InkBlack
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TelegramBlue
import kotlinx.coroutines.delay

private data class CountryDialOption(
    val flag: String,
    val dialCode: String,
    val countryName: String
)

private val countryDialOptions = listOf(
    CountryDialOption("🇧🇩", "+880", "Bangladesh"),
    CountryDialOption("🇦🇪", "+971", "United Arab Emirates"),
    CountryDialOption("🇸🇦", "+966", "Saudi Arabia"),
    CountryDialOption("🇮🇳", "+91", "India"),
    CountryDialOption("🇵🇰", "+92", "Pakistan"),
    CountryDialOption("🇲🇾", "+60", "Malaysia"),
    CountryDialOption("🇸🇬", "+65", "Singapore"),
    CountryDialOption("🇺🇸", "+1", "United States"),
    CountryDialOption("🇬🇧", "+44", "United Kingdom"),
    CountryDialOption("🇨🇦", "+1", "Canada"),
    CountryDialOption("🇩🇪", "+49", "Germany"),
    CountryDialOption("🇶🇦", "+974", "Qatar"),
    CountryDialOption("🇰🇼", "+965", "Kuwait"),
    CountryDialOption("🇴🇲", "+968", "Oman")
)

/**
 * Full-screen Telegram Authentication & Private Channel Management destination.
 * Uses the minimalist 2-step phone-number onboarding flow when signed out, and
 * transitions directly into Private Channel & Saved Messages management when authenticated.
 */
@Composable
fun TelegramAuthAndChannelScreen(
    viewModel: MainViewModel,
    onNavigateBack: () -> Unit
) {
    val authState by viewModel.telegramAuthState.collectAsStateWithLifecycle()

    if (authState !is TelegramAuthState.Ready) {
        TelegramPhoneLoginFlow(
            viewModel = viewModel,
            showBackOnWelcome = true,
            onNavigateBack = onNavigateBack
        )
    } else {
        TelegramConnectedChannelManager(
            viewModel = viewModel,
            readyState = authState as TelegramAuthState.Ready,
            onNavigateBack = onNavigateBack
        )
    }
}

/**
 * Minimalist 2-step Telegram Phone Number Login UX:
 * - Step 1: "Your Telegram, as a cloud drive." welcome screen with 3 trust pillars + "Connect Telegram" pill CTA
 * - Step 2: "Connect Telegram" phone number entry with flag + country dial pill + outlined Phone number field + "Send code"
 * - Step 3: Verification code entry (TDLib WaitingForCode)
 * - Step 4: Two-step verification password (TDLib WaitingForPassword)
 */
@Composable
fun TelegramPhoneLoginFlow(
    viewModel: MainViewModel,
    showBackOnWelcome: Boolean = false,
    bottomContentPadding: androidx.compose.ui.unit.Dp = 24.dp,
    onNavigateBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val effectiveBottomPadding = if (isImeVisible) 16.dp else bottomContentPadding + 20.dp
    val authState by viewModel.telegramAuthState.collectAsStateWithLifecycle()
    val lastError by viewModel.telegramLastError.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var showPhoneStep by rememberSaveable { mutableStateOf(false) }
    var editingPhoneFromCode by rememberSaveable { mutableStateOf(false) }
    var aboutAppExpanded by rememberSaveable { mutableStateOf(false) }
    var selectedCountryIndex by rememberSaveable { mutableStateOf(0) }
    var countryDropdownOpen by remember { mutableStateOf(false) }
    var phoneInput by rememberSaveable { mutableStateOf("") }
    var codeInput by rememberSaveable { mutableStateOf("") }
    var passwordInput by rememberSaveable { mutableStateOf("") }
    var lastAutoSubmittedCode by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.ensureTelegramInitialized()
    }

    LaunchedEffect(showPhoneStep) {
        if (showPhoneStep) {
            viewModel.ensureTelegramInitialized()
        }
    }

    LaunchedEffect(authState) {
        if (authState is TelegramAuthState.WaitingForCode) {
            editingPhoneFromCode = false
            showPhoneStep = true
        } else if (authState is TelegramAuthState.WaitingForPassword) {
            editingPhoneFromCode = false
            showPhoneStep = true
        }
    }

    val selectedCountry = countryDialOptions.getOrElse(selectedCountryIndex) { countryDialOptions.first() }

    val effectiveStep = when (authState) {
        is TelegramAuthState.WaitingForCode -> if (editingPhoneFromCode) 2 else 3
        is TelegramAuthState.WaitingForPassword -> 4
        else -> if (showPhoneStep) 2 else 1
    }

    BackHandler(enabled = effectiveStep == 2 && !showBackOnWelcome) {
        if (editingPhoneFromCode && authState is TelegramAuthState.WaitingForCode) {
            editingPhoneFromCode = false
        } else {
            showPhoneStep = false
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        when (effectiveStep) {
            1 -> {
                // Step 1: Welcome ("Your Telegram, as a cloud drive.")
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp)
                        .padding(top = 18.dp, bottom = bottomContentPadding + 16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
                        if (showBackOnWelcome) {
                            IconButton(
                                onClick = onNavigateBack,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        } else {
                            Spacer(Modifier.height(10.dp))
                        }

                        // Dark charcoal circular paper-plane emblem (matching reference Welcome screenshot)
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(HeroCharcoalTile),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Send,
                                contentDescription = "Telegram Cloud",
                                tint = Color.White,
                                modifier = Modifier
                                    .size(26.dp)
                                    .rotate(-30f)
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "Your Telegram,\nas a cloud drive.",
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontSize = 35.sp,
                                    lineHeight = 41.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.8).sp
                                ),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Sign in once. Your files live in your own Telegram account — Backups Masters keeps the folders.",
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 15.5.sp,
                                    lineHeight = 23.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(Modifier.height(6.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            OnboardingFeatureRow(
                                icon = Icons.Outlined.Lock,
                                title = "Private",
                                subtitle = "Only you can see your files"
                            )
                            OnboardingFeatureRow(
                                icon = Icons.Outlined.Devices,
                                title = "Everywhere",
                                subtitle = "Phone, web, Mac and desktop"
                            )
                            OnboardingFeatureRow(
                                icon = Icons.Outlined.CloudQueue,
                                title = "Free",
                                subtitle = "Uses the storage Telegram gives you"
                            )
                        }

                        // Welcome About App Card
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("welcome_about_app_card")
                                        .clickable { aboutAppExpanded = !aboutAppExpanded }
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = Color.White,
                                            shadowElevation = 1.dp,
                                            modifier = Modifier.size(42.dp)
                                        ) {
                                            Image(
                                                painter = painterResource(id = R.drawable.ic_app_logo),
                                                contentDescription = "Backups Masters Logo",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(2.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "About Backups Masters",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "v${BuildConfig.VERSION_NAME} · Developed by HAKIM404BD",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Icon(
                                            imageVector = if (aboutAppExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = if (aboutAppExpanded) "Hide app details" else "Show app details",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Text(
                                        text = "Turn your own Telegram Private Channel or Saved Messages into a personal cloud backup drive with zero third-party servers.",
                                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                AnimatedVisibility(visible = aboutAppExpanded) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                                            .testTag("welcome_about_app_details"),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                                        AboutBulletRow(
                                            title = "Direct Telegram MTProto (TDLib)",
                                            detail = "Official user-session encryption with no external backend or bot middleman."
                                        )
                                        AboutBulletRow(
                                            title = "AES-256-GCM Private Vault",
                                            detail = "Hardware-backed Keystore encryption, PIN + Biometric lock, and Recovery Key."
                                        )
                                        AboutBulletRow(
                                            title = "Auto Backup & Root Support",
                                            detail = "Scheduled folder sync, SHA-256 deduplication, and APatch / Magisk / KernelSU Root Backup."
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(22.dp))

                    Surface(
                        onClick = { showPhoneStep = true },
                        shape = RoundedCornerShape(30.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .testTag("telegram_welcome_connect_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "Connect Telegram",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(12.dp))
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onPrimary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Send,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .rotate(-30f)
                                )
                            }
                        }
                    }
                }
            }

            2 -> {
                // Step 2: Phone Number Login ("Connect Telegram")
                val cleanedDigits = phoneInput.filter { it.isDigit() }
                val isTdLibInitializing = authState is TelegramAuthState.Initializing ||
                    authState is TelegramAuthState.LoggingOut
                val isTdLibReadyForPhone = authState is TelegramAuthState.WaitingForPhone ||
                    (editingPhoneFromCode && authState is TelegramAuthState.WaitingForCode)
                val canRecoverAndSubmit = (authState is TelegramAuthState.Error || authState is TelegramAuthState.Closed) &&
                    !isBusy && cleanedDigits.length >= 6
                val canSubmitPhone = (isTdLibReadyForPhone && !isBusy && cleanedDigits.length >= 6) || canRecoverAndSubmit

                var phoneValidationHint by remember { mutableStateOf<String?>(null) }
                var showSlowInitRetry by remember(authState) { mutableStateOf(false) }
                LaunchedEffect(isTdLibInitializing) {
                    if (isTdLibInitializing) {
                        delay(5_000L)
                        showSlowInitRetry = true
                    } else {
                        showSlowInitRetry = false
                    }
                }

                val triggerSendCode = {
                    when {
                        cleanedDigits.length < 6 -> {
                            phoneValidationHint = "Enter a valid phone number (at least 6 digits)."
                        }
                        canSubmitPhone -> {
                            phoneValidationHint = null
                            keyboardController?.hide()
                            editingPhoneFromCode = false
                            val fullNumber = formatFullPhoneNumber(selectedCountry.dialCode, phoneInput)
                            viewModel.submitPhone(fullNumber)
                        }
                        isTdLibInitializing -> {
                            phoneValidationHint = "Telegram TDLib is still starting — wait a moment and try again."
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp)
                        .padding(top = 6.dp, bottom = effectiveBottomPadding),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start
                    ) {
                        IconButton(
                            onClick = {
                                keyboardController?.hide()
                                if (editingPhoneFromCode && authState is TelegramAuthState.WaitingForCode) {
                                    editingPhoneFromCode = false
                                } else {
                                    showPhoneStep = false
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("telegram_phone_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }

                    // Keep header compact while the keyboard is open so Phone field + Send code button stay 100% visible
                    if (!isImeVisible) {
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudQueue,
                                contentDescription = "Telegram Cloud Storage",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                    } else {
                        Spacer(Modifier.height(2.dp))
                    }

                    Text(
                        text = "Connect Telegram",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = if (isImeVisible) 21.sp else 23.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(6.dp))

                    Text(
                        text = "Sign in to your Telegram account. Your files stay private inside your own channel or Saved Messages.",
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 19.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )

                    Spacer(Modifier.height(if (isImeVisible) 14.dp else 20.dp))

                    // Country Code Pill + Phone Number Outlined Field
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            Surface(
                                onClick = { countryDropdownOpen = true },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .height(56.dp)
                                    .testTag("telegram_country_code_pill")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "${selectedCountry.flag} ${selectedCountry.dialCode}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = "Choose country code",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = countryDropdownOpen,
                                onDismissRequest = { countryDropdownOpen = false }
                            ) {
                                countryDialOptions.forEachIndexed { idx, opt ->
                                    DropdownMenuItem(
                                        text = {
                                            Text("${opt.flag}  ${opt.countryName} (${opt.dialCode})")
                                        },
                                        onClick = {
                                            selectedCountryIndex = idx
                                            countryDropdownOpen = false
                                        }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = phoneInput,
                            onValueChange = { raw ->
                                phoneInput = raw.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }
                                phoneValidationHint = null
                                if (lastError != null) viewModel.clearTelegramError()
                            },
                            label = { Text("Phone number") },
                            placeholder = { Text("Your number") },
                            trailingIcon = {
                                if (canSubmitPhone) {
                                    IconButton(
                                        onClick = triggerSendCode,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("telegram_phone_inline_send_button")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                contentDescription = "Send code",
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Phone,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { triggerSendCode() },
                                onSend = { triggerSendCode() },
                                onGo = { triggerSendCode() },
                                onNext = { triggerSendCode() },
                                onSearch = { triggerSendCode() }
                            ),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.onBackground,
                                unfocusedBorderColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                                focusedLabelColor = MaterialTheme.colorScheme.onBackground,
                                cursorColor = MaterialTheme.colorScheme.onBackground
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .onPreviewKeyEvent { keyEvent ->
                                    if (keyEvent.type == KeyEventType.KeyDown &&
                                        (keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter)
                                    ) {
                                        triggerSendCode()
                                        true
                                    } else {
                                        false
                                    }
                                }
                                .testTag("telegram_phone_input")
                        )
                    }

                    if (!phoneValidationHint.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = phoneValidationHint.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = StatusDanger,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = "Enter your number (no need to add ${selectedCountry.dialCode}). Telegram will send a login code.",
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(8.dp))

                    // Live TDLib Readiness Pill
                    when {
                        isTdLibInitializing -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.testTag("telegram_tdlib_initializing_status")
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = TelegramBlue
                                )
                                Text(
                                    text = "Initializing Telegram TDLib client…",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (showSlowInitRetry) {
                                    TextButton(
                                        onClick = { viewModel.reconnectTelegram() },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Text("Retry", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                        isTdLibReadyForPhone -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.testTag("telegram_tdlib_ready_status")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(OnlineGreen)
                                )
                                Text(
                                    text = "Telegram MTProto client ready",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Button(
                        onClick = triggerSendCode,
                        enabled = canSubmitPhone,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            disabledContainerColor = Color(0xFFCFD6DF),
                            disabledContentColor = Color(0xFF5A6472)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("telegram_send_code_button")
                    ) {
                        if (isBusy || isTdLibInitializing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = if (canSubmitPhone) MaterialTheme.colorScheme.onPrimary else Color(0xFF5A6472)
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        Text(
                            text = when {
                                isTdLibInitializing -> "Initializing Telegram…"
                                isBusy -> "Sending code…"
                                else -> "Send code"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    // Honest runtime status diagnostics (never fakes success)
                    when (val state = authState) {
                        is TelegramAuthState.MissingCredentials -> {
                            InfoBannerCard(
                                icon = Icons.Default.ErrorOutline,
                                title = "Telegram API Credentials Required",
                                message = state.message,
                                accent = StatusWarning
                            )
                        }
                        is TelegramAuthState.NativeLibraryUnavailable -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                InfoBannerCard(
                                    icon = Icons.Default.ErrorOutline,
                                    title = "TDLib Native Runtime Error",
                                    message = state.reason,
                                    accent = StatusDanger
                                )
                                OutlinedButton(
                                    onClick = { viewModel.reconnectTelegram() },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("telegram_retry_init_button")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Retry TDLib Initialization")
                                }
                            }
                        }
                        is TelegramAuthState.Error -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                InfoBannerCard(
                                    icon = Icons.Default.ErrorOutline,
                                    title = "Telegram Initialization Error",
                                    message = state.message,
                                    accent = StatusDanger
                                )
                                OutlinedButton(
                                    onClick = { viewModel.reconnectTelegram() },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("telegram_retry_init_button")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Retry TDLib Initialization")
                                }
                            }
                        }
                        is TelegramAuthState.Closed -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                InfoBannerCard(
                                    icon = Icons.Default.ErrorOutline,
                                    title = "TDLib Session Closed",
                                    message = "The Telegram client session is closed. Tap below to initialize a fresh MTProto session.",
                                    accent = StatusWarning
                                )
                                OutlinedButton(
                                    onClick = { viewModel.reconnectTelegram() },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("telegram_retry_init_button")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Restart TDLib Session")
                                }
                            }
                        }
                        else -> {
                            if (!lastError.isNullOrBlank()) {
                                InfoBannerCard(
                                    icon = Icons.Default.ErrorOutline,
                                    title = "Authentication Error",
                                    message = lastError.orEmpty(),
                                    accent = StatusDanger
                                )
                            }
                        }
                    }
                }
            }

            3 -> {
                // Step 3: Verification Code Entry ("Enter the code" with full OTP paste & auto-enter)
                val waitCode = authState as? TelegramAuthState.WaitingForCode
                val expectedCodeLength = (waitCode?.codeLength ?: 5).coerceIn(4, 8)

                // Automatically submit as soon as a full OTP is typed or pasted (guarded against retry loops)
                LaunchedEffect(codeInput, isBusy, expectedCodeLength) {
                    if (!isBusy && codeInput.length == expectedCodeLength && codeInput != lastAutoSubmittedCode) {
                        lastAutoSubmittedCode = codeInput
                        viewModel.submitCode(codeInput)
                    }
                }

                val applyRawOtpInput: (String) -> Unit = { raw ->
                    val extracted = extractOtpDigits(raw, expectedCodeLength)
                    codeInput = extracted
                    if (extracted.length < expectedCodeLength) {
                        lastAutoSubmittedCode = null
                    }
                    if (lastError != null) viewModel.clearTelegramError()
                }

                val triggerVerifyCode = {
                    if (!isBusy && codeInput.length >= 4) {
                        keyboardController?.hide()
                        lastAutoSubmittedCode = codeInput
                        viewModel.submitCode(codeInput)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp)
                        .padding(top = 8.dp, bottom = effectiveBottomPadding),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                        IconButton(
                            onClick = {
                                keyboardController?.hide()
                                editingPhoneFromCode = true
                                showPhoneStep = true
                                codeInput = ""
                                lastAutoSubmittedCode = null
                                viewModel.clearTelegramError()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("telegram_code_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Change phone number",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }

                    if (!isImeVisible) {
                        Spacer(Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ChatBubbleOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                    } else {
                        Spacer(Modifier.height(4.dp))
                    }

                    Text(
                        text = "Enter the code",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (waitCode?.deliveryDescription == "SMS") {
                            "Telegram sent a ${expectedCodeLength}-digit code via SMS to ${waitCode.phoneNumber}. Paste or enter it to sign in automatically."
                        } else {
                            "Telegram sent the code to your Telegram app — check your other signed-in devices, not your SMS inbox."
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                            lineHeight = 20.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )

                    Spacer(Modifier.height(if (isImeVisible) 14.dp else 22.dp))

                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = applyRawOtpInput,
                        label = { Text("Login code") },
                        placeholder = { Text("Paste $expectedCodeLength-digit code") },
                        trailingIcon = {
                            TextButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    val clipText = clipboard?.primaryClip
                                        ?.takeIf { it.itemCount > 0 }
                                        ?.getItemAt(0)
                                        ?.coerceToText(context)
                                        ?.toString()
                                        .orEmpty()
                                    if (clipText.isNotBlank()) {
                                        applyRawOtpInput(clipText)
                                    } else {
                                        viewModel.postMessage("Clipboard is empty. Copy the code from Telegram first.")
                                    }
                                },
                                modifier = Modifier.testTag("telegram_paste_code_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentPaste,
                                    contentDescription = "Paste code",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Paste", style = MaterialTheme.typography.labelLarge)
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { triggerVerifyCode() },
                            onSend = { triggerVerifyCode() },
                            onGo = { triggerVerifyCode() },
                            onNext = { triggerVerifyCode() }
                        ),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.onBackground,
                            unfocusedBorderColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f),
                            focusedLabelColor = MaterialTheme.colorScheme.onBackground,
                            cursorColor = MaterialTheme.colorScheme.onBackground
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onPreviewKeyEvent { keyEvent ->
                                if (keyEvent.type == KeyEventType.KeyDown &&
                                    (keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter)
                                ) {
                                    triggerVerifyCode()
                                    true
                                } else {
                                    false
                                }
                            }
                            .testTag("telegram_code_input")
                    )

                    Spacer(Modifier.height(16.dp))

                    Button(
                        onClick = triggerVerifyCode,
                        enabled = !isBusy && codeInput.length >= 4,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            disabledContainerColor = Color(0xFFCFD6DF),
                            disabledContentColor = Color(0xFF5A6472)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("telegram_verify_code_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        Text(
                            text = if (isBusy) "Verifying…" else "Verify",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium)
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    TextButton(
                        onClick = {
                            lastAutoSubmittedCode = null
                            viewModel.resendCode()
                        },
                        enabled = !isBusy,
                        modifier = Modifier.testTag("telegram_resend_code_button")
                    ) {
                        Text(
                            text = "Resend code",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                        )
                    }

                    if (!lastError.isNullOrBlank()) {
                        Spacer(Modifier.height(14.dp))
                        InfoBannerCard(
                            icon = Icons.Default.ErrorOutline,
                            title = "Verification Failed",
                            message = lastError.orEmpty(),
                            accent = StatusDanger
                        )
                    }
                }
            }

            else -> {
                // Step 4: Two-Step Verification Password
                val waitPass = authState as? TelegramAuthState.WaitingForPassword
                val triggerUnlock = {
                    if (!isBusy && passwordInput.isNotEmpty()) {
                        keyboardController?.hide()
                        viewModel.submitPassword(passwordInput)
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp)
                        .padding(top = if (isImeVisible) 16.dp else 28.dp, bottom = effectiveBottomPadding),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (!isImeVisible) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                    }

                    Text(
                        text = "Two-step password",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (!waitPass?.passwordHint.isNullOrBlank()) {
                            "Your account is protected by a cloud password. Hint: ${waitPass.passwordHint}"
                        } else {
                            "Enter your Telegram two-step verification password to finish signing in."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(if (isImeVisible) 14.dp else 22.dp))

                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = {
                            passwordInput = it
                            if (lastError != null) viewModel.clearTelegramError()
                        },
                        label = { Text("Cloud password") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { triggerUnlock() },
                            onSend = { triggerUnlock() },
                            onGo = { triggerUnlock() },
                            onNext = { triggerUnlock() }
                        ),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.onBackground,
                            unfocusedBorderColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f),
                            focusedLabelColor = MaterialTheme.colorScheme.onBackground,
                            cursorColor = MaterialTheme.colorScheme.onBackground
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onPreviewKeyEvent { keyEvent ->
                                if (keyEvent.type == KeyEventType.KeyDown &&
                                    (keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter)
                                ) {
                                    triggerUnlock()
                                    true
                                } else {
                                    false
                                }
                            }
                            .testTag("telegram_password_input")
                    )

                    Spacer(Modifier.height(16.dp))

                    Button(
                        onClick = triggerUnlock,
                        enabled = !isBusy && passwordInput.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            disabledContainerColor = Color(0xFFCFD6DF),
                            disabledContentColor = Color(0xFF5A6472)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("telegram_verify_password_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        Text(
                            text = if (isBusy) "Unlocking…" else "Unlock session",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium)
                        )
                    }

                    if (!lastError.isNullOrBlank()) {
                        Spacer(Modifier.height(14.dp))
                        InfoBannerCard(
                            icon = Icons.Default.ErrorOutline,
                            title = "Password Error",
                            message = lastError.orEmpty(),
                            accent = StatusDanger
                        )
                    }
                }
            }
        }
    }
}

internal fun formatFullPhoneNumber(dialCode: String, rawPhone: String): String {
    val cleaned = rawPhone.trim().replace(" ", "").replace("-", "").replace("(", "").replace(")", "")
    if (cleaned.startsWith("+")) return cleaned
    val dialDigits = dialCode.removePrefix("+")
    val withoutLeadingZeros = cleaned.trimStart('0')
    return if (dialDigits.isNotEmpty() && withoutLeadingZeros.startsWith(dialDigits) &&
        withoutLeadingZeros.length >= dialDigits.length + 7
    ) {
        "+$withoutLeadingZeros"
    } else {
        "$dialCode$withoutLeadingZeros"
    }
}

internal fun extractOtpDigits(raw: String, expectedLength: Int): String {
    val maxLen = expectedLength.coerceIn(4, 8)
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    // If user pasted a full Telegram message (e.g. "Login code: 54321. Do not give this code..."),
    // prefer an exact standalone digit sequence matching expectedLength.
    if (trimmed.any { !it.isDigit() && !it.isWhitespace() && it != '-' }) {
        val exactMatch = Regex("\\b\\d{$maxLen}\\b").find(trimmed)?.value
        if (exactMatch != null) return exactMatch
    }
    return trimmed.filter { it.isDigit() }.take(maxLen)
}

@Composable
private fun AboutBulletRow(
    title: String,
    detail: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = "• $title",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 10.dp)
        )
    }
}

@Composable
private fun OnboardingFeatureRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(21.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TelegramConnectedChannelManager(
    viewModel: MainViewModel,
    readyState: TelegramAuthState.Ready,
    onNavigateBack: () -> Unit
) {
    val connStatus by viewModel.telegramConnectionStatus.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val channels by viewModel.availableChannels.collectAsStateWithLifecycle()
    val restoreReport by viewModel.lastRestoreReport.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var channelManualInput by remember { mutableStateOf("") }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp),
            contentPadding = PaddingValues(top = 14.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Telegram Cloud",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = TelegramConfigProvider.maskedSummary(),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(label = connStatus.label, dotColor = OnlineGreen)
                }
            }

            // Connected Owner Account Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(TelegramBlue),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(readyState.displayName, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                Text(
                                    buildString {
                                        if (readyState.username.isNotBlank()) append("@${readyState.username} • ")
                                        append(readyState.phoneMasked)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(label = "Connected", dotColor = OnlineGreen)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { viewModel.reconnectTelegram() },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(16.dp)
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
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusDanger),
                                border = BorderStroke(1.dp, StatusDanger.copy(alpha = 0.45f))
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Logout")
                            }
                        }
                    }
                }
            }

            // Storage Backend Section
            item {
                SectionHeader(
                    title = "Storage Destination",
                    subtitle = "Use a private Telegram channel or your Saved Messages",
                    trailing = {
                        OutlinedButton(
                            onClick = { viewModel.refreshChannels() },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("telegram_load_channels_button")
                        ) { Text("Load Channels") }
                    }
                )
            }

            // Active Channel Card
            if (settings.connectedChannelId != 0L) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        border = BorderStroke(1.dp, OnlineGreen.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(OnlineGreen.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.CloudDone, contentDescription = null, tint = OnlineGreen)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(settings.connectedChannelTitle, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                                    Text(
                                        "Chat ID ${settings.connectedChannelId} • Verified write access",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Button(
                                onClick = { viewModel.rebuildLibraryFromChannel() },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("telegram_rebuild_index_button"),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Scan & Rebuild File Library")
                            }
                            restoreReport?.let { rep ->
                                Text(
                                    "Scanned ${rep.scannedMessages} msgs • +${rep.restoredRegularFiles} files • +${rep.restoredVaultItems} Vault",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = StatusSuccess
                                )
                            }
                        }
                    }
                }
            }

            // Quick Saved Messages Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.connectSavedMessages() },
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(TelegramBlue.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Bookmark, contentDescription = null, tint = TelegramBlue)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Use Saved Messages", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                            Text(
                                "Store cloud files in your personal Saved Messages chat",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Manual Private Channel Input
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = channelManualInput,
                        onValueChange = { channelManualInput = it },
                        label = { Text("Private Channel ID (-100...) or link") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { viewModel.connectChannelByInput(channelManualInput) },
                        enabled = !isBusy && channelManualInput.isNotBlank(),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.height(54.dp)
                    ) { Text("Connect") }
                }
            }

            items(channels, key = { it.chatId }) { ch ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.connectChannel(ch.chatId) },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(
                        1.dp,
                        if (settings.connectedChannelId == ch.chatId) TelegramBlue else MaterialTheme.colorScheme.outline
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(TelegramBlue.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.CloudSync, contentDescription = null, tint = TelegramBlue)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ch.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${if (ch.isPrivate) "Private channel" else "@${ch.username}"} • ${if (ch.canPostMessages) "Can Post" else "Read-Only"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (settings.connectedChannelId == ch.chatId) {
                            StatusPill(label = "Active", dotColor = OnlineGreen)
                        }
                    }
                }
            }

            item {
                InfoBannerCard(
                    icon = Icons.Default.Security,
                    title = "Privacy & Reinstall Recovery",
                    message = "Standard Telegram channels are not E2EE Secret Chats. Use Private Vault for AES-256-GCM encryption before upload. After reinstall, sign in with your phone number, reconnect the same channel, and tap 'Scan & Rebuild File Library'.",
                    accent = TelegramBlue
                )
            }
        }
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text("Log out of Telegram?") },
            text = { Text("This ends the TDLib session on this device. Your files remain safely stored in your Telegram account.") },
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
