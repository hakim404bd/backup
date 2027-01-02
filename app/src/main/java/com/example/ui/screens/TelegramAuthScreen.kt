package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.telephony.TelephonyManager
import android.widget.Toast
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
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
import java.util.Locale
import java.util.TimeZone

internal data class CountryDialOption(
    val isoCode: String,
    val flag: String,
    val dialCode: String,
    val countryName: String
)

internal val countryDialOptions = listOf(
    CountryDialOption("BD", "🇧🇩", "+880", "Bangladesh"),
    CountryDialOption("AE", "🇦🇪", "+971", "United Arab Emirates"),
    CountryDialOption("SA", "🇸🇦", "+966", "Saudi Arabia"),
    CountryDialOption("IN", "🇮🇳", "+91", "India"),
    CountryDialOption("PK", "🇵🇰", "+92", "Pakistan"),
    CountryDialOption("QA", "🇶🇦", "+974", "Qatar"),
    CountryDialOption("KW", "🇰🇼", "+965", "Kuwait"),
    CountryDialOption("OM", "🇴🇲", "+968", "Oman"),
    CountryDialOption("BH", "🇧🇭", "+973", "Bahrain"),
    CountryDialOption("MY", "🇲🇾", "+60", "Malaysia"),
    CountryDialOption("SG", "🇸🇬", "+65", "Singapore"),
    CountryDialOption("US", "🇺🇸", "+1", "United States"),
    CountryDialOption("GB", "🇬🇧", "+44", "United Kingdom"),
    CountryDialOption("CA", "🇨🇦", "+1", "Canada"),
    CountryDialOption("AU", "🇦🇺", "+61", "Australia"),
    CountryDialOption("DE", "🇩🇪", "+49", "Germany"),
    CountryDialOption("FR", "🇫🇷", "+33", "France"),
    CountryDialOption("IT", "🇮🇹", "+39", "Italy"),
    CountryDialOption("ES", "🇪🇸", "+34", "Spain"),
    CountryDialOption("NL", "🇳🇱", "+31", "Netherlands"),
    CountryDialOption("TR", "🇹🇷", "+90", "Turkey"),
    CountryDialOption("EG", "🇪🇬", "+20", "Egypt"),
    CountryDialOption("ID", "🇮🇩", "+62", "Indonesia"),
    CountryDialOption("PH", "🇵🇭", "+63", "Philippines"),
    CountryDialOption("TH", "🇹🇭", "+66", "Thailand"),
    CountryDialOption("VN", "🇻🇳", "+84", "Vietnam"),
    CountryDialOption("NP", "🇳🇵", "+977", "Nepal"),
    CountryDialOption("LK", "🇱🇰", "+94", "Sri Lanka"),
    CountryDialOption("JP", "🇯🇵", "+81", "Japan"),
    CountryDialOption("KR", "🇰🇷", "+82", "South Korea"),
    CountryDialOption("CN", "🇨🇳", "+86", "China"),
    CountryDialOption("HK", "🇭🇰", "+852", "Hong Kong"),
    CountryDialOption("TW", "🇹🇼", "+886", "Taiwan"),
    CountryDialOption("RU", "🇷🇺", "+7", "Russia"),
    CountryDialOption("UA", "🇺🇦", "+380", "Ukraine"),
    CountryDialOption("PL", "🇵🇱", "+48", "Poland"),
    CountryDialOption("SE", "🇸🇪", "+46", "Sweden"),
    CountryDialOption("NO", "🇳🇴", "+47", "Norway"),
    CountryDialOption("CH", "🇨🇭", "+41", "Switzerland"),
    CountryDialOption("AT", "🇦🇹", "+43", "Austria"),
    CountryDialOption("BE", "🇧🇪", "+32", "Belgium"),
    CountryDialOption("PT", "🇵🇹", "+351", "Portugal"),
    CountryDialOption("GR", "🇬🇷", "+30", "Greece"),
    CountryDialOption("IE", "🇮🇪", "+353", "Ireland"),
    CountryDialOption("NZ", "🇳🇿", "+64", "New Zealand"),
    CountryDialOption("BR", "🇧🇷", "+55", "Brazil"),
    CountryDialOption("MX", "🇲🇽", "+52", "Mexico"),
    CountryDialOption("AR", "🇦🇷", "+54", "Argentina"),
    CountryDialOption("CO", "🇨🇴", "+57", "Colombia"),
    CountryDialOption("ZA", "🇿🇦", "+27", "South Africa"),
    CountryDialOption("NG", "🇳🇬", "+234", "Nigeria"),
    CountryDialOption("KE", "🇰🇪", "+254", "Kenya"),
    CountryDialOption("MA", "🇲🇦", "+212", "Morocco"),
    CountryDialOption("IQ", "🇮🇶", "+964", "Iraq"),
    CountryDialOption("JO", "🇯🇴", "+962", "Jordan"),
    CountryDialOption("LB", "🇱🇧", "+961", "Lebanon")
)

