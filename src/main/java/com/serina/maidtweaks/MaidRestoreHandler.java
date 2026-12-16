package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.world.backups.MaidBackupsManager;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * One-shot recovery helper: if config/maidtweaks/restore-maid.txt exists, read
 * "playerName|maidUuid|backupFileName", load the TLM maid backup and spawn the
 * maid at the player's safe position, then delete the flag file.
 */
@EventBusSubscriber(modid = "maidtweaks")
public final class MaidRestoreHandler {
    private MaidRestoreHandler() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 0) return;
        Path flag = FMLPaths.CONFIGDIR.get().resolve("maidtweaks").resolve("restore-maid.txt");
        if (!Files.exists(flag)) return;
        try {
            List<String> lines = Files.readAllLines(flag, StandardCharsets.UTF_8);
            String spec = null;
            for (String line : lines) {
                String s = line.trim();
                if (!s.isEmpty() && !s.startsWith("#")) {
                    spec = s;
                    break;
                }
            }
            if (spec == null) {
                Files.deleteIfExists(flag);
                return;
            }
            String[] parts = spec.split("\\|");
            if (parts.length < 3) {
                Files.deleteIfExists(flag);
                return;
            }
            ServerPlayer player = server.getPlayerList().getPlayerByName(parts[0]);
            if (player == null) return;
            UUID maidUuid = UUID.fromString(parts[1]);
            String fileName = parts[2];
            ServerLevel level = player.serverLevel();

            for (EntityMaid existing : level.getEntities(EntityMaid.TYPE, m -> maidUuid.equals(m.getUUID()))) {
                MaidTweaksMod.LOGGER.info("[maidtweaks] maid {} already exists; skipping backup restore", maidUuid);
                Files.deleteIfExists(flag);
                return;
            }

            CompoundTag backup = MaidBackupsManager.getMaidBackFile(player, maidUuid, fileName);
            if (backup.isEmpty()) {
                MaidTweaksMod.LOGGER.warn("[maidtweaks] maid backup {} not found for {}", fileName, maidUuid);
                Files.deleteIfExists(flag);
                return;
            }
            backup.putString("id", "touhou_little_maid:maid");
            Optional<Entity> created = EntityType.create(backup, level);
            if (created.isEmpty() || !(created.get() instanceof EntityMaid maid)) {
                MaidTweaksMod.LOGGER.warn("[maidtweaks] could not create maid from backup {}", fileName);
                Files.deleteIfExists(flag);
                return;
            }
            BlockPos spawn = MaidRestoreHandler.findSpawnPos(level, player);
            maid.moveTo((double) spawn.getX() + 0.5, (double) spawn.getY(), (double) spawn.getZ() + 0.5,
                    player.getYRot(), 0.0F);
            if (!level.addFreshEntity(maid)) {
                MaidTweaksMod.LOGGER.warn("[maidtweaks] could not add restored maid {} to level", maidUuid);
                Files.deleteIfExists(flag);
                return;
            }
            MaidTweaksMod.LOGGER.info("[maidtweaks] restored maid {} from backup {} at {}",
                    maidUuid, fileName, spawn);
            Files.deleteIfExists(flag);
        } catch (Throwable t) {
            MaidTweaksMod.LOGGER.warn("[maidtweaks] maid restore failed: {}", t.toString());
        }
    }

    private static BlockPos findSpawnPos(ServerLevel level, ServerPlayer player) {
        BlockPos base = player.blockPosition();
        for (int dy = 0; dy <= 4; dy++) {
            BlockPos pos = base.above(dy);
            if (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                    && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) {
                return pos;
            }
        }
        return base.above();
    }
}
