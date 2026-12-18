package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Persistent "soul ledger" for maid tweaks (the reliable road, independent of
 * chunk loading and of the live entity universe).
 *
 * Each player gets a hidden stable account UUID. Every owned maid is mirrored
 * into this world-saved archive as full vanilla NBT keyed by the maid UUID,
 * stamped with a monotonically increasing generation. A newer generation is
 * the sole authoritative copy; an old-generation entity that later leaks in
 * from an unloaded chunk is rejected on join/tick.
 *
 * Bell recall reads the archive (or a freshly captured live copy) and creates
 * the destination EntityMaid through the same NBT round-trip TLM Camera/Photo
 * and Smart Slab use. No world entity searches and no forced chunk loads.
 *
 * Death is mirrored as state DEAD by an observing MaidDeathEvent listener, so
 * a later film/rollback integration can restore the complete pre-death data.
 */
public final class MaidSoulArchive extends SavedData {
    private static final String DATA_NAME = "maidtweaks_soul_archive";
    public static final String KEY_GEN = "maidtweaks:soul_generation";
    public static final String KEY_ACCOUNT = "maidtweaks:soul_account";
    public static final int STATE_ACTIVE = 0;
    public static final int STATE_DEAD = 1;
    /** One immediate snapshot is always kept current; up to four slower periodic snapshots rotate beside it. */
    public static final int PERIODIC_SNAPSHOT_SLOTS = 4;
    /** Wall-clock cadence: immune to server tick count resetting on every restart. */
    public static final long PERIODIC_SNAPSHOT_INTERVAL_MILLIS = 60_000L;

    /** player UUID -> hidden stable account UUID */
    private final Map<UUID, UUID> accounts = new HashMap<>();
    /** maid UUID -> serialized archive record */
    private final Map<UUID, CompoundTag> maids = new HashMap<>();

    private MaidSoulArchive() {
    }

