# ToastLift Sync Host (Option 1 — Host Data Layer & Automated Versioned Backups)

Implements Phase 1 of [`docs/ideas/agent-forward-sync.md`](../docs/ideas/agent-forward-sync.md) (Option 1):

1. **Host data layer** — shared validation for local file imports and `PUT /v1/snapshot`, immutable encrypted snapshot storage, atomic derived SQLite indexing (cumulative history never double-counted), version pinning, host event log, scoped bearer authentication, and queryable training history aligned with ToastLift's progress rules (`docs/EXERCISE_TEMPLATES.md`).
2. **Automated versioned backups** — AES-256-GCM encryption at rest, bounded retention policy (always preserving the latest good copy and explicitly protected snapshots), optional independent mirror sync & disaster recovery, full cryptographic/schema/DB/mirror integrity verification, derived view rebuilds from preserved backups, and isolated ToastLift database restore verification via `PersonalDataImporter`.

> **Play Store isolation:** This host service runs independently of the Android app. Play Store `release` builds remain 100% offline with zero network permissions.

## Quick Start (Make Targets)

```bash
# Initialize state (~/.local/state/toastlift-sync), 0600 master key, and scoped tokens
make sync-init

# Import a real ToastLift personal-data export (.json or .json.gz)
make sync-import EXPORT=/path/to/toastlift-personal-data-....json

# Inspect status, latest snapshot, retention policy, and integrity health
make sync-status

# Verify cryptographic integrity, schema validity, derived DB parity, and mirror parity
make sync-verify

# Restore an earlier versioned backup inside ToastLift's real isolated database
make sync-verify-restore            # picks earlier non-latest version if >=2 exist
make sync-verify-restore VERSION=1  # or pin an exact snapshot_version

# Start / stop the authenticated HTTP service (default 127.0.0.1:8390)
make sync-start
make sync-stop

# Run the complete unit, API, integrity, and isolated-DB recovery test suite
make test-sync
```

## Independent Mirror (Protecting Against Host Loss)

A second copy inside the same host directory does not protect against losing the host. Point `TOASTLIFT_SYNC_MIRROR_DIR` (or `SYNC_MIRROR_DIR=...`) at an independent volume, mounted network share, or off-host synced path:

```bash
make sync-start SYNC_MIRROR_DIR=/mnt/offhost-backups/toastlift-sync
```

Only AES-256-GCM encrypted backup blobs and metadata sidecars (no plaintext workout data) are written to the mirror. `make sync-verify` checks both primary and mirror checksums. To reconstruct a lost primary host from the mirror (with your backed-up master key):

```bash
PYTHONPATH=sync-host python3 -m toastlift_sync recover-mirror /mnt/offhost-backups/toastlift-sync
```

## Security & Scoped Tokens

`make sync-init` creates `0600` token files under `~/.config/toastlift-sync/tokens/`:
- `operator.token` — `upload`, `analytics_read`, `backup_admin`
- `upload.token` — `upload` only (`PUT /v1/snapshot`)
- `analytics.token` — `analytics_read` only (read-only training queries; cannot upload, download raw backups, or delete)

Tokens are stored salted and SHA-256 hashed in SQLite (`api_tokens`) and are never logged. To enforce Tailscale Serve peer identity in addition to bearer tokens, set `TOASTLIFT_SYNC_ALLOWED_TAILSCALE_USERS="user@example.com"`.

## HTTP API (`/v1/*`)

- `GET /v1/health` — public liveness check (no personal data)
- `PUT /v1/snapshot` (`upload`) — ingest raw JSON or `Content-Encoding: gzip` export (`X-ToastLift-Device-Id`, `X-ToastLift-Source-Revision`, `X-ToastLift-Event-Type`)
- `GET /v1/snapshots`, `/v1/snapshots/latest`, `/v1/snapshots/{version}` (`analytics_read` | `backup_admin`)
- `GET /v1/summary` (`analytics_read`) — weekly breakdown, partial-week flags, previous-period deltas (`?version=`, `?weeks=`, `?from=`, `?to=`, `?tz=`, `?location_mode_id=`, `?template_id=`, `?focus_key=`)
- `GET /v1/sessions`, `/v1/sessions/{workout_id}` (`analytics_read`) — session list and full set/template detail
- `GET /v1/exercises`, `/v1/exercises/{exercise_id}/trends` (`analytics_read`) — chronological e1RM / assistance / reps / work-unit series
- `GET /v1/templates`, `/v1/events` (`analytics_read`)
- `GET /v1/backups`, `GET /v1/backups/{version}/download`, `POST /v1/backups/verify`, `POST /v1/backups/prune`, `POST /v1/backups/rebuild`, `DELETE /v1/backups/{version}` (`backup_admin`)

## Ephemeral Live Workout & Agent Analytics Endpoints

- `GET /v1/sync-ping` (`upload` | `analytics_read` | `backup_admin`) — authenticated end-to-end connectivity probe for the phone Hero card indicator
- `PUT /v1/live-workout` (`upload`) — full-state replacement of the device's ephemeral live workout (`X-ToastLift-Device-Id`, `X-ToastLift-Client-Sequence`, optional `Content-Encoding: gzip`)
- `DELETE /v1/live-workout` (`upload`) — tombstone/clear the device's ephemeral live workout (`?reason=abandoned|finished`, `X-ToastLift-Session-Id`, `X-ToastLift-Client-Sequence`)
- `GET /v1/live-workout` (`analytics_read`) — current non-expired live workout (add `?include_context=1` for historical comparisons)
- `GET /v1/agent/{workout-context,live-workout,exercise-progress,training-summary,muscle-volume,compare-workouts,query,sync-status}` (`analytics_read`) — token-efficient endpoints backing the read-only MCP server (`python3 -m toastlift_sync mcp`)

See `docs/ideas/agent-analytics-access.md` and `agent-integration/scripts/install-agent-integration.sh` for MCP and skill setup across Codex and agy (Gemini).
