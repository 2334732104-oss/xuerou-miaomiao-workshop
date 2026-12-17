#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Build dist/MaidTweaks-ModChinese.zip from pack/ and validate all zh_cn.json."""
import json
import re
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PACK = ROOT / 'pack'
DIST = ROOT / 'dist'
OUT = DIST / 'MaidTweaks-ModChinese.zip'
PLACEHOLDER = re.compile(r'%(?:\d+\$)?[dsf]|%[a-z]|\{[^{}]+\}|§[0-9a-fk-or]')


def main():
    if not (PACK / 'pack.mcmeta').is_file():
        print('missing pack/pack.mcmeta', file=sys.stderr)
        return 1
    json.loads((PACK / 'pack.mcmeta').read_text(encoding='utf-8'))
    files = []
    keys_total = 0
    for f in sorted(PACK.rglob('*')):
        if not f.is_file():
            continue
        rel = f.relative_to(PACK).as_posix()
        if f.suffix == '.json':
            data = json.loads(f.read_text(encoding='utf-8'))
            if not isinstance(data, dict):
                print('not an object:', rel, file=sys.stderr)
                return 1
            for k, v in data.items():
                if not isinstance(k, str) or not isinstance(v, str) or not v.strip():
                    print('bad value:', rel, k, file=sys.stderr)
                    return 1
            keys_total += len(data)
        files.append((f, rel))
    DIST.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(OUT, 'w', zipfile.ZIP_DEFLATED) as z:
        for f, rel in files:
            z.write(f, rel)
        z.writestr(
            'README-MaidTweaks-ModChinese.txt',
            'MaidTweaks ModChinese pack (localization completion). '
            'Missing keys only; merges over mod jars and CFPA language pack. '
            'Machine-assisted translations; not official.\n',
        )
    print(f'Built {OUT} ({OUT.stat().st_size} bytes), {len(files)} pack files, {keys_total} keys')
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
