package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.serina.maidtweaks.mixin.MobAccessor;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.behavior.PositionTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Water-to-land logic based on vanilla Wolf (dog).
 *
 * Vanilla dog does not scan for a shoreline block. FollowOwnerGoal temporarily
 * sets PathType.WATER malus to 0 and uses ordinary GroundPathNavigation
 * (canFloat = false) to path directly to the owner; the ground MoveControl
 * triggers a jump at the bank and Mob.jumpInLiquidInternal adds +0.3 Y because
 * the ground navigation cannot float. For random wandering in water the dog
 * uses LandRandomPos(15, 7).
 *
 * Maid dog-landing mode mirrors this:
 * - keep the basic ground navigation (MaidPathNavigation, canFloat=false);
 * - suppress TLM MaidNavigationManager's amphibious water mode and wantToSwim;
 * - PathType.WATER malus = 0;
 * - non-home: target the owner directly; home: LandRandomPos(15, 7);
 * - leave dog mode when dry and grounded.
 */
@EventBusSubscriber(modid = "maidtweaks")
public final class MaidSwimFollowHandler {
    private static final String SWIM_TO_LAND = "maidtweaks_swim_to_land";
    private static final Map<UUID, Float> SAVED_WATER_MALUS = new ConcurrentHashMap<>();
    // Maid swim speed target: 80% of the player's observed vanilla swim speed
    // (baseline player swimming is about 0.10 blocks/tick; sprint/dolphin grace
    // are measured from the owner's actual per-tick displacement).
    private static final double SWIM_SPEED_RATIO = 0.8;
    private static final double DEFAULT_PLAYER_SWIM_SPEED = 0.1;
    private static final double MIN_SWIM_SPEED = 0.04;
    private static final double MAX_SWIM_SPEED = 0.5;
    private static final Map<UUID, Vec3> LAST_PLAYER_SWIM_POS = new ConcurrentHashMap<>();
    private static final Map<UUID, Double> OWNER_SWIM_SPEED = new ConcurrentHashMap<>();
    private static final Map<UUID, MoveControl> SAVED_MOVE_CONTROL = new ConcurrentHashMap<>();
    private static final Map<UUID, PathNavigation> DOG_NAVIGATIONS = new ConcurrentHashMap<>();
    // Broad swimsuit lexicon: model id / YSM id / texture / name / tags are checked.
    private static final List<String> SWIMSUIT_KEYWORDS = List.of("swim", "swimsuit", "swimwear", "swim_suit", "swim-suit", "bikini", "maillot", "beachwear", "poolside", "swimwearhina", "泳装", "泳裝", "泳衣", "泳服", "水着", "水泳", "競泳水着", "スクール水着", "ビキニ", "比基尼", "死库水", "连体泳衣", "分体泳衣", "海滩", "沙滩", "海边", "泳池", "夏日", "夏装", "度假", "beach", "summer", "vacation", "resort", "tropical", "hawaii", "aloha");
    // Explicitly verified swimsuit models currently installed in this modpack.
    // When new models are downloaded, inspect their filename/info and add the exact
    // YSM model id here as well; keyword matching below is the broad fallback.
    private static final Set<String> SWIMSUIT_MODEL_IDS = Set.of("ba_圣园未花：泳装.ysm", "ba_桐藤渚：泳装.ysm", "ba_百合园圣娅：泳装.ysm", "ba_空崎日奈：泳装.ysm");


    private MaidSwimFollowHandler() {
    }

    public static boolean isDogLanding(EntityMaid maid) {
        return maid.getPersistentData().getBoolean(SWIM_TO_LAND);
    }

