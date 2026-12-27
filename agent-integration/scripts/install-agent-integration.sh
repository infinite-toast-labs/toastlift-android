#!/usr/bin/env bash
# Idempotent macOS host installer for ToastLift MCP server + shared skill (Codex + agy/Gemini).
set -euo pipefail

CONTAINER="${TOASTLIFT_SANDBOX_CONTAINER:-llm-sandbox-android}"
REPO_IN_CONTAINER="/home/gem/workspace/itl/toastlift-android"
LOCAL_BIN="$HOME/.local/bin"
MCP_WRAPPER="$LOCAL_BIN/toastlift-mcp"
SKILL_DEST="$HOME/.agents/skills/toastlift-analytics"
AGY_SKILL_LINK="$HOME/.gemini/config/skills/toastlift-analytics"
AGY_MCP_CONFIG="$HOME/.gemini/config/mcp_config.json"

mkdir -p "$LOCAL_BIN" "$SKILL_DEST/references" "$HOME/.gemini/config/skills"

# 1. Install host MCP wrapper script
docker exec -u gem "$CONTAINER" cat "$REPO_IN_CONTAINER/agent-integration/bin/toastlift-mcp" > "$MCP_WRAPPER.tmp"
chmod 0755 "$MCP_WRAPPER.tmp"
mv "$MCP_WRAPPER.tmp" "$MCP_WRAPPER"

# 2. Install shared skill to ~/.agents/skills/toastlift-analytics/
docker exec -u gem "$CONTAINER" cat "$REPO_IN_CONTAINER/agent-integration/skills/toastlift-analytics/SKILL.md" > "$SKILL_DEST/SKILL.md"
docker exec -u gem "$CONTAINER" cat "$REPO_IN_CONTAINER/agent-integration/skills/toastlift-analytics/references/data-semantics.md" > "$SKILL_DEST/references/data-semantics.md"

# 3. Symlink into ~/.gemini/config/skills so agy discovers it globally
ln -sfn "../../../.agents/skills/toastlift-analytics" "$AGY_SKILL_LINK"

# 4. Configure agy (Gemini) MCP config (~/.gemini/config/mcp_config.json)
python3 - "$AGY_MCP_CONFIG" "$MCP_WRAPPER" <<'PY'
import json, os, sys
from pathlib import Path

cfg_path = Path(sys.argv[1])
wrapper = sys.argv[2]
cfg_path.parent.mkdir(parents=True, exist_ok=True)
data = json.loads(cfg_path.read_text(encoding="utf-8")) if cfg_path.is_file() and cfg_path.stat().st_size > 0 else {}
servers = data.setdefault("mcpServers", {})
servers["toastlift"] = {
    "command": wrapper,
    "args": [],
    "env": {
        "PATH": "/opt/homebrew/bin:/usr/local/bin:/usr/bin:/bin"
    },
}
tmp = cfg_path.with_suffix(".json.tmp")
tmp.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")
os.replace(tmp, cfg_path)
PY

# 5. Configure Codex MCP server
if command -v codex >/dev/null 2>&1; then
  codex mcp remove toastlift >/dev/null 2>&1 || true
  codex mcp add toastlift -- "$MCP_WRAPPER"
else
  echo "Warning: codex CLI not found in PATH; skipped Codex MCP registration." >&2
fi

# 6. Verify stdio MCP handshake and get_sync_status
python3 - "$MCP_WRAPPER" <<'PY'
import json, subprocess, sys, time

wrapper = sys.argv[1]
proc = subprocess.Popen(
    [wrapper],
    stdin=subprocess.PIPE,
    stdout=subprocess.PIPE,
    stderr=subprocess.PIPE,
    text=True,
)
reqs = [
    {"jsonrpc": "2.0", "id": 1, "method": "initialize", "params": {"protocolVersion": "2025-03-26", "clientInfo": {"name": "installer-verify"}}},
    {"jsonrpc": "2.0", "method": "notifications/initialized"},
    {"jsonrpc": "2.0", "id": 2, "method": "tools/list", "params": {}},
    {"jsonrpc": "2.0", "id": 3, "method": "tools/call", "params": {"name": "get_sync_status", "arguments": {}}},
]
t0 = time.perf_counter()
out, err = proc.communicate("\n".join(json.dumps(r) for r in reqs) + "\n", timeout=15)
elapsed_ms = (time.perf_counter() - t0) * 1000.0
assert proc.returncode == 0, f"MCP exited {proc.returncode}: {err}"
lines = [json.loads(l) for l in out.splitlines() if l.strip()]
assert len(lines) == 3, f"Expected 3 JSON-RPC responses, got {len(lines)}"
tools = lines[1]["result"]["tools"]
status_call = lines[2]["result"]
assert not status_call["isError"], f"get_sync_status failed: {status_call}"
status_data = json.loads(status_call["content"][0]["text"])
ver = status_data["permanent_history"]["latest_snapshot_version"]
print(f"Verified toastlift MCP: {len(tools)} tools, snapshot v{ver}, roundtrip {elapsed_ms:.0f} ms")
PY
