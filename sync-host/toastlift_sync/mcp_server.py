"""Zero-dependency stdio MCP server exposing read-only ToastLift training analytics."""

from __future__ import annotations

import http.client
import json
import os
from pathlib import Path
import sys
from typing import Any, Callable, Optional
from urllib.parse import urlencode

from .config import SyncHostConfig

SERVER_NAME = "toastlift-analytics"
SERVER_VERSION = "1.0.0"
SUPPORTED_PROTOCOL_VERSIONS = ("2025-06-18", "2025-03-26", "2024-11-05")

READ_ONLY_ANNOTATIONS = {
    "readOnlyHint": True,
    "destructiveHint": False,
    "idempotentHint": True,
    "openWorldHint": False,
}

DETAIL_SCHEMA = {
    "type": "string",
    "enum": ["brief", "standard", "detailed"],
    "default": "standard",
    "description": "Response verbosity: brief (~300-600 tokens), standard (~1000-2000 tokens), detailed (~3000-5000 tokens).",
}

TOOLS: list[dict[str, Any]] = [
    {
        "name": "get_workout_context",
        "description": (
            "Retrieve a completed workout with full historical context in one call: logged sets, "
            "prescribed vs actual performance, previous comparable sessions, all-time PRs, recent trends, "
            "days since previous training, skipped/substituted template exercises, comparability flags, and data freshness."
        ),
        "inputSchema": {
            "type": "object",
            "properties": {
                "workout": {
                    "type": "string",
                    "default": "latest",
                    "description": "Workout selector: 'latest' (default), 'previous', '-N' (offset from latest), or numeric performed_workout_id.",
                },
                "detail": DETAIL_SCHEMA,
                "tz": {"type": "string", "description": "Optional IANA timezone (defaults to user's local timezone)."},
            },
            "additionalProperties": False,
        },
        "annotations": READ_ONLY_ANNOTATIONS,
    },
    {
        "name": "get_live_workout",
        "description": (
            "Inspect the currently active or paused in-progress workout (temporary/provisional state, "
            "excluded from permanent history) along with per-exercise historical comparisons, PRs, and freshness."
        ),
        "inputSchema": {
            "type": "object",
            "properties": {
                "detail": DETAIL_SCHEMA,
                "tz": {"type": "string", "description": "Optional IANA timezone."},
            },
            "additionalProperties": False,
        },
        "annotations": READ_ONLY_ANNOTATIONS,
    },
    {
        "name": "get_exercise_progress",
        "description": (
            "Analyze progression, PRs, and session history for one exercise by exercise_id or exercise_name. "
            "Properly distinguishes e1RM (higher is better) from assisted counterweight machines (lower assistance is better)."
        ),
        "inputSchema": {
            "type": "object",
            "properties": {
                "exercise_id": {"type": "integer", "description": "ToastLift exercise ID."},
                "exercise_name": {"type": "string", "description": "Case-insensitive exercise name (exact or substring match)."},
                "weeks": {"type": "integer", "minimum": 1, "maximum": 260, "description": "Optional lookback window in weeks."},
                "limit": {"type": "integer", "minimum": 1, "maximum": 50, "default": 12, "description": "Maximum sessions to return."},
                "detail": DETAIL_SCHEMA,
                "tz": {"type": "string", "description": "Optional IANA timezone."},
            },
            "additionalProperties": False,
        },
        "annotations": READ_ONLY_ANNOTATIONS,
    },
    {
        "name": "get_training_summary",
        "description": (
            "Summarize training frequency, consistency, total sets, duration, weekly breakdown (including gap weeks), "
            "and previous-period deltas."
        ),
        "inputSchema": {
            "type": "object",
            "properties": {
                "weeks": {"type": "integer", "minimum": 1, "maximum": 104, "default": 4, "description": "Number of weeks to include (default 4)."},
                "from": {"type": "string", "description": "Optional start date YYYY-MM-DD."},
                "to": {"type": "string", "description": "Optional end date YYYY-MM-DD."},
                "focus_key": {"type": "string", "description": "Optional focus filter (e.g. upper_pull_strength)."},
                "location_mode_id": {"type": "integer", "description": "Optional location mode ID filter."},
                "detail": DETAIL_SCHEMA,
                "tz": {"type": "string", "description": "Optional IANA timezone."},
            },
            "additionalProperties": False,
        },
        "annotations": READ_ONLY_ANNOTATIONS,
    },
    {
        "name": "get_muscle_volume",
        "description": (
            "Compute completed training volume (sets and sets/week) by target muscle group for a date/week range. "
            "When include_live is true and a workout is in progress, reports provisional live sets in a separate field."
        ),
        "inputSchema": {
            "type": "object",
            "properties": {
                "weeks": {"type": "integer", "minimum": 1, "maximum": 104, "default": 1, "description": "Number of weeks (default 1 = current week)."},
                "from": {"type": "string", "description": "Optional start date YYYY-MM-DD."},
                "to": {"type": "string", "description": "Optional end date YYYY-MM-DD."},
                "include_live": {"type": "boolean", "default": True, "description": "Include separate provisional live workout sets if active."},
                "detail": DETAIL_SCHEMA,
                "tz": {"type": "string", "description": "Optional IANA timezone."},
            },
            "additionalProperties": False,
        },
        "annotations": READ_ONLY_ANNOTATIONS,
    },
    {
        "name": "compare_workouts",
        "description": (
            "Compare two workouts side by side on shared exercises, deltas, and differences. "
            "Supports 'live', 'latest', 'previous', 'previous_similar', '-N', or numeric workout IDs."
        ),
        "inputSchema": {
            "type": "object",
            "properties": {
                "workout_a": {"type": "string", "default": "latest", "description": "First workout ('live', 'latest', '-N', or workout_id)."},
                "workout_b": {"type": "string", "default": "previous_similar", "description": "Second workout ('previous_similar', 'previous', '-N', or workout_id)."},
                "detail": DETAIL_SCHEMA,
                "tz": {"type": "string", "description": "Optional IANA timezone."},
            },
            "additionalProperties": False,
        },
        "annotations": READ_ONLY_ANNOTATIONS,
    },
    {
        "name": "query_training_data",
        "description": (
            "Run flexible, filtered analytical queries without raw SQL. "
            "Modes: 'sessions' (filtered workout list), 'sets' (filtered sets incl. RIR filters), "
            "'prs' (best performances in window), 'plateaus' (exercises with >=3 sessions and flat/down trend)."
        ),
        "inputSchema": {
            "type": "object",
            "properties": {
                "mode": {"type": "string", "enum": ["sessions", "sets", "prs", "plateaus"], "default": "sessions"},
                "weeks": {"type": "integer", "minimum": 1, "maximum": 260, "default": 8},
                "from": {"type": "string", "description": "Optional start date YYYY-MM-DD."},
                "to": {"type": "string", "description": "Optional end date YYYY-MM-DD."},
                "exercise_id": {"type": "integer"},
                "exercise_name": {"type": "string"},
                "muscle_group": {"type": "string"},
                "focus_key": {"type": "string"},
                "location_mode_id": {"type": "integer"},
                "min_rir": {"type": "integer", "minimum": 0, "maximum": 10},
                "max_rir": {"type": "integer", "minimum": 0, "maximum": 10},
                "limit": {"type": "integer", "minimum": 1, "maximum": 100, "default": 25},
                "detail": DETAIL_SCHEMA,
                "tz": {"type": "string", "description": "Optional IANA timezone."},
            },
            "additionalProperties": False,
        },
        "annotations": READ_ONLY_ANNOTATIONS,
    },
    {
        "name": "get_sync_status",
        "description": "Lightweight status check returning the latest_completed_workout cursor (workout_id, title, date, completed_at_utc, minutes_since_completed) for cheap polling, plus backup snapshot freshness, integrity status, and whether a live workout is active.",
        "inputSchema": {
            "type": "object",
            "properties": {
                "tz": {"type": "string", "description": "Optional IANA timezone."},
            },
            "additionalProperties": False,
        },
        "annotations": READ_ONLY_ANNOTATIONS,
    },
]

