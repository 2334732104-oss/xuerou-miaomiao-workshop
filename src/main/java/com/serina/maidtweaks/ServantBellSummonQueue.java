package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.world.data.MaidInfo;
import com.github.tartaricacid.touhoulittlemaid.world.data.MaidWorldData;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Summoning a maid whose chunk is not loaded.
 *
 * TLM's MaidWorldData can contain several records for the same maid UUID
 * (addInfo appends without replacing). Always choose the newest timestamp,
 * force-load that chunk, wait for the entity, then use MaidSummonUtil.summonMaid
 * for cross-dimension transfer and full state reset.
 */
@EventBusSubscriber(modid = "maidtweaks")
public final class ServantBellSummonQueue {
    private static final int TIMEOUT_TICKS = 1200;
    private static final List<Pending> PENDING = new ArrayList<>();

    private ServantBellSummonQueue() {
    }

    public static boolean enqueue(ServerPlayer player, UUID maidId) {
        MaidWorldData data = MaidWorldData.get(player.serverLevel());
        if (data == null) return false;
        List<MaidInfo> infos = data.getPlayerMaidInfos(player);
        if (infos == null) return false;
        MaidInfo best = null;
        for (MaidInfo info : infos) {
            if (!maidId.equals(info.getEntityId())) continue;
            if (best == null || info.getTimestamp() >= best.getTimestamp()) {
                best = info;
            }
        }
        if (best == null || best.getDimension() == null) return false;
        String dim = best.getDimension();
        if (!dim.equals(player.level().dimension().location().toString())
                && !MaidConfig.BELL_CROSS_DIMENSION.get()) {
            return false;
        }
        ResourceLocation id = ResourceLocation.tryParse(dim);
        if (id == null) return false;
        ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, id);
        ServerLevel level = player.server.getLevel(dimension);
        if (level == null) return false;
        BlockPos pos = best.getChunkPos();
        if (pos == null) return false;
        ChunkPos chunk = new ChunkPos(pos);
        level.setChunkForced(chunk.x, chunk.z, true);
        PENDING.add(new Pending(player.getUUID(), maidId, dimension, chunk,
                player.server.getTickCount() + TIMEOUT_TICKS));
        player.displayClientMessage(Component.literal("正在从 " + dim + " 召唤女仆..."), true);
        return true;
    }    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) return;
        MinecraftServer server = event.getServer();
        long now = server.getTickCount();
        Iterator<Pending> it = PENDING.iterator();
        while (it.hasNext()) {
            Pending p = it.next();
            ServerLevel level = server.getLevel(p.dimension());
            ServerPlayer player = server.getPlayerList().getPlayer(p.playerId());
            EntityMaid maid = null;
            if (level != null) {
                List<? extends EntityMaid> found = level.getEntities(EntityMaid.TYPE,
                        m -> p.maidId().equals(m.getUUID()));
                if (!found.isEmpty()) maid = found.get(0);
            }
            if (maid != null && player != null && MaidSummonUtil.summonMaid(maid, player)) {
                player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.BELL_BLOCK,
                        SoundSource.BLOCKS, 2.0f, 1.0f);
                release(level, p);
                it.remove();
                continue;
            }
            if (now < (long) p.expiresAt()) continue;
            release(level, p);
            if (player != null) {
                player.displayClientMessage(Component.literal("没能找到女仆"), true);
            }
            it.remove();
        }
    }

    private static void release(ServerLevel level, Pending p) {
        if (level != null) {
            level.setChunkForced(p.chunk().x, p.chunk().z, false);
        }
    }

    private record Pending(UUID playerId, UUID maidId, ResourceKey<Level> dimension, ChunkPos chunk, int expiresAt) {
    }
}