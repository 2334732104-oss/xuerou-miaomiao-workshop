package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.api.event.MaidDeathEvent;
import com.github.tartaricacid.touhoulittlemaid.api.event.MaidTickEvent;
import com.github.tartaricacid.touhoulittlemaid.api.event.MaidAndItemTransformEvent;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.world.backups.MaidBackupsManager;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.living.AnimalTameEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.minecraft.server.level.ServerPlayer;

/**
 * Performance-first event glue for {@link MaidSoulArchive}.
 *
 * No per-maid per-tick listener. Lifecycle events (join/leave/death/recall)
 * update the archive immediately; a single cheap server tick gate runs at
 * most once per second and only refreshes maids whose low-frequency heartbeat
 * is due. Identical serialized states are not recommitted.
 */
@EventBusSubscriber(modid = MaidTweaksMod.MODID)
public final class MaidSoulArchiveEvents {
    /** Global gate, checked once per second rather than doing work every tick. */
    private static final int SCHEDULER_GATE_TICKS = 20;
    /** Online heartbeat for the immediate snapshot: at most once per 10 seconds per maid. */
    public static final int IMMEDIATE_REFRESH_TICKS = 200;
    private static final Map<UUID, WeakReference<EntityMaid>> LIVE = new ConcurrentHashMap<>();
    /** Maid objects that left visibility/chunk but may still hold a UUID reservation in the level entity manager. */
    private static final Map<UUID, WeakReference<EntityMaid>> DORMANT = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_REFRESH_TICK = new ConcurrentHashMap<>();
    private static final Set<UUID> IN_TRANSFER = ConcurrentHashMap.newKeySet();
    private static final Queue<LegacyCandidate> LEGACY_QUEUE = new ConcurrentLinkedQueue<>();

    /**
     * TLM's film/altar revival creates EntityMaid with a fresh random UUID and
     * only calls readAdditionalSaveData (not Entity.load), so the UUID stored
     * in the film is otherwise ignored. Restore that original UUID before the
     * entity joins; the soul ledger can then promote the same UUID record
     * instead of accidentally enrolling a brand-new maid identity.
     */
    @SubscribeEvent
    public static void onMaidFromItem(MaidAndItemTransformEvent.ToMaid event) {
        EntityMaid maid = event.getMaid();
        CompoundTag data = event.getData();
        if (!data.hasUUID("UUID")) return;
        UUID original = data.getUUID("UUID");
        if (!original.equals(maid.getUUID())) {
            maid.setUUID(original);
        }
    }

    private MaidSoulArchiveEvents() {
    }

    static void beginTransfer(UUID id) {
        IN_TRANSFER.add(id);
    }

    static void endTransfer(UUID id) {
        IN_TRANSFER.remove(id);
    }

    static void track(EntityMaid maid) {
        LIVE.put(maid.getUUID(), new WeakReference<>(maid));
        DORMANT.remove(maid.getUUID());
    }

    /** Weak lookup of an entity that left visibility but may not be GC'd yet. Never scans levels. */
    public static EntityMaid dormant(UUID id) {
        WeakReference<EntityMaid> ref = DORMANT.get(id);
        if (ref == null) return null;
        EntityMaid maid = ref.get();
        if (maid == null) {
            DORMANT.remove(id, ref);
            return null;
        }
        return maid;
    }

