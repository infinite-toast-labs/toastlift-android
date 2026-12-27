# ToastLift Agent Analytics Access & Live Workout Sync

## Overview

ToastLift exposes two clean, isolated data layers behind a shared deterministic analytics engine and a read-only stdio MCP server (`toastlift-analytics`):

1. **Permanent Training History (`snapshots` + derived tables):** Encrypted, versioned personal backups committed on workout completion, template edits, or manual backup. Sole source of truth for historical metrics, PRs, trends, and volume totals.
2. **Ephemeral Live Workout (`live_workouts`):** One mutable snapshot per device representing the currently active or paused workout. Never written to permanent backup blobs, excluded from historical PRs/totals, automatically expired after 18 hours (flagged stale after 15 minutes), and protected against delayed post-abandon resurrection via monotonic per-device `client_sequence` tombstones.

```text
   Codex / agy (Gemini)
            │  (stdio JSON-RPC 2.0 via ~/.local/bin/toastlift-mcp)
            ▼
  toastlift_sync mcp  (inside llm-sandbox-android, reads analytics.token)
            │  (loopback HTTP 127.0.0.1:8390)
            ▼
    AgentAnalyticsService  (shared deterministic calculations)
       ┌────┴─────┐
       ▼          ▼
  snapshots   live_workouts
 (permanent)  (ephemeral)
```

## Ephemeral Live Workout Lifecycle

| Phone action | Transport | Backend behavior |
|---|---|---|
| Start workout | `PUT /v1/live-workout` (immediate) | Create temporary live session (`active`) |
| Log / edit / delete set, swap/add/remove exercise | `PUT /v1/live-workout` (debounced 1.5s / immediate on set completion) | Full-state replacement |
| Pause / resume workout | `PUT /v1/live-workout` (immediate) | Update `state` (`paused` / `active`) |
| Abandon workout | `DELETE /v1/live-workout?reason=abandoned` (immediate) | Tombstone row (`payload_json = NULL`, monotonic sequence) |
| Resume abandoned workout | `PUT /v1/live-workout` (higher `client_sequence`) | Restore live session (`disposition: "resumed"`) |
| Finish workout | `PUT /v1/snapshot` (`event_type=workout_finished`) + best-effort `DELETE` | Commit permanent backup and atomically tombstone live session in one SQLite transaction |
| Connection check / idle heartbeat | `GET /v1/sync-ping` (authenticated) | End-to-end verification (phone → Tailscale → Mac proxy → container → auth) |

## Read-Only MCP Contract (`toastlift`)

All 8 tools are read-only (`readOnlyHint: true`, `destructiveHint: false`), authenticate internally using `~/.config/toastlift-sync/tokens/analytics.token` (never exposed to LLMs), and support progressive disclosure (`detail: "brief" | "standard" | "detailed"`):

| Tool | Purpose |
|---|---|
| `get_workout_context` | One-call completed workout analysis with prescribed vs actual, previous comparable sessions, PRs, trends, training gap, template diffs, comparability flags, and freshness |
| `get_live_workout` | Current active/paused temporary session with per-exercise historical comparisons and freshness |
| `get_exercise_progress` | Single-exercise progression series, PRs, and trend (aware of assisted counterweight direction) |
| `get_training_summary` | Weekly breakdown, frequency, consistency, gap weeks, and previous-period deltas |
| `get_muscle_volume` | Completed sets by target muscle group with separate `provisional_live_sets_by_muscle` |
| `compare_workouts` | Side-by-side comparison (`live`, `latest`, `previous_similar`, `-N`, or workout IDs) |
| `query_training_data` | Filtered analytical modes: `sessions`, `sets` (incl. RIR filters), `prs`, `plateaus` |
| `get_sync_status` | Snapshot freshness, retained backups, integrity status, and live session state |

## Token & Latency Budgets

| Metric | Target | Observed (real workout #87) |
|---|---:|---:|
| Routine workout retrieval | 1 MCP call | 1 call |
| Backend response time | < 250 ms | ~4–15 ms |
| `brief` context | 300–600 tokens | ~550–680 tokens |
| `standard` context | 1,000–2,000 tokens | ~980 tokens (down from 65.7 KB) |
| `detailed` context | 3,000–5,000 tokens | ~2,380 tokens |
| Credentials exposed to LLM | Zero | Zero |

## Installation & Skill Discovery

Version-controlled integration files live in `agent-integration/`:
- `agent-integration/skills/toastlift-analytics/SKILL.md` (installed to `~/.agents/skills/toastlift-analytics/` and symlinked into `~/.gemini/config/skills/toastlift-analytics`)
- `agent-integration/bin/toastlift-mcp` (installed to `~/.local/bin/toastlift-mcp`)
- `agent-integration/scripts/install-agent-integration.sh` (idempotent installer for Codex + agy/Gemini + verification)
