# Release readiness audit — 2026-12-19 06:35 (Round45)

## Artifact pins verified from live mods directory

| Artifact | Bytes | SHA-256 | Source branch tip |
|---|---:|---|---|
| maidtweaks-1.0.3-beta.jar (soul-ledger road-test build) | 238133 | `57FE2F3E9445C4B6FB155EB1F0EF0AEB5820631DCE5054C50841E41443E28B49` | maidtweaks-soul-ledger `531c4b0` |
| maidguard-1.0.3-beta.5.jar | 30872 | `1FB798AE946B524972627F1A661FF1BC23DDCD9C26C2E310A4EBC963E3C6C897` | maidguard `e7aefec` |
| termbridge-0.1.0.jar (live filename retained; content is hardened 0.2.0 dev build) | 20593 | `482D8D081052D681650B33BF03B537F968E8DF78E25807C6246255F1E3FC8A56` | termbridge `0310dcd` |
| maidtweaks-unification-2.0.0.jar | 106888 | `9139D28081658C5F3C3C717A8B29629A5A36FF90E79770A7E0270A6C90AAA753` | maidtweaks-unification `bb28985` |

All four tracked worktrees local/remote tips above matched via `git ls-remote`; generated `tools/__pycache__` removed from soul-ledger/termbridge worktrees, dirty count0 for each. Artifact hashes are the binaries deployed/live audited, not claims about any GitHub Release asset (none promoted as Stable in this round).

## Clean runtime/persistence state at 06:35:15

- World12138 opened after clean restart; status screen=none, player `(238.92,74,302.79)`, creative, Health20, Food20, mainHand empty, hotbar slot7/8 empty.
- Agent full-level state: e34a1a53 tags[hina,test_melee] idle/DAY/homeMode true/guardActive false/Health40; 0cdf2652 [hina,base_maid] idle/DAY/home true/guard false/Health40; c3b1a7a2 [hina,test_trident] idle/DAY/home false/guard false/Health104. No tombstones/test tags.
- Agent save then offline NBT: Accounts1, Maids4 — real e34a/0cdf/c3b1 + dormant backup seed1ee2, all State0/Gen1; no test UUID.
- Previous round cleanup confirmed no new test backups; offline polluted ledger already removed/archived.

## Gate decision

**Do not publish a Stable GitHub Release from this audit.** Artifacts are pinned/pushed and clean runtime; core soul/film, major conflicts and ten actual-output task probes passed as documented. But the evidence ledger `ROADTEST-STATUS-R41.md` still records: actual world/inventory/interaction effects only 10/45 registered tasks (22.2%), 23 state-only, four addon combat tasks without direct run evidence, plus no production-grade long-duration performance, multiplayer/dedicated-server or visual sign-off. Beta/road-test builds remain available as pushed branches/archived artifacts; stable promotion waits for further verified coverage and any upstream TLM observations (trident CREATIVE_ONLY projectile accumulation, feed work-meal behaviors) to be dispositioned.
