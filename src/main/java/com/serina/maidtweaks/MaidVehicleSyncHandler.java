package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Keep a maid's vehicle riding state in sync with the owner:
 * - if the owner is riding the same vehicle/root vehicle, leave TLM's native
 *   riding logic completely untouched;
 * - if the owner is not riding that vehicle (or the maid is in any other
 *   vehicle by herself), dismount her and teleport her down to safe ground.
 * TLM chairs (EntitySit) and other non-vehicle mounts are never touched.
 */
@EventBusSubscriber(modid = "maidtweaks")
public final class MaidVehicleSyncHandler {
    private MaidVehicleSyncHandler() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 10 != 0) return;
        for (ServerLevel level : server.getAllLevels()) {
            List<? extends EntityMaid> riding = level.getEntities(EntityMaid.TYPE, EntityMaid::isPassenger);
            for (EntityMaid maid : riding) {
                Entity root = maid.getRootVehicle();
                if (!(root instanceof VehicleEntity)) continue;
                LivingEntity owner = maid.getOwner();
                Entity ownerRoot = owner != null ? owner.getRootVehicle() : null;
                if (ownerRoot == root) continue;
                maidtweaks$dismountAndTeleportDown(maid, root);
            }
        }
    }

    private static void maidtweaks$dismountAndTeleportDown(EntityMaid maid, Entity root) {
        if (!(maid.level() instanceof ServerLevel level)) return;
        Vec3 dismount = null;
        try {
            dismount = root.getDismountLocationForPassenger(maid);
        } catch (Throwable ignored) {
        }
        double x = dismount != null ? dismount.x() : maid.getX();
        double z = dismount != null ? dismount.z() : maid.getZ();
        Vec3 target = maidtweaks$findGround(level, x, maid.getY(), z);

        maid.stopRiding();
        if (maid.isPassenger()) {
            Entity remaining = maid.getVehicle();
            if (remaining != null) remaining.ejectPassengers();
        }
        maid.teleportTo(target.x, target.y, target.z);
        maid.setDeltaMovement(Vec3.ZERO);
        maid.fallDistance = 0.0F;
        try {
            maid.getNavigation().stop();
        } catch (Throwable ignored) {
        }
        MaidTweaksMod.LOGGER.info("[maidtweaks] dismounted maid {} from vehicle {} (owner not in same vehicle), teleported to {}",
                maid.getUUID(), root.getType().builtInRegistryHolder().key().location(), target);
    }

    private static Vec3 maidtweaks$findGround(ServerLevel level, double x, double startY, double z) {
        BlockPos base = BlockPos.containing(x, startY, z);
        int bottom = Math.max(level.getMinBuildHeight(), base.getY() - 64);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = base.getY(); y >= bottom; y--) {
            pos.set(base.getX(), y, base.getZ());
            BlockState at = level.getBlockState(pos);
            BlockState below = level.getBlockState(pos.below());
            BlockState above = level.getBlockState(pos.above());
            if (!below.getCollisionShape(level, pos.below()).isEmpty()
                    && at.getCollisionShape(level, pos).isEmpty()
                    && above.getCollisionShape(level, pos.above()).isEmpty()
                    && at.getFluidState().isEmpty()) {
                return new Vec3((double) base.getX() + 0.5, y, (double) base.getZ() + 0.5);
            }
        }
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, base.getX(), base.getZ());
        return new Vec3((double) base.getX() + 0.5, surface, (double) base.getZ() + 0.5);
    }
}
