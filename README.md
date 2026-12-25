<div align="center">

# ⚡ OpenStore Manager

**Non-Root Shizuku FOSS App Replacer, Hardware Telemetry, Private DNS Manager & AI Safe-Debloat Utility for Android**

[![Version](https://img.shields.io/badge/version-v1.0.0-FACC15?style=for-the-badge&labelColor=000000)](https://github.com/francisrozarioshovon-cell/OpenStoreManager/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-3DDC84?style=for-the-badge&logo=android&logoColor=white)](app/build.gradle.kts)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0%20%7C%20Compose%20M3-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](app/build.gradle.kts)
[![Shizuku](https://img.shields.io/badge/Shizuku-UID%202000%20(Non--Root)-000000?style=for-the-badge)](https://shizuku.rikka.app/)
[![License](https://img.shields.io/badge/License-MIT-blue?style=for-the-badge)](LICENSE)

[Download Latest APK](https://github.com/francisrozarioshovon-cell/OpenStoreManager/releases/latest) · [UI Showcase](#-ui-showcase) · [Features](#-features) · [Safety Architecture](#-safety-guardrails) · [Setup Guide](#-setup--shizuku) · [Build From Source](#%EF%B8%8F-building-from-source)

</div>

---

## ⚡ Overview

**OpenStore Manager** is an open-source Android developer utility built with **Kotlin** and **Jetpack Compose (Material 3)**. Inspired by high-contrast minimal developer tools (crisp white light mode, pitch-black AMOLED dark mode, `#FACC15` electric yellow accents, and monospace telemetry), it helps you replace proprietary OEM bloatware with curated open-source apps directly from **official GitHub Releases** — without requiring root access.

Privileged ADB-level (`UID 2000`) operations run through a dedicated **Shizuku `UserService`** (`IShellUserService.aidl`) with strict argument validation and a hardcoded **Bootloop Protection Blocklist**.

---

## 📸 UI Showcase

### 1. Hardware Telemetry Dashboard & OpenStore FOSS Directory
*AMOLED pitch-black surfaces with `#FACC15` electric yellow accents: live Shizuku UID 2000 status, RAM/Storage/Battery health readouts, and curated GitHub Release FOSS cards with automatic OEM stock equivalent detection.*

![OpenStore Manager Dashboard and OpenStore UI](docs/images/ui-dashboard-openstore.jpg)

### 2. Safe 6-Step Replace Pipeline & Net Manager (Private DNS / Ad Shield)
*Real-time SHA-256 checksum & VirusTotal v3 verification before silent Shizuku installation, alongside live Rx/Tx network throughput, TCP ping latency testing, AdBlocker shield, and one-click Private DNS switching.*

![OpenStore Manager Replace Pipeline and Net Manager UI](docs/images/ui-pipeline-netmanager.jpg)

### 3. Light & AMOLED Dark Themes — Keystore Vault & AI Safe-Debloat Advisor
*Crisp high-contrast Light mode Settings with Android Keystore-encrypted API keys and Gemini model picker, paired with the AI Safe-Debloat Advisor protected by the non-overridable hardcoded BootloopGuard.*

![OpenStore Manager Settings Light Mode and AI Safe-Debloat Advisor UI](docs/images/ui-settings-ai-advisor.jpg)

---

## ✨ Features

### 1. Dashboard — Live Hardware Telemetry
- **RAM:** Real-time used / free / total memory bar and utilization percentage.
- **Internal Storage:** Live used / free / total disk breakdown.
- **Battery Health:** Percentage, charging state, temperature (°C), voltage (mV), health status, and cycle count (via Android 14+ API or Shizuku `dumpsys battery` fallback).
- **Device Specs:** Manufacturer, model, SoC / CPU ABI, Android release, API level, security patch date, kernel version, and live **Shizuku service status badge** (`CONNECTED · UID 2000`, `AUTH REQUIRED`, `DISCONNECTED`, `NOT INSTALLED`).

### 2. OpenStore — Safe One-Click FOSS Replacement
Curated directory of verified FOSS Android apps sourced from [offa/android-foss](https://github.com/offa/android-foss) across **10 categories**:
- **Dialer / Phone** (`Fossify Phone`, `Koler`)
- **SMS / Messaging** (`Fossify SMS Messenger`, `QUIK SMS`)
- **Contacts** (`Fossify Contacts`, `Connect You`)
- **Keyboards** (`HeliBoard`, `FlorisBoard`)
- **File Manager** (`Material Files`, `Fossify File Manager`)
- **Music Player** (`Auxio`, `Gramophone`)
- **YouTube / Media** (`NewPipe`, `LibreTube`, `Next Player`)
- **Browser** (`Cromite`, `EinkBro`)
- **Gallery** (`Fossify Gallery`, `Aves Libre`)
- **Notes** (`Fossify Notes`, `Markor`)

**6-Step Live Replace Pipeline (Modal Bottom Sheet):**
1. **Fetch & Download** the latest `.apk` directly from official GitHub Releases with SHA-256 verification.
2. **VirusTotal v3 Scan** *(optional, when API key is configured)* — checks SHA-256 hash (or uploads APK ≤ 32 MB) and blocks installation on malicious/suspicious detections.
3. **Silent Install via Shizuku** — streams the APK directly into `pm install -r -S <bytes>` via `ParcelFileDescriptor` (with system `PackageInstaller` fallback if Shizuku is disconnected).
4. **Verify & Grant Permissions** — confirms the replacement package is installed and enabled via `PackageManager`, then grants required runtime permissions & `appops`.
5. **Default Role Assignment** — assigns `ROLE_DIALER`, `ROLE_SMS`, or `ROLE_BROWSER` via Shizuku (`cmd role add-role-holder`) or Android `RoleManager`.
6. **Non-Destructive OEM Cleanup & Restore** — safely disables (`pm disable-user --user 0`, default) or removes for user 0 (`pm uninstall -k --user 0`) without touching `/system`, recording a backup entry for one-tap **Restore**.

### 3. Net Manager — Speed, Private DNS & Ad-Blocking
- **Live Network Telemetry:** Active transport (Wi-Fi / Cellular / Ethernet), live Download / Upload throughput, TCP latency ping test (`1.1.1.1:443`), and active Private DNS readout.
- **One-Click Private DNS Switcher (Shizuku):** Instantly configure `private_dns_mode` and `private_dns_specifier` for:
  - **Cloudflare DNS** (`one.one.one.one`)
  - **OpenDNS** (`dns.opendns.com`)
  - **AdGuard DNS** (`dns.adguard-dns.com`)
  - **Quad9** (`dns.quad9.net`)
  - **Automatic** / **Off**
- **AdBlocker Shield Toggle:** Choose between zero-VPN **Private DNS (AdGuard DoT)** or lightweight **Local DNS VPN** (`LocalDnsVpnService`).

### 4. Settings — Encrypted Vault, AI Safe-Debloat Advisor & Backups
- **Android Keystore Vault:** Encrypts your **VirusTotal v3** and **Gemini** API keys at rest with a hardware-backed `AES-256-GCM` key.
- **AI Safe-Debloat Advisor (Gemini Interactions API v1):** Analyzes installed OEM/system packages using current Gemini models (`gemini-helium`, `gemini-4-neon`, `gemini-4-carbon`, `gemini-3.5-flash-lite`) and classifies them as *Safe to Replace*, *Safe to Disable*, *Caution*, or *Critical (Bootloop Risk)*.
- **Preferences & Backups:** System / Light / AMOLED Dark theme toggle, *"Disable instead of Uninstall (--user 0)"* safety switch, Shizuku status & setup link, and a one-tap **Restore Backup** list for all previously replaced OEM apps.

---

## 🛡️ Safety Guardrails

1. **Hardcoded Bootloop Protection Blocklist (`BootloopGuard`):** Core packages (`android`, `com.android.systemui`, `com.android.settings`, telephony, package installer, permission controller, WebView, network stack, launchers, Shizuku, etc.) are permanently locked and **cannot be overridden even by AI output**.
2. **Replacement-First Invariant:** Critical stock apps (Dialer, SMS, Contacts, Keyboards) cannot be disabled or removed until the replacement FOSS app is installed and verified via `PackageManager`.
3. **Zero Shell Injection (`CommandSanitizer`):** Every Shizuku command is strictly regex-validated and executed via `ProcessBuilder(argv)` — never `sh -c` string concatenation.
4. **Reversible `--user 0` Operations:** Never modifies `/system`, `/vendor`, or `/product`. Every disabled/uninstalled OEM app can be restored in one tap (`cmd package install-existing --user 0` + `pm enable`).

---

## 🚀 Setup & Shizuku

1. Install the latest APK from [Releases](https://github.com/francisrozarioshovon-cell/OpenStoreManager/releases/latest).
2. *(Recommended)* Install [Shizuku](https://shizuku.rikka.app/guide/setup/) and start it via **Wireless Debugging** (Android 11+) or **ADB**.
3. Open **OpenStore Manager** and tap **Authorize Shizuku** on the Dashboard banner.
4. *(Optional)* Open **Settings** to configure your **VirusTotal v3** API key (for pre-install APK scans) and **Gemini** API key (for the AI Safe-Debloat Advisor).

---

## 🛠️ Building From Source

**Prerequisites:** JDK 17+, Android SDK (`compileSdk 35`, `build-tools 35.0.0`).

```bash
git clone https://github.com/francisrozarioshovon-cell/OpenStoreManager.git
cd OpenStoreManager

# Run unit tests (BootloopGuard, CommandSanitizer, FossCatalog, VirusTotal & Gemini parsers)
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug
```

Output APK: `app/build/outputs/apk/debug/app-debug.apk`

---

## 📚 Project Docs for Contributors & AI Agents
- [memory.md](memory.md) — Architecture decisions, package structure, Shizuku IPC details, and API schemas.
- [skill.md](skill.md) — Engineering conventions, safe-debloat checklist, and recipes for adding FOSS apps, DNS providers, or Shizuku operations.
- [CONTRIBUTING.md](CONTRIBUTING.md) & [SECURITY.md](SECURITY.md)

## 🙏 Acknowledgments
- Curated FOSS app metadata inspired by [offa/android-foss](https://github.com/offa/android-foss).
- Privileged non-root execution powered by [RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku).
