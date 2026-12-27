# Idea: Agent-Forward Sync Architecture (Wi-Fi / ADB-Free)

**Status:** Exploratory / Brainstorming  
**Scope:** Zstore / private builds (Play Store `release` remains 100% offline/no-internet)

**First milestone:** Store a real ToastLift export on the private host, query it, and recover an earlier version. The first interactive client would be a desktop browser dashboard. Agent access and phone commands can follow once the data is trustworthy.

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
  - *Agent:* Checks when the latest snapshot was exported, reads the relevant training history from the host, and suggests concrete adjustments. If the last workout hasn't synced, it says which session the analysis covers.
- **Turn 2 (Action):**
  - *User:* "Create a template for tomorrow in Exercise Templates mode targeting those recommendations."
  - *Agent:* Pushes the new template payload using the existing `TemplateApiService` schema (`upsert_template`, `set_default`, etc.) so it lands cleanly in ToastLift.

---

## 2. Architecture Options Evaluated

### Option 1: Two-Way Tailscale Sync Inbox (Event-Driven Push + Pull-on-Open)

Run a small authenticated service on a private Tailscale host such as `llm-sandbox-android`. The phone remains the source of truth. The host stores recoverable copies and serves read-only queries even when the phone is offline. All endpoints below are proposed.

#### Host data layer and versioned backups

1. **Ingest.** Start with an existing [personal-data export](../../app/src/main/java/dev/toastlabs/toastlift/data/UserRepository.kt) so the host can be tested before changing Android. Use the same validation for file imports and `PUT /v1/snapshot`. Check the backup kind, supported `schema_version` (currently 10), and required records before accepting a snapshot.
2. **Preserve.** Keep the original export as an immutable, compressed backup with a checksum. Record its source device, `exported_at_utc`, host receipt time, and a host-assigned `snapshot_version`. This version identifies a specific export independently of the Android schema version.
3. **Publish.** Build queryable workout, exercise, set, and template records from that export. Each export contains cumulative history, so never add the totals from consecutive exports together. Switch the latest pointer only after the backup and derived records are durable. Duplicate, invalid, or out-of-order uploads must never replace newer data. For manual imports, use the checksum to detect duplicates and keep older or ambiguously dated exports as historical copies.
4. **Read.** Serve snapshot metadata, training summaries, exercise trends, and session details. Return the version and export time with each response. Let the browser pin a version so a new upload can't change the numbers halfway through a comparison. The host can rebuild these views from the preserved export.

Keep the latest good copy and a bounded history of prior versions, encrypted at rest. Give the owner a way to list, verify, download, and explicitly delete retained backups. Test an older copy with ToastLift's existing restore flow in an isolated database. A second copy in the same host directory won't protect against losing the host.

#### Phone uploads and host events

On **Finish Workout**, a template edit, or a custom exercise change, export in memory, gzip, and upload over Tailscale. If offline, use `WorkManager` to retry when connected. Track a monotonically increasing source revision per device so a late retry can't move the latest pointer backwards. If several offline edits collapse into one export, only the uploaded state is recoverable.

Record an `event_type` such as `workout_finished` or `template_changed` with the upload. After a successful commit, publish a host event with a stable event ID and `snapshot_version`. Later, server-side subscriptions could refresh a dashboard or trigger an analysis once per event without polling the phone. Subscribers can request the records they have permission to read. No agent or external webhook is required for backups.

#### Queued commands and safeguards (later)

Wrap the existing [TemplateApiService payload](../ADB_TEMPLATE_API.md) in a command envelope for `POST /v1/ops`. On app resume or an opportunistic work window, the phone calls `GET /v1/ops/pending`, validates each command against local state, applies eligible operations, refreshes the UI, and reports results via `POST /v1/ops/{id}/ack`.

| Field or control | Behavior |
| --- | --- |
| `capabilities` | Advertise the operations supported by the installed build and allowed for the caller. |
| Scoped permissions | Separate upload, analytics read, backup access, template edits, and destructive operations. A dashboard session gets analytics read only. |
| `expected_version` | Identify the snapshot used to prepare a change. Check for a newer host snapshot and unsynced phone edits before applying it. Return a conflict if stale. |
| `idempotency_key` | Deduplicate retries at the host and phone. If an acknowledgment is lost, return the recorded outcome without reapplying the operation. |
| `expires_at` | Skip expired commands, including a workout change intended for yesterday. |
| `dry_run` | Preview the exercise diff and affected days without writing. Recheck the version when applying an approved change. |
| Command audit history | Record caller, operation, target, version, timestamps, and outcome, including rejected or expired requests. Keep credentials and full exports out of logs. |

