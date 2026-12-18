#!/usr/bin/env python3
"""Repeatable single-player road-test helpers for TermBridge Agent API (stdlib only).

This does NOT create or delete maids/world fixtures. The operator/caller must first
prepare an explicitly disposable, owned, default-model test maid with a unique tag,
and must clean TLM backups + polluted ledger offline after stopping the game.

Examples:
  python roadtest_harness.py --dir <config/termbridge> state --type touhou_little_maid:maid --radius 1000
  python roadtest_harness.py --dir <...> bench --samples 12 --radius 1000 --type touhou_little_maid:maid --out perf.json
  python roadtest_harness.py --dir <...> sweep --maid-tag mt_sweep --owner-pos 238.92 74 302.79 --alt-pos 245.92 74 302.79 \
      --tasks touhou_little_maid:farm maidsoulkitchen:furnace --out sweep.json --allow-owner-teleport

`sweep` only reads task state before/after and (optionally) teleports the single player
between two explicit coordinates to exercise follow logic. State-level retention is
not proof of real production, damage, item consumption, or visual correctness.
"""
from __future__ import annotations

import argparse
import json
import os
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from agent_client import request  # noqa: E402


def emit(obj) -> None:
    print(json.dumps(obj, ensure_ascii=False))


def get_dir(arg: str | None) -> Path:
    raw = arg or os.environ.get("TERMBRIDGE_DIR")
    if not raw:
        raise SystemExit("missing --dir or TERMBRIDGE_DIR")
    path = Path(raw)
    if not path.is_dir():
        raise SystemExit(f"not a termbridge directory: {path}")
    return path


def cmd(bridge_dir: Path, command: str, timeout: float = 8.0) -> str:
    """Send one command.txt line and wait for a new result line. Never retry blindly."""
    status = bridge_dir / "status.log"
    before = len(status.read_text(encoding="utf-8", errors="replace").splitlines())
    (bridge_dir / "command.txt").write_text("cmd " + command, encoding="ascii")
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        lines = status.read_text(encoding="utf-8", errors="replace").splitlines()
        fresh = [x for x in lines[before:] if "cmd result" in x]
        if fresh:
            return fresh[-1]
        time.sleep(0.12)
    raise TimeoutError("command result not observed; inspect status.log before retrying: " + command)


def state(**filters) -> dict:
    response = request({"action": "state", **filters}, timeout=45.0)
    if not response.get("ok"):
        raise RuntimeError(f"state failed: {response.get('error')}")
    return response["data"]


def find_maid(tag: str, radius: float = 1000.0) -> dict:
    data = state(radius=radius, type="touhou_little_maid:maid", tag=tag)
    matches = [e for e in data["entities"] if tag in e.get("tags", [])]
    if len(matches) != 1:
        raise RuntimeError(f"expected exactly one disposable maid tagged {tag}, got {len(matches)}")
    return matches[0]


def settled_maid(maid_uuid: str, radius: float = 1000.0, tries: int = 8) -> dict:
    """Some ticks transiently omit a moving maid from a sampled entity list."""
    last_error = "not found"
    for _ in range(tries):
        try:
            entities = state(radius=radius, type="touhou_little_maid:maid")["entities"]
            for entity in entities:
                if entity.get("uuid") == maid_uuid:
                    return entity
        except Exception as exc:  # transport timeout is recorded as an error below
            last_error = str(exc)
        time.sleep(0.6)
    raise RuntimeError(f"maid {maid_uuid} not observed after {tries} tries: {last_error}")


def parser() -> argparse.ArgumentParser:
    root = argparse.ArgumentParser(description="TermBridge Agent road-test helpers (single-player fixtures only)")
    root.add_argument("--dir", help="termbridge config directory; defaults to TERMBRIDGE_DIR")
    sub = root.add_subparsers(dest="command", required=True)

    p_state = sub.add_parser("state", help="read player/entity state")
    p_state.add_argument("--radius", type=float, default=8.0)
    p_state.add_argument("--type", dest="type_filter", default="")
    p_state.add_argument("--tag", default="")

    p_tasks = sub.add_parser("tasks", help="enumerate registered TLM/addon IMaidTask implementations")

    p_bench = sub.add_parser("bench", help="short-window server tick-rate and Agent RTT probe")
    p_bench.add_argument("--samples", type=int, default=12)
    p_bench.add_argument("--interval", type=float, default=0.4)
    p_bench.add_argument("--radius", type=float, default=1000.0)
    p_bench.add_argument("--type", dest="type_filter", default="touhou_little_maid:maid")
    p_bench.add_argument("--out")

    p_sweep = sub.add_parser("sweep", help="state-level task retention sweep with two owner positions")
    p_sweep.add_argument("--maid-tag", required=True, help="tag on an already-created disposable maid")
    p_sweep.add_argument("--tasks", nargs="+", required=True, help="full registered task UIDs")
    p_sweep.add_argument("--owner-pos", nargs=3, type=float, required=True, metavar=("X", "Y", "Z"))
    p_sweep.add_argument("--alt-pos", nargs=3, type=float, required=True, metavar=("X", "Y", "Z"))
    p_sweep.add_argument("--settle", type=float, default=1.3)
    p_sweep.add_argument("--after", type=float, default=1.7)
    p_sweep.add_argument("--out", required=True)
    p_sweep.add_argument("--allow-owner-teleport", action="store_true", help="explicitly permit tp @a[limit=1] in a single-player fixture")
    return root


