# Idea: Agent-Forward Sync Architecture (Wi-Fi / ADB-Free)

**Status:** Exploratory / Brainstorming  
**Scope:** Zstore / private builds (Play Store `release` remains 100% offline/no-internet)

---

## 1. Background & Problem Statement

ToastLift currently ships a zero-battery native ADB Template API (`docs/ADB_TEMPLATE_API.md`) using `ContentProvider.call()` over Binder IPC (`adb shell content call`). It works cleanly for pushing templates without UI automation, but it has structural friction for an everyday agent-forward workflow:

1. **Wireless ADB dependency:** Android Wireless Debugging requires Wi-Fi, disables itself periodically, and rotates its dynamic port (requiring mDNS discovery or manual port entry).
2. **Manual history export:** Before an agent can analyze recent training trends, the user has to export a personal-data JSON backup from the phone and upload it manually.
3. **Android Doze mode physics:** Once the phone screen turns off, Android suspends app network sockets within minutes. Keeping an inbound HTTP/WebSocket/MQTT listener alive inside ToastLift (even over Tailscale) requires a persistent **Foreground Service** plus keepalive wakeups—causing unnecessary battery drain and a permanent notification for commands that only happen a few times a week.

### Target Agent-Forward Workflow

The architecture should natively support a frictionless two-turn coaching loop over 5G or Wi-Fi:

- **Turn 1 (Analysis):**
  - *User:* "Pull my latest workout history and see where I can improve."
  - *Agent:* Reads a fresh full export directly from the sync service (no JSON file left behind on phone storage), analyzes trends/volume/progression, and suggests concrete adjustments.
- **Turn 2 (Action):**
  - *User:* "Create a template for tomorrow in Exercise Templates mode targeting those recommendations."
  - *Agent:* Pushes the new template payload using the existing `TemplateApiService` schema (`upsert_template`, `set_default`, etc.) so it lands cleanly in ToastLift.

---

## 2. Architecture Options Evaluated

### Option 1: Two-Way Tailscale Sync Inbox (Event-Driven Push + Pull-on-Open)

Run a small authenticated sync inbox alongside Zstore on the private Tailscale host (`llm-sandbox-android`, reachable over Tailscale on both 5G and Wi-Fi).

- **Phone → Server (Event-Driven Snapshot Upload):**
  - Workout history only changes while ToastLift is already open in the foreground.
  - When the user taps **Finish Workout**, edits/creates a template, or adds a custom exercise, ToastLift runs its existing personal-data exporter **in memory**, gzips the payload (~150–250 KB), and sends a single `PUT /v1/snapshot` over Tailscale—never writing a JSON file to phone storage.
  - If offline (e.g., gym basement), a one-shot Android `WorkManager` job (`NetworkType.CONNECTED`) delivers the upload automatically once connectivity returns.
- **Server → Phone (Queued Command Ops):**
  - The agent sends `POST /v1/ops` with the exact same JSON format already handled by `TemplateApiService`.
  - When ToastLift opens (`onResume`)—or opportunistically during a Doze-friendly `WorkManager` window—it executes `GET /v1/ops/pending`, applies each op through `TemplateApiService`, refreshes the UI live, and reports results via `POST /v1/ops/{id}/ack`.
- **Battery impact:** **0.00% idle drain** (zero background services, zero wake locks, zero open sockets while closed).
- **Privacy & dependencies:** Zero Google/Firebase dependencies; 100% private on the tailnet.

### Option 2: Tailscale Sync Inbox + "Doorbell" Wakeup (FCM or UnifiedPush / `ntfy`)

Extends Option 1 using the **doorbell pattern** (used by Signal/Matrix) so the agent can wake a locked phone on demand without ever placing workout data inside third-party push payloads:

1. The agent writes the real command (or an `export_now` request) to the private Tailscale Sync Inbox.
2. The server sends a tiny, empty **"sync now" doorbell** message.
3. Android wakes ToastLift for ~300 ms → ToastLift fetches pending ops over Tailscale, applies them (or uploads a fresh mid-session snapshot), posts the ACK, and immediately goes back to sleep.