    public static EntityMaid live(UUID id) {
        WeakReference<EntityMaid> ref = LIVE.get(id);
        if (ref == null) return null;
        EntityMaid maid = ref.get();
        if (maid == null || maid.isRemoved() || !maid.isAlive()) {
            LIVE.remove(id, ref);
            return null;
        }
        return maid;
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && MaidConfig.ENABLED.get()) {
            MaidSoulArchive archive = MaidSoulArchive.get(player.server);
            archive.accountIdFor(player.getUUID());
            try {
                // Cheap index scan only. Actual backup-file reads are paced one maid per second.
                Map<UUID, MaidBackupsManager.IndexData> index = MaidBackupsManager.getMaidIndexMap(player);
                for (UUID maidId : index.keySet()) {
                    if (archive.hasRecord(maidId)) continue;
                    List<String> files = MaidBackupsManager.getMaidBackupFiles(player, maidId);
                    if (!files.isEmpty()) {
                        LEGACY_QUEUE.offer(new LegacyCandidate(player.getUUID(), maidId, files.get(0)));
                    }
                }
            } catch (Throwable t) {
                MaidTweaksMod.LOGGER.warn("[maidtweaks] legacy maid migration index scan failed: {}", t.toString());
            }
        }
    }

    private record LegacyCandidate(UUID playerId, UUID maidId, String fileName) {
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof EntityMaid maid)) return;
        if (!MaidConfig.ENABLED.get()) return;
        MinecraftServer server = level.getServer();
        try {
            if (!MaidSoulArchive.get(server).acceptJoin(maid, server.getTickCount())) {
                event.setCanceled(true);
            } else if (maid.getOwnerUUID() != null) {
                track(maid);
                LAST_REFRESH_TICK.put(maid.getUUID(), (long) server.getTickCount());
            }
        } catch (Throwable t) {
            MaidTweaksMod.LOGGER.warn("[maidtweaks] soul archive join handling failed: {}", t.toString());
        }
    }

    /**
     * A wild maid may join the level before being tamed. When taming happens,
     * enroll immediately and add her to the live index instead of waiting for
     * an unrelated chunk reload.
     */
    @SubscribeEvent
    public static void onAnimalTamed(AnimalTameEvent event) {
        if (!(event.getEntity() instanceof EntityMaid maid) || !(maid.level() instanceof ServerLevel level)) return;
        if (!MaidConfig.ENABLED.get() || maid.getOwnerUUID() == null) return;
        try {
            MinecraftServer server = level.getServer();
            MaidSoulArchive.get(server).mirrorLive(maid, server.getTickCount());
            track(maid);
            LAST_REFRESH_TICK.put(maid.getUUID(), (long) server.getTickCount());
        } catch (Throwable t) {
            MaidTweaksMod.LOGGER.warn("[maidtweaks] soul archive taming enrollment failed: {}", t.toString());
        }
    }

    @SubscribeEvent
    public static void onEntityLeave(EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof EntityMaid maid)) return;
        if (!MaidConfig.ENABLED.get()) return;
        UUID id = maid.getUUID();
        if (IN_TRANSFER.contains(id) || !maid.isAlive()) {
            LIVE.remove(id);
            LAST_REFRESH_TICK.remove(id);
            return;
        }
        // EntityLeaveLevelEvent also fires when an alive entity merely ends
        // client tracking due to distance (e.g. TLM home-mode teleport).
        // Keep the weak live handle + dormant marker; a tick removes dormant
        // and resumes heartbeats without waiting for a chunk reload.
        LIVE.put(id, new WeakReference<>(maid));
        DORMANT.put(id, new WeakReference<>(maid));
        try {
            MinecraftServer server = level.getServer();
            // isRemoved() may already be true during chunk unload; saveWithoutId still works on this object.
            if (server != null && maid.isAlive()) {
                MaidSoulArchive.get(server).mirrorLive(maid, server.getTickCount());
            }
        } catch (Throwable t) {
            MaidTweaksMod.LOGGER.warn("[maidtweaks] soul archive leave snapshot failed: {}", t.toString());
        }
    }

    /**
     * Cheap re-acquire only while a dormant marker exists. No NBT work here;
     * this exists because leaving tracking range is not entity removal and
     * does not produce a new EntityJoinLevelEvent when she ticks again.
     */
    @SubscribeEvent
    public static void onDormantMaidTicks(MaidTickEvent event) {
        if (DORMANT.isEmpty()) return;
        EntityMaid maid = event.getMaid();
        if (!(maid.level() instanceof ServerLevel level)) return;
        UUID id = maid.getUUID();
        if (DORMANT.remove(id) == null) return;
        MinecraftServer server = level.getServer();
        if (server != null) {
            LIVE.put(id, new WeakReference<>(maid));
            LAST_REFRESH_TICK.put(id, (long) server.getTickCount());
        }
    }

    /** One global, throttled maintenance pass. No per-maid tick hooks. */
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        int now = server.getTickCount();
        if (now % SCHEDULER_GATE_TICKS != 0) return;
        if (!MaidConfig.ENABLED.get() || (LIVE.isEmpty() && LEGACY_QUEUE.isEmpty())) return;
        try {
            MaidSoulArchive archive = MaidSoulArchive.get(server);
            // One-time legacy enrollment: at most one old backup file per second,
            // only while online and only for maids missing from the ledger.
            LegacyCandidate legacy = LEGACY_QUEUE.peek();
            if (legacy != null) {
                ServerPlayer owner = server.getPlayerList().getPlayer(legacy.playerId());
                if (owner == null) {
                    LEGACY_QUEUE.poll();
                } else {
                    LEGACY_QUEUE.poll();
                    if (!archive.hasRecord(legacy.maidId())) {
                        CompoundTag backup = MaidBackupsManager.getMaidBackFile(owner, legacy.maidId(), legacy.fileName());
                        if (archive.seedLegacyBackup(legacy.playerId(), legacy.maidId(), backup, now)) {
                            MaidTweaksMod.LOGGER.info("[maidtweaks] soul ledger enrolled legacy maid {} from TLM backup", legacy.maidId());
                        }
                    }
                }
            }
            for (Map.Entry<UUID, WeakReference<EntityMaid>> entry : LIVE.entrySet()) {
                UUID id = entry.getKey();
                EntityMaid maid = entry.getValue().get();
                if (maid == null || maid.isRemoved() || !maid.isAlive() || IN_TRANSFER.contains(id)) {
                    if (maid == null || maid.isRemoved() || !maid.isAlive()) {
                        LIVE.remove(id, entry.getValue());
                        LAST_REFRESH_TICK.remove(id);
                    }
                    continue;
                }
                if (DORMANT.containsKey(id)) continue; // truly unloaded/inactive: freeze mirror
                long last = LAST_REFRESH_TICK.getOrDefault(id, Long.MIN_VALUE / 2);
                if ((long) now - last < IMMEDIATE_REFRESH_TICKS) continue;
                LAST_REFRESH_TICK.put(id, (long) now);
                archive.mirrorLive(maid, server.getTickCount());
            }
        } catch (Throwable t) {
            if (now % 1200 == 0) {
                MaidTweaksMod.LOGGER.warn("[maidtweaks] soul archive maintenance failed: {}", t.toString());
            }
        }
    }

    /** Observe only. Never cancels or changes vanilla TLM death. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onMaidDeath(MaidDeathEvent event) {
        if (!MaidConfig.ENABLED.get() || event.isCanceled()) return;
        EntityMaid maid = event.getMaid();
        if (!(maid.level() instanceof ServerLevel level)) return;
        try {
            MinecraftServer server = level.getServer();
            MaidSoulArchive.get(server).recordDeath(maid, server.getTickCount());
            LIVE.remove(maid.getUUID());
            DORMANT.remove(maid.getUUID());
            LAST_REFRESH_TICK.remove(maid.getUUID());
            MaidTweaksMod.LOGGER.info("[maidtweaks] soul archive stored death rollback snapshot for {}", maid.getUUID());
        } catch (Throwable t) {
            MaidTweaksMod.LOGGER.warn("[maidtweaks] soul archive death snapshot failed: {}", t.toString());
        }
    }
}
