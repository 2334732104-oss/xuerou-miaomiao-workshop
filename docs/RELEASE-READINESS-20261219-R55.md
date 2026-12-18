# Release readiness re-audit — 2026-12-19 07:21 (Round55)

Supersedes Round45 `RELEASE-READINESS-20261219-R45.md` only for current coverage counts/environment state. Stable decision remains HOLD.

## Artifact pins unchanged and live

| Artifact | Bytes | SHA-256 | Source branch at audit |
|---|---:|---|---|
| maidtweaks-1.0.3-beta.jar | 238133 | `57FE2F3E9445C4B6FB155EB1F0EF0AEB5820631DCE5054C50841E41443E28B49` | maidtweaks-soul-ledger `e2229b6` (before this docs report commit) |
| maidguard-1.0.3-beta.5.jar | 30872 | `1FB798AE946B524972627F1A661FF1BC23DDCD9C26C2E310A4EBC963E3C6C897` | maidguard `e7aefec` |
| termbridge-0.1.0.jar (live filename; hardened content) | 20593 | `482D8D081052D681650B33BF03B537F968E8DF78E25807C6246255F1E3FC8A56` | termbridge `0310dcd` |
| maidtweaks-unification-2.0.0.jar | 106888 | `9139D28081658C5F3C3C717A8B29629A5A36FF90E79770A7E0270A6C90AAA753` | maidtweaks-unification `bb28985` |

All four local branch tips matched `git ls-remote origin` at audit; generated `tools/__pycache__` removed again, all four worktrees dirty=0. No new binary/code change in Rounds45–54: only tests/docs; actual live hashes match the tested artifacts above. No GitHub Release was created/promoted in these rounds.

## Clean live/persistence state at 07:21:21

- Relaunch following RT-ADDON-001 cleanup reached `status screen=none` on world12138.
- Player `(238.92,74,302.79)`, creative, Health20/Food20, main empty, hotbar slots7/8 empty.
- Real maids: 0cdf `idle/DAY/home=true/guard=false/Health40`; e34a same; c3b1 `idle/DAY/home=false/guard=false/Health104`. No tombstones.
- Agent save ↔ offline NBT Accounts1/Maids4 (three real + dormant seed1ee2), all State0/Gen1; no temporary test UUID. TLM owner backup cleanup kept only four real UUID directories; polluted test archive archived outside saves and deleted.

## Current evidence totals (not pass rates)

- Actual world/inventory/interaction outputs: **16 of 45 registered tasks (35.6%)**. Original TLM actual15; addons actual1 (`maid_useful_task:maid_tree`, oak_log×4 from real generated oak trunk). Honey two branches; RT8/RT17/RT18/RT19/RT20/RT21/RT22/RT23C/RT24/RT24B/RT-ADDON-001 etc recorded in git docs.
- Partial actual interaction2 (feed; gun_attack TACZ real participation without isolated ammo accounting).
- Deep restoration/state chain4 (attack/farm/fishing/maidsoulkitchen:furnace) without full production.
- State-only17 (original board_games1 + addon16); idle roam smoke1; guard-selection-only1 (spell far); untested direct run4 (spell melee + lost maid3).
- Sum16+2+4+17+1+1+4=45.
- Soul/film automated **48/48 PASS** on final combination remains last rerun Round32; no binary changes since. Guard beta.5 fixes, follow-only-idle fix, sleep wake, multi-threat real kills, negative cow, safety/swim, bridge hardening all archived. RT-PERF-002 two-minute real3 baseline120/120 Agent state count3 average20.01 tps, memory change not GC-attributed. None is production-scale longevity/multiplayer/visual signoff.

## Gate decision

**HOLD Stable.** Improvements since R45: more real TLM effects (snow/melon/cocoa/sugar_cane/honey), combat actual outputs (crossbow/trident/danmaku), extended baseline performance, first real addon production. Remaining open: 4 addon combat no direct run, 16 addon state-only, no real addon cooking/kitchen/storage/restaurant/kaleidoscope production, no reliable TACZ/MaidSpell isolated damage/ammo/mana accounting, no broad friendly/AOE/summoned-entity friendly-fire matrix, no multi-hour/GC/memory-curve/dense-50+ benchmark, no multiplayer/dedicated server, vehicle/aircraft/camera/photo copy/visual GUI/particle/animation. Upstream TLM observations (trident CREATIVE_ONLY copies, work-meal samples) documented not patched. Stability publication only after further gate evidence; keep road-test branches pushed/archived.
