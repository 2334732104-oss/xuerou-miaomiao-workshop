package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.api.event.MaidDeathEvent;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * Maid bed respawn (independent branch maidtweaks-maid-respawn).
 *
 * Records the bed a maid actually fell asleep in. When that maid later takes
 * lethal damage, the TLM {@link MaidDeathEvent} is cancelled at LOWEST
 * priority and the same EntityMaid is revived at that bed, mirroring vanilla
 * player bed respawn as closely as a mob allows:
 *  - same entity instance/UUID/inventory/favorability/backup data are kept
 *    (no duplicate clone, no item drop);
 *  - fire/freeze/all effects/fall/velocity are cleared and health is restored;
 *  - the stand-up position is resolved with vanilla BedBlock#findStandUpPosition;
 *  - a broken or blocked bed falls back to the overworld spawn when configured;
 *  - a maid that never slept in a bed is left to vanilla TLM death handling.
 *
 * TLM's own extra-life baubles run before this event is posted; they still
 * win and consume the bauble without teleporting the maid.
 */
@EventBusSubscriber(modid = MaidTweaksMod.MODID)
public final class MaidBedRespawnHandler {
    private static final String KEY_DIM = "maidtweaks:last_bed_dim";
    private static final String KEY_X = "maidtweaks:last_bed_x";
    private static final String KEY_Y = "maidtweaks:last_bed_y";
    private static final String KEY_Z = "maidtweaks:last_bed_z";
    private static final int RESPAWN_INVULNERABLE_TICKS = 60;

    private MaidBedRespawnHandler() {
    }

    /** Called at RETURN of EntityMaid#startSleeping on the logical server. */
    public static void rememberSleepingBed(EntityMaid maid, ServerLevel level, BlockPos rawPos) {
        BlockPos pos = maid.getSleepingPos().orElse(rawPos);
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof BedBlock && state.getValue(BedBlock.PART) == BedPart.FOOT) {
            BlockPos head = pos.relative(state.getValue(BedBlock.FACING));
            if (level.getBlockState(head).isBed(level, head, maid)) {
                pos = head;
            }
        }
        CompoundTag data = maid.getPersistentData();
        data.putString(KEY_DIM, level.dimension().location().toString());
        data.putInt(KEY_X, pos.getX());
        data.putInt(KEY_Y, pos.getY());
        data.putInt(KEY_Z, pos.getZ());
        MaidTweaksMod.LOGGER.info("[maidtweaks] maid {} remembered bed {} in {}", maid.getUUID(), pos,
                level.dimension().location());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onMaidDeath(MaidDeathEvent event) {
        if (!MaidConfig.ENABLED.get() || !MaidConfig.MAID_RESPAWN_ENABLED.get()) return;
        if (event.isCanceled()) return;
        EntityMaid maid = event.getMaid();
        if (!(maid.level() instanceof ServerLevel currentLevel) || maid.isRemoved()) return;
        MinecraftServer server = currentLevel.getServer();
        if (server == null) return;

        try {
            RespawnTarget target = resolveTarget(maid, server);
            if (target == null) {
                MaidTweaksMod.LOGGER.info("[maidtweaks] maid {} died without a usable respawn bed; normal death",
                        maid.getUUID());
                return;
            }

            // Release any bed occupancy / vehicle before moving the maid, then
            // clear lethal state exactly at the point where she would die.
            if (maid.isSleeping()) {
                maid.stopSleeping();
            }
            if (maid.isPassenger()) {
                maid.stopRiding();
            }
            maid.clearFire();
            maid.setTicksFrozen(0);
            maid.removeAllEffects();
            maid.setPose(Pose.STANDING);
            maid.setSprinting(false);
            maid.setDeltaMovement(Vec3.ZERO);
            maid.fallDistance = 0.0F;
            maid.hurtTime = 0;
            float maxHealth = Math.max(1.0F, maid.getMaxHealth());
            maid.setHealth(maxHealth);
            maid.setYRot(target.yaw);
            maid.setYHeadRot(target.yaw);
            maid.setYBodyRot(target.yaw);
            maid.setXRot(0.0F);

            boolean moved = maid.teleportTo(target.level, target.position.x, target.position.y, target.position.z,
                    Set.<RelativeMovement>of(), target.yaw, 0.0F);
            if (!moved) {
                MaidTweaksMod.LOGGER.warn("[maidtweaks] maid {} respawn teleport failed; falling back to normal death",
                        maid.getUUID());
                return;
            }
            maid.setYHeadRot(target.yaw);
            maid.setYBodyRot(target.yaw);
            maid.invulnerableTime = RESPAWN_INVULNERABLE_TICKS;
            event.setCanceled(true);

            target.level.sendParticles(net.minecraft.core.particles.ParticleTypes.PORTAL,
                    target.position.x, target.position.y + 1.0D, target.position.z,
                    24, 0.3D, 0.5D, 0.3D, 0.05D);
            MaidTweaksMod.LOGGER.info("[maidtweaks] maid respawn uuid={} reason={} target=({}, {}, {}) dim={}",
                    maid.getUUID(), target.reason,
                    String.format(java.util.Locale.ROOT, "%.3f", target.position.x),
                    String.format(java.util.Locale.ROOT, "%.3f", target.position.y),
                    String.format(java.util.Locale.ROOT, "%.3f", target.position.z),
                    target.level.dimension().location());
            if (maid.getOwner() instanceof ServerPlayer owner && owner.connection != null) {
                String key = target.bed ? "maidtweaks.maid_respawned" : "maidtweaks.maid_respawned_world_spawn";
                owner.displayClientMessage(Component.translatable(key, maid.getDisplayName()), false);
            }
        } catch (Throwable t) {
            MaidTweaksMod.LOGGER.warn("[maidtweaks] maid {} bed respawn failed: {}", maid.getUUID(), t.toString());
        }
    }

