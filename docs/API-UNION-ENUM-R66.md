# R66 TermBridge state enumeration hardening

Observed in R56 polluted environment: vanilla server selector counted 7 maids while Agent state listed 3; historical getAllEntities-only path also previously missed a moving real maid. R66 changes ServerLevel state enumeration to union `getAllEntities()` and player-AABB `getEntities()`, de-duplicated by entity UUID before filtering/rendering. Removes dependence on a single server enumeration view; no new per-tick NBT/inventory polling.

Artifact live filename `termbridge-0.1.0.jar` contains hardened 0.2.0 build: 20755 bytes SHA-256 `8EC1B32AE66A22FED87D1385BEECA48880C9FC677FC177C42AD036C5986E44F7`. Prior renamed0.1 artifact archived (SHA256482D…). Clean restart loaded08:07:43, world ready08:10:07. 30 consecutive Agent state calls returned count3/unique3 each (actual ids 0cdf2652,c3b1a7a2,e34a1a53), no duplicate UUIDs introduced by union. Real tasks idle, health40/104/40. Evidence `R66-UNION-STATE-samples.json`.

This is a code/regression improvement, not a claim the historical transient omission is mathematically impossible. Rare-pollution repro and broader API regression still recommended before Stable. Existing harness/soul regression use state; source-only R66 test is 30 baseline samples, not full53 rerun on new TermBridge. Do not promote Stable solely from this change.

## R67 full regression on new bridge

After clean reload with union build SHA `8EC1B32A…`, hardened `soul_ledger_regression.py` ran end-to-end: **exit0, RESULT 53/53 checks passed**, including vanilla selector counts, forced old remote chunk reload, cross-dimension count, film/death/stale-generation/bell revive. `runtime cleanup executed`. This exercises new enumeration across the soul/film action matrix, not the full gameplay task matrix. stdout/log archived `R67-NEWBRIDGE-53-*`. Post-run interactive save timed out but normal server quit saved; polluted archive archived then removed, two non-real backup dirs moved out, clean relaunch31956 pending final count. Stable still HOLD.
