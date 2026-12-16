package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.behavior.PositionTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Swim-to-shore helper.
 *
 * A maid in water never targets the owner directly when the owner is on land;
 * she first targets an adjacent shoreline block. Once she is dry and grounded,
 * SWIM_TO_LAND is cleared and normal ground following resumes. This prevents the
 * water-edge oscillation between TLM's water navigation and ground navigation.
 * When the owner is also in water, the owner remains the follow target.
 */
@EventBusSubscriber(modid = "maidtweaks")
public final class MaidSwimFollowHandler {
    private static final int SHORE_SEARCH_RADIUS = 18;
    private static final int SHORE_CACHE_TICKS = 60;
    private static final String SWIM_TO_LAND = "maidtweaks_swim_to_land";
    private static final Map<UUID, CachedShore> SHORE_CACHE = new ConcurrentHashMap<>();

    private MaidSwimFollowHandler() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!MaidConfig.ENABLED.get() || !MaidConfig.SWIM_FOLLOW_TO_LAND.get()) return;
        int interval = Math.max(1, MaidConfig.SWIM_FOLLOW_INTERVAL.get());
        if (event.getServer().getTickCount() % interval != 0) return;
        for (ServerLevel level : event.getServer().getAllLevels()) {
            for (EntityMaid maid : level.getEntities(EntityMaid.TYPE, m -> true)) {
                if (!maid.isAlive() || !maid.canBrainMoving()) continue;
                if (maid.getTarget() != null
                        || maid.getPersistentData().getBoolean("maidguard_active")
                        || maid.getPersistentData().getBoolean("maidtweaks_going_to_bed")
                        || MaidSleepHandler.isSleepTimeAtHome(maid)) continue;
                boolean wet = maid.isInWater() || maid.isUnderWater();
                if (wet) {
                    handleSwimming(level, maid);
                } else if (maid.getPersistentData().getBoolean(SWIM_TO_LAND)) {
                    // Stop swim physics as soon as the maid is out of water; keep the
                    // shore target until she actually lands instead of re-targeting
                    // the owner mid-jump (the old edge twitch).
                    maid.getSwimManager().setWantToSwim(false);
                    if (maid.onGround()) {
                        handleReachedLand(maid);
                    }
                }
            }
        }
    }

    private static void handleSwimming(ServerLevel level, EntityMaid maid) {
        if (!maid.getPersistentData().getBoolean(SWIM_TO_LAND)) {
            maid.getPersistentData().putBoolean(SWIM_TO_LAND, true);
            if (maid.isHomeModeEnable()) {
                maid.restrictTo(maid.blockPosition(), 64);
            }
        }
        // Do not force wantToSwim: TLM's navigation manager must clear it when the
        // shore end node is reached so ground movement can jump out cleanly.
        maid.getSwimManager().setGoingToBreath(false);
        refreshWaterBreathing(maid);
        ensureSwimTarget(level, maid, maid.getOwner());
    }

    public static void ensureSwimTarget(ServerLevel level, EntityMaid maid, LivingEntity owner) {
        double speed = MaidConfig.FOLLOW_WALK_SPEED.get();
        int stop = 1;
        if (!maid.isHomeModeEnable() && owner != null && owner.level() == level) {
            if (owner.isInWater() || owner.isUnderWater()) {
                if (maid.distanceToSqr(owner) > (double) (stop * stop)
                        && !isTracking(maid, owner)) {
                    BehaviorUtils.setWalkAndLookTargetMemories(maid, owner, (float) speed, stop);
                }
                return;
            }
            // Owner on land: aim for the shore first.
            if (setShoreTarget(level, maid, speed, stop)) return;
            if (maid.distanceToSqr(owner) <= 32.0 * 32.0 && !isTracking(maid, owner)) {
                BehaviorUtils.setWalkAndLookTargetMemories(maid, owner, (float) speed, stop);
                return;
            }
        }
        setShoreTarget(level, maid, speed, stop);
    }

    private static boolean setShoreTarget(ServerLevel level, EntityMaid maid, double speed, int stop) {
        BlockPos shore = getShore(level, maid);
        if (shore == null) return false;
        if (!isTracking(maid, shore)) {
            BehaviorUtils.setWalkAndLookTargetMemories(maid, shore, (float) speed, stop);
        }
        return true;
    }
    private static void refreshWaterBreathing(EntityMaid maid) {
        if (!MaidConfig.SWIM_WATER_BREATHING.get()) return;
        MobEffectInstance current = maid.getEffect(MobEffects.WATER_BREATHING);
        if (current != null && current.getDuration() > 60) return;
        maid.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,
                MaidConfig.SWIM_BUFF_DURATION.get(), 0, false, true, true));
    }

    private static void handleReachedLand(EntityMaid maid) {
        maid.getPersistentData().remove(SWIM_TO_LAND);
        SHORE_CACHE.remove(maid.getUUID());
        maid.getSwimManager().setWantToSwim(false);
        maid.getSwimManager().setReadyToLand(false);
        try {
            if (maid.getNavigation() != maid.getNavigationManager().getBasicNavigation()) {
                maid.getNavigationManager().resetNavigation();
            }
        } catch (Throwable ignored) {
        }
        try {
            maid.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            maid.getBrain().eraseMemory(MemoryModuleType.PATH);
        } catch (Throwable ignored) {
        }
        if (maid.isHomeModeEnable()) {
            try {
                maid.getSchedulePos().restrictTo(maid);
            } catch (Throwable ignored) {
            }
        }
        LivingEntity owner = maid.getOwner();
        if (!maid.isHomeModeEnable() && owner != null && owner.level() == maid.level()
                && !owner.isInWater() && !owner.isUnderWater()) {
            int stopDistance = MaidConfig.FOLLOW_STOP_DISTANCE.get();
            if (maid.distanceToSqr(owner) > (double) (stopDistance * stopDistance)
                    && !isTracking(maid, owner)) {
                BehaviorUtils.setWalkAndLookTargetMemories(maid, owner,
                        MaidConfig.FOLLOW_WALK_SPEED.get().floatValue(), stopDistance);
            }
        }
    }

    private static BlockPos getShore(ServerLevel level, EntityMaid maid) {
        UUID id = maid.getUUID();
        long now = level.getGameTime();
        CachedShore cached = SHORE_CACHE.get(id);
        if (cached != null && now < cached.expiresAt()) {
            if (cached.pos() == null || (isShore(level, cached.pos()) && hasAdjacentWater(level, cached.pos()))) {
                return cached.pos();
            }
        }
        BlockPos shore = findShore(level, maid.blockPosition());
        SHORE_CACHE.put(id, new CachedShore(shore, now + SHORE_CACHE_TICKS));
        return shore;
    }

    private static boolean isTracking(EntityMaid maid, LivingEntity owner) {
        return maid.getBrain().getMemory(MemoryModuleType.WALK_TARGET).map(walkTarget -> {
            PositionTracker tracker = walkTarget.getTarget();
            return tracker instanceof EntityTracker entityTracker && entityTracker.getEntity() == owner;
        }).orElse(false);
    }

    private static boolean isTracking(EntityMaid maid, BlockPos pos) {
        return maid.getBrain().getMemory(MemoryModuleType.WALK_TARGET)
                .map(walkTarget -> pos.equals(walkTarget.getTarget().currentBlockPosition()))
                .orElse(false);
    }

    private static boolean isShore(ServerLevel level, BlockPos pos) {
        BlockState at = level.getBlockState(pos);
        if (!at.getFluidState().isEmpty() || at.blocksMotion()
                || !at.getCollisionShape(level, pos).isEmpty()) return false;
        BlockState below = level.getBlockState(pos.below());
        if (!below.blocksMotion() || !below.getFluidState().isEmpty()) return false;
        BlockState above = level.getBlockState(pos.above());
        return above.getFluidState().isEmpty() && !above.blocksMotion();
    }

    private static boolean hasAdjacentWater(ServerLevel level, BlockPos pos) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (level.getFluidState(pos.relative(dir)).is(FluidTags.WATER)) return true;
        }
        return false;
    }

    private static BlockPos findShore(ServerLevel level, BlockPos center) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int r = 1; r <= SHORE_SEARCH_RADIUS; ++r) {
            BlockPos best = null;
            double bestScore = Double.MAX_VALUE;
            for (int dx = -r; dx <= r; ++dx) {
                for (int dz = -r; dz <= r; ++dz) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    for (int dy = -1; dy <= 2; ++dy) {
                        pos.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                        if (!isShore(level, pos) || !hasAdjacentWater(level, pos)) continue;
                        double score = center.distSqr(pos) + Math.abs(pos.getY() - center.getY()) * 4.0;
                        if (score < bestScore) {
                            bestScore = score;
                            best = pos.immutable();
                        }
                    }
                }
            }
            if (best != null) return best;
        }
        return null;
    }

    private record CachedShore(BlockPos pos, long expiresAt) {
    }
}