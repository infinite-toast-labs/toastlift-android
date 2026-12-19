# ToastLift 1.0.31

- Moved the **Developer Settings** card above **Private Backup Sync** on the Profile screen so developer sections stay grouped above backup and privacy controls.
- Added bottom empty space below the **Save changes** button on the Profile screen so confirmation toasts/snackbars no longer cover the button.

Verified with `make verify-templates` (`:app:testDebugUnitTest`, `:app:compileDebugAndroidTestKotlin`, `:app:lintDebug`, `:app:testZstoreUnitTest`, `:app:lintZstore`), `make check-version`, and full-scroll AppReveal visual verification of `profile.main` on `emulator-5560` (`realStateUnchanged=true`).