TOOL_TO_ENDPOINT: dict[str, str] = {
    "get_workout_context": "/v1/agent/workout-context",
    "get_live_workout": "/v1/agent/live-workout",
    "get_exercise_progress": "/v1/agent/exercise-progress",
    "get_training_summary": "/v1/agent/training-summary",
    "get_muscle_volume": "/v1/agent/muscle-volume",
    "compare_workouts": "/v1/agent/compare-workouts",
    "query_training_data": "/v1/agent/query",
    "get_sync_status": "/v1/agent/sync-status",
}


class LoopbackAnalyticsClient:
    """Persistent loopback HTTP client authenticating with the local read-only analytics token."""

    def __init__(self, host: str, port: int, token_path: Path, default_tz: str = "UTC") -> None:
        self.host = host
        self.port = port
        self.token_path = token_path
        self.default_tz = default_tz
        self._token: Optional[str] = None
        self._conn: Optional[http.client.HTTPConnection] = None

    def _read_token(self) -> str:
        if self._token is None:
            if not self.token_path.is_file():
                raise RuntimeError("ToastLift analytics token is not initialized.")
            raw = self.token_path.read_text(encoding="utf-8").strip()
            if not raw:
                raise RuntimeError("ToastLift analytics token file is empty.")
            self._token = raw
        return self._token

    def _connect(self) -> http.client.HTTPConnection:
        if self._conn is None:
            self._conn = http.client.HTTPConnection(self.host, self.port, timeout=15)
        return self._conn

    def _reset_conn(self) -> None:
        if self._conn is not None:
            try:
                self._conn.close()
            except Exception:
                pass
            self._conn = None

    def call_tool(self, name: str, arguments: dict[str, Any]) -> tuple[bool, Any]:
        endpoint = TOOL_TO_ENDPOINT.get(name)
        if endpoint is None:
            return True, {"error": "unknown_tool", "message": f"Unknown tool: {name}"}

        params: dict[str, str] = {}
        for k, v in (arguments or {}).items():
            if v is None:
                continue
            if isinstance(v, bool):
                params[k] = "1" if v else "0"
            else:
                params[k] = str(v)
        if "tz" not in params and self.default_tz:
            params["tz"] = self.default_tz

        path = f"{endpoint}?{urlencode(params)}" if params else endpoint
        try:
            token = self._read_token()
        except Exception as exc:
            return True, {"error": "auth_config_error", "message": str(exc)}

        headers = {"Authorization": f"Bearer {token}", "Accept": "application/json"}

        for attempt in range(2):
            try:
                conn = self._connect()
                conn.request("GET", path, headers=headers)
                resp = conn.getresponse()
                raw = resp.read().decode("utf-8", errors="replace")
                try:
                    data = json.loads(raw) if raw else {}
                except json.JSONDecodeError:
                    data = {"message": raw[:400]}
                if 200 <= resp.status < 300:
                    return False, data
                # Scrub any accidental token echo just in case
                msg = str(data.get("message") or f"Backend returned HTTP {resp.status}").replace(token, "[redacted]")
                return True, {"error": data.get("error") or "backend_error", "status": resp.status, "message": msg}
            except (http.client.HTTPException, OSError):
                self._reset_conn()
                if attempt == 1:
                    return True, {
                        "error": "service_unavailable",
                        "message": f"ToastLift sync service is unavailable at {self.host}:{self.port}.",
                    }
        return True, {"error": "service_unavailable", "message": "ToastLift sync service request failed."}