    private static void applyMaidSwimSpeed(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            for (ServerPlayer player : level.players()) {
                UUID pid = player.getUUID();
                if (player.isInWater() && !player.isPassenger() && !player.isFallFlying()) {
                    Vec3 now = player.position();
                    Vec3 prev = LAST_PLAYER_SWIM_POS.put(pid, now);
                    if (prev != null) {
                        double h = Math.hypot(now.x - prev.x, now.z - prev.z);
                        if (h > 0.015 && h < 0.8) {
                            double old = OWNER_SWIM_SPEED.getOrDefault(pid, DEFAULT_PLAYER_SWIM_SPEED);
                            double ema = old + (h - old) * 0.35;
                            OWNER_SWIM_SPEED.put(pid, Math.max(0.02, Math.min(0.6, ema)));
                        } else if (h <= 0.015) {
                            OWNER_SWIM_SPEED.remove(pid);
                        }
                    }
                } else {
                    LAST_PLAYER_SWIM_POS.remove(pid);
                    OWNER_SWIM_SPEED.remove(pid);
                }
            }
            for (EntityMaid maid : level.getEntities(EntityMaid.TYPE, m -> true)) {
                if (!maid.isAlive() || !(maid.isInWater() || maid.isUnderWater())) continue;
                if (!maid.getSwimManager().wantToSwim() || isDogLanding(maid)) continue;
                LivingEntity owner = maid.getOwner();
                double targetSpeed = DEFAULT_PLAYER_SWIM_SPEED;
                double dirX = 0.0;
                double dirZ = 0.0;
                boolean hasDir = false;
                if (!maid.isHomeModeEnable() && owner != null && owner.level() == level
                        && (owner.isInWater() || owner.isUnderWater())) {
                    if (owner instanceof ServerPlayer sp) {
                        targetSpeed = OWNER_SWIM_SPEED.getOrDefault(sp.getUUID(), DEFAULT_PLAYER_SWIM_SPEED);
                    }
                    double dx = owner.getX() - maid.getX();
                    double dz = owner.getZ() - maid.getZ();
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d > 1.0) {
                        dirX = dx / d;
                        dirZ = dz / d;
                        hasDir = true;
                    }
                }
                if (!hasDir) {
                    Vec3 dm0 = maid.getDeltaMovement();
                    double h0 = dm0.horizontalDistance();
                    if (h0 > 0.002) {
                        dirX = dm0.x / h0;
                        dirZ = dm0.z / h0;
                        hasDir = true;
                    } else {
                        var wt = maid.getBrain().getMemory(MemoryModuleType.WALK_TARGET);
                        if (wt.isPresent()) {
                            Vec3 t = wt.get().getTarget().currentPosition();
                            double dx = t.x - maid.getX();
                            double dz = t.z - maid.getZ();
                            double d = Math.sqrt(dx * dx + dz * dz);
                            if (d > 0.2) {
                                dirX = dx / d;
                                dirZ = dz / d;
                                hasDir = true;
                            }
                        }
                    }
                }
                if (!hasDir) continue;
                double v = Math.max(MIN_SWIM_SPEED, Math.min(MAX_SWIM_SPEED, targetSpeed * SWIM_SPEED_RATIO));
                Vec3 dm = maid.getDeltaMovement();
                maid.setDeltaMovement(dirX * v, dm.y, dirZ * v);
            }
        }
    }

    public static boolean isSwimsuitMaid(EntityMaid maid) {
        try {
            String ysmId = maid.getYsmModelId();
            if (ysmId != null) {
                String normalized = ysmId.toLowerCase(Locale.ROOT).replace('\\', '/');
                int slash = normalized.lastIndexOf('/');
                if (slash >= 0) normalized = normalized.substring(slash + 1);
                if (SWIMSUIT_MODEL_IDS.contains(normalized)) return true;
            }
        } catch (Throwable ignored) {}
        StringBuilder sb = new StringBuilder();
        appendForSwimsuit(sb, maid.getModelId());
        appendForSwimsuit(sb, maid.getYsmModelId());
        try { appendForSwimsuit(sb, maid.getYsmModelTexture()); } catch (Throwable ignored) {}
        try {
            var name = maid.getYsmModelName();
            if (name != null) appendForSwimsuit(sb, name.getString());
        } catch (Throwable ignored) {}
        try {
            var custom = maid.getCustomName();
            if (custom != null) appendForSwimsuit(sb, custom.getString());
        } catch (Throwable ignored) {}
        for (String tag : maid.getTags()) appendForSwimsuit(sb, tag);
        String text = sb.toString().toLowerCase(Locale.ROOT);
        for (String keyword : SWIMSUIT_KEYWORDS) {
            if (text.contains(keyword)) return true;
        }
        return false;
    }

    private static void appendForSwimsuit(StringBuilder sb, String value) {
        if (value == null || value.isEmpty()) return;
        sb.append(value.toLowerCase(Locale.ROOT)).append('\n');
    }

    /** Only water exactly one block deep (solid below, no second water layer) counts as shallow float area. */
    public static boolean isInOneBlockDeepWater(EntityMaid maid) {
        if (!(maid.level() instanceof ServerLevel level)) return false;
        BlockPos pos = maid.blockPosition();
        if (!level.getFluidState(pos).is(FluidTags.WATER)) return false;
        BlockPos below = pos.below();
        return !level.getFluidState(below).is(FluidTags.WATER) && level.getBlockState(below).blocksMotion();
    }

    /** Owner is resting on dry shore within 32 blocks and this is a swimsuit maid. */
    public static boolean shouldWaterIdle(EntityMaid maid, LivingEntity owner) {
        if (!MaidConfig.ENABLED.get() || !MaidConfig.SWIM_FOLLOW_TO_LAND.get()) return false;
        if (maid.isHomeModeEnable()) return false;
        if (!(maid.isInWater() || maid.isUnderWater())) return false;
        if (!isInOneBlockDeepWater(maid)) return false;
        if (owner == null || owner.level() != maid.level()) return false;
        if (owner.isInWater() || owner.isUnderWater()) return false;
        if (!isSwimsuitMaid(maid)) return false;
        if (MaidFollowHandler.isOwnerMoving(owner)) return false;
        double max = ((Number) MaidConfig.FOLLOW_WALK_DISTANCE.get()).doubleValue();
        return maid.distanceToSqr(owner) <= max * max;
    }

    /** Random water-surface target around the maid, bounded by owner's 32-block anchor. */
    public static Vec3 pickWaterIdleTarget(EntityMaid maid, LivingEntity owner) {
        if (!(maid.level() instanceof ServerLevel level) || owner == null) return null;
        double max = ((Number) MaidConfig.FOLLOW_WALK_DISTANCE.get()).doubleValue();
        double maxSqr = max * max;
        BlockPos base = maid.blockPosition();
        for (int attempt = 0; attempt < 20; attempt++) {
            int dx = maid.getRandom().nextInt(13) - 6;
            int dz = maid.getRandom().nextInt(13) - 6;
            if (dx * dx + dz * dz < 4) continue;
            for (int dy = -2; dy <= 2; dy++) {
                BlockPos pos = base.offset(dx, dy, dz);
                if (!level.getFluidState(pos).is(FluidTags.WATER)) continue;
                if (!level.getBlockState(pos.above()).isAir()) continue;
                BlockPos below = pos.below();
                if (level.getFluidState(below).is(FluidTags.WATER)) continue;
                if (!level.getBlockState(below).blocksMotion()) continue;
                Vec3 target = new Vec3(pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5);
                if (target.distanceToSqr(owner.getX(), owner.getY(), owner.getZ()) <= maxSqr) {
                    return target;
                }
            }
        }
        return null;
    }

    public static void cancelDogLanding(EntityMaid maid) {
        if (isDogLanding(maid)) disableDogMode(maid);
    }

    public static boolean canReachOwnerWhileSwimming(EntityMaid maid, LivingEntity owner) {
        if (!MaidConfig.ENABLED.get() || !MaidConfig.SWIM_FOLLOW_TO_LAND.get()) return false;
        if (!(maid.isInWater() || maid.isUnderWater())) return false;
        if (owner == null || owner.level() != maid.level()) return false;
        if (!(owner.isInWater() || owner.isUnderWater())) return false;
        try {
            var path = maid.getNavigation().createPath(owner.blockPosition(), 1);
            return path != null && path.canReach();
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * True when the maid is in water, the owner is on land, and the dog-style
     * ground navigation can actually reach the owner. In that case we keep
     * swimming to shore instead of teleporting.
     */
    public static boolean canReachOwnerOnLand(EntityMaid maid, LivingEntity owner) {
        if (!MaidConfig.ENABLED.get() || !MaidConfig.SWIM_FOLLOW_TO_LAND.get()) return false;
        if (!(maid.isInWater() || maid.isUnderWater())) return false;
        if (owner == null || owner.isInWater() || owner.isUnderWater()) return false;
        if (owner.level() != maid.level()) return false;
        try {
            var path = maid.getNavigation().createPath(owner.blockPosition(), 1);
            return path != null && path.canReach();
        } catch (Throwable ignored) {
            return false;
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!MaidConfig.ENABLED.get()) return;
        MaidSwimFollowHandler.applyMaidSwimSpeed(event.getServer());
        if (!MaidConfig.SWIM_FOLLOW_TO_LAND.get()) return;
        int interval = Math.max(1, MaidConfig.SWIM_FOLLOW_INTERVAL.get());
        if (event.getServer().getTickCount() % interval != 0) return;
        for (ServerLevel level : event.getServer().getAllLevels()) {
            for (EntityMaid maid : level.getEntities(EntityMaid.TYPE, m -> true)) {
                if (!maid.isAlive() || !maid.canBrainMoving()) continue;
                if (maid.getTarget() != null
                        || maid.getPersistentData().getBoolean("maidguard_active")
                        || maid.getPersistentData().getBoolean("maidtweaks_going_to_bed")
                        || MaidSleepHandler.isSleepingOrGoingToBed(maid)) continue;
                boolean wet = maid.isInWater() || maid.isUnderWater();
                LivingEntity owner = maid.getOwner();
                boolean ownerInWater = owner != null && owner.level() == level
                        && (owner.isInWater() || owner.isUnderWater());
                if (wet) {
                    if (!maid.isHomeModeEnable() && ownerInWater) {
                        // Dog follows the owner directly in water; TLM water navigation is fine here.
                        if (isDogLanding(maid)) disableDogMode(maid);
                        maid.getSwimManager().setGoingToBreath(false);
                        refreshWaterBreathing(maid);
                        double speed = MaidConfig.FOLLOW_WALK_SPEED.get();
                        if (owner != null && owner.level() == level
                                && maid.distanceToSqr(owner) > 1.0 && !isTracking(maid, owner)) {
                            BehaviorUtils.setWalkAndLookTargetMemories(maid, owner, (float) speed, 1);
                        }
                    } else if (shouldWaterIdle(maid, owner)) {
                        // Swimsuit maid: owner is resting on shore within the
                        // 32-block anchor range; float/swim in water instead of
                        // forcing her ashore. Idle roam picks water targets.
                        if (isDogLanding(maid)) disableDogMode(maid);
                        refreshWaterBreathing(maid);
                    } else {
                        ensureDogLanding(level, maid, owner);
                        refreshWaterBreathing(maid);
                    }
                } else if (isDogLanding(maid)) {
                    maid.getSwimManager().setWantToSwim(false);
                    maid.getSwimManager().setReadyToLand(false);
                    if (maid.onGround()) {
                        finishDogLanding(maid);
                    }
                }
            }
        }
    }

    public static void ensureDogLanding(ServerLevel level, EntityMaid maid, LivingEntity owner) {
        enableDogMode(maid);
        maid.getSwimManager().setGoingToBreath(false);
        maid.getSwimManager().setWantToSwim(false);
        maid.getSwimManager().setReadyToLand(false);
        try {
            MobAccessor accessor = (MobAccessor) (Object) maid;
            PathNavigation dogNav = DOG_NAVIGATIONS.get(maid.getUUID());
            if (dogNav != null && accessor.maidtweaks$getNavigation() != dogNav) {
                accessor.maidtweaks$setNavigation(dogNav);
            }
        } catch (Throwable ignored) {
        }
        double speed = MaidConfig.FOLLOW_WALK_SPEED.get();
        if (!maid.isHomeModeEnable() && owner != null && owner.level() == level) {
            int stop = MaidConfig.FOLLOW_STOP_DISTANCE.get();
            if (!isTracking(maid, owner)) {
                BehaviorUtils.setWalkAndLookTargetMemories(maid, owner, (float) speed, stop);
            }
            // Dog FollowOwnerGoal recalculates the path to the owner every 10 ticks.
            try {
                maid.getNavigation().moveTo(owner, speed);
            } catch (Throwable ignored) {
            }
            return;
        }
        // Home mode: same choice as vanilla WaterAvoidingRandomStrollGoal in water.
        try {
            if (maid.getNavigation().isDone() || maid.getNavigation().getPath() == null) {
                Vec3 land = LandRandomPos.getPos(maid, 15, 7);
                if (land == null) land = LandRandomPos.getPos(maid, 10, 7);
                if (land != null) {
                    maid.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(land, (float) speed, 0));
                    maid.getNavigation().moveTo(land.x, land.y, land.z, speed);
                }
            }
        } catch (Throwable ignored) {
        }
    }
    private static void enableDogMode(EntityMaid maid) {
        if (isDogLanding(maid)) return;
        maid.getPersistentData().putBoolean(SWIM_TO_LAND, true);
        MaidTweaksMod.LOGGER.info("[maidtweaks] dog landing start {} (pos={}, onGround={}) -> vanilla GroundPathNavigation + MoveControl",
                maid.getUUID(), maid.blockPosition(), maid.onGround());
        try {
            SAVED_WATER_MALUS.putIfAbsent(maid.getUUID(), maid.getPathfindingMalus(PathType.WATER));
            maid.setPathfindingMalus(PathType.WATER, 0.0f);
        } catch (Throwable ignored) {
        }
        try {
            MobAccessor accessor = (MobAccessor) (Object) maid;
            MoveControl savedControl = accessor.maidtweaks$getMoveControl();
            if (savedControl != null) SAVED_MOVE_CONTROL.putIfAbsent(maid.getUUID(), savedControl);
            accessor.maidtweaks$setMoveControl(new MoveControl(maid));
            PathNavigation dogNav = new GroundPathNavigation(maid, maid.level());
            DOG_NAVIGATIONS.put(maid.getUUID(), dogNav);
            accessor.maidtweaks$setNavigation(dogNav);
        } catch (Throwable t) {
            MaidTweaksMod.LOGGER.warn("[maidtweaks] dog landing swap failed for {}: {}", maid.getUUID(), String.valueOf(t));
        }
        maid.getSwimManager().setGoingToBreath(false);
        maid.getSwimManager().setWantToSwim(false);
        maid.getSwimManager().setReadyToLand(false);
    }

    private static void disableDogMode(EntityMaid maid) {
        maid.getPersistentData().remove(SWIM_TO_LAND);
        Float old = SAVED_WATER_MALUS.remove(maid.getUUID());
        if (old != null) {
            try {
                maid.setPathfindingMalus(PathType.WATER, old);
            } catch (Throwable ignored) {
            }
        }
        maid.getSwimManager().setWantToSwim(false);
        maid.getSwimManager().setReadyToLand(false);
        try {
            MobAccessor accessor = (MobAccessor) (Object) maid;
            PathNavigation current = accessor.maidtweaks$getNavigation();
            if (current != null) {
                try { current.stop(); } catch (Throwable ignored) {}
            }
            MoveControl savedControl = SAVED_MOVE_CONTROL.remove(maid.getUUID());
            if (savedControl != null) accessor.maidtweaks$setMoveControl(savedControl);
            DOG_NAVIGATIONS.remove(maid.getUUID());
            maid.getNavigationManager().resetNavigation();
        } catch (Throwable ignored) {
        }
    }

    private static void finishDogLanding(EntityMaid maid) {
        boolean home = maid.isHomeModeEnable();
        MaidTweaksMod.LOGGER.info("[maidtweaks] dog landing finished {} at {}", maid.getUUID(), maid.blockPosition());
        disableDogMode(maid);
        try {
            maid.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            maid.getBrain().eraseMemory(MemoryModuleType.PATH);
            maid.getBrain().eraseMemory(MemoryModuleType.LOOK_TARGET);
        } catch (Throwable ignored) {
        }
        try {
            maid.getNavigation().stop();
        } catch (Throwable ignored) {
        }
        if (home) {
            try {
                maid.getSchedulePos().restrictTo(maid);
            } catch (Throwable ignored) {
            }
            return;
        }
        LivingEntity owner = maid.getOwner();
        if (owner != null && owner.level() == maid.level()
                && !owner.isInWater() && !owner.isUnderWater()) {
            int stop = MaidConfig.FOLLOW_STOP_DISTANCE.get();
            if (maid.distanceToSqr(owner) > (double) (stop * stop) && !isTracking(maid, owner)) {
                BehaviorUtils.setWalkAndLookTargetMemories(maid, owner,
                        MaidConfig.FOLLOW_WALK_SPEED.get().floatValue(), stop);
            }
        }
    }

    private static void refreshWaterBreathing(EntityMaid maid) {
        if (!MaidConfig.SWIM_WATER_BREATHING.get()) return;
        MobEffectInstance current = maid.getEffect(MobEffects.WATER_BREATHING);
        if (current != null && current.getDuration() > 60) return;
        maid.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,
                MaidConfig.SWIM_BUFF_DURATION.get(), 0, false, true, true));
    }

    private static boolean isTracking(EntityMaid maid, LivingEntity owner) {
        return maid.getBrain().getMemory(MemoryModuleType.WALK_TARGET).map(walkTarget -> {
            PositionTracker tracker = walkTarget.getTarget();
            return tracker instanceof EntityTracker entityTracker && entityTracker.getEntity() == owner;
        }).orElse(false);
    }
}