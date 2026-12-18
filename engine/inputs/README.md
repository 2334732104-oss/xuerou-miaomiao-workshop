# Inputs not shipped

The engine reads two locally derived inputs that are intentionally absent from this public archive:

1. `UNIFY_AUDIT_DIR` (default `engine/inputs/modpack-static-audit`):
   - `item_same_name_enriched.json`: same-display-name cross-mod item groups with usage features from the local modpack audit.
   - `item_tag_overlap_groups.json`: item tag membership overlaps.
2. `UNIFY_RESTORE_DATA` (default `engine/inputs/restore-datapack/data`):
   - `minecraft/recipe/*.json`: the four vanilla recipes restored because empty third-party overrides were shadowing them.

Provide equivalents from your own pack audit to rebuild. `engine/ghosts.json` is included because it is the output of the runtime validation probe. No third-party jar, texture, save, player name/UUID, token or private absolute path is required or shipped by this branch.
