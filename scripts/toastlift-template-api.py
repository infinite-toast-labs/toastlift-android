#!/usr/bin/env python3
"""Zero-dependency CLI for ToastLift's on-demand native ADB Template API."""

import argparse
import base64
import json
import os
import re
import subprocess
import sys


PROTECTED_SERIALS = {"emulator-5570"}


def resolve_adb_bin():
    return os.environ.get("ADB_BIN", "adb")


def detect_serial(explicit_serial):
    serial = explicit_serial or os.environ.get("TOASTLIFT_ADB_SERIAL") or os.environ.get("ADB_SERIAL")
    if serial:
        if serial in PROTECTED_SERIALS:
            raise SystemExit(f"Refusing to touch protected device: {serial}")
        return serial
    out = subprocess.check_output([resolve_adb_bin(), "devices"], text=True)
    candidates = []
    for line in out.splitlines()[1:]:
        parts = line.split()
        if len(parts) >= 2 and parts[1] == "device" and parts[0] not in PROTECTED_SERIALS:
            candidates.append(parts[0])
    # Prefer a non-emulator (wireless/USB phone) if exactly one exists
    phones = [c for c in candidates if not c.startswith("emulator-")]
    if len(phones) == 1:
        return phones[0]
    if len(candidates) == 1:
        return candidates[0]
    raise SystemExit(
        f"Specify --serial explicitly. Connected eligible devices: {candidates}"
    )


def call_api(serial, package_id, method, payload_dict=None):
    uri = f"content://{package_id}.template_api"
    cmd = [resolve_adb_bin(), "-s", serial, "shell", "content", "call", "--uri", uri, "--method", method]
    if payload_dict is not None:
        raw_json = json.dumps(payload_dict, separators=(",", ":"), ensure_ascii=False)
        b64 = base64.b64encode(raw_json.encode("utf-8")).decode("ascii")
        cmd.extend(["--extra", f"payload_b64:s:{b64}"])
    proc = subprocess.run(cmd, capture_output=True, text=True)
    if proc.returncode != 0:
        raise RuntimeError(f"adb content call failed (exit {proc.returncode}): {proc.stderr or proc.stdout}")
    combined = proc.stdout + "\n" + proc.stderr
    m = re.search(r"json_b64=([A-Za-z0-9+/=]+)", combined)
    if m:
        decoded = base64.b64decode(m.group(1)).decode("utf-8")
        return json.loads(decoded)
    raise RuntimeError(f"Unexpected content call response: {combined.strip()}")


def main():
    parser = argparse.ArgumentParser(description="Call ToastLift's native ADB Template API")
    parser.add_argument("method", help="ping | list_scopes | search_exercises | list_templates | upsert_template | set_default | archive_template | delete_template")
    parser.add_argument("--serial", "-s", help="ADB serial (e.g. 100.99.165.105:38215)")
    parser.add_argument("--package", "-p", default="dev.toastlabs.toastlift.zstore", help="ToastLift applicationId")
    parser.add_argument("--json", "-j", dest="json_str", help="Inline JSON payload")
    parser.add_argument("--file", "-f", dest="json_file", help="Path to JSON payload file (or '-' for stdin)")
    args = parser.parse_args()

    payload = None
    if args.json_str:
        payload = json.loads(args.json_str)
    elif args.json_file:
        text = sys.stdin.read() if args.json_file == "-" else open(args.json_file, "r", encoding="utf-8").read()
        payload = json.loads(text)

    serial = detect_serial(args.serial)
    resp = call_api(serial, args.package, args.method, payload)
    print(json.dumps(resp, indent=2, ensure_ascii=False))
    if not resp.get("ok"):
        sys.exit(1)


if __name__ == "__main__":
    main()
