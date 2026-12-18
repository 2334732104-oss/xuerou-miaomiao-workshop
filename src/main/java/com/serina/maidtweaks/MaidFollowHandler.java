package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.api.task.IMaidTask;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.behavior.PositionTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Cat-like follow supervisor.
 * - Far/out-of-sight teleport works even while the owner is stationary, teleporting,
 *   or riding a vehicle.
 * - Owner movement is tracked server-side by per-tick position delta because server
 *   player velocity / walk animation are not reliable while riding or after teleports.
 * - When the owner is idle the stale owner target is cleared so the idle roam
 *   scheduler can take over.
 */
@EventBusSubscriber(modid = "maidtweaks")
public final class MaidFollowHandler {
    private static final Map<UUID, Long> LAST_ATTEMPT = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> NEXT_PATH_CHECK = new ConcurrentHashMap<>();
    private static final Map<UUID, Vec3> LAST_OWNER_POS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> OWNER_MOVING_UNTIL = new ConcurrentHashMap<>();
    private static final Map<UUID, Vec3> OWNER_IDLE_ANCHOR = new ConcurrentHashMap<>();
    /** Owner-relative maid loading bands, in blocks (never chunks / never environment-derived). */
    public static final double STRONG_LOAD_RADIUS_BLOCKS = 12.0;
    public static final double WEAK_LOAD_RADIUS_BLOCKS = 24.0;
    public static final double OUTER_ROAM_RADIUS_BLOCKS = 32.0;
    private static final int CHECK_INTERVAL_TICKS = 5;
    private static final int ATTEMPT_COOLDOWN_TICKS = 10;
    private static final int PATH_RECHECK_TICKS = 20;
    private static final double MIN_PATH_CHECK_DISTANCE_SQR = 36.0;
    private static final int POST_TELEPORT_PATH_GRACE_TICKS = 60;
    private static final double OWNER_MOVE_EPSILON_SQR = 0.0004;
    private static final int OWNER_MOVING_GRACE_TICKS = 10;
    private static final Map<UUID, Long> RECALL_UNTIL = new ConcurrentHashMap<>();
    private static final Set<UUID> FOLLOW_ARMED = ConcurrentHashMap.newKeySet();
    private static final int RECALL_MAX_TICKS = 100;
    private static final int RECALL_LOOK_TICKS = 30;
    private static final Map<UUID, Long> LOOK_OWNER_UNTIL = new ConcurrentHashMap<>();

