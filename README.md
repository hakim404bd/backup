# BACKUPS MASTERS

**Developed by HAKIM404BD**  
**Application ID:** `com.hakim404bd.backupmasters`  
**Edition:** Private Personal Native Android Application (Zero Ads • Zero SaaS • Zero Analytics)

---

## 1. Architecture & Technology Stack

Backups Masters is a native Android Kotlin + Jetpack Compose application architected with MVVM / Clean Architecture and manual dependency injection (`AppContainer`):

| Component | Technology / Version |
|---|---|
| Language & UI | Kotlin `2.4.21`, Jetpack Compose BOM `2026.06.01`, Material 3 |
| Navigation | Navigation Compose `2.8.9` with `@Serializable` type-safe routes |
| Telegram Transport | Official Telegram MTProto via TDLib (`io.github.tdlib-android:core:0.1.6` — `org.drinkless.tdlib.Client` / `TdApi`) |
| Local Database | Room `2.7.0` with KSP (`2.3.14`) |
| Preferences | Jetpack DataStore Preferences `1.1.7` |
| Background Backup | AndroidX WorkManager `2.10.1` |
| Encryption & Auth | Streaming AES-256-GCM, Android Keystore, PBKDF2-HMAC-SHA256, AndroidX BiometricPrompt `1.1.0` |
| Media Player | AndroidX Media3 ExoPlayer & MediaSession `1.6.1` |
| Storage Access | Zero-permission Android Photo Picker + SAF (`androidx.documentfile:1.1.0`) |
| Fonts | Local bundled Google Fonts (`Space Grotesk`, `Inter`, `JetBrains Mono`) |

---

## 2. Telegram API Configuration (Secrets Management)

**NEVER commit real Telegram API secrets to GitHub or hardcode `TELEGRAM_API_HASH` in Kotlin source files.**

