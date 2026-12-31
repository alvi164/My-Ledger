# Changelog

## 1.1.0 (versionCode 2)

### Security
- PINs are now hashed with PBKDF2-HMAC-SHA256 (600,000 iterations, per-PIN
  random salt, self-describing stored format) instead of a single salted
  SHA-256 round. Existing PINs keep working and are transparently re-hashed
  on the first successful unlock.
- Failed PIN attempts are now rate-limited: after 5 failures, PIN entry locks
  for 30 seconds, doubling on each further failure up to 30 minutes. The
  counters persist across restarts; a successful PIN or biometric unlock
  resets them.

### Build and release
- Release builds now minify and shrink resources, with keep rules for the
  kotlinx.serialization backup format.
- Release signing is configured from environment variables
  (`MYLEDGER_KEYSTORE_PATH`, `MYLEDGER_KEYSTORE_PASSWORD`, `MYLEDGER_KEY_ALIAS`,
  `MYLEDGER_KEY_PASSWORD`); unsigned release builds still work without them.
- Removed a machine-specific `org.gradle.java.home` path from
  `gradle.properties` so the project builds on other machines and in CI.
- Added Dependabot configuration for Gradle and GitHub Actions updates.

### Backup and restore
- Backup JSON encode/decode moved to a testable `BackupCodec`; restore now
  validates the backup schema version before touching existing data, and
  schema v1 backups (without loans) still restore.

### Docs and tests
- README rewritten (architecture, setup, testing, security model, release
  signing, application ID migration notes) and MIT `LICENSE` added.
- New unit tests for PIN hashing/migration, the lockout policy, backup
  round-trip/validation, and recurring-date edge cases (leap day, DST,
  occurrence cap).

## 1.0.0 (versionCode 1)

- Initial release: offline-first personal finance with dashboard,
  transactions, categories, accounts/assets, liabilities, loans, budgets,
  reports, recurring transactions, JSON/CSV backup and restore, PIN lock and
  optional biometric unlock.
