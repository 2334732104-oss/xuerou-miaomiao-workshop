package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.behavior.PositionTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Swim-to-shore + in-water cat-like idle + swimsuit rules.
 *
 * Shore swimming uses the proven shore-block approach: when the owner is on
 * land, the maid targets a reachable shoreline block on the owner's side
 * (within the unified 32-block range) instead of the owner entity in water.
 * TLM water navigation carries her to that shore node, then ground movement
 * climbs out. Once dry and grounded, normal follow resumes.
 *
 * Swimsuit maids may instead idle/float in exactly one-block-deep water when
 * the owner is resting on dry shore within 32 blocks; two-or-deeper water is
 * not an idle float area and they swim ashore. This handler never swaps
 * MoveControl/navigation; it only adjusts swim speed (80% of the player's
 * observed swimming speed) while TLM's wantToSwim is active.
 */
@EventBusSubscriber(modid = "maidtweaks")
public final class MaidSwimFollowHandler {
    private static final int SHORE_SEARCH_RADIUS = 32;
    private static final int SHORE_CACHE_TICKS = 60;
    private static final String SWIM_TO_LAND = "maidtweaks_swim_to_land";
    private static final Map<UUID, CachedShore> SHORE_CACHE = new ConcurrentHashMap<>();

    private static final double SWIM_SPEED_RATIO = 0.8;
    private static final double DEFAULT_PLAYER_SWIM_SPEED = 0.1;
    private static final double MIN_SWIM_SPEED = 0.04;
    private static final double MAX_SWIM_SPEED = 0.5;
    private static final Map<UUID, Vec3> LAST_PLAYER_SWIM_POS = new ConcurrentHashMap<>();
    private static final Map<UUID, Double> OWNER_SWIM_SPEED = new ConcurrentHashMap<>();

    private static final List<String> SWIMSUIT_KEYWORDS = List.of("swim", "swimsuit", "swimwear", "swim_suit", "swim-suit", "bikini", "maillot", "beachwear", "poolside", "swimwearhina", "泳装", "泳裝", "泳衣", "泳服", "水着", "水泳", "競泳水着", "スクール水着", "ビキニ", "比基尼", "死库水", "连体泳衣", "分体泳衣", "海滩", "沙滩", "海边", "泳池", "夏日", "夏装", "度假", "beach", "summer", "vacation", "resort", "tropical", "hawaii", "aloha");
    private static final Set<String> SWIMSUIT_MODEL_IDS = Set.of("ba_圣园未花：泳装.ysm", "ba_桐藤渚：泳装.ysm", "ba_百合园圣娅：泳装.ysm", "ba_空崎日奈：泳装.ysm");

    private MaidSwimFollowHandler() {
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
                boolean shoreActive = maid.getPersistentData().getBoolean(SWIM_TO_LAND);
                if (wet) {
                    if (!maid.isHomeModeEnable() && !shoreActive && shouldWaterIdle(maid, owner)) {
                        refreshWaterBreathing(maid);
                        continue;
                    }
                    handleSwimming(level, maid);
                } else if (shoreActive) {
                    maid.getSwimManager().setWantToSwim(false);
                    maid.getSwimManager().setReadyToLand(false);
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
            SHORE_CACHE.remove(maid.getUUID());
            if (maid.isHomeModeEnable()) {
                maid.restrictTo(maid.blockPosition(), 64);
            }
        }
        maid.getSwimManager().setGoingToBreath(false);
        refreshWaterBreathing(maid);
        ensureSwimTarget(level, maid, maid.getOwner());
    }

    public static void ensureSwimTarget(ServerLevel level, EntityMaid maid, LivingEntity owner) {
        double speed = MaidConfig.FOLLOW_WALK_SPEED.get();
        int stop = 1;
        if (!maid.isHomeModeEnable() && owner != null && owner.level() == level) {
            if (owner.isInWater() || owner.isUnderWater()) {
                if (maid.distanceToSqr(owner) > 1.0 && !isTracking(maid, owner)) {
                    BehaviorUtils.setWalkAndLookTargetMemories(maid, owner, (float) speed, stop);
                }
                return;
            }
            // Owner on land: target the shoreline block on the owner's side.
            if (setShoreTarget(level, maid, speed, stop, owner)) return;
            if (maid.distanceToSqr(owner) <= 32.0 * 32.0 && !isTracking(maid, owner)) {
                BehaviorUtils.setWalkAndLookTargetMemories(maid, owner, (float) speed, stop);
                return;
            }
        }
        setShoreTarget(level, maid, speed, stop, owner);
    }