### In Google AI Studio
1. Open the **Secrets panel** in AI Studio.
2. Add:
   - `TELEGRAM_API_ID` — your numeric API ID from [https://my.telegram.org](https://my.telegram.org)
   - `TELEGRAM_API_HASH` — your 32-character hex API Hash from [https://my.telegram.org](https://my.telegram.org)

### In Local Android Studio
1. Copy `.env.example` to `.env` (already excluded by `.gitignore`):
   ```properties
   TELEGRAM_API_ID=YOUR_NUMERIC_API_ID
   TELEGRAM_API_HASH=YOUR_32_CHAR_HEX_API_HASH
   ```
2. The Secrets Gradle Plugin injects these values into `BuildConfig.TELEGRAM_API_ID` and `BuildConfig.TELEGRAM_API_HASH` at build time.
3. `RedactingLogger` strips 32–64 char hex strings, phone numbers, PINs, OTPs, and recovery keys from diagnostic logs.

> **Security Warning — APK Decompilation Risk:** Credentials compiled into an Android APK via `BuildConfig` can potentially be extracted if the APK is decompiled. Because Backups Masters is for personal use only, **keep your compiled APK private and never distribute it publicly**.

---

## 3. TDLib / MTProto & NDK Setup

Backups Masters uses official Telegram MTProto through **TDLib** (`io.github.tdlib-android:core:0.1.6`), which bundles prebuilt 16 KB page-aligned native binaries (`libtdjson.so` / `libtdjni.so`) for `arm64-v8a`, `armeabi-v7a`, `x86_64`, and `x86`. No manual NDK build is required for standard Android Studio builds.

If you prefer compiling TDLib from C++ source with Android NDK:
1. Follow the official TDLib build generator at [https://tdlib.github.io/td/build.html?language=Java](https://tdlib.github.io/td/build.html?language=Java).
2. Place compiled `libtdjni.so` binaries into `app/src/main/jniLibs/<abi>/`.
3. Replace `implementation(libs.tdlib.android.core)` with your local TDLib Java AAR/module; `TdLibTelegramGateway` calls standard `org.drinkless.tdlib.Client` and `org.drinkless.tdlib.TdApi`.

Session files are stored strictly inside app-private `context.filesDir/tdlib_private/` (`android:allowBackup="false"`).

---

## 4. Private Telegram Channel Storage

Telegram does not expose a POSIX filesystem. Backups Masters maintains a reliable local Room index synchronized with structured JSON metadata captions (`BM_META_V1:{...}`) attached to each uploaded Telegram document:
- App-managed folder mapping (`Photos`, `Videos`, `Music & Audio`, `Documents`, `Archives & APKs`, `Downloads`, `WhatsApp Media`, `Root Backups`, and custom folders)
- Streaming SHA-256 checksums for duplicate detection (64 KB buffer — never loads large files into RAM)
- Telegram Chat ID, Message ID, local File ID, and Remote File ID

> **Privacy Note:** A private Telegram channel is cloud-stored by Telegram and is **not** Secret Chat end-to-end encrypted. Use **Private Vault** for client-side AES-256-GCM encryption before upload.

---

## 5. Private Vault & Recovery Key Documentation

- **Encryption:** Streaming 64 KB chunked **AES-256-GCM** (`BMV1` container format) with unique per-chunk derived nonces and authenticated AAD (`magic + chunkIndex + isFinal`) to prevent tampering, reordering, or truncation.
- **Key Protection:** A randomly generated 256-bit Data Encryption Key (DEK) is wrapped using a hardware-backed **Android Keystore** AES-256-GCM Key Encryption Key (`backups_masters_vault_kek_v1`). Neither plaintext keys nor plaintext PINs are ever stored in Room or DataStore.
- **PIN & Biometrics:** Custom 4–12 digit Vault PIN hashed with salted **PBKDF2WithHmacSHA256** (120,000 iterations) + Android `BiometricPrompt`.
- **Auto-Lock:** Locks automatically on app background (`ON_STOP`), `ACTION_SCREEN_OFF`, idle timeout, or manual Lock button, zeroing the in-memory DEK and wiping temporary decrypted cache files.
- **Auto Backup Exclusion:** Private Vault directories and `.bmv` files are strictly excluded from ordinary Auto Backup.

> **Critical Recovery Warning:** Android Keystore keys and Telegram sessions **do not survive app uninstall or factory reset**. Export and store your checksummed Base32 **Recovery Key** safely offline. Losing all recovery material makes encrypted Vault backups permanently unrecoverable.

---

## 6. Root Backup Documentation (APatch / Magisk / KernelSU / KernelSU Next)

Backups Masters supports three backup modes:
1. **Standard Backup** (scoped SAF folders & selected files — works on all devices without root)
2. **Root Backup** (owner-selected accessible root directories)
3. **Full Selected Backup** (combines Standard & Root rules)

Root safeguards strictly enforced in `RootManager`:
- Detects **APatch** (owner's primary), **Magisk**, **KernelSU**, and **KernelSU Next**.
- Superuser permission (`su -c id`) is requested **only on explicit owner action**.
- **SELinux is never bypassed or set to permissive.**
- Boot, modem, radio firmware, bootloader, `/dev/block`, `/system`, `/vendor`, `/proc`, and `/sys` paths are hard-blocked.
- Inaccessible or SELinux-denied paths are reported clearly in Backup Reports.
- Uploaded `.apk` files are never executed automatically.

---

## 7. Reinstallation & Full Recovery Procedure

1. Reinstall **Backups Masters** (`com.hakim404bd.backupmasters`).
2. Open **Settings → Telegram → Account & Private Channel** and sign in with your personal Telegram account.
3. Reconnect the same private Telegram channel.
4. Tap **Scan Channel & Rebuild File Library** (`ChannelRestoreEngine`) to scan channel messages and restore folders, file metadata, and Vault references into Room.
5. Open **Private Vault → Restore with Recovery Key**, enter your saved checksummed Recovery Key, and set a new local PIN.
6. Re-enable Auto Backup folder rules under **Upload → Auto Backup**.

---

## 8. Building & Testing in Android Studio / CLI

### Run Unit & Robolectric Tests
```bash
./gradlew :app:testDebugUnitTest
```

### Build Debug APK
```bash
./gradlew :app:assembleDebug
```
**Output location:** `app/build/outputs/apk/debug/app-debug.apk`

### Build Release APK
Configure your release signing environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) and run:
```bash
./gradlew :app:assembleRelease
```
**Output location:** `app/build/outputs/apk/release/app-release.apk`
