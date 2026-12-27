# ToastLift 1.0.34

- Live Workout Sync automatically syncs active and paused workouts to your private host without creating permanent backups until you finish. Abandoning clears the live session and resuming restores it cleanly.
- Main workout Hero card now includes a green/red/gray live connection indicator (tap for last sync time and Retry now) plus a Sync now option in the workout overflow menu.
- Automatic reconnection resumes immediately when switching back to ToastLift after re-enabling internet or Tailscale VPN, with capped exponential retries and seamless offline workout completion.
- Added shared read-only ToastLift Analytics MCP server and agent skill for fast historical and mid-workout LLM coaching.

Device testing on the dedicated Zstore emulator (`emulator-5580`) was skipped because that emulator was offline; verified with full unit tests, lint, offline release manifest checks, and live backend/MCP integration tests.