    private static boolean setShoreTarget(ServerLevel level, EntityMaid maid, double speed, int stop, LivingEntity owner) {
        BlockPos shore = getShore(level, maid, owner);
        if (shore == null) return false;
        if (!isTracking(maid, shore)) {
            BehaviorUtils.setWalkAndLookTargetMemories(maid, shore, (float) speed, stop);
        }
        return true;
    }

    private static BlockPos getShore(ServerLevel level, EntityMaid maid, LivingEntity owner) {
        UUID id = maid.getUUID();
        long now = level.getGameTime();
        BlockPos ownerPos = owner != null && owner.level() == level ? owner.blockPosition() : null;
        CachedShore cached = SHORE_CACHE.get(id);
        if (cached != null && now < cached.expiresAt()) {
            boolean ownerStillNear = ownerPos != null && cached.ownerPos() != null
                    && cached.ownerPos().distSqr(ownerPos) <= 16.0;
            if (ownerPos == null || ownerStillNear) {
                if (cached.pos() == null || (isShore(level, cached.pos()) && hasAdjacentWater(level, cached.pos()))) {
                    return cached.pos();
                }
            }
        }
        BlockPos shore = findShore(level, maid.blockPosition(), owner);
        SHORE_CACHE.put(id, new CachedShore(shore, now + SHORE_CACHE_TICKS, ownerPos));
        return shore;
    }

    private static BlockPos findShore(ServerLevel level, BlockPos center, LivingEntity owner) {
        BlockPos ownerPos = owner != null ? owner.blockPosition() : center;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        for (int r = 1; r <= SHORE_SEARCH_RADIUS; ++r) {
            for (int dx = -r; dx <= r; ++dx) {
                for (int dz = -r; dz <= r; ++dz) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    for (int dy = -2; dy <= 3; ++dy) {
                        pos.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                        if (!isShore(level, pos) || !hasAdjacentWater(level, pos)) continue;
                        double ownerDist = pos.distSqr(ownerPos);
                        double maidDist = pos.distSqr(center);
                        double score = ownerDist + maidDist * 0.15 + Math.abs(pos.getY() - center.getY()) * 6.0;
                        if (score < bestScore) {
                            bestScore = score;
                            best = pos.immutable();
                        }
                    }
                }
            }
        }
        return best;
    }

    private static boolean isShore(ServerLevel level, BlockPos pos) {
        BlockState at = level.getBlockState(pos);
        if (!at.getFluidState().isEmpty() || at.blocksMotion() || !at.getCollisionShape(level, pos).isEmpty()) return false;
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

    private static void handleReachedLand(EntityMaid maid) {
        clearShoreState(maid);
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
            if (maid.distanceToSqr(owner) > (double) (stopDistance * stopDistance) && !isTracking(maid, owner)) {
                BehaviorUtils.setWalkAndLookTargetMemories(maid, owner,
                        MaidConfig.FOLLOW_WALK_SPEED.get().floatValue(), stopDistance);
            }
        }
    }

    public static void clearShoreState(EntityMaid maid) {
        maid.getPersistentData().remove(SWIM_TO_LAND);
        SHORE_CACHE.remove(maid.getUUID());
        maid.getSwimManager().setWantToSwim(false);
        maid.getSwimManager().setReadyToLand(false);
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

    private static void refreshWaterBreathing(EntityMaid maid) {
        if (!MaidConfig.SWIM_WATER_BREATHING.get()) return;
        MobEffectInstance current = maid.getEffect(MobEffects.WATER_BREATHING);
        if (current != null && current.getDuration() > 60) return;
        maid.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,
                MaidConfig.SWIM_BUFF_DURATION.get(), 0, false, true, true));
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
                if (!maid.getSwimManager().wantToSwim()) continue;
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

    /** Owner is resting on dry shore within 32 blocks and this is a swimsuit maid in exactly one-block-deep water. */
    public static boolean shouldWaterIdle(EntityMaid maid, LivingEntity owner) {
        if (!MaidConfig.ENABLED.get() || !MaidConfig.SWIM_FOLLOW_TO_LAND.get()) return false;
        if (maid.isHomeModeEnable()) return false;
        if (!(maid.isInWater() || maid.isUnderWater())) return false;
        if (!isInOneBlockDeepWater(maid)) return false;
        if (owner == null || owner.level() != maid.level()) return false;
        if (owner.isInWater() || owner.isUnderWater()) return false;
        if (!isSwimsuitMaid(maid)) return false;
        if (MaidFollowHandler.isOwnerLeaving(owner)) return false;
        double max = ((Number) MaidConfig.FOLLOW_WALK_DISTANCE.get()).doubleValue();
        return maid.distanceToSqr(owner) <= max * max;
    }

    /** Random one-block-deep water surface target around the maid, bounded by owner's 32-block anchor. */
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

    private record CachedShore(BlockPos pos, long expiresAt, BlockPos ownerPos) {
    }
}
