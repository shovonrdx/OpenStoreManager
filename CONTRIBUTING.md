# Contributing to OpenStore Manager

Thank you for contributing to **OpenStore Manager**!

Before submitting a pull request, please read:
- [memory.md](memory.md) — Architecture, package boundaries, Shizuku IPC design, and API schemas.
- [skill.md](skill.md) — Coding standards, safe-debloat checklist, and step-by-step guides for adding FOSS apps, Private DNS presets, or Shizuku commands.

## Contribution Rules
1. **Verified Open-Source Only:** Every app added to `FossCatalog.kt` must have publicly auditable source code and publish release APKs on official GitHub Releases.
2. **Safety First:** Never weaken `BootloopGuard.CRITICAL_BLOCKLIST`, never bypass the replacement-first check for critical categories, and never use `sh -c` or raw string concatenation for shell commands.
3. **Zero Secrets:** Never commit API keys, keystores, or `local.properties`.
4. **Tests Required:** Run `./gradlew testDebugUnitTest assembleDebug` locally and include unit tests for any new parser, catalog entry, or safety rule.
