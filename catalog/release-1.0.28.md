# ToastLift 1.0.28

- Added an on-demand, zero-battery native ADB Template API (`content://dev.toastlabs.toastlift.zstore.template_api`) for debug and Zstore builds so templates can be listed, created, updated, or assigned directly over wireless ADB without UI scraping or background services.
- Restricted the provider to `adb shell` (UID 2000), root, and same-app callers, leaving Play release builds untouched.
- Added live in-app template refresh when a template is written through the ADB API while the template screen is open.

Local database, policy, and Robolectric provider tests passed. Device verification will be performed on the user's Pixel 9 Pro over wireless ADB after updating.