This design needs no persistent phone listener or Firebase dependency. Measure upload and retry costs on device.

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
| Idle battery considerations | No persistent listener. Uploads and retries use power. | Depends on push transport | No persistent listener |
| Works on cellular 5G (no Wi-Fi / no ADB) | **Yes** | **Yes** | **Yes** |
| Zero Google / Firebase dependencies | **Yes** | `ntfy`: **Yes** / FCM: No | **Yes** |

---

## 4. Recommendation (Phased Approach)

### Phase 1 — Host data layer and automated versioned backups

**Build the host first.** Import two successive exports, verify that the latest session and set counts agree with the phone, and restore the earlier version in isolation. Repeat the import with a duplicate, a delayed older export, and a damaged file. The latest good snapshot and its totals should survive all three cases.

**Automated versioned backups** are useful even when no agent is running. Once local import and recovery work, connect the `zstore` and `debug` upload path. Verify that an offline workout reaches the host after reconnection, survives a host restart, and leaves the previous version recoverable. Keep Play `release` offline. Provide Make targets for host startup, import, status, and restore verification when implementing this phase.

### Exploratory clients — Open-ended browser experiences

Treat the host analytics and history API as an open creative canvas for discovering what visualizations, analytical models, interactive workflows, and visual styles actually resonate. Rather than locking into a single fixed layout, date range, or feature list, experiment freely across multiple standalone views, metaphors, and analytical lenses — from structural ratios, physiological models, and custom query workbenches to spatial maps, modular widget builders, interactive simulations, and narrative or gamified explorations.

Keep data derivations honest and transparent (respecting recorded units, comparable sessions, and explicit gaps per [existing progress rules](../EXERCISE_TEMPLATES.md)), while leaving the interface, interaction model, and scope intentionally unconstrained so new ideas can be prototyped and evaluated rapidly.

### Later — Two-way sync and optional wakeups

Add command delivery and event subscribers once the read path is reliable. Consider a doorbell only if waiting for the next app open causes a concrete problem. The doorbell would trigger the same sync worker.

---

## 5. Open Questions Before Implementation

- **Sync server hosting:** Co-locate as a small authenticated service alongside Zstore inside `llm-sandbox-android`, or run as a dedicated standalone Tailscale service?
- **Auth model:** Device-scoped bearer token stored in Android encrypted prefs (configured once on Zstore builds, similar to Gemini API key persistence) plus Tailscale peer identity check?
- **Snapshot cadence:** Upload on **Finish Workout + template/custom-exercise mutations** only, or also offer a manual "Sync now" button in Developer/Zstore settings?
- **Backup retention:** How long should prior versions survive, where should an independent encrypted copy live, and what should a phone-side data deletion do to retained copies?
- **Locked-screen ACK priority:** Is instant ACK while ToastLift is closed important enough to justify running a self-hosted `ntfy` UnifiedPush distributor, or is `onResume` drain sufficient?

---

## 6. Implemented Extensions — Live Workout Sync & Agent Analytics Access

- **Ephemeral Live Workout Sync** extends Option 1 without requiring FCM/UnifiedPush phone wakeups: active/paused workouts sync automatically (debounced on edits, immediate on set completion and lifecycle transitions) to an isolated per-device `live_workouts` table with TTL expiry, resurrection-proof monotonic `client_sequence` tombstones, atomic cleanup on workout completion, and an authenticated Hero-card connection indicator (`GET /v1/sync-ping`).
- **Agent Analytics Access** provides a shared `AgentAnalyticsService`, compact `/v1/agent/*` endpoints, a zero-dependency stdio MCP server (`python3 -m toastlift_sync mcp`), and the shared `toastlift-analytics` skill for Codex and agy (Gemini). See [agent-analytics-access.md](./agent-analytics-access.md).
