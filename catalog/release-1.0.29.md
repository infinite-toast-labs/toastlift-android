# ToastLift 1.0.29

- Fixed the Gemini API key being lost after app updates by storing it in durable app-private storage (with an app-private `noBackupFilesDir` mirror) instead of relying solely on `AndroidKeyStore`, while automatically migrating any existing readable Keystore-encrypted key on first read.
- Wired Exercise Description AI generation in Zstore builds to use the same saved Gemini API key and sent Gemini API keys via the `x-goog-api-key` header across all Gemini endpoints.
- Unified the Gemini API key dialog across AI search, custom exercise generation, exercise descriptions, and Profile so you can see whether a key is already saved (masked suffix) and manage it in one place.

Verified with `:app:testDebugUnitTest`, `:app:testZstoreUnitTest`, `:app:lintDebug`, and `:app:lintZstore`. Emulator verification on `emulator-5580` was skipped because `emulator-5580` is currently offline.
