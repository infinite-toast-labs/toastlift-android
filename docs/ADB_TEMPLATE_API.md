# Native ADB Template API

ToastLift exposes an on-demand, zero-battery native IPC API on **Zstore** and **debug** builds so exercise templates can be inspected, created, updated, and assigned directly over USB or wireless ADB (including over Tailscale) without UI scraping or background services.

## Architecture & Security

- **Zero idle battery cost:** Implemented as an Android `ContentProvider` (`dev.toastlabs.toastlift.data.TemplateApiProvider`) using `ContentProvider.call()` over Binder IPC (`adb shell content call`). There is no background service, foreground notification, HTTP listener, or polling loop. Android starts the process only for the duration of the call.
- **Live UI refresh:** Writes go through `ExerciseTemplateStore` using the exact same validation, scope normalization, and immutable revision history as the UI. If ToastLift is open on the matching template scope, `ExerciseTemplateController` reloads automatically.
- **Build isolation:** Declared only in `app/src/zstore/AndroidManifest.xml` and `app/src/debug/AndroidManifest.xml`, and guarded in code by `TemplateApiPolicy.isBuildTypeAllowed()`. Play `release` and `staging` builds do not include or expose the provider.
- **Caller restriction:** `TemplateApiProvider.call()` enforces `Binder.getCallingUid()` and rejects every caller except `adb shell` (UID `2000`), `root` (UID `0`), or the app's own UID with `SecurityException`.

## Endpoint & Transport

- **Authority (Zstore):** `content://dev.toastlabs.toastlift.zstore.template_api`
- **Authority (Debug):** `content://dev.toastlabs.toastlift.debug.template_api`
- **Request encoding:** Pass UTF-8 JSON either Base64-encoded via `--extra payload_b64:s:<base64>` (recommended to avoid shell-quoting issues) or inline via `--extra payload:s:<json>`.
- **Response bundle:** Returns `ok` (`Boolean`), `json` (raw JSON string), `json_b64` (unwrapped Base64 UTF-8 JSON for reliable parsing), and `error` on failure.
- **Cold-start note:** If the app process was completely stopped prior to a call, the first `content call` can race `Application.onCreate()`; retrying once immediately succeeds.

## Supported Methods

| Method | Purpose | Key Payload Fields |
| --- | --- | --- |
| `ping` | Health check, app version, active split/location, and scheduled focus keys | *(none)* |
| `list_scopes` | List all training splits, sibling scheduled days, and location modes | *(none)* |
| `search_exercises` | Search built-in and custom exercises by name | `query`, `limit` (1–100, default 25) |
| `list_templates` | List active/archived templates and defaults for a scope | `focus` (required), optional `split`, `location` |
| `upsert_template` | Create a template or update an existing one by name (bumping revision if changed) | `focus`, `name`, `exercises` (ordered list of numeric IDs or exact names), optional `split`, `location`, `updateExisting` (default `true`), `setSharedDefault`, `assignDays`, `clearDays` |
| `set_default` | Change shared default or per-day assignment | `focus`, `mode` (`shared` \| `day` \| `clear_day`), `templateId` or `name`, `day` (for `day`/`clear_day`), optional `split`, `location` |
| `archive_template` | Archive an active template | `focus`, `templateId` or `name`, optional `replacementSharedDefaultId` / `replacementSharedDefaultName`, `split`, `location` |
| `delete_template` | Permanently delete an active or archived template | `focus`, `templateId` or `name`, optional `replacementSharedDefaultId` / `replacementSharedDefaultName`, `split`, `location` |

`split` and `location` accept numeric IDs, keys (`home`, `gym`), or display names and default to the active profile. `focus` accepts either a raw scheduled day (for example `upper_push_strength`) or a normalized scope key (`push_day`).

## CLI Usage

Use the zero-dependency helper [`scripts/toastlift-template-api.py`](../scripts/toastlift-template-api.py):

```bash
# Check connection and active profile
python3 scripts/toastlift-template-api.py -s <adb-serial> ping

# List Home Push templates
python3 scripts/toastlift-template-api.py -s <adb-serial> list_templates \
  --json '{"location": "home", "focus": "push_day"}'

# Create or update a template and set it as the shared default
python3 scripts/toastlift-template-api.py -s <adb-serial> upsert_template \
  --json '{
    "location": "gym",
    "focus": "upper_push_strength",
    "name": "Main",
    "setSharedDefault": true,
    "exercises": [
      "Chest Press Machine",
      "Machine Shoulder (Military) Press",
      "Pec Deck"
    ]
  }'
```

## Implementation & Tests

- Service & policy: `app/src/main/java/dev/toastlabs/toastlift/data/TemplateApiService.kt`
- Provider: `app/src/main/java/dev/toastlabs/toastlift/data/TemplateApiProvider.kt`
- Policy unit tests: `app/src/test/java/dev/toastlabs/toastlift/data/TemplateApiPolicyTest.kt`
- Robolectric DB & provider tests: `app/src/testDebug/java/dev/toastlabs/toastlift/data/TemplateApiIntegrationTest.kt`
