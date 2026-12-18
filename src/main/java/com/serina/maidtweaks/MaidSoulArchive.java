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

    /** player UUID -> hidden stable account UUID */
    private final Map<UUID, UUID> accounts = new HashMap<>();
    /** maid UUID -> serialized archive record */
    private final Map<UUID, CompoundTag> maids = new HashMap<>();
    /** Runtime-only flag: archive changed since the last local rotating backup. */
    private boolean backupPending;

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

    /** Marks both the vanilla SavedData dirty flag and our local backup rotation queue. */
    private void markChanged() {
        setDirty();
        backupPending = true;
    }

    public boolean isBackupPending() {
        return backupPending;
    }

    public void clearBackupPending() {
        backupPending = false;
    }

    public void markBackupPending() {
        backupPending = true;
    }

    /** Serializes the complete authoritative archive for a local rotating backup file. */
    public CompoundTag exportSnapshot(HolderLookup.Provider registries) {
        return save(new CompoundTag(), registries);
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
            markChanged();
        }
        return id;
    }

    public CompoundTag record(UUID maidId) {
        CompoundTag rec = maids.get(maidId);
        return rec == null ? null : rec.copy();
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
        return newRecord(id, owner, account, entityGen, STATE_ACTIVE, maid, serverTick);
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
        if (maid == null || !maid.isAlive() || maid.isRemoved() || maid.level().isClientSide()) return false;
        CompoundTag rec = activeRecord(maid, serverTick);
        if (rec == null) return false;
        maids.put(maid.getUUID(), rec);
        markChanged();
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
        maids.put(id, rec);
        markChanged();
    }

    /**
     * Validate a maid that has just joined a server level.
     * Returns false when the instance was a stale generation and has been discarded.
     */
    public boolean acceptJoin(EntityMaid maid, long serverTick) {
        UUID id = maid.getUUID();
        CompoundTag existing = maids.get(id);
        if (existing == null) return mirrorLive(maid, serverTick);
        long recGen = existing.getLong("Gen");
        int state = existing.getInt("State");
        long entityGen = new CompoundData(maid).getLong(KEY_GEN);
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
        if (snapshot.isEmpty()) return null;
        long newGen = recGen + 1L;
        CompoundTag forgeData = snapshot.contains("NeoForgeData", Tag.TAG_COMPOUND)
                ? snapshot.getCompound("NeoForgeData") : new CompoundTag();
        forgeData.putLong(KEY_GEN, newGen);
        forgeData.putUUID(KEY_ACCOUNT, account);
        snapshot.put("NeoForgeData", forgeData);
        snapshot.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(EntityMaid.TYPE).toString());

        ServerLevel destination = player.serverLevel();
        Optional<Entity> created = EntityType.create(snapshot, destination);
        if (created.isEmpty() || !(created.get() instanceof EntityMaid copy)) return null;
        copy.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0.0F);
        MaidSoulArchiveEvents.beginTransfer(maidId);
        try {
            if (live != null) {
                live.discard();
            }
            if (!destination.addFreshEntity(copy)) {
                copy.discard();
                return null;
            }
            MaidSummonUtil.arrive(copy, player);
            CompoundTag stored = newRecord(maidId, rec.getUUID("Owner"), account, newGen, STATE_ACTIVE, copy, player.server.getTickCount());
            maids.put(maidId, stored);
            markChanged();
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
