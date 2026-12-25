# Security Policy

## Security Architecture
- **Parameterized Shizuku Commands:** `ShellUserService` executes explicit `argv` arrays through `ProcessBuilder` with input allowlist validation in `CommandSanitizer`. Raw shell interpolation (`sh -c`) is prohibited.
- **Bootloop Protection:** `BootloopGuard` enforces an immutable, hardcoded critical package blocklist that cannot be bypassed by user settings or external AI verdicts.
- **Encrypted API Key Storage:** VirusTotal v3 and Gemini API keys are encrypted at rest via Android Keystore (`AES/GCM/NoPadding`, 256-bit) inside `SecureKeyStore` and are never written to Logcat.
- **Supply-Chain Verification:** Downloaded APKs compute SHA-256 digests during streaming, verify against official GitHub Release digests when available, and optionally check VirusTotal v3 before installation.

## Reporting a Vulnerability
If you discover a security issue (such as a command injection vector, BootloopGuard bypass, or key storage flaw), please open a private GitHub Security Advisory on this repository or report it responsibly without posting exploit details publicly until patched.
