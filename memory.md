# OpenStore Manager — Architecture & Continuity Memory (`memory.md`)

> Living technical reference for developers and AI agents continuing work on **OpenStore Manager**.

## 1. Project Overview
- **Application Name:** OpenStore Manager
- **Application ID:** `com.openstore.manager`
- **Target Platform:** Android 8.0+ (`minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`)
- **Language & UI:** Kotlin 2.0, Jetpack Compose (Material 3), Navigation Compose, Coroutines & StateFlow
- **Architecture:** MVVM + Clean Architecture with manual dependency container (`AppContainer` in `OpenStoreApplication`) for fast build times, zero kapt/KSP overhead, and straightforward unit testing.
- **Visual Direction:** Inspired by [locallyuncensored.com](https://locallyuncensored.com/) — high-contrast minimal developer utility.
  - **Light Mode:** `#FFFFFF` canvas, `#F7F7F7` surface, `#0A0A0A` ink, `#111111`/`#E2E2E2` crisp 1dp borders, `#FACC15` / `#FFD000` electric amber-yellow accents.
  - **Dark Mode (AMOLED):** `#000000` pitch-black canvas, `#0D0D0D` surface, `#FFFFFF` high-contrast ink, `#262626` crisp 1dp borders, `#FACC15` electric yellow accents.
  - **Typography:** Tight geometric sans-serif headers + monospace (`FontFamily.Monospace`) for telemetry readouts, SHA-256 digests, package IDs, DNS hostnames, versions, and latency.

---

## 2. Package Structure (`com.openstore.manager`)

```text
app/src/main/
├── aidl/com/openstore/manager/shizuku/
│   └── IShellUserService.aidl         # AIDL contract for UID 2000 Shizuku UserService
└── java/com/openstore/manager/
    ├── OpenStoreApplication.kt        # Application class & AppContainer DI graph
    ├── MainActivity.kt                # Single-activity Compose host + theme & role launcher
    ├── core/
    │   ├── safety/
    │   │   ├── BootloopGuard.kt       # Hardcoded non-overridable blocklist & pre-removal invariants
    │   │   └── CommandSanitizer.kt    # Strict parameter regex validation & argv-only builders
    │   └── theme/
    │       ├── Color.kt               # Light & AMOLED Dark high-contrast palettes
    │       ├── Type.kt                # Sans + Monospace developer typography scale
    │       └── Theme.kt               # Material 3 OpenStoreTheme with System/Light/Dark support
    ├── data/
    │   ├── catalog/
    │   │   └── FossCatalog.kt         # Curated offa/android-foss catalog across 10 categories
    │   ├── local/
    │   │   ├── PreferencesRepository.kt # DataStore prefs (theme, safety switches, restore backups)
    │   │   └── SecureKeyStore.kt      # Android Keystore AES-256-GCM encrypted API key storage
    │   ├── remote/
    │   │   ├── GitHubApiService.kt    # GitHub Releases API + streaming APK downloader + SHA-256
    │   │   ├── VirusTotalApiService.kt# VirusTotal v3 hash lookup, upload & analysis polling
    │   │   └── GeminiApiService.kt    # Gemini Interactions v1 REST API client
    │   ├── shizuku/
    │   │   ├── ShellUserService.kt    # Privileged UserService executing ProcessBuilder(argv)
    │   │   ├── ShizukuManager.kt      # Binder lifecycle, permission flow & typed ADB operations
    │   │   └── ShizukuModels.kt       # Connection state & command result models
    │   ├── telemetry/
    │   │   ├── DeviceTelemetryRepository.kt  # Live RAM, Storage, Battery, Device Specs
    │   │   └── NetworkTelemetryRepository.kt # Network type, Rx/Tx speed, TCP ping, active DNS
    │   └── vpn/
    │       └── LocalDnsVpnService.kt  # Lightweight local VpnService DNS ad-block stub/controller
    ├── domain/
    │   ├── model/
    │   │   └── DomainModels.kt        # Shared domain entities (FossApp, DnsProvider, DebloatVerdict, etc.)
    │   └── usecase/
    │       ├── ReplaceAppPipelineUseCase.kt  # Safe 6-step one-click FOSS replacement pipeline
    │       └── AnalyzePackageSafetyUseCase.kt# Gemini AI Safe-Debloat Advisor + BootloopGuard lock
    └── ui/
        ├── components/
        │   └── DeveloperComponents.kt # DevCard, StatusPill, MetricBar, ShizukuStatusBanner
        ├── navigation/
        │   └── OpenStoreNavHost.kt    # 4-tab Bottom Bar navigation (Dashboard/OpenStore/Net/Settings)
        ├── dashboard/
        │   ├── DashboardScreen.kt
        │   └── DashboardViewModel.kt
        ├── openstore/
        │   ├── OpenStoreScreen.kt
        │   ├── OpenStoreViewModel.kt
        │   └── ReplacePipelineSheet.kt
        ├── netmanager/
        │   ├── NetManagerScreen.kt
        │   └── NetManagerViewModel.kt
        └── settings/
            ├── SettingsScreen.kt
            ├── SettingsViewModel.kt
            └── AiDebloatAdvisorSheet.kt
```

---

## 3. Shizuku Privileged Access Workflow (UID 2000)

- **Libraries:** `dev.rikka.shizuku:api:13.1.5` and `dev.rikka.shizuku:provider:13.1.5`.
- **Provider Registration:** `rikka.shizuku.ShizukuProvider` is registered in `AndroidManifest.xml` with `${applicationId}.shizuku` authority.
- **Lifecycle:**
  1. `ShizukuManager` attaches `OnBinderReceivedListener` (sticky), `OnBinderDeadListener`, and `OnRequestPermissionResultListener`.
  2. Runtime checks differentiate: `NotInstalled`, `NotRunning`, `PermissionRequired`, `Connected(uid, version, serviceBound)`, and `BinderDead`.
  3. Once authorized (`Shizuku.checkSelfPermission() == PERMISSION_GRANTED`), `Shizuku.bindUserService(...)` binds `ShellUserService` in a standalone process running under Shizuku's UID (`2000` for ADB wireless/USB debugging, `0` if rooted).
- **Command Execution Model:**
  - `ShellUserService.exec(argv: Array<String>)` passes `argv` directly into `ProcessBuilder(argv.toList())` — **never** `sh -c` with concatenated strings.
  - All arguments are pre-validated by `CommandSanitizer` before crossing IPC.
  - Silent APK installation uses `execWithFileInput(arrayOf("pm", "install", "-r", "-S", sizeBytes.toString()), fd)` via `ParcelFileDescriptor` streaming so UID 2000 does not require direct read permissions inside `/data/data/com.openstore.manager/cache`.
- **Graceful Fallback:**
  - If Shizuku is disconnected or unauthorized, UI renders an actionable status banner with "Request Permission" / "Install Shizuku" actions.
  - Non-privileged features (Dashboard telemetry, GitHub browsing, APK download, VirusTotal scanning, AI Safe-Debloat Advisor, system `RoleManager` prompt, standard Android installer intent) remain functional.

---

## 4. External API Schemas

### 4.1 GitHub Releases API
- **Endpoint:** `GET https://api.github.com/repos/{owner}/{repo}/releases/latest`
- **Headers:** `Accept: application/vnd.github+json`, `User-Agent: OpenStoreManager-Android/1.0`
- **Key Response Fields:** `tag_name`, `name`, `published_at`, `html_url`, `body`, `assets[]` (`name`, `browser_download_url`, `size`, `content_type`, `digest`).
- **Asset Selection:** Matches `.apk` assets preferring device ABI (`arm64-v8a` / `universal` / `foss` / `release`), skipping `.asc`, `.sig`, `debug`, or `wear` APKs.
- **Integrity Verification:** Computes local SHA-256 while streaming to disk; compares against GitHub's `asset.digest` (`sha256:...`), companion `.sha256` asset, or SHA-256 hex strings published in release notes when present.
- **Rate Limits:** Inspects `X-RateLimit-Remaining` and `X-RateLimit-Reset` on HTTP 403/429 and surfaces clear inline countdown messages.

### 4.2 VirusTotal v3 API
- **Base URL:** `https://www.virustotal.com/api/v3/`
- **Auth Header:** `x-apikey: <encrypted-vt-key>`
- **Workflow:**
  1. `GET files/{sha256}` — instant lookup without uploading large APKs.
  2. If `404 Not Found` and APK size ≤ 32 MB: `POST files` (multipart form upload) → returns `data.id`, then poll `GET analyses/{id}` until `status == "completed"`.
  3. Verdict extraction from `data.attributes.last_analysis_stats` (`malicious`, `suspicious`, `harmless`, `undetected`).
  4. **Test Key:** `GET files/44d88612fea8a8f36de82e1278abb02f` (EICAR known hash) — verifies HTTP 200/404 vs HTTP 401 (`WrongCredentialsError`) or HTTP 429 (`QuotaExceededError`).

### 4.3 Gemini Interactions API (v1)
- **Endpoint:** `POST https://generativelanguage.googleapis.com/v1/interactions`
- **Auth Header:** `x-goog-api-key: <encrypted-gemini-key>`
- **Supported Current Models:**
  - `gemini-helium` (default — fast, token-efficient)
  - `gemini-4-neon` (frontier intelligence, fast completion)
  - `gemini-4-carbon` (strongest frontier reasoning & security auditing)
  - `gemini-3.5-flash-lite` (fastest, lowest cost)
- **Request Payload:**
  ```json
  {
    "model": "gemini-helium",
    "system_instruction": "Android system package debloat safety advisor...",
    "input": "Analyze package: com.samsung.android.bixby.agent ...",
    "store": false
  }
  ```
- **Response Parsing:** Reads trailing `steps[]` where `type == "model_output"`, concatenates `content[]` items with `type == "text"`, extracts strict JSON payload `{ "risk": "SAFE_TO_REPLACE | SAFE_TO_DISABLE | CAUTION | CRITICAL_BOOTLOOP_RISK", "summary": "...", "dependencies": [...], "recommendation": "..." }`, and **unconditionally passes the result through `BootloopGuard.enforceOnVerdict(...)`**.

---

## 5. Safety Guardrails

1. **Hardcoded Bootloop Protection Blocklist (`BootloopGuard.CRITICAL_BLOCKLIST`):**
   - Immutable set covering `android`, `com.android.systemui`, `com.android.settings`, `com.android.providers.settings`, `com.android.phone`, `com.android.server.telecom`, `com.android.packageinstaller`, `com.google.android.packageinstaller`, `com.android.permissioncontroller`, `com.google.android.permissioncontroller`, `com.android.keychain`, `com.android.shell`, `com.android.webview`, `com.google.android.webview`, `com.android.externalstorage`, `com.android.providers.media`, `com.android.providers.media.module`, `com.android.networkstack`, `com.android.resolv`, `com.android.inputdevices`, `com.android.bluetooth`, `com.android.se`, `com.android.nfc`, and critical OS framework prefixes.
   - Cannot be bypassed by user toggles or Gemini AI output.
2. **Replacement-First Invariant:**
   - Stock critical-category apps (Dialer, SMS, Launcher, Keyboard, Contacts) can **never** be disabled or uninstalled until the replacement FOSS package is confirmed installed & enabled via `PackageManager`.
3. **Non-Destructive User-0 Removal & Restore:**
   - Never touches `/system` or `/product` partitions.
   - Defaults to `pm disable-user --user 0 <pkg>` (configurable in Settings vs `pm uninstall -k --user 0 <pkg>`).
   - Every removed/disabled stock package is recorded in DataStore (`ReplacedPackageRecord`) and restorable in one tap via `cmd package install-existing --user 0 <pkg>` + `pm enable --user 0 <pkg>`.
4. **Strict Parameterization:**
   - Zero raw shell interpolation; `CommandSanitizer` validates package names, permissions, roles, and DNS hostnames with strict allowlist regexes.
5. **Encrypted Secret Storage:**
   - VirusTotal and Gemini API keys are encrypted with an Android Keystore `AES/GCM/NoPadding` key (`OpenStoreApiMasterKey`) and never logged to Logcat.

---

## 6. Current Implementation State
- [x] Architecture & Continuity Memory (`memory.md`) created and updated.
- [x] Developer & AI Skill Playbook (`skill.md`) created.
- [x] Gradle project scaffold, version catalog, wrapper, AIDL (`IShellUserService.aidl`), and `AndroidManifest.xml`.
- [x] Core Material 3 theme (Light & AMOLED Dark), `BootloopGuard`, `CommandSanitizer`, and Shizuku `UserService` stack (`ShellUserService` + `ShizukuManager`).
- [x] Networking (GitHub Releases + SHA-256, VirusTotal v3, Gemini Interactions v1), DataStore, Android Keystore AES-256-GCM vault, Hardware/Network Telemetry, `offa/android-foss` Catalog (10 categories), and `LocalDnsVpnService`.
- [x] 4-tab Jetpack Compose Material 3 UI (`DashboardScreen`, `OpenStoreScreen` + 6-step `ReplacePipelineSheet`, `NetManagerScreen`, `SettingsScreen` + `AiDebloatAdvisorSheet`).
- [x] JVM unit test suite (`BootloopGuardTest`, `CommandSanitizerTest`, `FossCatalogTest`, `RemoteApisTest`) passing via `testDebugUnitTest` and debug APK built via `assembleDebug`.
