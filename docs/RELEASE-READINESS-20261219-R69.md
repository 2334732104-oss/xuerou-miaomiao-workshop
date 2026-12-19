# Release readiness audit — 2026-12-19 08:17+ (Round69)

Supersedes R61 pins: TermBridge is now union-enumeration build; MaidTweaks F18 candidate unchanged since durable recall fix.

| Artifact live | Bytes | SHA-256 |
|---|---:|---|
| maidtweaks-1.0.3-beta.jar | 239615 | `F18BA1B5793DFE14A2188ECFB49A262D5ADD55372583B8D0A16FEC3B14FC2085` |
| maidguard-1.0.3-beta.5.jar | 30872 | `1FB798AE946B524972627F1A661FF1BC23DDCD9C26C2E310A4EBC963E3C6C897` |
| termbridge-0.1.0.jar (live filename for union 0.2.0 build) | 20755 | `8EC1B32AE66A22FED87D1385BEECA48880C9FC677FC177C42AD036C5986E44F7` |
| maidtweaks-unification-2.0.0.jar | 106888 | `9139D28081658C5F3C3C717A8B29629A5A36FF90E79770A7E0270A6C90AAA753` |

Local and remote branch tips equal at audit: soul-ledger a38ddf5 (code fix3666811, hardened test a91403b); maidguard e7aefec; termbridge e981ad3 (code fix1511406); unification bb28985. All dirty0. No Stable GitHub Release created.

## Validated on these live binaries

- Recall persistent-copy retirement: full strengthened regression **53/53 PASS** on new TermBridge, including vanilla counts, forced reload old remote overworld chunk, cross-dimension recall. Normal restart08:17:17: vanilla tagged0/total3; Agent3 unique real; save offline Accounts1/Maids3 all State0 Gen1; no tombstones/player baseline.
- Earlier separate manual nether old-position reload showed tagged0. Agent state union enumeration baseline30 samples count3/unique3 and passes entire53 regression.
- Coverage unchanged: actual outputs16/45=35.6%, partial interactions2, deep-state chain4, state-only17, idle smoke1, selection-only1, direct-run untested4. Existing soul/film/guard/safety/performance evidence retained; fixed binaries were not all re-exercised for every prior gameplay test after bridge union change beyond53 regression and baseline.

## Gate

**HOLD Stable.** Open items: addon combat4 untested/direct; addon16 state-only and most actual production untested; broad friendly/AOE/summoned damage; isolated TACZ/MaidSpell damage/ammo/mana; corrupted/offline chunk and concurrent recall; multi-hour GC/memory/50+ dense AI; multiplayer/dedicated; vehicle/aircraft/camera/visual. Upstream TLM trident/work-meal behavior documented not patched. Candidate branch/artifacts are road-test deliverables only.
