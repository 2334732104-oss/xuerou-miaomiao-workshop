package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.api.event.MaidDeathEvent;
import com.github.tartaricacid.touhoulittlemaid.api.event.MaidTickEvent;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Event glue for {@link MaidSoulArchive}; server side only, never cancels death. */
@EventBusSubscriber(modid = MaidTweaksMod.MODID)
public final class MaidSoulArchiveEvents {
    private static final int MIRROR_INTERVAL_TICKS = 20;
    /** At most five local rotating backups of the soul ledger; the oldest slot is overwritten. */
    public static final int LOCAL_BACKUP_SLOTS = 5;
    private static final int BACKUP_CHECK_INTERVAL_TICKS = 200;
    private static final int BACKUP_MIN_INTERVAL_TICKS = 600;
    private static final Map<UUID, WeakReference<EntityMaid>> LIVE = new ConcurrentHashMap<>();
    private static final Set<UUID> IN_TRANSFER = ConcurrentHashMap.newKeySet();
    private static long nextBackupTick = 0L;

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
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) {
            MaidSoulArchive.get(player.server).accountIdFor(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!MaidConfig.ENABLED.get()) return;
        MinecraftServer server = event.getServer();
        int now = server.getTickCount();
        if (now < nextBackupTick || now % BACKUP_CHECK_INTERVAL_TICKS != 0) return;
        try {
            MaidSoulArchive archive = MaidSoulArchive.get(server);
            if (!archive.isBackupPending()) return;
            if (writeRotatingBackup(server, archive)) {
                nextBackupTick = now + BACKUP_MIN_INTERVAL_TICKS;
            }
        } catch (Throwable t) {
            MaidTweaksMod.LOGGER.warn("[maidtweaks] soul ledger local backup tick failed: {}", t.toString());
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        if (!MaidConfig.ENABLED.get()) return;
        try {
            MinecraftServer server = event.getServer();
            MaidSoulArchive archive = MaidSoulArchive.get(server);
            if (archive.isBackupPending()) writeRotatingBackup(server, archive);
        } catch (Throwable t) {
            MaidTweaksMod.LOGGER.warn("[maidtweaks] soul ledger final backup failed: {}", t.toString());
        }
    }

    /**
     * Writes one gzip NBT snapshot of the authoritative ledger into a ring of
     * at most five local files (missing slot first, otherwise oldest file).
     * Uses a temporary file + replace so an interrupted write cannot corrupt
     * the previously valid slot.
     */
    private static boolean writeRotatingBackup(MinecraftServer server, MaidSoulArchive archive) {
        try {
            Path dir = server.getWorldPath(LevelResource.ROOT).resolve("maidtweaks").resolve("soul_ledger_backups");
            Files.createDirectories(dir);
            int slot = -1;
            long oldestTime = Long.MAX_VALUE;
            for (int i = 0; i < LOCAL_BACKUP_SLOTS; i++) {
                Path candidate = dir.resolve("slot-" + i + ".dat");
                if (!Files.exists(candidate)) {
                    slot = i;
                    break;
                }
                long modified = Files.getLastModifiedTime(candidate).toMillis();
                if (modified < oldestTime) {
                    oldestTime = modified;
                    slot = i;
                }
            }
            if (slot < 0) slot = 0;
            CompoundTag snapshot = archive.exportSnapshot(server.registryAccess());
            snapshot.putInt("BackupSlot", slot);
            snapshot.putLong("BackupTick", server.getTickCount());
            snapshot.putLong("BackupEpochMillis", System.currentTimeMillis());
            Path target = dir.resolve("slot-" + slot + ".dat");
            Path tmp = dir.resolve("slot-" + slot + ".dat.tmp");
            NbtIo.writeCompressed(snapshot, tmp);
            try {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            }
            archive.clearBackupPending();
            MaidTweaksMod.LOGGER.info("[maidtweaks] soul ledger local backup written slot={} (max {} rotating copies)",
                    slot, LOCAL_BACKUP_SLOTS);
            return true;
        } catch (Throwable t) {
            archive.markBackupPending();
            MaidTweaksMod.LOGGER.warn("[maidtweaks] soul ledger local backup failed: {}", t.toString());
            return false;
        }
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof EntityMaid maid)) return;
        if (!MaidConfig.ENABLED.get()) return;
        MinecraftServer server = level.getServer();
        try {
            if (!MaidSoulArchive.get(server).acceptJoin(maid, server.getTickCount())) {
                event.setCanceled(true);
            } else {
                track(maid);
            }
        } catch (Throwable t) {
            MaidTweaksMod.LOGGER.warn("[maidtweaks] soul archive join handling failed: {}", t.toString());
        }
    }

    @SubscribeEvent
    public static void onEntityLeave(EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof EntityMaid maid)) return;
        if (!MaidConfig.ENABLED.get()) return;
        UUID id = maid.getUUID();
        LIVE.remove(id);
        if (IN_TRANSFER.contains(id)) return;
        try {
            MinecraftServer server = level.getServer();
            if (server != null && maid.isAlive() && !maid.isRemoved()) {
                MaidSoulArchive.get(server).mirrorLive(maid, server.getTickCount());
            }
        } catch (Throwable t) {
            MaidTweaksMod.LOGGER.warn("[maidtweaks] soul archive leave snapshot failed: {}", t.toString());
        }
    }

    @SubscribeEvent
    public static void onMaidTick(MaidTickEvent event) {
        EntityMaid maid = event.getMaid();
        if (!MaidConfig.ENABLED.get() || !(maid.level() instanceof ServerLevel level)) return;
        UUID id = maid.getUUID();
        if (IN_TRANSFER.contains(id)) return;
        try {
            MinecraftServer server = level.getServer();
            MaidSoulArchive archive = MaidSoulArchive.get(server);
            if (!archive.validateLive(maid)) {
                LIVE.remove(id);
                event.setCanceled(true);
                return;
            }
            LIVE.put(id, new WeakReference<>(maid));
            if (maid.tickCount % MIRROR_INTERVAL_TICKS == 0) {
                archive.mirrorLive(maid, server.getTickCount());
            }
        } catch (Throwable t) {
            if ((maid.tickCount & 255) == 0) {
                MaidTweaksMod.LOGGER.warn("[maidtweaks] soul archive mirror failed: {}", t.toString());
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
            MaidTweaksMod.LOGGER.info("[maidtweaks] soul archive stored death rollback snapshot for {}", maid.getUUID());
        } catch (Throwable t) {
            MaidTweaksMod.LOGGER.warn("[maidtweaks] soul archive death snapshot failed: {}", t.toString());
        }
    }
}
