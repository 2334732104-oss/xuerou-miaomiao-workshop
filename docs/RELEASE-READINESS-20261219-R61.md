# Release readiness re-audit — Round61 (2026-12-19)

Current live MaidTweaks candidate supersedes R55 hash and includes durable recall-copy retirement fix (3666811, docs6212921).

| artifact | bytes | SHA-256 |
|---|---:|---|
| maidtweaks-1.0.3-beta.jar | 239615 | `F18BA1B5793DFE14A2188ECFB49A262D5ADD55372583B8D0A16FEC3B14FC2085` |
| maidguard-1.0.3-beta.5.jar | 30872 | `1FB798AE946B524972627F1A661FF1BC23DDCD9C26C2E310A4EBC963E3C6C897` |
| termbridge-0.1.0.jar | 20593 | `482D8D081052D681650B33BF03B537F968E8DF78E25807C6246255F1E3FC8A56` |
| maidtweaks-unification-2.0.0.jar | 106888 | `9139D28081658C5F3C3C717A8B29629A5A36FF90E79770A7E0270A6C90AAA753` |

Local/remote branch tips audited equal: soul-ledger6212921, maidguarde7aefec, termbridge0310dcd, unificationbb28985; generated pycache removed, dirty0. No Stable GitHub Release published.

## Current verification state

- Durable recall fix: full regression48/48, vanilla tagged0/total3, remote reload tagged0, normal restart still tagged0/total3; Agent save offline Accounts1/Maids3 three real only. Candidate replaces prior57FE backup which remains rollback archive.
- World07:57:13 clean; player baseline creative20/20 main empty slots7/8 empty; three real healthy idle guardfalse no tombstones.
- Coverage unchanged actual outputs16/45=35.6%; soul regression coverage now includes durable remote retirement.
- Still HOLD: Agent historical list omission not proven fixed; cross-dimension old-copy reload, corrupted/offline chunk recovery and concurrent recall not specifically tested. Other open gaps: 4 addon combat no direct run, 16 addon state-only, most addon production, isolated TACZ/MaidSpell accounting, broad friendly/AOE hazard, multi-hour GC/memory/50+ dense AI, multiplayer/dedicated, vehicle/aircraft/camera/visual. Upstream TLM observations documented not patched.
- Gate: repaired recall blocker does not equal full production signoff. Keep road-test candidate pushed/archived; do not promote Stable yet.