private val timeZoneToIsoMap = mapOf(
    "Asia/Dhaka" to "BD",
    "Asia/Dacca" to "BD",
    "Asia/Dubai" to "AE",
    "Asia/Riyadh" to "SA",
    "Asia/Qatar" to "QA",
    "Asia/Kuwait" to "KW",
    "Asia/Muscat" to "OM",
    "Asia/Bahrain" to "BH",
    "Asia/Kolkata" to "IN",
    "Asia/Calcutta" to "IN",
    "Asia/Karachi" to "PK",
    "Asia/Kuala_Lumpur" to "MY",
    "Asia/Kuching" to "MY",
    "Asia/Singapore" to "SG",
    "Asia/Jakarta" to "ID",
    "Asia/Makassar" to "ID",
    "Asia/Manila" to "PH",
    "Asia/Bangkok" to "TH",
    "Asia/Ho_Chi_Minh" to "VN",
    "Asia/Saigon" to "VN",
    "Asia/Kathmandu" to "NP",
    "Asia/Katmandu" to "NP",
    "Asia/Colombo" to "LK",
    "Asia/Tokyo" to "JP",
    "Asia/Seoul" to "KR",
    "Asia/Shanghai" to "CN",
    "Asia/Hong_Kong" to "HK",
    "Asia/Taipei" to "TW",
    "Asia/Baghdad" to "IQ",
    "Asia/Amman" to "JO",
    "Asia/Beirut" to "LB",
    "Europe/London" to "GB",
    "Europe/Berlin" to "DE",
    "Europe/Paris" to "FR",
    "Europe/Rome" to "IT",
    "Europe/Madrid" to "ES",
    "Europe/Amsterdam" to "NL",
    "Europe/Istanbul" to "TR",
    "Asia/Istanbul" to "TR",
    "Africa/Cairo" to "EG",
    "Europe/Moscow" to "RU",
    "Europe/Kiev" to "UA",
    "Europe/Kyiv" to "UA",
    "Europe/Warsaw" to "PL",
    "Europe/Stockholm" to "SE",
    "Europe/Oslo" to "NO",
    "Europe/Zurich" to "CH",
    "Europe/Vienna" to "AT",
    "Europe/Brussels" to "BE",
    "Europe/Lisbon" to "PT",
    "Europe/Athens" to "GR",
    "Europe/Dublin" to "IE",
    "Australia/Sydney" to "AU",
    "Australia/Melbourne" to "AU",
    "Australia/Brisbane" to "AU",
    "Australia/Perth" to "AU",
    "Pacific/Auckland" to "NZ",
    "America/Toronto" to "CA",
    "America/Vancouver" to "CA",
    "America/New_York" to "US",
    "America/Chicago" to "US",
    "America/Denver" to "US",
    "America/Los_Angeles" to "US",
    "America/Sao_Paulo" to "BR",
    "America/Mexico_City" to "MX",
    "America/Argentina/Buenos_Aires" to "AR",
    "America/Bogota" to "CO",
    "Africa/Johannesburg" to "ZA",
    "Africa/Lagos" to "NG",
    "Africa/Nairobi" to "KE",
    "Africa/Casablanca" to "MA"
)

internal fun resolveCountryIndexFromHints(
    networkIso: String?,
    simIso: String?,
    timeZoneId: String?,
    localeCountry: String?
): Int {
    val candidates = buildList {
        networkIso?.trim()?.uppercase(Locale.US)?.takeIf { it.length == 2 }?.let { add(it) }
        simIso?.trim()?.uppercase(Locale.US)?.takeIf { it.length == 2 }?.let { add(it) }
        timeZoneId?.trim()?.let { tz -> timeZoneToIsoMap[tz]?.let { add(it) } }
        localeCountry?.trim()?.uppercase(Locale.US)?.takeIf { it.length == 2 }?.let { add(it) }
    }
    for (iso in candidates) {
        val idx = countryDialOptions.indexOfFirst { it.isoCode.equals(iso, ignoreCase = true) }
        if (idx >= 0) return idx
    }
    return 0
}

