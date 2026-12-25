# OpenStore Manager — Engineering Skill & Playbook (`skill.md`)

> Reusable coding rules, conventions, safe-debloat checklist, and step-by-step extension recipes for OpenStore Manager.

---

## 1. Coding Rules & Conventions

1. **Architecture & Unidirectional Data Flow**
   - Every screen owns a single immutable `UiState` data class exposed as `StateFlow<UiState>` from its `ViewModel`.
   - Composables receive state and lambdas; never call Retrofit, DataStore, or `ShizukuManager` directly from `@Composable` functions.
   - Long-running operations (APK downloads, VirusTotal scans, Shizuku installs, ping tests, Gemini queries) run on `Dispatchers.IO` inside repositories/use cases with cooperative cancellation.
2. **Visual Language (Locally Uncensored Developer Aesthetic)**
   - Use crisp `1.dp` card borders (`MaterialTheme.colorScheme.outline`) and tight corner radii (`8.dp`–`12.dp`) instead of soft drop shadows.
   - Light mode: `#FFFFFF` background, `#F7F7F7` cards, `#0A0A0A` text, `#FACC15` accent.
   - Dark mode: `#000000` AMOLED background, `#0D0D0D` cards, `#FFFFFF` text, `#FACC15` accent.
   - Use `DeveloperTypography.mono*` (`FontFamily.Monospace`) for package IDs, SHA-256 hashes, version tags, RAM/storage numbers, DNS hostnames, and latency figures.
   - Prefer concise inline status banners and progress steps over blocking dialogs whenever possible.
3. **Security & Zero-Injection Rule**
   - **Never** run `Runtime.getRuntime().exec(String)` or `sh -c "<interpolated string>"`.
   - Always pass explicit `Array<String>` / `List<String>` argument arrays to `ShellUserService.exec(argv)` after validating each argument with `CommandSanitizer`.
   - Never print API keys in Logcat, crash reports, or UI error toasts. Always redact keys before formatting HTTP errors.
4. **Gemini API Compliance**
   - Always call the modern Interactions API (`POST https://generativelanguage.googleapis.com/v1/interactions`) with current models (`gemini-helium`, `gemini-4-neon`, `gemini-4-carbon`, `gemini-3.5-flash-lite`).
   - Never use deprecated `gemini-1.5-*`, `gemini-2.0-*`, or `gemini-2.5-*` model identifiers.
   - Always pass AI debloat outputs through `BootloopGuard.enforceOnVerdict(...)` before presenting them to the user.

---

## 2. Safe-Debloat Checklist

Before any stock/OEM package is disabled or removed for `--user 0`, verify every item below:

- [ ] **Blocklist Check:** `BootloopGuard.isCriticalSystemPackage(stockPkg)` returns `false`.
- [ ] **Exact Package Validation:** `CommandSanitizer.isValidPackageName(stockPkg)` returns `true`.
- [ ] **Replacement Verified (Critical Categories):** For Dialer, SMS, Launcher, Keyboard, and Contacts, verify `replacementPkg` is installed, enabled, and queryable via `PackageManager` BEFORE touching `stockPkg`.
- [ ] **Integrity & Malware Gate:** Downloaded APK SHA-256 is computed; if a VirusTotal API key is configured and Auto-Scan is enabled, scan finishes with `malicious == 0 && suspicious == 0` (or explicit user override after viewing the detection warning).
- [ ] **Role & Permission Handoff:** Required permissions (`pm grant` / `appops`) are granted and default role (`cmd role add-role-holder` or `RoleManager` prompt) is requested before disabling the OEM app.
- [ ] **Reversible Operation Only:** Use `pm disable-user --user 0 <pkg>` (default safe mode) or `pm uninstall -k --user 0 <pkg>`. **Never** delete APKs from `/system`, `/vendor`, or `/product`.
- [ ] **Restore Record Persisted:** Save `ReplacedPackageRecord` to DataStore so Settings → Restore Backup and the OpenStore card can restore the OEM package via `cmd package install-existing --user 0 <pkg>` and `pm enable --user 0 <pkg>`.

