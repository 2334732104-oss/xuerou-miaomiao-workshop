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
    private static final Map<UUID, WeakReference<EntityMaid>> LIVE = new ConcurrentHashMap<>();
    private static final Set<UUID> IN_TRANSFER = ConcurrentHashMap.newKeySet();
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