internal fun detectDefaultCountryIndex(context: Context): Int {
    val tm = runCatching {
        context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
    }.getOrNull()
    val networkIso = runCatching { tm?.networkCountryIso }.getOrNull()
    val simIso = runCatching { tm?.simCountryIso }.getOrNull()
    val timeZoneId = runCatching { TimeZone.getDefault().id }.getOrNull()
    val localeCountry = runCatching {
        context.resources.configuration.locales[0]?.country?.ifBlank { Locale.getDefault().country }
            ?: Locale.getDefault().country
    }.getOrElse { Locale.getDefault().country }
    return resolveCountryIndexFromHints(networkIso, simIso, timeZoneId, localeCountry)
}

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
 * Complete Telegram Authentication flow powered by official TDLib MTProto:
 * - Step 1: Welcome screen with Backups Masters preview, expandable About App card, and pinned CTA
 * - Step 2: Phone number entry with auto-detected country code, searchable picker, live TDLib status,
 *           in-app MissingCredentials setup, keyboard Enter submit, and pinned Send code + QR option
 * - Step 3: Live scannable QR code sign-in (`tg://login?token=...`) with 1-tap same-phone confirmation
 * - Step 4: OTP code entry with full message paste extraction, auto-submit, auto-clear on error, and resend timer
 * - Step 5: Two-step verification cloud password with visibility toggle and hint display
 * - Step 6: Unsupported auth state (unregistered number or email step) with safe return to phone entry
 */
