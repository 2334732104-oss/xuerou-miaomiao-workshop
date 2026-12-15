package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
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

@EventBusSubscriber(modid = "maidtweaks")
public final class MaidSwimFollowHandler {
    private static final int SHORE_SEARCH_RADIUS = 18;
    private static final int MAX_SWIM_TARGET_DISTANCE_SQR = 64 * 64;
    private static final int SHORE_CACHE_TICKS = 60;
    private static final String SWIM_TO_LAND = "maidtweaks_swim_to_land";
    private static final Map<UUID, CachedShore> SHORE_CACHE = new ConcurrentHashMap<>();

    private MaidSwimFollowHandler() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!((Boolean) MaidConfig.ENABLED.get()).booleanValue()
                || !((Boolean) MaidConfig.SWIM_FOLLOW_TO_LAND.get()).booleanValue()) {
            return;
        }
        int interval = Math.max(1, ((Integer) MaidConfig.SWIM_FOLLOW_INTERVAL.get()).intValue());
        if (event.getServer().getTickCount() % interval != 0) {
            return;
        }
        for (ServerLevel level : event.getServer().getAllLevels()) {
            for (EntityMaid maid : level.getEntities(EntityMaid.TYPE, m -> true)) {
                if (!maid.isAlive() || !maid.canBrainMoving()) continue;
                if (maid.getTarget() != null
                        || maid.getPersistentData().getBoolean("maidguard_active")
                        || maid.getPersistentData().getBoolean("maidtweaks_going_to_bed")) continue;
                if (maid.isInWater() || maid.isUnderWater()) {
                    MaidSwimFollowHandler.handleSwimming(level, maid);
                } else if (maid.getPersistentData().getBoolean(SWIM_TO_LAND) && maid.onGround()) {
                    MaidSwimFollowHandler.handleReachedLand(maid);
                }
            }
        }
    }

    private static void handleSwimming(ServerLevel level, EntityMaid maid) {
        boolean wasSwimming = maid.getPersistentData().getBoolean(SWIM_TO_LAND);
        if (!wasSwimming) {
            maid.getPersistentData().putBoolean(SWIM_TO_LAND, true);
            if (maid.isHomeModeEnable()) {
                maid.restrictTo(maid.blockPosition(), 64);
            }
        }
        // Do not force wantToSwim here: TLM's navigation manager needs to clear it
        // when the shore end node is reached so the maid can use ground movement and
        // jump out of the water instead of twitching at the water edge.
        maid.getSwimManager().setGoingToBreath(false);
        MaidSwimFollowHandler.refreshWaterBreathing(maid);

        LivingEntity owner = maid.getOwner();
        double speed = ((Double) MaidConfig.FOLLOW_WALK_SPEED.get()).doubleValue();
        int stop = 1;
        if (owner != null && owner.level() == level && !owner.isInWater() && !owner.isUnderWater()
                && maid.distanceToSqr(owner) <= (double) MAX_SWIM_TARGET_DISTANCE_SQR) {
            if (!MaidSwimFollowHandler.isTracking(maid, owner)) {
                BehaviorUtils.setWalkAndLookTargetMemories(maid, owner, (float) speed, stop);
            }
            return;
        }
        BlockPos shore = MaidSwimFollowHandler.getShore(level, maid);
        if (shore != null && !MaidSwimFollowHandler.isTracking(maid, shore)) {
            BehaviorUtils.setWalkAndLookTargetMemories(maid, shore, (float) speed, stop);
        }
    }

    private static void refreshWaterBreathing(EntityMaid maid) {
        if (!((Boolean) MaidConfig.SWIM_WATER_BREATHING.get()).booleanValue()) return;
        MobEffectInstance current = maid.getEffect(MobEffects.WATER_BREATHING);
        if (current != null && current.getDuration() > 60) return;
        maid.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,
                ((Integer) MaidConfig.SWIM_BUFF_DURATION.get()).intValue(), 0, false, true, true));
    }

    private static void handleReachedLand(EntityMaid maid) {
        maid.getPersistentData().remove(SWIM_TO_LAND);
        SHORE_CACHE.remove(maid.getUUID());
        if (maid.isHomeModeEnable()) {
            maid.getSchedulePos().restrictTo(maid);
        }
        LivingEntity owner = maid.getOwner();
        if (!maid.isHomeModeEnable() && owner != null && owner.level() == maid.level()
                && !owner.isInWater() && !owner.isUnderWater()) {
            int stopDistance = ((Integer) MaidConfig.FOLLOW_STOP_DISTANCE.get()).intValue();
            if (maid.distanceToSqr(owner) > (double) (stopDistance * stopDistance)
                    && !MaidSwimFollowHandler.isTracking(maid, owner)) {
                BehaviorUtils.setWalkAndLookTargetMemories(maid, owner,
                        (float) ((Double) MaidConfig.FOLLOW_WALK_SPEED.get()).doubleValue(), stopDistance);
            }
        }
    }

    private static BlockPos getShore(ServerLevel level, EntityMaid maid) {
        UUID id = maid.getUUID();
        long now = level.getGameTime();
        CachedShore cached = SHORE_CACHE.get(id);
        if (cached != null && now < cached.expiresAt()) {
            if (cached.pos() == null || MaidSwimFollowHandler.isShore(level, cached.pos())) {
                return cached.pos();
            }
        }
        BlockPos shore = MaidSwimFollowHandler.findShore(level, maid.blockPosition());
        SHORE_CACHE.put(id, new CachedShore(shore, now + SHORE_CACHE_TICKS));
        return shore;
    }

    private static boolean isTracking(EntityMaid maid, LivingEntity owner) {
        return maid.getBrain().getMemory(MemoryModuleType.WALK_TARGET).map(walkTarget -> {
            PositionTracker tracker = walkTarget.getTarget();
            return tracker instanceof EntityTracker && ((EntityTracker) tracker).getEntity() == owner;
        }).orElse(false);
    }

    private static boolean isTracking(EntityMaid maid, BlockPos pos) {
        return maid.getBrain().getMemory(MemoryModuleType.WALK_TARGET)
                .map(walkTarget -> pos.equals(walkTarget.getTarget().currentBlockPosition()))
                .orElse(false);
    }

    private static boolean isShore(ServerLevel level, BlockPos pos) {
        BlockState at = level.getBlockState(pos);
        if (!at.getFluidState().isEmpty() || at.blocksMotion()) return false;
        BlockState below = level.getBlockState(pos.below());
        if (!below.blocksMotion() || !below.getFluidState().isEmpty()) return false;
        return level.getBlockState(pos.above()).getFluidState().isEmpty();
    }

    private static BlockPos findShore(ServerLevel level, BlockPos center) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int r = 1; r <= SHORE_SEARCH_RADIUS; ++r) {
            for (int dx = -r; dx <= r; ++dx) {
                for (int dz = -r; dz <= r; ++dz) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    for (int dy = -1; dy <= 4; ++dy) {
                        pos.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                        if (!MaidSwimFollowHandler.isShore(level, pos)) continue;
                        return pos.immutable();
                    }
                }
            }
        }
        return null;
    }

    private record CachedShore(BlockPos pos, long expiresAt) {
    }
}