    public static MaidSoulArchive get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(MaidSoulArchive::new, MaidSoulArchive::load), DATA_NAME);
    }

    private static MaidSoulArchive load(CompoundTag tag, HolderLookup.Provider registries) {
        MaidSoulArchive archive = new MaidSoulArchive();
        ListTag accountList = tag.getList("Accounts", Tag.TAG_COMPOUND);
        for (int i = 0; i < accountList.size(); i++) {
            CompoundTag e = accountList.getCompound(i);
            if (e.hasUUID("Player") && e.hasUUID("Account")) archive.accounts.put(e.getUUID("Player"), e.getUUID("Account"));
        }
        ListTag maidList = tag.getList("Maids", Tag.TAG_COMPOUND);
        for (int i = 0; i < maidList.size(); i++) {
            CompoundTag e = maidList.getCompound(i);
            if (e.hasUUID("Maid")) archive.maids.put(e.getUUID("Maid"), e.copy());
        }
        return archive;
    }

    /** Every record holds at most five saves: Snapshot (immediate) + Periodic list (max 4, oldest overwritten). */
    private static ListTag rotatedPeriodic(CompoundTag existing, CompoundTag instantSnapshot, long gen, long tick, long wallMillis) {
        ListTag list = new ListTag();
        if (existing != null && existing.contains("Periodic", Tag.TAG_LIST)) {
            ListTag old = existing.getList("Periodic", Tag.TAG_COMPOUND);
            for (int i = 0; i < old.size(); i++) list.add(old.getCompound(i).copy());
        }
        CompoundTag slot = new CompoundTag();
        slot.put("Snapshot", instantSnapshot.copy());
        slot.putLong("Gen", gen);
        slot.putLong("Time", tick);
        slot.putLong("WallTime", wallMillis);
        list.add(slot);
        while (list.size() > PERIODIC_SNAPSHOT_SLOTS) list.remove(0); // oldest periodic save overwritten
        return list;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag accountList = new ListTag();
        for (Map.Entry<UUID, UUID> e : accounts.entrySet()) {
            CompoundTag c = new CompoundTag();
            c.putUUID("Player", e.getKey());
            c.putUUID("Account", e.getValue());
            accountList.add(c);
        }
        tag.put("Accounts", accountList);
        ListTag maidList = new ListTag();
        for (CompoundTag rec : maids.values()) maidList.add(rec.copy());
        tag.put("Maids", maidList);
        return tag;
    }

    public UUID accountIdFor(UUID playerId) {
        UUID id = accounts.get(playerId);
        if (id == null) {
            id = UUID.randomUUID();
            accounts.put(playerId, id);
            setDirty();
        }
        return id;
    }

    public CompoundTag record(UUID maidId) {
        CompoundTag rec = maids.get(maidId);
        return rec == null ? null : rec.copy();
    }

    public boolean hasRecord(UUID maidId) {
        return maids.containsKey(maidId);
    }

    /**
     * One-time legacy enrollment from a TLM automatic backup. This is a
     * provisional generation-1 snapshot for an old maid never seen by the
     * archive; once her real live entity loads it immediately supersedes it.
     */
    public boolean seedLegacyBackup(UUID ownerId, UUID maidId, CompoundTag backup, long serverTick) {
        if (backup == null || backup.isEmpty() || maids.containsKey(maidId)) return false;
        if (!backup.hasUUID("Owner") || !ownerId.equals(backup.getUUID("Owner"))) return false;
        String typeId = backup.getString("id");
        if (!typeId.isEmpty() && !"touhou_little_maid:maid".equals(typeId)) return false;
        UUID account = accountIdFor(ownerId);
        CompoundTag snapshot = backup.copy();
        snapshot.putUUID("UUID", maidId);
        CompoundTag forgeData = snapshot.contains("NeoForgeData", Tag.TAG_COMPOUND)
                ? snapshot.getCompound("NeoForgeData") : new CompoundTag();
        forgeData.putLong(KEY_GEN, 1L);
        forgeData.putUUID(KEY_ACCOUNT, account);
        snapshot.put("NeoForgeData", forgeData);
        CompoundTag rec = new CompoundTag();
        rec.putUUID("Maid", maidId);
        rec.putUUID("Owner", ownerId);
        rec.putUUID("Account", account);
        rec.putLong("Gen", 1L);
        rec.putInt("State", STATE_ACTIVE);
        rec.putLong("Updated", serverTick);
        rec.putString("Source", "TLM_BACKUP");
        rec.putString("Dim", "");
        rec.putDouble("X", 0.0D);
        rec.putDouble("Y", 0.0D);
        rec.putDouble("Z", 0.0D);
        rec.put("Snapshot", snapshot);
        rec.put("Periodic", new ListTag());
        rec.putLong("LastPeriodic", 0L);
        rec.putLong("LastPeriodicWall", 0L);
        maids.put(maidId, rec);
        setDirty();
        return true;
    }

    /** True only when this owner's maid is recorded as actually dead in the ledger. */
    public boolean isRecordedDead(UUID ownerId, UUID maidId) {
        CompoundTag rec = maids.get(maidId);
        return rec != null && rec.getInt("State") == STATE_DEAD && ownerId.equals(rec.getUUID("Owner"));
    }

    private CompoundTag activeRecord(EntityMaid maid, long serverTick) {
        UUID owner = maid.getOwnerUUID();
        if (owner == null) return null;
        UUID account = accountIdFor(owner);
        UUID id = maid.getUUID();
        CompoundData data = new CompoundData(maid);
        CompoundTag existing = maids.get(id);
        long recGen = existing == null ? 0L : existing.getLong("Gen");
        int recState = existing == null ? STATE_ACTIVE : existing.getInt("State");
        long entityGen = data.getLong(KEY_GEN);
        if (existing != null && entityGen > 0 && entityGen < recGen) return null; // stale copy: never overwrite authority
        if (entityGen == 0 || (recState == STATE_DEAD && maid.isAlive())) {
            entityGen = recGen + 1L;
        } else if (entityGen > recGen) {
            recGen = entityGen;
        }
        data.putLong(KEY_GEN, entityGen);
        data.putUUID(KEY_ACCOUNT, account);
        CompoundTag rec = newRecord(id, owner, account, entityGen, STATE_ACTIVE, maid, serverTick);
        ListTag periodic = new ListTag();
        long lastPeriodic = existing == null ? 0L : existing.getLong("LastPeriodic");
        long lastPeriodicWall = existing == null ? 0L : existing.getLong("LastPeriodicWall");
        if (existing != null && existing.contains("Periodic", Tag.TAG_LIST)) {
            ListTag old = existing.getList("Periodic", Tag.TAG_COMPOUND);
            for (int i = 0; i < old.size(); i++) periodic.add(old.getCompound(i).copy());
        }
        long nowWall = System.currentTimeMillis();
        if (existing == null || lastPeriodicWall == 0L || nowWall < lastPeriodicWall
                || nowWall - lastPeriodicWall >= PERIODIC_SNAPSHOT_INTERVAL_MILLIS) {
            periodic = rotatedPeriodic(existing, rec.getCompound("Snapshot"), entityGen, serverTick, nowWall);
            lastPeriodic = serverTick;
            lastPeriodicWall = nowWall;
        }
        rec.put("Periodic", periodic);
        rec.putLong("LastPeriodic", lastPeriodic);
        rec.putLong("LastPeriodicWall", lastPeriodicWall);
        return rec;
    }

    private CompoundTag newRecord(UUID id, UUID owner, UUID account, long gen, int state, EntityMaid maid, long tick) {
        CompoundTag rec = new CompoundTag();
        rec.putUUID("Maid", id);
        rec.putUUID("Owner", owner);
        rec.putUUID("Account", account);
        rec.putLong("Gen", gen);
        rec.putInt("State", state);
        rec.putLong("Updated", tick);
        rec.putString("Dim", maid.level().dimension().location().toString());
        rec.putDouble("X", maid.getX());
        rec.putDouble("Y", maid.getY());
        rec.putDouble("Z", maid.getZ());
        CompoundTag snapshot = new CompoundTag();
        maid.saveWithoutId(snapshot);
        rec.put("Snapshot", snapshot);
        return rec;
    }

    /** Periodic or event-driven mirror of a loaded, alive, owned maid. */
    public boolean mirrorLive(EntityMaid maid, long serverTick) {
        // isRemoved() may already be true in EntityLeaveLevelEvent during chunk unload.
        if (maid == null || !maid.isAlive() || maid.level().isClientSide()) return false;
        UUID id = maid.getUUID();
        CompoundTag existing = maids.get(id);
        CompoundTag rec = activeRecord(maid, serverTick);
        if (rec == null) return false;
        // Deduplicate identical states: heartbeat serialization alone must not dirty SavedData.
        if (existing != null
                && existing.getLong("Gen") == rec.getLong("Gen")
                && existing.getInt("State") == rec.getInt("State")
                && existing.getLong("LastPeriodic") == rec.getLong("LastPeriodic")
                && existing.getLong("LastPeriodicWall") == rec.getLong("LastPeriodicWall")
                && existing.getCompound("Snapshot").equals(rec.getCompound("Snapshot"))) {
            return false;
        }
        maids.put(id, rec);
        setDirty();
        return true;
    }

    /** Observing death snapshot: never cancels death; stores complete pre-death NBT as DEAD. */
    public void recordDeath(EntityMaid maid, long serverTick) {
        if (maid == null || maid.level().isClientSide()) return;
        UUID owner = maid.getOwnerUUID();
        if (owner == null) return;
        UUID account = accountIdFor(owner);
        UUID id = maid.getUUID();
        CompoundData data = new CompoundData(maid);
        CompoundTag existing = maids.get(id);
        long gen = Math.max(1L, Math.max(data.getLong(KEY_GEN), existing == null ? 0L : existing.getLong("Gen")));
        data.putLong(KEY_GEN, gen);
        data.putUUID(KEY_ACCOUNT, account);
        CompoundTag rec = newRecord(id, owner, account, gen, STATE_DEAD, maid, serverTick);
        ListTag periodic = new ListTag();
        long lastPeriodic = 0L;
        long lastPeriodicWall = 0L;
        if (existing != null) {
            lastPeriodic = existing.getLong("LastPeriodic");
            lastPeriodicWall = existing.getLong("LastPeriodicWall");
            if (existing.contains("Periodic", Tag.TAG_LIST)) {
                ListTag old = existing.getList("Periodic", Tag.TAG_COMPOUND);
                for (int i = 0; i < old.size(); i++) periodic.add(old.getCompound(i).copy());
            }
        }
        rec.put("Periodic", periodic);
        rec.putLong("LastPeriodic", lastPeriodic);
        rec.putLong("LastPeriodicWall", lastPeriodicWall);
        maids.put(id, rec);
        setDirty();
    }

    /**
     * Validate a maid that has just joined a server level.
     * Returns false when the instance was a stale generation and has been discarded.
     */
    public boolean acceptJoin(EntityMaid maid, long serverTick) {
        // Only tamed/owned maids belong to the soul ledger. Wild maids are not
        // enrolled, not tracked, and must always be allowed to join untouched.
        if (maid.getOwnerUUID() == null) return true;
        UUID id = maid.getUUID();
        CompoundTag existing = maids.get(id);
        if (existing == null) return mirrorLive(maid, serverTick);
        long recGen = existing.getLong("Gen");
        int state = existing.getInt("State");
        long entityGen = new CompoundData(maid).getLong(KEY_GEN);
        // Untagged old entity is only accepted for a virgin/provisional generation 1.
        // After a recall advanced a seeded legacy record to gen 2+, that old chunk
        // copy must be rejected even though it never carried our NeoForgeData keys.
        if (entityGen == 0 && state == STATE_ACTIVE && recGen > 1) {
            maid.discard();
            MaidTweaksMod.LOGGER.info("[maidtweaks] soul archive rejected untagged legacy maid {} (authority gen={})", id, recGen);
            return false;
        }
        if (entityGen > 0 && entityGen < recGen) {
            maid.discard();
            MaidTweaksMod.LOGGER.info("[maidtweaks] soul archive rejected stale maid {} gen={} (authority gen={})", id, entityGen, recGen);
            return false;
        }
        if (state == STATE_DEAD && maid.isAlive()) {
            // Film / backup revival came back with an old generation (or none): promote it.
            return mirrorLive(maid, serverTick);
        }
        if (entityGen == 0) return mirrorLive(maid, serverTick);
        return true;
    }

    /** Returns false if the live instance is stale and should not tick. */
    public boolean validateLive(EntityMaid maid) {
        CompoundTag rec = maids.get(maid.getUUID());
        if (rec == null) return true;
        if (rec.getInt("State") == STATE_DEAD) return true; // normal death flow handles it
        long entityGen = new CompoundData(maid).getLong(KEY_GEN);
        long recGen = rec.getLong("Gen");
        if (entityGen > 0 && entityGen < recGen) {
            maid.discard();
            MaidTweaksMod.LOGGER.info("[maidtweaks] soul archive discarded stale maid {} gen={} (authority gen={})", maid.getUUID(), entityGen, recGen);
            return false;
        }
        return true;
    }

    private record RecallSnapshot(CompoundTag snapshot, long gen, UUID account, UUID owner) {
    }

    /**
     * Deterministic archive-to-entity recall. The caller supplies the live
     * instance from our in-memory weak index, or null when the source is not
     * loaded. No level entity scan, no chunk force-load.
     */
    public EntityMaid recall(ServerPlayer player, UUID maidId, EntityMaid liveOrNull) {
        CompoundTag rec = maids.get(maidId);
        if (rec == null || rec.getInt("State") != STATE_ACTIVE) return null;
        if (!player.getUUID().equals(rec.getUUID("Owner"))) return null;
        UUID account = rec.getUUID("Account");
        if (!account.equals(accountIdFor(player.getUUID()))) return null;
        long recGen = rec.getLong("Gen");
        EntityMaid live = liveOrNull;
        boolean usableLive = live != null && live.isAlive() && !live.isRemoved()
                && live.getUUID().equals(maidId) && live.level() instanceof ServerLevel
                && live.getPersistentData().getLong(KEY_GEN) >= recGen;
        CompoundTag snapshot;
        if (usableLive) {
            CompoundTag fresh = new CompoundTag();
            live.saveWithoutId(fresh);
            snapshot = fresh;
        } else {
            live = null;
            snapshot = rec.getCompound("Snapshot").copy();
        }
        if (snapshot.isEmpty()) {
            MaidTweaksMod.LOGGER.warn("[maidtweaks] soul recall precheck: empty snapshot id={}", maidId);
            return null;
        }
        long newGen = recGen + 1L;
        // A weak handle/discard only fixes the in-memory projection. The old
        // copy can still be persisted in the remote chunk that held her when
        // the bell was used. Load that recorded chunk now, retire every stored
        // copy of this UUID, and write the removal before creating the new
        // authoritative generation; otherwise the remote copy resurrects when
        // the owner later visits/reloads it.
        purgeRecordedStoredCopies(player.server, maidId, rec);
        CompoundTag forgeData = snapshot.contains("NeoForgeData", Tag.TAG_COMPOUND)
                ? snapshot.getCompound("NeoForgeData") : new CompoundTag();
        forgeData.putLong(KEY_GEN, newGen);
        forgeData.putUUID(KEY_ACCOUNT, account);
        snapshot.put("NeoForgeData", forgeData);
        snapshot.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(EntityMaid.TYPE).toString());

        ServerLevel destination = player.serverLevel();
        // Same-session unloaded entities can remain reserved in the level's
        // entity manager even though they no longer tick or show up in queries.
        // Evict that dormant old projection via our weak handle before adding
        // the new authoritative copy with the same UUID.
        EntityMaid dormant = MaidSoulArchiveEvents.dormant(maidId);
        if (dormant != null && dormant != live) {
            try {
                if (!dormant.isRemoved()) dormant.discard();
            } catch (Throwable ignored) {
            }
        }
        Optional<Entity> created = EntityType.create(snapshot, destination);
        if (created.isEmpty() || !(created.get() instanceof EntityMaid copy)) {
            MaidTweaksMod.LOGGER.warn("[maidtweaks] soul recall precheck: EntityType.create empty/invalid id={} usableLive={} snapKeys={} snapId={} uuid={}",
                    maidId, usableLive, snapshot.getAllKeys(), snapshot.getString("id"), snapshot.hasUUID("UUID") ? snapshot.getUUID("UUID") : "none");
            return null;
        }
        copy.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0.0F);
        MaidSoulArchiveEvents.beginTransfer(maidId);
        try {
            if (live != null) live.discard();
            if (!destination.addFreshEntity(copy)) {
                MaidTweaksMod.LOGGER.warn("[maidtweaks] soul recall precheck: addFreshEntity rejected id={} usableLive={} dormant={}",
                        maidId, usableLive, dormant != null);
                copy.discard();
                return null;
            }
            try {
                // Persist both sides immediately: retirement of the old
                // remote entity and arrival of the authoritative generation.
                destination.save(null, true, true);
            } catch (Throwable t) {
                MaidTweaksMod.LOGGER.warn("[maidtweaks] soul recall post-save failed for {}: {}", maidId, t.toString());
            }
            MaidSummonUtil.arrive(copy, player);
            CompoundTag stored = newRecord(maidId, rec.getUUID("Owner"), account, newGen, STATE_ACTIVE, copy, player.server.getTickCount());
            ListTag periodic = new ListTag();
            if (rec.contains("Periodic", Tag.TAG_LIST)) {
                ListTag old = rec.getList("Periodic", Tag.TAG_COMPOUND);
                for (int i = 0; i < old.size(); i++) periodic.add(old.getCompound(i).copy());
            }
            stored.put("Periodic", periodic);
            stored.putLong("LastPeriodic", rec.getLong("LastPeriodic"));
            stored.putLong("LastPeriodicWall", rec.getLong("LastPeriodicWall"));
            maids.put(maidId, stored);
            setDirty();
            MaidSoulArchiveEvents.track(copy);
            return copy;
        } catch (Throwable t) {
            MaidTweaksMod.LOGGER.warn("[maidtweaks] soul archive recall failed for {}: {}", maidId, t.toString());
            if (!copy.isRemoved()) copy.discard();
            return null;
        } finally {
            MaidSoulArchiveEvents.endTransfer(maidId);
        }
    }

    /** Retire persisted copies in the chunk recorded by the ledger, not just loaded projections. */
    private static void purgeRecordedStoredCopies(MinecraftServer server, UUID maidId, CompoundTag rec) {
        String dim = rec.getString("Dim");
        if (dim.isEmpty() || !rec.contains("X") || !rec.contains("Z")) return;
        ResourceLocation key = ResourceLocation.tryParse(dim);
        ServerLevel oldLevel = key == null ? null : server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, key));
        if (oldLevel == null) return;
        List<EntityMaid> hints = new java.util.ArrayList<>();
        EntityMaid h = MaidSoulArchiveEvents.live(maidId); if (h != null) hints.add(h);
        h = MaidSoulArchiveEvents.dormant(maidId); if (h != null && !hints.contains(h)) hints.add(h);
        // Archive coordinates can lag behind a weak/dormant remote entity; use
        // both recorded and live-handle coordinates, and check both dimensions.
        List<ServerLevel> levels = new java.util.ArrayList<>();
        List<int[]> chunks = new java.util.ArrayList<>();
        levels.add(oldLevel); chunks.add(new int[]{((int)Math.floor(rec.getDouble("X"))) >> 4, ((int)Math.floor(rec.getDouble("Z"))) >> 4});
        for (EntityMaid hint : hints) {
            if (hint.level() instanceof ServerLevel hl && hint.getPersistentData() != null) {
                levels.add(hl); chunks.add(new int[]{hint.chunkPosition().x, hint.chunkPosition().z});
            }
        }
        MaidSoulArchiveEvents.beginTransfer(maidId);
        try {
            for (int i = 0; i < levels.size(); i++) {
                ServerLevel lv = levels.get(i); int[] cc = chunks.get(i);
                lv.getChunk(cc[0], cc[1]);
                List<EntityMaid> stale = new java.util.ArrayList<>();
                for (Entity e : lv.getAllEntities()) {
                    if (e instanceof EntityMaid m && maidId.equals(m.getUUID())) stale.add(m);
                }
                for (EntityMaid m : stale) m.discard();
                if (!stale.isEmpty()) {
                    MaidTweaksMod.LOGGER.info("[maidtweaks] soul recall retired {} stored projection(s) id={} level={} chunk={},{}",
                            stale.size(), maidId, lv.dimension().location(), cc[0], cc[1]);
                }
            }
        } catch (Throwable t) {
            MaidTweaksMod.LOGGER.warn("[maidtweaks] soul recall stored-copy purge failed id={}: {}", maidId, t.toString());
        } finally {
            MaidSoulArchiveEvents.endTransfer(maidId);
        }
    }

    /** Small helper: writes through to the entity's persistent NeoForgeData. */
    private static final class CompoundData {
        private final CompoundTag data;

        CompoundData(EntityMaid maid) {
            this.data = maid.getPersistentData();
        }

        long getLong(String key) {
            return data.getLong(key);
        }

        void putLong(String key, long value) {
            data.putLong(key, value);
        }

        void putUUID(String key, UUID value) {
            data.putUUID(key, value);
        }
    }
}
