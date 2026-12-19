#!/usr/bin/env python3
"""Read-only verifier for the tested MishangUC + Sinytra Connector stack.

Usage:
  python tools/verify_stack.py --mods-dir "<game>/mods"

It hashes existing jars, never downloads, copies, deletes, edits, or launches
anything. Exit code 0 means every required artifact fingerprint was found once.
"""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import sys


def sha256_file(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(block)
    return digest.hexdigest().upper()


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--mods-dir", required=True, type=Path)
    parser.add_argument(
        "--manifest",
        type=Path,
        default=Path(__file__).resolve().parent.parent / "manifest.json",
    )
    args = parser.parse_args(argv)

    if not args.mods_dir.is_dir():
        print(f"FAIL mods directory not found: {args.mods_dir}")
        return 2

    manifest = json.loads(args.manifest.read_text(encoding="utf-8"))
    jars = sorted(p for p in args.mods_dir.iterdir() if p.is_file() and p.suffix.lower() == ".jar")
    if not jars:
        print(f"FAIL no .jar files in: {args.mods_dir}")
        return 2

    print(f"Checking {len(jars)} jars in {args.mods_dir} (read-only)")
    digests = {path: sha256_file(path) for path in jars}
    all_ok = True

    for artifact in manifest["artifacts"]:
        if not artifact.get("required"):
            continue
        accepted = [value.upper() for value in artifact["acceptedHashes"]]
        matches = [path for path, digest in digests.items() if digest in accepted]
        label = f"{artifact['id']} {artifact['version']}"

        if len(matches) == 1:
            found = matches[0]
            digest = digests[found]
            if digest == accepted[0]:
                print(f"PASS {label} | {found.name} | SHA256 {digest}")
            else:
                print(f"WARN {label} | {found.name} | SHA256 {digest}")
                print("     Recognized alternate fingerprint validated in the real full-modpack run,")
                print("     not the canonical upstream release asset. Keep provenance for this file.")
        elif len(matches) == 0:
            all_ok = False
            print(f"FAIL {label} | expected one of SHA256 {', '.join(accepted)} | not found")
            if artifact["id"] == "connector":
                print("     Ensure a matching Sinytra Connector release is installed; do not guess a newer build.")
            elif artifact["id"] == "ffapi":
                print("     This tested runtime uses FFAPI 2.3.4. Newer 2.3.6 requires a newer NeoForge.")
        else:
            all_ok = False
            print(f"FAIL {label} | duplicate matching jars are installed: {', '.join(p.name for p in matches)}")
            print("     Keep exactly one copy of each dependency in the mods directory.")

    forbidden_ffapi = "BCBB5D8479032690D53DEBFCF61C0477080FF6D1D4DAE9A9A85122B47377646A"
    wrong = [path for path, digest in digests.items() if digest == forbidden_ffapi]
    if wrong:
        all_ok = False
        print("FAIL known-incompatible FFAPI 0.116.15+2.3.6 is installed:")
        for path in wrong:
            print(f"     {path.name} | requires NeoForge 21.1.262+; tested runtime is 21.1.235")

    if all_ok:
        print("RESULT PASS: required fingerprints found once each. This verifies files only, not a live game session.")
        return 0
    print("RESULT FAIL: resolve the items above before using the tested compatibility recipe.")
    return 1


if __name__ == "__main__":
    sys.exit(main())
