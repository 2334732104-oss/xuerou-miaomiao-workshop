package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.behavior.PositionTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Cat-like idle roam scheduler. Vanilla Cat uses WaterAvoidingRandomStrollGoal
 * (interval 120, half-interval random check -> expected 60 ticks / 3 seconds,
 * LandRandomPos 10x7, speed 0.8). Maids keep the villager/TLM walk speed 0.4
 * and search 10x7, but use the same ~60 tick cadence. Runs in both follow mode
 * (when owner is idle) and home mode so idle maids never stand still.
 */
@EventBusSubscriber(modid = "maidtweaks")
public final class MaidIdleRoamHandler {
    private static final int CHECK_INTERVAL_TICKS = 5;
    private static final int STROLL_INTERVAL_MIN = 50;
    private static final int STROLL_INTERVAL_MAX = 70;
    private static final int STUCK_CHECKS = 4;
    // Idle roaming only: 10% slower than the previous 0.40. Follow and player
    // movement speeds are separate settings and stay unchanged.
    private static final double WALK_SPEED = 0.36;
    private static final Map<UUID, Long> NEXT_ROAM = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> STUCK_COUNTER = new ConcurrentHashMap<>();

    private MaidIdleRoamHandler() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!((Boolean) MaidConfig.ENABLED.get()).booleanValue()) return;
        if (event.getServer().getTickCount() % CHECK_INTERVAL_TICKS != 0) return;
        for (ServerLevel level : event.getServer().getAllLevels()) {
            for (EntityMaid maid : level.getEntities(EntityMaid.TYPE, m -> true)) {
                MaidIdleRoamHandler.tickMaid(level, maid);
            }
        }
    }

    private static void tickMaid(ServerLevel level, EntityMaid maid) {
        UUID id = maid.getUUID();
        if (!MaidIdleRoamHandler.isEligible(maid)) {
            STUCK_COUNTER.remove(id);
            return;
        }
        long now = level.getGameTime();
        Optional<WalkTarget> walkTarget = maid.getBrain().getMemory(MemoryModuleType.WALK_TARGET);
        if (walkTarget.isPresent()) {
            if (MaidIdleRoamHandler.isOwnerTarget(maid, walkTarget.get()) && MaidIdleRoamHandler.isFollowActive(maid)) {
                STUCK_COUNTER.remove(id);
                return;
            }
            boolean moving = maid.getNavigation().getPath() != null && !maid.getNavigation().isDone();
            if (moving) {
                STUCK_COUNTER.remove(id);
                return;
            }
            int stuck = STUCK_COUNTER.merge(id, 1, Integer::sum);
            if (stuck < STUCK_CHECKS) return;
            if (!MaidIdleRoamHandler.isIdleTask(maid)) {
                STUCK_COUNTER.remove(id);
                return;
            }
            maid.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            maid.getBrain().eraseMemory(MemoryModuleType.PATH);
            maid.getBrain().eraseMemory(MemoryModuleType.LOOK_TARGET);
            maid.getNavigation().stop();
            STUCK_COUNTER.remove(id);
        } else {
            STUCK_COUNTER.remove(id);
        }
        if (MaidIdleRoamHandler.isFollowActive(maid)) return;
        long next = NEXT_ROAM.getOrDefault(id, 0L);
        if (now < next) return;
        Vec3 target = MaidIdleRoamHandler.pickIdleTarget(maid);
        if (target != null) {
        double roamSpeed = MaidConfig.ROAM_WALK_SPEED.get();
        maid.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(target, (float) roamSpeed, 0));
            long interval = STROLL_INTERVAL_MIN
                    + maid.getRandom().nextInt(STROLL_INTERVAL_MAX - STROLL_INTERVAL_MIN + 1);
            NEXT_ROAM.put(id, now + interval);
        } else {
            NEXT_ROAM.put(id, now + 20L);
        }
    }
    public static void delayRoam(EntityMaid maid, int ticks) {
        NEXT_ROAM.put(maid.getUUID(), maid.level().getGameTime() + Math.max(1, ticks));
    }

    private static boolean isEligible(EntityMaid maid) {
        if (!maid.isAlive() || !maid.canBrainMoving() || maid.isSleeping() || maid.isPassenger()) return false;
        if (maid.getPersistentData().getBoolean("maidtweaks_going_to_bed")
                || maid.getPersistentData().getBoolean("maidtweaks_swim_to_land")) return false;
        if (MaidSleepHandler.isSleepingOrGoingToBed(maid)) return false;
        if (maid.getTarget() != null || maid.getPersistentData().getBoolean("maidguard_active")) return false;
        return maid.getTask() != null && maid.getTask().enableLookAndRandomWalk(maid);
    }

    private static boolean isIdleTask(EntityMaid maid) {
        return maid.getTask() != null && "idle".equals(maid.getTask().getUid().getPath());
    }

    private static boolean isOwnerTarget(EntityMaid maid, WalkTarget walkTarget) {
        PositionTracker tracker = walkTarget.getTarget();
        return tracker instanceof EntityTracker entityTracker && entityTracker.getEntity() == maid.getOwner();
    }

    private static boolean isFollowActive(EntityMaid maid) {
        if (maid.isHomeModeEnable()) return false;
        if (MaidFollowHandler.isRecallPending(maid)) return true;
        LivingEntity owner = maid.getOwner();
        if (owner == null || owner.level() != maid.level() || owner.isSpectator() || owner.isDeadOrDying()) return false;
        double distSqr = maid.distanceToSqr(owner);
        double max = ((Number) MaidConfig.FOLLOW_WALK_DISTANCE.get()).doubleValue();
        if (distSqr > max * max) {
            if (maid.isInWater() || maid.isUnderWater()) return true;
            return MaidFollowHandler.isOwnerLeaving(owner);
        }
        if (MaidFollowHandler.isOwnerLeaving(owner)) return true;
        return MaidFollowHandler.isSwimFollowActive(maid, owner, distSqr);
    }

    private static Vec3 pickIdleTarget(EntityMaid maid) {
        ServerLevel level = (ServerLevel) maid.level();
        if (maid.isHomeModeEnable()) return pickHomeTarget(level, maid);
        LivingEntity owner = maid.getOwner();
        if (owner != null && owner.level() == level && !owner.isSpectator() && !owner.isDeadOrDying()) {
            if (MaidSwimFollowHandler.shouldWaterIdle(maid, owner)) {
                return MaidSwimFollowHandler.pickWaterIdleTarget(maid, owner);
            }
            double max = ((Number) MaidConfig.FOLLOW_WALK_DISTANCE.get()).doubleValue();
            double maxSqr = max * max;
            for (int attempt = 0; attempt < 16; attempt++) {
                Vec3 candidate = LandRandomPos.getPos(maid, 10, 7);
                if (candidate == null) candidate = LandRandomPos.getPos(maid, 5, 3);
                if (candidate != null && candidate.distanceToSqr(owner.getX(), owner.getY(), owner.getZ()) <= maxSqr) {
                    return candidate;
                }
            }
            // Anchor is always the owner: if near/outside the boundary, choose a
            // natural return point inside the anchor instead of teleporting.
            double dist = Math.sqrt(maid.distanceToSqr(owner));
            if (dist > max * 0.55) {
                double ratio = Math.min(1.0, (max * 0.45) / Math.max(dist, 0.1));
                double tx = owner.getX() + (maid.getX() - owner.getX()) * ratio;
                double tz = owner.getZ() + (maid.getZ() - owner.getZ()) * ratio;
                BlockPos base = BlockPos.containing(tx, maid.getY(), tz);
                BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, base);
                if (ground.distSqr(owner.blockPosition()) <= maxSqr) return Vec3.atBottomCenterOf(ground);
            }
            return null;
        }
        Vec3 pos = LandRandomPos.getPos(maid, 10, 7);
        if (pos == null) pos = LandRandomPos.getPos(maid, 5, 3);
        if (pos != null) return pos;
        BlockPos base = maid.blockPosition().offset(maid.getRandom().nextInt(11) - 5, 0, maid.getRandom().nextInt(11) - 5);
        BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, base);
        if (Math.abs(ground.getX() - maid.blockPosition().getX()) <= 5
                && Math.abs(ground.getZ() - maid.blockPosition().getZ()) <= 5) {
            return Vec3.atBottomCenterOf(ground);
        }
        return null;
    }

    private static Vec3 pickHomeTarget(ServerLevel level, EntityMaid maid) {
        BlockPos center = maid.hasRestriction() ? maid.getRestrictCenter() : null;
        double radius = Math.max(6.0, center != null ? (double) maid.getRestrictRadius() - 2.0 : 30.0);
        double radiusSqr = radius * radius;
        for (int attempt = 0; attempt < 16; attempt++) {
            Vec3 candidate = LandRandomPos.getPos(maid, 10, 7);
            if (candidate == null) continue;
            BlockPos pos = BlockPos.containing(candidate);
            if (!maid.isWithinRestriction(pos) || !MaidHomeArea.isWithinHomeArea(maid, pos)) continue;
            if (center != null && center.distSqr(pos) > radiusSqr) continue;
            return candidate;
        }
        if (center != null) {
            for (int attempt = 0; attempt < 12; attempt++) {
                double angle = maid.getRandom().nextDouble() * Math.PI * 2.0;
                double dist = 2.0 + maid.getRandom().nextDouble() * Math.max(2.0, radius - 3.0);
                BlockPos base = BlockPos.containing(center.getX() + 0.5 + Math.cos(angle) * dist,
                        center.getY(), center.getZ() + 0.5 + Math.sin(angle) * dist);
                BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, base);
                if (!maid.isWithinRestriction(ground) || !MaidHomeArea.isWithinHomeArea(maid, ground)) continue;
                if (center.distSqr(ground) > radiusSqr) continue;
                return Vec3.atBottomCenterOf(ground);
            }
        }
        return null;
    }
}