**Two doorbell transports:**
- **FCM data-only message:** Piggybacks on the single Google Play Services socket already open 24/7 on Pixel devices (**~0% marginal battery**, punches straight through Doze). *Tradeoff:* requires adding `firebase-messaging` + a Firebase project (currently forbidden by `scripts/verify_zstore_dependencies.sh`, so Zstore policy would need an explicit exception).
- **UnifiedPush + self-hosted `ntfy` (zero Google):** A lightweight self-hosted `ntfy` container on the tailnet paired with the open-source `ntfy` Android app as the UnifiedPush distributor. One persistent socket can wake *all* private ITL apps (ToastLift, Zstore, etc.). *Tradeoff:* ~1–2%/day battery for `ntfy`'s persistent connection unless using FCM relay.

### Option 3: Custom Deep Link (`toastlift://template?b64=...`)

- ToastLift registers a custom URI scheme on Zstore builds. The agent outputs a clickable link containing the Base64 JSON template payload; tapping it opens a 1-tap confirmation sheet in ToastLift.
- **Pros:** 0% battery, zero server infrastructure, works on 5G.
- **Cons:** One-way only (cannot pull workout history or inspect current templates) and requires a manual tap per batch.

### Approaches Explicitly Not Recommended

- **In-app HTTP / WebSocket / MQTT server over Tailscale:** Killed by Android Doze unless backed by a persistent Foreground Service (permanent notification + continuous keepalive battery drain).
- **`adb tcpip 5555` over Tailscale:** Resets on every phone reboot (requires USB to re-enable on non-rooted devices) and exposes an unauthenticated ADB port on the tailnet.

---

## 3. Comparison Summary

| Capability | Pure Option 1 (Tailscale Event-Driven) | Option 1 + Doorbell (FCM / `ntfy`) | Option 3 (Deep Link) |
| --- | --- | --- | --- |
| Turn 1: Agent pulls latest history without phone JSON file | **Yes** (instant from last workout-finish upload) | **Yes** (+ on-demand live export while locked) | No |
| Turn 2: Template ready when opening ToastLift | **Yes** (~50 ms on `onResume`) | **Yes** (already applied before opening) | Yes (manual tap) |
| Turn 2: Immediate "applied" ACK while phone is locked | No (ACKs on next open / WorkManager) | **Yes** (~500 ms round-trip on 5G) | No |
| Idle battery cost | **0.00%** | **~0%** (FCM) / **~1–2%/day** (`ntfy`) | **0.00%** |
| Works on cellular 5G (no Wi-Fi / no ADB) | **Yes** | **Yes** | **Yes** |
| Zero Google / Firebase dependencies | **Yes** | `ntfy`: **Yes** / FCM: No | **Yes** |

---

## 4. Recommendation (Phased Approach)

1. **Phase 1 — Build Option 1 (Two-Way Tailscale Event-Driven Sync Inbox):**
   - Solves ~95% of the agent-forward workflow with **0% idle battery cost**, **zero Google/Firebase dependencies**, and **works anywhere on 5G or Wi-Fi**.
   - Reuses **100% of `TemplateApiService`** (`upsert_template`, `set_default`, `list_templates`, `archive_template`, `delete_template`) and ToastLift's existing in-memory personal-data exporter.
   - Keeps Play `release` builds 100% offline/untouched by gating sync strictly to `zstore` and `debug`.
2. **Phase 2 — Optional Doorbell Bolt-On (Only if Needed):**
   - Because Phase 1 already defines the complete Tailscale REST contract (`PUT /v1/snapshot`, `GET /v1/ops/pending`, `POST /v1/ops/{id}/ack`), adding a **UnifiedPush/`ntfy`** or **Zstore-only FCM** doorbell later requires zero changes to the sync protocol—it only triggers the existing sync worker immediately instead of waiting for `onResume`.

---

## 5. Open Questions Before Implementation

- **Sync server hosting:** Co-locate as a small authenticated service alongside Zstore inside `llm-sandbox-android`, or run as a dedicated standalone Tailscale service?
- **Auth model:** Device-scoped bearer token stored in Android encrypted prefs (configured once on Zstore builds, similar to Gemini API key persistence) plus Tailscale peer identity check?
- **Snapshot cadence:** Upload on **Finish Workout + template/custom-exercise mutations** only, or also offer a manual "Sync now" button in Developer/Zstore settings?
- **Locked-screen ACK priority:** Is instant ACK while ToastLift is closed important enough to justify running a self-hosted `ntfy` UnifiedPush distributor in Phase 2, or is `onResume` drain sufficient?