def do_bench(args, bridge_dir: Path) -> int:
    rows = []
    started = time.monotonic()
    for _ in range(args.samples):
        t0 = time.monotonic()
        try:
            data = state(radius=args.radius, type=args.type_filter)
            rows.append({"wall": round(time.monotonic() - started, 3), "tick": data["tick"],
                         "rtt": round(time.monotonic() - t0, 3), "count": data["entityCount"], "ok": True})
        except Exception as exc:
            rows.append({"wall": round(time.monotonic() - started, 3), "rtt": round(time.monotonic() - t0, 3),
                         "ok": False, "error": str(exc)})
        time.sleep(args.interval)
    good = [r for r in rows if r["ok"]]
    report = {"kind": "short-window-smoke-only", "rows": rows, "samples": len(rows), "ok": len(good)}
    if len(good) >= 2:
        wall = good[-1]["wall"] - good[0]["wall"]
        ticks = good[-1]["tick"] - good[0]["tick"]
        report.update(wall_seconds=wall, tick_delta=ticks, average_tps=round(ticks / wall, 2) if wall > 0 else None,
                      average_rtt=round(sum(r["rtt"] for r in good) / len(good), 3))
    if args.out:
        Path(args.out).write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding="utf-8")
    emit(report)
    return 0 if len(good) == len(rows) else 1


def do_sweep(args, bridge_dir: Path) -> int:
    if not args.allow_owner_teleport:
        raise SystemExit("sweep teleports the first player; pass --allow-owner-teleport after verifying single-player fixture")
    title = find_maid(args.maid_tag)
    mid = title["uuid"]
    owner = list(args.owner_pos)
    alt = list(args.alt_pos)
    rows = []
    for uid in args.tasks:
        try:
            response = request({"action": "set_maid_task", "uuid": mid, "task": uid})
            time.sleep(args.settle)
            before = settled_maid(mid)
            target = alt if owner[0] == args.owner_pos[0] else list(args.owner_pos)
            result = cmd(bridge_dir, "tp @a[limit=1] %s %s %s 0 0" % tuple(target))
            owner = target
            time.sleep(args.after)
            after = settled_maid(mid)
            row = {"requested": uid, "setOk": response.get("ok"), "setError": response.get("error"),
                   "beforeTask": before.get("maidTask"), "beforeClass": before.get("maidTaskClass"),
                   "beforeActivity": before.get("nonCoreActivity"),
                   "afterTask": after.get("maidTask"), "afterActivity": after.get("nonCoreActivity"),
                   "afterY": round(after["y"], 2), "health": after.get("health"),
                   "taskRetained": after.get("maidTask") == uid, "ownerTpResult": result}
        except Exception as exc:
            row = {"requested": uid, "error": str(exc)}
        rows.append(row)
        emit(row)
    report = {"kind": "state-level-only; not production/damage/visual sign-off", "maid": mid, "rows": rows,
              "count": len(rows), "retained": sum(bool(r.get("taskRetained")) for r in rows)}
    Path(args.out).write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding="utf-8")
    emit(report)
    return 0


def main() -> int:
    args = parser().parse_args()
    bridge_dir = get_dir(args.dir)
    if args.command == "state":
        filters = {"radius": args.radius}
        if args.type_filter:
            filters["type"] = args.type_filter
        if args.tag:
            filters["tag"] = args.tag
        emit(state(**filters))
        return 0
    if args.command == "tasks":
        response = request({"action": "maid_tasks"}, timeout=45.0)
        emit(response)
        return 0 if response.get("ok") else 1
    if args.command == "bench":
        return do_bench(args, bridge_dir)
    if args.command == "sweep":
        return do_sweep(args, bridge_dir)
    return 2


if __name__ == "__main__":
    raise SystemExit(main())