@Composable
fun TelegramPhoneLoginFlow(
    viewModel: MainViewModel,
    showBackOnWelcome: Boolean = false,
    bottomContentPadding: androidx.compose.ui.unit.Dp = 24.dp,
    onNavigateBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val effectiveBottomPadding = if (isImeVisible) 12.dp else bottomContentPadding + 16.dp
    val authState by viewModel.telegramAuthState.collectAsStateWithLifecycle()
    val lastError by viewModel.telegramLastError.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var showPhoneStep by rememberSaveable { mutableStateOf(false) }
    var editingPhoneFromCode by rememberSaveable { mutableStateOf(false) }
    var aboutAppExpanded by rememberSaveable { mutableStateOf(false) }
    val detectedCountryIdx = remember { detectDefaultCountryIndex(context) }
    var selectedCountryIndex by rememberSaveable { mutableStateOf(detectedCountryIdx) }
    var countryDropdownOpen by remember { mutableStateOf(false) }
    var countrySearchQuery by remember { mutableStateOf("") }
    var phoneInput by rememberSaveable { mutableStateOf("") }
    var codeInput by rememberSaveable { mutableStateOf("") }
    var passwordInput by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var lastAutoSubmittedCode by rememberSaveable { mutableStateOf<String?>(null) }
    var apiIdInput by rememberSaveable { mutableStateOf("") }
    var apiHashInput by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.ensureTelegramInitialized()
    }

    LaunchedEffect(showPhoneStep) {
        if (showPhoneStep) {
            viewModel.ensureTelegramInitialized()
        }
    }

    LaunchedEffect(authState) {
        when (authState) {
            is TelegramAuthState.WaitingForQrConfirmation,
            is TelegramAuthState.WaitingForCode,
            is TelegramAuthState.WaitingForPassword,
            is TelegramAuthState.UnsupportedAuth -> {
                editingPhoneFromCode = false
                showPhoneStep = true
            }
            else -> Unit
        }
    }

    val selectedCountry = countryDialOptions.getOrElse(selectedCountryIndex) { countryDialOptions.first() }

    val effectiveStep = when (authState) {
        is TelegramAuthState.WaitingForQrConfirmation -> if (editingPhoneFromCode) 2 else 3
        is TelegramAuthState.WaitingForCode -> if (editingPhoneFromCode) 2 else 4
        is TelegramAuthState.WaitingForPassword -> 5
        is TelegramAuthState.UnsupportedAuth -> if (editingPhoneFromCode) 2 else 6
        else -> if (showPhoneStep) 2 else 1
    }

    BackHandler(enabled = effectiveStep == 2 && !showBackOnWelcome) {
        if (editingPhoneFromCode && authState is TelegramAuthState.WaitingForCode) {
            editingPhoneFromCode = false
        } else {
            showPhoneStep = false
        }
    }

    BackHandler(enabled = effectiveStep == 3) {
        viewModel.usePhoneFromQr()
    }

    BackHandler(enabled = effectiveStep == 4) {
        editingPhoneFromCode = true
        viewModel.clearTelegramError()
    }

    BackHandler(enabled = effectiveStep == 6) {
        showPhoneStep = true
        viewModel.startOverTelegramAuth()
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        when (effectiveStep) {
            1 -> {
                // Step 1: Welcome — Backups Masters brand lockup, 3-row drive preview, expandable About App, pinned CTA
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding()
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 440.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 24.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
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
                                }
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
                                Column {
                                    Text(
                                        text = "Backups Masters",
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 20.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = "Private Telegram Cloud Drive",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            WelcomeDrivePreviewCard()

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "Your files, kept in your own Telegram.",
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontSize = 30.sp,
                                        lineHeight = 36.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.6).sp
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "Everything you upload lives in a private channel or Saved Messages inside your account. Sign in with Telegram to start.",
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = 15.sp,
                                        lineHeight = 22.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // Welcome About Backups Masters Card
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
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
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Info,
                                                contentDescription = "About Backups Masters",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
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
                    }

                    // Pinned bottom Welcome CTA
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .padding(top = 8.dp, bottom = effectiveBottomPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 440.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    viewModel.clearTelegramError()
                                    viewModel.ensureTelegramInitialized()
                                    showPhoneStep = true
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .testTag("telegram_welcome_connect_button")
                            ) {
                                Text(
                                    text = "Sign in with Telegram",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                                Spacer(Modifier.width(10.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Send,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(19.dp)
                                        .rotate(-30f)
                                )
                            }
                            Text(
                                text = "Independent app, not affiliated with Telegram.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            2 -> {
                // Step 2: Phone Number Login with pinned Send code + QR option above keyboard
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
                            focusManager.clearFocus(force = true)
                            keyboardController?.hide()
                            editingPhoneFromCode = false
                            codeInput = ""
                            lastAutoSubmittedCode = null
                            val fullNumber = formatFullPhoneNumber(selectedCountry.dialCode, phoneInput)
                            viewModel.submitPhone(fullNumber)
                        }
                        isTdLibInitializing -> {
                            phoneValidationHint = "Telegram TDLib is still starting — wait a moment and try again."
                        }
                    }
                }

                AuthStepScaffold(
                    title = "Your phone number",
                    subtitle = "Enter the number on your Telegram account. Telegram will send a code there.",
                    bottomPadding = effectiveBottomPadding,
                    onBack = {
                        keyboardController?.hide()
                        if (editingPhoneFromCode && authState is TelegramAuthState.WaitingForCode) {
                            editingPhoneFromCode = false
                        } else {
                            showPhoneStep = false
                        }
                    },
                    backButtonTestTag = "telegram_phone_back_button",
                    primaryAction = {
                        AuthBusyButton(
                            label = if (isTdLibInitializing) "Connecting to Telegram…" else "Send code",
                            busy = isBusy || isTdLibInitializing,
                            enabled = canSubmitPhone,
                            onClick = triggerSendCode,
                            testTag = "telegram_send_code_button",
                            busyLabel = if (isTdLibInitializing) "Initializing Telegram…" else "Sending code…"
                        )
                    },
                    secondaryAction = {
                        TextButton(
                            onClick = {
                                keyboardController?.hide()
                                phoneValidationHint = null
                                viewModel.clearTelegramError()
                                viewModel.requestQrCode()
                            },
                            enabled = isTdLibReadyForPhone && !isBusy,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("telegram_use_qr_button")
                        ) {
                            Text(
                                text = "Sign in with a QR code instead",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                ) {
                    // Country Code Pill + Phone Number Outlined Field
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = {
                                focusManager.clearFocus(force = true)
                                keyboardController?.hide()
                                countrySearchQuery = ""
                                countryDropdownOpen = true
                            },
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

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = "${selectedCountry.countryName} (${selectedCountry.dialCode}) auto-selected — tap the code to change.",
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(10.dp))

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

                    // Inline validation or authentication error
                    if (authState !is TelegramAuthState.MissingCredentials) {
                        AuthFormError(message = phoneValidationHint ?: lastError)
                    } else if (!phoneValidationHint.isNullOrBlank()) {
                        AuthFormError(message = phoneValidationHint)
                    }

                    // Honest runtime status diagnostics (never fakes success)
                    when (val state = authState) {
                        is TelegramAuthState.MissingCredentials -> {
                            Spacer(Modifier.height(14.dp))
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("telegram_missing_credentials_card"),
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.55f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ErrorOutline,
                                            contentDescription = null,
                                            tint = StatusWarning,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = "Telegram API Credentials Required",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    OutlinedTextField(
                                        value = apiIdInput,
                                        onValueChange = { raw -> apiIdInput = raw.trim() },
                                        label = { Text("API ID (digits from my.telegram.org)") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Number,
                                            imeAction = ImeAction.Next
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("telegram_api_id_input")
                                    )
                                    OutlinedTextField(
                                        value = apiHashInput,
                                        onValueChange = { raw -> apiHashInput = raw.trim() },
                                        label = { Text("API Hash (32-char hex)") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Ascii,
                                            imeAction = ImeAction.Done
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onDone = {
                                                keyboardController?.hide()
                                                viewModel.saveTelegramApiCredentials(apiIdInput, apiHashInput)
                                            }
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("telegram_api_hash_input")
                                    )
                                    Button(
                                        onClick = {
                                            keyboardController?.hide()
                                            viewModel.saveTelegramApiCredentials(apiIdInput, apiHashInput)
                                        },
                                        enabled = apiIdInput.isNotBlank() && apiHashInput.isNotBlank(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("telegram_save_credentials_button")
                                    ) {
                                        Text("Save & Connect Telegram", style = MaterialTheme.typography.labelLarge)
                                    }
                                    AuthFormError(message = lastError)
                                }
                            }
                        }

                        is TelegramAuthState.NativeLibraryUnavailable -> {
                            Spacer(Modifier.height(14.dp))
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
                            Spacer(Modifier.height(14.dp))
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
                            Spacer(Modifier.height(14.dp))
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

                        else -> Unit
                    }
                }
            }

            3 -> {
                // Step 3: Live Scannable QR Code Sign-In (AuthorizationStateWaitOtherDeviceConfirmation)
                val qrState = authState as TelegramAuthState.WaitingForQrConfirmation
                AuthStepScaffold(
                    title = "Scan to sign in",
                    subtitle = "Open Telegram on another device → Settings → Devices → Link Desktop Device, then point it here.",
                    bottomPadding = effectiveBottomPadding,
                    onBack = { viewModel.usePhoneFromQr() },
                    primaryAction = {
                        AuthBusyButton(
                            label = "Confirm in Telegram on this phone",
                            busy = false,
                            enabled = qrState.link.isNotBlank(),
                            onClick = {
                                val opened = runCatching {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(qrState.link)).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(intent)
                                    true
                                }.getOrDefault(false)
                                if (!opened) {
                                    Toast.makeText(
                                        context,
                                        "Telegram isn't installed on this device.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            testTag = "telegram_qr_confirm_button"
                        )
                    },
                    secondaryAction = {
                        TextButton(
                            onClick = { viewModel.usePhoneFromQr() },
                            enabled = !isBusy,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("telegram_qr_use_phone_button")
                        ) {
                            Text("Use phone number instead")
                        }
                    }
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        QrCodeMatrixCanvas(data = qrState.link)
                        Text(
                            text = "The code refreshes by itself.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                    AuthFormError(message = lastError)
                }
            }

            4 -> {
                // Step 4: Verification Code Entry with full OTP paste auto-enter, auto-clear on error, and live resend timer
                val waitCode = authState as? TelegramAuthState.WaitingForCode
                val expectedCodeLength = (waitCode?.codeLength ?: 5).coerceIn(4, 8)
                val initialTimeout = (waitCode?.timeoutSeconds ?: 60).coerceAtLeast(0)
                var resendSecondsLeft by remember(waitCode?.phoneNumber, waitCode?.deliveryDescription, initialTimeout) {
                    mutableStateOf(initialTimeout)
                }

                LaunchedEffect(waitCode?.phoneNumber, waitCode?.deliveryDescription, initialTimeout) {
                    resendSecondsLeft = initialTimeout
                    while (resendSecondsLeft > 0) {
                        delay(1_000L)
                        resendSecondsLeft = (resendSecondsLeft - 1).coerceAtLeast(0)
                    }
                }

                // Auto-clear wrong OTP code when Telegram reports an error so user can immediately type/paste again
                LaunchedEffect(lastError) {
                    if (!lastError.isNullOrBlank()) {
                        codeInput = ""
                        lastAutoSubmittedCode = null
                    }
                }

                // Automatically submit as soon as a full OTP is typed or pasted (guarded against retry loops)
                LaunchedEffect(codeInput, isBusy, expectedCodeLength) {
                    if (!isBusy && codeInput.length == expectedCodeLength && codeInput != lastAutoSubmittedCode) {
                        focusManager.clearFocus(force = true)
                        keyboardController?.hide()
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
                    if (lastError != null && extracted.isNotEmpty()) viewModel.clearTelegramError()
                }

                val triggerVerifyCode = {
                    if (!isBusy && codeInput.length >= 4) {
                        focusManager.clearFocus(force = true)
                        keyboardController?.hide()
                        lastAutoSubmittedCode = codeInput
                        viewModel.submitCode(codeInput)
                    }
                }

                val deliverySubtitle = buildString {
                    append(
                        waitCode?.deliveryMessage
                            ?: "We sent a code to your Telegram app. Check the chat from \"Telegram\" on any device you're signed in on."
                    )
                    if (!waitCode?.phoneNumber.isNullOrBlank()) {
                        append(" (${waitCode.phoneNumber})")
                    }
                }

                AuthStepScaffold(
                    title = "Enter the code",
                    subtitle = deliverySubtitle,
                    bottomPadding = effectiveBottomPadding,
                    onBack = {
                        keyboardController?.hide()
                        editingPhoneFromCode = true
                        showPhoneStep = true
                        codeInput = ""
                        lastAutoSubmittedCode = null
                        viewModel.clearTelegramError()
                    },
                    backButtonTestTag = "telegram_code_back_button",
                    primaryAction = {
                        AuthBusyButton(
                            label = "Continue",
                            busy = isBusy,
                            enabled = codeInput.length >= 4,
                            onClick = triggerVerifyCode,
                            testTag = "telegram_verify_code_button",
                            busyLabel = "Verifying…"
                        )
                    },
                    secondaryAction = {
                        TextButton(
                            onClick = {
                                keyboardController?.hide()
                                editingPhoneFromCode = true
                                showPhoneStep = true
                                codeInput = ""
                                lastAutoSubmittedCode = null
                                viewModel.clearTelegramError()
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("telegram_change_phone_button")
                        ) {
                            Text("Wrong number? Change it")
                        }
                    }
                ) {
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = applyRawOtpInput,
                        label = { Text("Login code") },
                        placeholder = {
                            Text(
                                text = List(expectedCodeLength) { "•" }.joinToString(" "),
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center
                            )
                        },
                        textStyle = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 26.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 10.sp,
                            textAlign = TextAlign.Center,
                            fontFamily = MonoFontFamily
                        ),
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

                    AuthFormError(message = lastError)

                    if (waitCode?.hasNextType != false) {
                        Spacer(Modifier.height(14.dp))
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            if (resendSecondsLeft > 0) {
                                val mins = resendSecondsLeft / 60
                                val secs = (resendSecondsLeft % 60).toString().padStart(2, '0')
                                Text(
                                    text = "Send another way in $mins:$secs",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                TextButton(
                                    onClick = {
                                        lastAutoSubmittedCode = null
                                        viewModel.resendCode()
                                        resendSecondsLeft = 60
                                    },
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("telegram_resend_code_button")
                                ) {
                                    Text(
                                        text = "Didn't get it? Send another way",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            5 -> {
                // Step 5: Two-Step Verification Password
                val waitPass = authState as? TelegramAuthState.WaitingForPassword
                val triggerUnlock = {
                    if (!isBusy && passwordInput.isNotEmpty()) {
                        keyboardController?.hide()
                        viewModel.submitPassword(passwordInput)
                    }
                }

                AuthStepScaffold(
                    title = "Two-step verification",
                    subtitle = "Your account has a cloud password. Enter it to finish signing in.",
                    bottomPadding = effectiveBottomPadding,
                    onBack = null,
                    primaryAction = {
                        AuthBusyButton(
                            label = "Unlock",
                            busy = isBusy,
                            enabled = passwordInput.isNotEmpty(),
                            onClick = triggerUnlock,
                            testTag = "telegram_verify_password_button",
                            busyLabel = "Unlocking…"
                        )
                    },
                    secondaryAction = {
                        TextButton(
                            onClick = {
                                passwordInput = ""
                                passwordVisible = false
                                viewModel.startOverTelegramAuth()
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("telegram_wrong_account_button")
                        ) {
                            Text("Wrong account? Use another")
                        }
                    }
                ) {
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = {
                            passwordInput = it
                            if (lastError != null) viewModel.clearTelegramError()
                        },
                        label = { Text("Cloud password") },
                        visualTransformation = if (passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        supportingText = if (!waitPass?.passwordHint.isNullOrBlank()) {
                            { Text("Hint: ${waitPass.passwordHint}") }
                        } else {
                            null
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { passwordVisible = !passwordVisible },
                                modifier = Modifier.testTag("telegram_password_visibility_toggle")
                            ) {
                                Icon(
                                    imageVector = if (passwordVisible) {
                                        Icons.Default.VisibilityOff
                                    } else {
                                        Icons.Default.Visibility
                                    },
                                    contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                )
                            }
                        },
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

                    AuthFormError(message = lastError)
                }
            }

            else -> {
                // Step 6: Unsupported Auth (Unregistered phone number or email verification step)
                val unsupported = authState as? TelegramAuthState.UnsupportedAuth
                val isRegistration = unsupported?.isRegistration ?: true
                AuthStepScaffold(
                    title = if (isRegistration) "No Telegram account yet" else "Finish in Telegram",
                    subtitle = if (isRegistration) {
                        "This number isn't registered on Telegram. Create an account in the official Telegram app first, then come back to sign in."
                    } else {
                        "Telegram asked for an email verification step that this app doesn't handle. Complete it in the official Telegram app, then come back."
                    },
                    bottomPadding = effectiveBottomPadding,
                    onBack = {
                        showPhoneStep = true
                        viewModel.startOverTelegramAuth()
                    },
                    primaryAction = {
                        AuthBusyButton(
                            label = "Use a different number",
                            busy = isBusy,
                            enabled = true,
                            onClick = {
                                showPhoneStep = true
                                viewModel.startOverTelegramAuth()
                            },
                            testTag = "telegram_unsupported_change_number_button"
                        )
                    }
                ) {
                    AuthFormError(message = lastError)
                }
            }
        }
    }

    // Hoisted Country Picker Dialog (outside AuthStepScaffold/Row so focus & IME teardown remain clean)
    if (countryDropdownOpen) {
        val filteredCountries = remember(countrySearchQuery) {
            val q = countrySearchQuery.trim()
            if (q.isEmpty()) {
                countryDialOptions.withIndex().toList()
            } else {
                countryDialOptions.withIndex().filter { (_, opt) ->
                    opt.countryName.contains(q, ignoreCase = true) ||
                        opt.dialCode.contains(q, ignoreCase = true) ||
                        opt.isoCode.contains(q, ignoreCase = true)
                }
            }
        }
        AlertDialog(
            onDismissRequest = {
                keyboardController?.hide()
                countryDropdownOpen = false
            },
            title = { Text("Select Country", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = countrySearchQuery,
                        onValueChange = { countrySearchQuery = it },
                        placeholder = { Text("Search country or +code") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                    ) {
                        items(filteredCountries, key = { it.value.isoCode }) { indexed ->
                            val opt = indexed.value
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        keyboardController?.hide()
                                        selectedCountryIndex = indexed.index
                                        countryDropdownOpen = false
                                    }
                                    .padding(vertical = 12.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${opt.flag}  ${opt.countryName}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = opt.dialCode,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        keyboardController?.hide()
                        countryDropdownOpen = false
                    }
                ) {
                    Text("Close")
                }
            }
        )
    }
}

internal fun formatFullPhoneNumber(dialCode: String, rawPhone: String): String {
    val cleaned = rawPhone.trim().replace(" ", "").replace("-", "").replace("(", "").replace(")", "")
    if (cleaned.startsWith("+")) return cleaned
    val dialDigits = dialCode.removePrefix("+")
    val minExpectedTotal = if (dialDigits.length == 1) 11 else dialDigits.length + 7
    if (!cleaned.startsWith("0") &&
        dialDigits.isNotEmpty() &&
        cleaned.startsWith(dialDigits) &&
        cleaned.length >= minExpectedTotal
    ) {
        return "+$cleaned"
    }
    val localDigits = cleaned.trimStart('0')
    return "$dialCode$localDigits"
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
