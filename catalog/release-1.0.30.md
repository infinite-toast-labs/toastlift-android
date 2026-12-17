# ToastLift 1.0.30

- Added Private Backup Sync (Zstore and debug builds only; Play release stays 100% offline) to automatically export, gzip, and upload full schema-v10 backups to your private sync host on workout finish, template edits, and custom exercise saves.
- Added durable app-private sync host configuration (URL, upload bearer token, monotonic per-device source revision) in Profile with a manual "Sync now" button and network-constrained background retry (`JobScheduler`) so offline workouts upload automatically once reconnected.
- Added the Option 1 host data layer (`sync-host/`) with AES-256-GCM encrypted versioned backups, bounded retention, integrity verification, independent mirror support, scoped bearer auth, and queryable training history.

Verified with `make test-sync` (14 Python unit/API/SIGTERM/nanosecond tests), live Android-to-host gzip upload + restart persistence + isolated-DB restore of `v1`, `make verify-release-no-internet`, `:app:testZstoreUnitTest`, `:app:lintDebug`, `:app:lintZstore`, and `scripts/verify_zstore_dependencies.sh`. Emulator UI testing on `emulator-5580` was skipped (not required for this headless sync/host release).