    private record RespawnTarget(ServerLevel level, Vec3 position, float yaw, boolean bed, String reason) {
    }

    private static RespawnTarget resolveTarget(EntityMaid maid, MinecraftServer server) {
        CompoundTag data = maid.getPersistentData();
        ResourceKey<Level> bedDimension = null;
        BlockPos bedPos = null;
        if (data.contains(KEY_DIM)) {
            ResourceLocation dimId = ResourceLocation.tryParse(data.getString(KEY_DIM));
            if (dimId != null) {
                bedDimension = ResourceKey.create(Registries.DIMENSION, dimId);
                bedPos = new BlockPos(data.getInt(KEY_X), data.getInt(KEY_Y), data.getInt(KEY_Z));
            }
        }
        // A maid that has never slept in a recorded bed keeps vanilla TLM death
        // handling; world-spawn fallback only applies to a broken/blocked bed.
        if (bedDimension == null || bedPos == null) {
            return null;
        }

        ServerLevel bedLevel = server.getLevel(bedDimension);
        if (bedLevel != null) {
            // Make sure the stored location is actually loaded before testing it.
            bedLevel.getChunkAt(bedPos);
            BlockState state = bedLevel.getBlockState(bedPos);
            if (state.isBed(bedLevel, bedPos, maid) && state.hasProperty(BedBlock.FACING)) {
                Direction facing = state.getValue(BedBlock.FACING);
                Optional<Vec3> stand = BedBlock.findStandUpPosition(maid.getType(), bedLevel, bedPos, facing,
                        maid.getYRot());
                if (stand.isPresent()) {
                    Vec3 position = stand.get();
                    Vec3 away = Vec3.atBottomCenterOf(bedPos).subtract(position).normalize();
                    float yaw = (float) (Mth.wrapDegrees(Math.atan2(away.z, away.x) * 180.0F / Math.PI - 90.0D));
                    return new RespawnTarget(bedLevel, position, yaw, true, "last-slept-bed");
                }
            }
        }

        if (!MaidConfig.MAID_RESPAWN_FALLBACK_WORLD_SPAWN.get()) {
            return null;
        }
        ServerLevel overworld = server.overworld();
        BlockPos spawn = overworld.getSharedSpawnPos();
        if (overworld.getChunkAt(spawn) == null) {
            return null;
        }
        Vec3 safe = findWorldSpawnSpot(overworld, spawn);
        return new RespawnTarget(overworld, safe, 0.0F, false, "world-spawn-fallback");
    }

    private static Vec3 findWorldSpawnSpot(ServerLevel level, BlockPos base) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int radius = 0; radius <= 4; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    for (int dy = 6; dy >= -10; dy--) {
                        cursor.set(base.getX() + dx, base.getY() + dy, base.getZ() + dz);
                        BlockPos below = cursor.below();
                        BlockState floor = level.getBlockState(below);
                        BlockState feet = level.getBlockState(cursor);
                        BlockState head = level.getBlockState(cursor.above());
                        if (!floor.getCollisionShape(level, below).isEmpty()
                                && feet.getCollisionShape(level, cursor).isEmpty()
                                && head.getCollisionShape(level, cursor.above()).isEmpty()
                                && feet.getFluidState().isEmpty() && head.getFluidState().isEmpty()) {
                            return Vec3.atBottomCenterOf(cursor);
                        }
                    }
                }
            }
        }
        return Vec3.atBottomCenterOf(base.above());
    }
}