class ToastLiftMcpServer:
    """Line-delimited JSON-RPC 2.0 MCP stdio server."""

    def __init__(self, tool_caller: Callable[[str, dict[str, Any]], tuple[bool, Any]]) -> None:
        self._call_tool = tool_caller

    def handle_message(self, msg: dict[str, Any]) -> Optional[dict[str, Any]]:
        if not isinstance(msg, dict) or msg.get("jsonrpc") != "2.0":
            return {
                "jsonrpc": "2.0",
                "id": msg.get("id") if isinstance(msg, dict) else None,
                "error": {"code": -32600, "message": "Invalid JSON-RPC 2.0 request."},
            }

        method = msg.get("method")
        req_id = msg.get("id")
        params = msg.get("params") if isinstance(msg.get("params"), dict) else {}

        # Notifications have no id and expect no response.
        if req_id is None:
            return None

        if method == "initialize":
            requested = params.get("protocolVersion")
            proto = requested if requested in SUPPORTED_PROTOCOL_VERSIONS else SUPPORTED_PROTOCOL_VERSIONS[1]
            return {
                "jsonrpc": "2.0",
                "id": req_id,
                "result": {
                    "protocolVersion": proto,
                    "capabilities": {"tools": {"listChanged": False}},
                    "serverInfo": {"name": SERVER_NAME, "version": SERVER_VERSION},
                    "instructions": (
                        "Read-only ToastLift workout analytics server. Use get_workout_context for completed workout "
                        "analysis in one call, get_live_workout for active/paused in-progress sessions (provisional, "
                        "isolated from permanent history), get_muscle_volume for weekly sets, and query_training_data "
                        "for filtered analytical queries such as plateaus or PRs."
                    ),
                },
            }

        if method == "ping":
            return {"jsonrpc": "2.0", "id": req_id, "result": {}}

        if method == "tools/list":
            return {"jsonrpc": "2.0", "id": req_id, "result": {"tools": TOOLS}}

        if method == "tools/call":
            tool_name = params.get("name")
            arguments = params.get("arguments")
            if not isinstance(tool_name, str) or tool_name not in TOOL_TO_ENDPOINT:
                return {
                    "jsonrpc": "2.0",
                    "id": req_id,
                    "error": {"code": -32602, "message": f"Unknown tool: {tool_name!r}"},
                }
            if arguments is None:
                arguments = {}
            if not isinstance(arguments, dict):
                return {
                    "jsonrpc": "2.0",
                    "id": req_id,
                    "error": {"code": -32602, "message": "Tool arguments must be a JSON object."},
                }
            is_error, payload = self._call_tool(tool_name, arguments)
            compact_text = json.dumps(payload, separators=(",", ":"), ensure_ascii=False)
            return {
                "jsonrpc": "2.0",
                "id": req_id,
                "result": {
                    "content": [{"type": "text", "text": compact_text}],
                    "isError": bool(is_error),
                },
            }

        return {
            "jsonrpc": "2.0",
            "id": req_id,
            "error": {"code": -32601, "message": f"Method not found: {method!r}"},
        }

    def serve_stdio(self, stdin: Any = None, stdout: Any = None) -> int:
        in_stream = stdin or sys.stdin
        out_stream = stdout or sys.stdout
        for raw_line in in_stream:
            line = raw_line.strip()
            if not line:
                continue
            try:
                msg = json.loads(line)
            except json.JSONDecodeError:
                resp = {
                    "jsonrpc": "2.0",
                    "id": None,
                    "error": {"code": -32700, "message": "Parse error: invalid JSON."},
                }
            else:
                resp = self.handle_message(msg)
            if resp is not None:
                out_stream.write(json.dumps(resp, separators=(",", ":"), ensure_ascii=False) + "\n")
                out_stream.flush()
        return 0


def run_mcp_stdio(
    config: SyncHostConfig,
    *,
    default_tz: Optional[str] = None,
    token_file: Optional[Path] = None,
) -> int:
    tz = (default_tz or os.environ.get("TOASTLIFT_DEFAULT_TZ") or "UTC").strip() or "UTC"
    tok = token_file or (config.tokens_dir / "analytics.token")
    client = LoopbackAnalyticsClient(config.host, config.port, tok, default_tz=tz)
    server = ToastLiftMcpServer(client.call_tool)
    return server.serve_stdio()
