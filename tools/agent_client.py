#!/usr/bin/env python3
"""Tiny stdlib client for TermBridge 0.2.0 file-based Agent API.

Usage:
  python agent_client.py state --radius 8
  python agent_client.py use_block --x 248 --y 121 --z 305
  python agent_client.py --raw '{"action":"save"}'

The config directory defaults to %APPDATA%/.minecraft/config/termbridge on
Windows; pass --dir or set TERMBRIDGE_DIR for custom game instances.
Requests are assigned an incrementing unique id; the response file is read
only when its id matches.
"""
from __future__ import annotations
import argparse
import json
import os
from pathlib import Path
import sys
import time
import uuid


def config_dir(explicit: str | None = None) -> Path:
    if explicit:
        return Path(explicit)
    if os.environ.get("TERMBRIDGE_DIR"):
        return Path(os.environ["TERMBRIDGE_DIR"])
    return Path.home() / "AppData" / "Roaming" / ".minecraft" / "config" / "termbridge"


def request(payload: dict, directory: str | None = None, timeout: float = 12.0) -> dict:
    d = config_dir(directory)
    d.mkdir(parents=True, exist_ok=True)
    payload = dict(payload)
    payload["id"] = payload.get("id") or uuid.uuid4().hex
    req = d / "agent-request.json"
    resp = d / "agent-response.json"
    tmp = d / "agent-request.json.tmp"
    tmp.write_text(json.dumps(payload, ensure_ascii=False), encoding="utf-8")
    os.replace(tmp, req)
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        if resp.exists():
            try:
                data = json.loads(resp.read_text(encoding="utf-8"))
            except (OSError, json.JSONDecodeError):
                time.sleep(0.05)
                continue
            if data.get("id") == payload["id"]:
                return data
        time.sleep(0.05)
    raise TimeoutError(f"no matching response for request id {payload['id']} in {timeout}s")


def main(argv: list[str]) -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--dir", dest="directory")
    parser.add_argument("--timeout", type=float, default=12.0)
    parser.add_argument("--raw", help="full JSON request object")
    parser.add_argument("action", nargs="?")
    parser.add_argument("args", nargs=argparse.REMAINDER)
    ns = parser.parse_args(argv)
    if ns.raw:
        payload = json.loads(ns.raw)
    else:
        if not ns.action:
            parser.error("action or --raw required")
        payload = {"action": ns.action}
        i = 0
        while i < len(ns.args):
            option = ns.args[i]
            if option == "--":
                i += 1
                continue
            if not option.startswith("--"):
                parser.error(f"expected option, got {option!r}")
            key = option[2:].replace("-", "_")
            if i + 1 < len(ns.args) and not ns.args[i + 1].startswith("--"):
                raw = ns.args[i + 1]
                try:
                    payload[key] = json.loads(raw)
                except json.JSONDecodeError:
                    payload[key] = raw
                i += 2
            else:
                payload[key] = True
                i += 1
    response = request(payload, ns.directory, ns.timeout)
    print(json.dumps(response, ensure_ascii=False, indent=2))
    return 0 if response.get("ok") else 1


if __name__ == "__main__":
    raise SystemExit(main(sys.argv[1:]))