---

## 3. Step-by-Step Extension Guides

### 3.1 How to Add a New FOSS App Category (or App)
1. **Verify Source:** Confirm the app is listed in `offa/android-foss` (or verified FOSS repo) and publishes signed `.apk` binaries on official **GitHub Releases**.
2. **Add Category Enum (if new):**
   - Open `app/src/main/java/com/openstore/manager/domain/model/DomainModels.kt`.
   - Add a value to `FossCategory` with `displayName`, `requiresReplacementBeforeRemoval`, and optional `androidRole` (e.g., `RoleManager.ROLE_BROWSER`).
3. **Register Curated App Entry:**
   - Open `app/src/main/java/com/openstore/manager/data/catalog/FossCatalog.kt`.
   - Add a `FossAppEntry` with:
     - `id`, `name`, `category`, `packageName` (exact `applicationId` of the GitHub release build)
     - `githubOwner`, `githubRepo`
     - `shortDescription`, `license`
     - `stockEquivalents`: list of known OEM/Google stock package names (never include any package in `BootloopGuard.CRITICAL_BLOCKLIST`)
     - `requiredPermissions`: runtime permissions to grant via Shizuku (`pm grant`)
     - `specialAppOps`: optional appops (e.g. `MANAGE_EXTERNAL_STORAGE`)
     - `preferredAssetRegex`: regex prioritizing universal/arm64 release APKs (excluding debug/play/wear flavors)
4. **Test:** Add/update assertions in `FossCatalogTest.kt` to verify valid `owner/repo`, valid `packageName`, and zero overlap with `BootloopGuard.CRITICAL_BLOCKLIST`.

### 3.2 How to Add a New Private DNS Provider
1. **Define Provider:**
   - Open `app/src/main/java/com/openstore/manager/domain/model/DomainModels.kt`.
   - Add a `DnsPreset` entry to `DnsPresets.ALL` with `id`, `name`, `hostname` (TLS DoT hostname, e.g., `dns.quad9.net`), `mode = PrivateDnsMode.HOSTNAME`, `blocksAds`, `blocksMalware`, and `description`.
2. **Validate Hostname:**
   - Ensure `CommandSanitizer.isValidDnsHostname(preset.hostname)` returns `true` (ASCII letters, digits, hyphens, dots; max 253 chars; no whitespace or shell metacharacters).
3. **Wire AdBlocker Option (if ad-blocking):**
   - If the provider blocks ads/trackers, set `blocksAds = true` so `NetManagerViewModel` can offer it under the AdBlocker DNS mode.
4. **Verify UI & Shizuku Command:**
   - `ShizukuManager.setPrivateDns(...)` invokes:
     - `["settings", "put", "global", "private_dns_mode", "hostname"]`
     - `["settings", "put", "global", "private_dns_specifier", hostname]`
   - Add a test case in `CommandSanitizerTest.kt`.

### 3.3 How to Add a New Shizuku Operation
1. **Validate Inputs First:**
   - Add or reuse a strict validator in `CommandSanitizer.kt`. Reject invalid inputs with `IllegalArgumentException` before touching IPC.
2. **Verify Safety Constraints:**
   - If the operation modifies package state (`pm`, `cmd package`, `cmd role`), enforce `BootloopGuard` invariants inside `ShizukuManager` (not just the UI layer) so no caller can bypass protection.
3. **Add Typed Method on `ShizukuManager`:**
   - Build a parameterized `Array<String>` command list (e.g., `arrayOf("pm", "grant", pkg, perm)`).
   - Check `ShizukuState` is `Connected` and `userService != null`; return a typed `ShellResult.Error("Shizuku not connected")` cleanly if disconnected or if `RemoteException` occurs.
   - Execute via `userService.exec(argv)` on `Dispatchers.IO` with a bounded timeout.
4. **Expose to Domain / UI:**
   - Call the new `ShizukuManager` method from a repository or use case, never directly from a Composable.
   - Surface stdout/stderr failures cleanly as inline UI error banners with retry actions.