    private MaidFollowHandler() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!MaidConfig.ENABLED.get()) return;
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_INTERVAL_TICKS != 0) return;
        for (ServerLevel level : server.getAllLevels()) {
            for (EntityMaid maid : level.getEntities(EntityMaid.TYPE, m -> true)) {
                Long lookUntil = LOOK_OWNER_UNTIL.get(maid.getUUID());
                if (lookUntil != null && maid.level().getGameTime() > lookUntil) {
                    LOOK_OWNER_UNTIL.remove(maid.getUUID());
                    try {
                        maid.getBrain().eraseMemory(MemoryModuleType.LOOK_TARGET);
                    } catch (Throwable ignored) {
                    }
                }
                if (!maid.isAlive() || !maid.canBrainMoving() || maid.isSleeping() || maid.isHomeModeEnable()) continue;
                if (maid.getPersistentData().getBoolean("maidtweaks_going_to_bed")) continue;
                if (MaidSleepHandler.isSleepingOrGoingToBed(maid)) continue;
                if (maid.getTarget() != null || maid.getPersistentData().getBoolean("maidguard_active")) continue;
                // Road test RT-TASK-005: follow/recall is for the idle escort
                // task only. Teleporting a working maid (e.g. addon furnace)
                // yanks her away from her workstation when the owner moves.
                IMaidTask currentTask = maid.getTask();
                if (currentTask == null || !"idle".equals(currentTask.getUid().getPath())) continue;
                LivingEntity owner = maid.getOwner();
                if (owner == null || owner.level() != level || owner.isSpectator() || owner.isDeadOrDying()) continue;
                MaidFollowHandler.tickFollow(maid, owner);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        UUID id = player.getUUID();
        Vec3 current = player.position();
        Vec3 previous = LAST_OWNER_POS.put(id, current);
        long now = player.level().getGameTime();
        if (previous != null && current.distanceToSqr(previous) > OWNER_MOVE_EPSILON_SQR) {
            OWNER_MOVING_UNTIL.put(id, now + OWNER_MOVING_GRACE_TICKS);
            // Anchor where this movement episode began. A tiny twitch must not
            // pull the maid back; follow only arms after the owner actually
            // leaves the idle anchor by followStartDistance blocks.
            OWNER_IDLE_ANCHOR.putIfAbsent(id, previous);
        } else {
            Long until = OWNER_MOVING_UNTIL.get(id);
            if (until == null || now > until) {
                OWNER_IDLE_ANCHOR.put(id, current);
            }
        }
    }

    /** Bed-seeking takes priority: drop any pending follow/recall/sprint intent immediately. */
    public static void clearFollowIntent(EntityMaid maid) {
        UUID id = maid.getUUID();
        RECALL_UNTIL.remove(id);
        LOOK_OWNER_UNTIL.remove(id);
        NEXT_PATH_CHECK.remove(id);
        LAST_ATTEMPT.remove(id);
        FOLLOW_ARMED.remove(id);
        maid.setSprinting(false);
        maid.getPersistentData().remove("maidtweaks_follow_sprint");
    }

    public static void tickFollow(EntityMaid maid, LivingEntity owner) {
        if (!MaidFollowHandler.followConditionsMet(maid, owner)) return;
        long now = maid.level().getGameTime();
        double distSqr = maid.distanceToSqr(owner);
        int renderChunks = MaidFollowHandler.renderDistanceChunks(owner);
        double max = MaidConfig.FOLLOW_WALK_DISTANCE.get();
        // Owner-relative maid bands in blocks (12 / 24 / 32):
        // strong = 12: full active, never teleport for temporary path failure.
        // weak   = 24: active follow/swim recall boundary when owner is leaving or in water.
        // outer  = 32 (followWalkDistance): land idle cat-roam anchor / natural return range.
        double strong = strongLoadRadiusBlocks(owner);
        double recall = recallRadiusBlocks(owner);
        double outer = Math.max(OUTER_ROAM_RADIUS_BLOCKS, max);
        boolean maidWet = maid.isInWater() || maid.isUnderWater();
        boolean ownerWet = owner.isInWater() || owner.isUnderWater();
        boolean waterToLand = MaidConfig.SWIM_FOLLOW_TO_LAND.get() && maidWet && !ownerWet;
        // Follow trigger uses the owner-movement deadband (isOwnerLeaving), not raw
        // micro-motion. A tiny owner twitch keeps cat-like roaming active.
        boolean ownerMoving = isOwnerLeaving(owner);
        // Outside the weak maid band (24 blocks) while following or swimming:
        // hard recall back to the owner. While the owner is idle on land we do
        // NOT yank a roaming maid at 24 blocks; she naturally returns inside the
        // 32-block outer anchor. Only beyond the outer anchor fallback teleports.
        if (distSqr > recall * recall && (ownerMoving || maidWet)) {
            MaidFollowHandler.teleport(maid, owner, now, distSqr, renderChunks, "weak-load");
            return;
        }
        if (distSqr > outer * outer && (ownerMoving || maidWet)) {
            MaidFollowHandler.teleport(maid, owner, now, distSqr, renderChunks, "distance");
            return;
        }
        if (!ownerMoving) {
            if (maidWet) {
                if (waterToLand) {
                    if (!MaidSwimFollowHandler.shouldWaterIdle(maid, owner)
                            && maid.getPersistentData().getBoolean("maidtweaks_swim_to_land")
                            && maid.level() instanceof ServerLevel serverLevel) {
                        MaidSwimFollowHandler.ensureSwimTarget(serverLevel, maid, owner);
                    }
                } else if (ownerWet && !MaidFollowHandler.tracksOwner(maid, owner)) {
                    BehaviorUtils.setWalkAndLookTargetMemories(maid, owner,
                            MaidConfig.FOLLOW_WALK_SPEED.get().floatValue(), 1);
                }
                return;
            }
            if (!MaidFollowHandler.isSwimFollowActive(maid, owner, distSqr)) {
                MaidFollowHandler.handleOwnerIdle(maid, owner, distSqr);
            }
            return;
        }
        RECALL_UNTIL.remove(maid.getUUID());
        if (maidWet) {
            // Shore swimming is owned by MaidSwimFollowHandler's shore targets.
            // When both are in water keep the owner as the water-follow target.
            if (ownerWet && !MaidFollowHandler.tracksOwner(maid, owner)) {
                BehaviorUtils.setWalkAndLookTargetMemories(maid, owner,
                        MaidConfig.FOLLOW_WALK_SPEED.get().floatValue(), 1);
            }
            return;
        }
        MaidFollowHandler.maintainFollowTarget(maid, owner, distSqr);
        if (maidWet || ownerWet) return;
        UUID id = maid.getUUID();
        if (distSqr <= MIN_PATH_CHECK_DISTANCE_SQR) {
            NEXT_PATH_CHECK.remove(id);
            return;
        }
        Long next = NEXT_PATH_CHECK.get(id);
        if (next != null && now < next) return;
        NEXT_PATH_CHECK.put(id, now + PATH_RECHECK_TICKS);

        Path navPath = maid.getNavigation().getPath();
        boolean headingToOwner = MaidFollowHandler.tracksOwner(maid, owner);
        if (navPath != null && !navPath.isDone()) {
            if (!headingToOwner) return;
            if (navPath.canReach()) return;
        }
        Path test = maid.getNavigation().createPath(owner.blockPosition(), 1);
        if (test == null || !test.canReach()) {
            // Owner-centered strong loading range: while the maid is inside the
            // actively ticking area, do not teleport for unreachable; let normal
            // repathing catch up. Only outside it does a single recall make sense.
            if (distSqr > strong * strong) {
                MaidFollowHandler.teleport(maid, owner, now, distSqr, renderChunks, "unreachable");
            }
        }
    }

    /** Effective follow movement: owner has actually left the idle anchor, not just twitched. */
    public static boolean isOwnerLeaving(LivingEntity owner) {
        if (!isOwnerMoving(owner)) return false;
        if (owner.isInWater() || owner.isUnderWater()) return true;
        if (owner instanceof ServerPlayer sp) {
            Vec3 anchor = OWNER_IDLE_ANCHOR.get(sp.getUUID());
            if (anchor == null) return true;
            double start = MaidConfig.FOLLOW_START_DISTANCE.get();
            double dx = owner.getX() - anchor.x;
            double dz = owner.getZ() - anchor.z;
            return dx * dx + dz * dz >= start * start;
        }
        return true;
    }

    /** Owner-relative maid strong band, in blocks. Never derived from game environment loading. */
    public static double strongLoadRadiusBlocks(LivingEntity owner) {
        return STRONG_LOAD_RADIUS_BLOCKS;
    }

    /** Owner-relative maid weak band, in blocks. Never derived from game environment loading. */
    public static double weakLoadRadiusBlocks(LivingEntity owner) {
        return WEAK_LOAD_RADIUS_BLOCKS;
    }

    /** Effective recall boundary for a following/swimming maid: only the owner-relative weak band. */
    public static double recallRadiusBlocks(LivingEntity owner) {
        double configured = MaidConfig.FOLLOW_WALK_DISTANCE.get();
        return Math.min(configured, WEAK_LOAD_RADIUS_BLOCKS);
    }

    public static boolean isOwnerMoving(LivingEntity owner) {
        if (owner instanceof ServerPlayer serverPlayer) {
            Long until = OWNER_MOVING_UNTIL.get(serverPlayer.getUUID());
            if (until != null && serverPlayer.level().getGameTime() <= until) return true;
            Vec3 previous = LAST_OWNER_POS.get(serverPlayer.getUUID());
            if (previous != null && !owner.isPassenger()
                    && owner.position().distanceToSqr(previous) > OWNER_MOVE_EPSILON_SQR) return true;
        }
        if (owner.isInWater() || owner.isUnderWater()) return true;
        double dx = owner.getX() - owner.xo;
        double dz = owner.getZ() - owner.zo;
        if (dx * dx + dz * dz > 0.0025) return true;
        if (owner.getDeltaMovement().horizontalDistanceSqr() > 0.0025) return true;
        if (owner.walkAnimation.speed() > 0.04) return true;
        Entity vehicle = owner.getVehicle();
        if (vehicle != null) {
            double vx = vehicle.getX() - vehicle.xo;
            double vz = vehicle.getZ() - vehicle.zo;
            if (vx * vx + vz * vz > 0.0025) return true;
            if (vehicle.getDeltaMovement().horizontalDistanceSqr() > 0.0025) return true;
        }
        return false;
    }

    public static void markFollowTriggered(EntityMaid maid) {
        FOLLOW_ARMED.add(maid.getUUID());
    }

    public static boolean isRecallPending(EntityMaid maid) {
        return RECALL_UNTIL.containsKey(maid.getUUID());
    }

    public static void handleOwnerIdle(EntityMaid maid, LivingEntity owner, double distSqr) {
        UUID id = maid.getUUID();
        long now = maid.level().getGameTime();
        int stopDistance = MaidConfig.FOLLOW_STOP_DISTANCE.get();
        double stopSqr = (double) stopDistance * stopDistance;
        Long until = RECALL_UNTIL.get(id);
        if (until != null) {
            if (distSqr <= stopSqr) {
                MaidFollowHandler.finishRecall(maid, owner);
                return;
            }
            if (now > until) {
                RECALL_UNTIL.remove(id);
                MaidFollowHandler.clearOwnerTarget(maid, owner);
                return;
            }
            MaidFollowHandler.ensureRecallTarget(maid, owner, distSqr, stopDistance);
            return;
        }
        if (FOLLOW_ARMED.remove(id)) {
            if (distSqr > stopSqr) {
                RECALL_UNTIL.put(id, now + RECALL_MAX_TICKS);
                MaidFollowHandler.ensureRecallTarget(maid, owner, distSqr, stopDistance);
            } else {
                MaidFollowHandler.finishRecall(maid, owner);
            }
            return;
        }
        MaidFollowHandler.clearOwnerTarget(maid, owner);
    }

    private static void finishRecall(EntityMaid maid, LivingEntity owner) {
        UUID id = maid.getUUID();
        RECALL_UNTIL.remove(id);
        MaidFollowHandler.clearOwnerTarget(maid, owner);
        try {
            maid.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(owner, true));
            maid.getLookControl().setLookAt(owner, 30.0f, 30.0f);
            LOOK_OWNER_UNTIL.put(id, maid.level().getGameTime() + RECALL_LOOK_TICKS);
        } catch (Throwable ignored) {
        }
        MaidIdleRoamHandler.delayRoam(maid, RECALL_LOOK_TICKS);
    }

    private static void ensureRecallTarget(EntityMaid maid, LivingEntity owner, double distSqr, int stopDistance) {
        if (maid.isInWater() && !owner.isInWater()) return;
        double jogDistance = MaidConfig.FOLLOW_JOG_DISTANCE.get();
        double speed = distSqr > jogDistance * jogDistance
                ? MaidConfig.FOLLOW_JOG_SPEED.get()
                : MaidConfig.FOLLOW_WALK_SPEED.get();
        if (!MaidFollowHandler.tracksOwner(maid, owner)) {
            BehaviorUtils.setWalkAndLookTargetMemories(maid, owner, (float) speed, stopDistance);
        }
        maid.setSprinting(false);
        maid.getPersistentData().remove("maidtweaks_follow_sprint");
    }

    public static boolean isSwimFollowActive(EntityMaid maid, LivingEntity owner, double distSqr) {
        return MaidConfig.SWIM_FOLLOW_TO_LAND.get()
                && (maid.isInWater() || maid.isUnderWater()) && distSqr <= 32.0 * 32.0;
    }

    public static void clearOwnerTarget(EntityMaid maid, LivingEntity owner) {
        if (!MaidFollowHandler.tracksOwner(maid, owner)) return;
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
        maid.setSprinting(false);
        maid.getPersistentData().remove("maidtweaks_follow_sprint");
    }

    public static boolean tryTeleport(EntityMaid maid, LivingEntity owner) {
        if (!MaidFollowHandler.followConditionsMet(maid, owner)) return false;
        if (maid.isHomeModeEnable()) return false;
        IMaidTask currentTask = maid.getTask();
        if (currentTask == null || !"idle".equals(currentTask.getUid().getPath())) return false;
        if (MaidSleepHandler.isSleepingOrGoingToBed(maid)) return false;
        double distSqr = maid.distanceToSqr(owner);
        double recall = MaidFollowHandler.recallRadiusBlocks(owner);
        if (distSqr <= recall * recall) return false;
        boolean ownerMoving = MaidFollowHandler.isOwnerLeaving(owner);
        boolean maidWet = maid.isInWater() || maid.isUnderWater();
        if (!ownerMoving && !maidWet) return false;
        return MaidFollowHandler.teleport(maid, owner, maid.level().getGameTime(), distSqr,
                MaidFollowHandler.renderDistanceChunks(owner), "weak-load");
    }

    private static boolean followConditionsMet(EntityMaid maid, LivingEntity owner) {
        if (!MaidConfig.ENABLED.get()) return false;
        if (!MaidConfig.FOLLOW_WALK_ENABLED.get()) return false;
        return owner != null && owner.level() == maid.level()
                && !owner.isSpectator() && !owner.isDeadOrDying();
    }    private static boolean teleport(EntityMaid maid, LivingEntity owner, long now, double distSqr, int renderChunks, String reason) {
        UUID id = maid.getUUID();
        Long last = LAST_ATTEMPT.get(id);
        if (last != null && now - last < ATTEMPT_COOLDOWN_TICKS) return false;
        LAST_ATTEMPT.put(id, now);
        NEXT_PATH_CHECK.put(id, now + POST_TELEPORT_PATH_GRACE_TICKS);
        boolean teleported = maid.teleportToOwner(owner);
        if (!teleported) {
            maid.stopRiding();
            maid.teleportTo(owner.getX(), owner.getY(), owner.getZ());
            maid.getNavigation().stop();
            reason = reason + "+direct";
            teleported = true;
        }
        try {
            maid.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            maid.getBrain().eraseMemory(MemoryModuleType.PATH);
        } catch (Throwable ignored) {
        }
        maid.setSprinting(false);
        maid.getPersistentData().remove("maidtweaks_follow_sprint");
        MaidSwimFollowHandler.clearShoreState(maid);
        maid.getNavigationManager().resetNavigation();
        MaidTweaksMod.LOGGER.info("[maidtweaks] follow teleport {} to owner (dist={}, render={}, reason={}, maidWet={}, ownerWet={}, shoreFlag={})",
                id, String.format("%.1f", Math.sqrt(distSqr)), renderChunks, reason,
                maid.isInWater() || maid.isUnderWater(), owner.isInWater() || owner.isUnderWater(),
                maid.getPersistentData().getBoolean("maidtweaks_swim_to_land"));
        return teleported;
    }

    private static boolean tracksOwner(EntityMaid maid, LivingEntity owner) {
        return maid.getBrain().getMemory(MemoryModuleType.WALK_TARGET).map(walkTarget -> {
            PositionTracker tracker = walkTarget.getTarget();
            return tracker instanceof EntityTracker && ((EntityTracker) tracker).getEntity() == owner;
        }).orElse(false);
    }

    public static int renderDistanceChunks(LivingEntity owner) {
        if (owner instanceof ServerPlayer player) {
            if (player.requestedViewDistance() > 0) return player.requestedViewDistance();
        }
        if (owner.getServer() != null) return owner.getServer().getPlayerList().getViewDistance();
        return 12;
    }

    /**
     * Re-assert the owner walk target while following so the TLM follow task's
     * 60-tick cycle cannot leave a window where idle RandomStroll grabs control.
     */
    private static void maintainFollowTarget(EntityMaid maid, LivingEntity owner, double distSqr) {
        if (maid.isInWater() && !owner.isInWater()) return;
        double start = MaidConfig.FOLLOW_START_DISTANCE.get();
        if (distSqr <= start * start) return;
        MaidFollowHandler.markFollowTriggered(maid);
        if (MaidFollowHandler.tracksOwner(maid, owner)) return;
        double jogDistance = MaidConfig.FOLLOW_JOG_DISTANCE.get();
        boolean jogging = distSqr > jogDistance * jogDistance;
        double speed = jogging ? MaidConfig.FOLLOW_JOG_SPEED.get() : MaidConfig.FOLLOW_WALK_SPEED.get();
        BehaviorUtils.setWalkAndLookTargetMemories(maid, owner, (float) speed,
                MaidConfig.FOLLOW_STOP_DISTANCE.get());
        double runDistance = MaidConfig.FOLLOW_RUN_ANIMATION_DISTANCE.get();
        boolean running = jogging && distSqr > runDistance * runDistance && MaidConfig.FOLLOW_SPRINT.get();
        if (running) {
            maid.setSprinting(true);
            maid.getPersistentData().putBoolean("maidtweaks_follow_sprint", true);
        } else {
            maid.setSprinting(false);
            maid.getPersistentData().remove("maidtweaks_follow_sprint");
        }
    }
}
