package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.behavior.PositionTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.level.pathfinder.Path;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = "maidtweaks")
public final class MaidFollowHandler {
    private static final Map<UUID, Long> LAST_ATTEMPT = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> NEXT_PATH_CHECK = new ConcurrentHashMap<>();
    private static final int CHECK_INTERVAL_TICKS = 10;
    private static final int ATTEMPT_COOLDOWN_TICKS = 10;
    private static final int PATH_RECHECK_TICKS = 20;
    private static final double MIN_PATH_CHECK_DISTANCE_SQR = 36.0;
    private static final int POST_TELEPORT_PATH_GRACE_TICKS = 60;

    private MaidFollowHandler() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!((Boolean) MaidConfig.ENABLED.get()).booleanValue()) return;
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_INTERVAL_TICKS != 0) return;
        for (ServerLevel level : server.getAllLevels()) {
            for (EntityMaid maid : level.getEntities(EntityMaid.TYPE, m -> true)) {
                if (!maid.isAlive() || !maid.canBrainMoving() || maid.isSleeping() || maid.isHomeModeEnable()) continue;
                if (maid.getPersistentData().getBoolean("maidtweaks_going_to_bed")) continue;
                if (MaidSleepHandler.isSleepTimeAtHome(maid)) continue;
                if (maid.getTarget() != null || maid.getPersistentData().getBoolean("maidguard_active")) continue;
                LivingEntity owner = maid.getOwner();
                if (owner == null || owner.level() != level || owner.isSpectator() || owner.isDeadOrDying()) continue;
                MaidFollowHandler.tickFollow(maid, owner);
            }
        }
    }

    public static void tickFollow(EntityMaid maid, LivingEntity owner) {
        if (!MaidFollowHandler.followConditionsMet(maid, owner)) return;
        long now = maid.level().getGameTime();
        double distSqr = maid.distanceToSqr(owner);
        int renderChunks = MaidFollowHandler.renderDistanceChunks(owner);
        double max = (double) ((Integer) MaidConfig.FOLLOW_WALK_DISTANCE.get()).intValue();
        double sight = (double) renderChunks * 16.0;
        if (distSqr > sight * sight) {
            MaidFollowHandler.teleport(maid, owner, now, distSqr, renderChunks, "out-of-sight");
            return;
        }
        if (distSqr > max * max) {
            MaidFollowHandler.teleport(maid, owner, now, distSqr, renderChunks, "distance");
            return;
        }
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
            MaidFollowHandler.teleport(maid, owner, now, distSqr, renderChunks, "unreachable");
        }
    }

    public static boolean tryTeleport(EntityMaid maid, LivingEntity owner) {
        if (!MaidFollowHandler.followConditionsMet(maid, owner)) return false;
        if (MaidSleepHandler.isSleepTimeAtHome(maid)) return false;
        double distSqr = maid.distanceToSqr(owner);
        double max = (double) ((Integer) MaidConfig.FOLLOW_WALK_DISTANCE.get()).intValue();
        if (distSqr <= max * max) return false;
        return MaidFollowHandler.teleport(maid, owner, maid.level().getGameTime(), distSqr,
                MaidFollowHandler.renderDistanceChunks(owner), "distance");
    }

    private static boolean followConditionsMet(EntityMaid maid, LivingEntity owner) {
        if (!((Boolean) MaidConfig.ENABLED.get()).booleanValue()) return false;
        if (!((Boolean) MaidConfig.FOLLOW_WALK_ENABLED.get()).booleanValue()) return false;
        if (owner == null || owner.level() != maid.level() || owner.isSpectator() || owner.isDeadOrDying()) return false;
        return true;
    }

    private static boolean teleport(EntityMaid maid, LivingEntity owner, long now, double distSqr, int renderChunks, String reason) {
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
        maid.setSprinting(false);
        maid.getPersistentData().remove("maidtweaks_follow_sprint");
        maid.getNavigationManager().resetNavigation();
        MaidTweaksMod.LOGGER.info("[maidtweaks] follow teleport {} to owner (dist={}, render={}, reason={})",
                id, String.format("%.1f", Math.sqrt(distSqr)), renderChunks, reason);
        return teleported;
    }

    private static boolean tracksOwner(EntityMaid maid, LivingEntity owner) {
        return maid.getBrain().getMemory(MemoryModuleType.WALK_TARGET).map(walkTarget -> {
            PositionTracker tracker = walkTarget.getTarget();
            return tracker instanceof EntityTracker && ((EntityTracker) tracker).getEntity() == owner;
        }).orElse(false);
    }

    public static int renderDistanceChunks(LivingEntity owner) {
        if (owner instanceof ServerPlayer) {
            ServerPlayer player = (ServerPlayer) owner;
            if (player.requestedViewDistance() > 0) return player.requestedViewDistance();
        }
        if (owner.getServer() != null) return owner.getServer().getPlayerList().getViewDistance();
        return 12;
    }
}
