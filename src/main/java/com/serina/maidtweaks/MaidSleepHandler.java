package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.entity.ai.brain.MaidSchedule;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.serina.maidtweaks.MaidConfig;
import com.serina.maidtweaks.MaidTweaksMod;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid="maidtweaks")
public final class MaidSleepHandler {
    private static final long[] BOUNDARIES = new long[]{0L, 8000L, 12000L, 13000L, 16000L};
    // Flexible ground sleep: DAY shift may turn in at dusk (13000) instead of waiting for TLM REST at 16000.
    private static final int FLEX_DAY_SLEEP_START = 13000;
    private static final int FLEX_NIGHT_SLEEP_END = 8000;
    private static final double PEER_SLEEP_RADIUS = 32.0;
    private static final int PEER_SLEEP_GRACE_TICKS = 1200;
    private static final long TIME_JUMP = 2000L;
    private static final String MAID_BED_ID = "touhou_little_maid:maid_bed";
    private static final Map<ResourceKey<Level>, Long> LAST_DAY_TIME = new HashMap<ResourceKey<Level>, Long>();
    private static final Set<UUID> SUPPRESS = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Long> SLEEP_ATTEMPT = new HashMap<UUID, Long>();
    private static final int SLEEP_COOLDOWN = 100;
    private static final Map<UUID, Retry> RETRIES = new ConcurrentHashMap<UUID, Retry>();
    private static final Map<UUID, Fallback> FALLBACKS = new ConcurrentHashMap<UUID, Fallback>();
    private static final String FALLBACK_ORIGINAL = "maidtweaks_bed_original_schedule";
    private static final String GOING_TO_BED = "maidtweaks_going_to_bed";
    private static final Map<UUID, BlockPos> BED_TARGETS = new HashMap<UUID, BlockPos>();
    /** Player-hand-openable door/gate positions temporarily opened only for a maid walking to bed. */
    private static final Map<GlobalPos, DoorAssist> DOOR_ASSISTS = new HashMap<GlobalPos, DoorAssist>();
    private static final Map<UUID, Long> NEXT_SLEEPY_PROMPT = new ConcurrentHashMap<UUID, Long>();
    private static final Map<UUID, Long> PEER_SLEEP_GRACE = new ConcurrentHashMap<UUID, Long>();
    private static final int SLEEPY_PROMPT_FIRST_MIN = 60;
    private static final int SLEEPY_PROMPT_FIRST_MAX = 140;
    private static final int SLEEPY_PROMPT_MIN = 240;
    private static final int SLEEPY_PROMPT_MAX = 480;
    private static final int SLEEPY_LINE_COUNT = 8;

    private record DoorAssist(WeakReference<EntityMaid> maid, long openedAt, boolean bedWalk) {
    }

    private MaidSleepHandler() {
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        Entity entity;
        if (event.getLevel().isClientSide() || !((entity = event.getEntity()) instanceof EntityMaid)) {
            return;
        }
        EntityMaid maid = (EntityMaid)entity;
        String stored = maid.getPersistentData().getString(FALLBACK_ORIGINAL);
        if (stored.isEmpty()) {
            return;
        }
        try {
            MaidSchedule original = MaidSchedule.valueOf((String)stored);
            FALLBACKS.put(maid.getUUID(), new Fallback(new WeakReference<EntityMaid>(maid), original, 0L, true));
        }
        catch (IllegalArgumentException illegalArgumentException) {
            // empty catch block
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!((Boolean)MaidConfig.ENABLED.get()).booleanValue() || !((Boolean)MaidConfig.SLEEP_ENABLED.get()).booleanValue()) {
            return;
        }
        MinecraftServer server = event.getServer();
        MaidSleepHandler.tickDoorAssists(server);
        if (!FALLBACKS.isEmpty()) {
            MaidSleepHandler.tickFallbacks(server);
        }
        if (!RETRIES.isEmpty()) {
            MaidSleepHandler.tickRetries(server);
        }
        boolean periodic = server.getTickCount() % 40 == 0;
        for (ServerLevel level : server.getAllLevels()) {
            // Toggling home mode through the config flag does not itself create
            // a configured work anchor. Give an unconfigured home-mode worker
            // her current post (not a random nearby bed), so non-follow work
            // tasks can start immediately just like a following professional.
            if (periodic) {
                for (EntityMaid hm : level.getEntities(EntityMaid.TYPE, MaidSleepHandler::needsHomeWorkAnchor)) {
                    try {
                        var sp = hm.getSchedulePos();
                        BlockPos anchor = hm.blockPosition();
                        sp.setWorkPos(anchor);
                        sp.setIdlePos(anchor);
                        sp.setConfigured(true);
                        MaidTweaksMod.LOGGER.info("[maidtweaks] maid {} initialized home work anchor at {}", hm.getUUID(), anchor);
                    } catch (Throwable ignored) {
                    }
                }
            }
            boolean crossed;
            if (periodic) {
                MaidSleepHandler.applySchedule(level);
            }
            long now = level.getDayTime() % 24000L;
            Long prev = LAST_DAY_TIME.put((ResourceKey<Level>)level.dimension(), now);
            if (prev == null) {
                MaidSleepHandler.applySchedule(level);
                continue;
            }
            long delta = now - prev;
            boolean bl = crossed = delta < 0L || delta > 2000L;
            if (!crossed) {
                for (long boundary : BOUNDARIES) {
                    if (prev >= boundary || now < boundary) continue;
                    crossed = true;
                    break;
                }
            }
            if (!crossed) continue;
            MaidSleepHandler.applySchedule(level);
        }
    }

    private static void applySchedule(ServerLevel level) {
        for (EntityMaid maid2 : level.getEntities(EntityMaid.TYPE, m -> true)) {
            if (maid2.isSleeping()) {
                if (!MaidSleepHandler.shouldStayAsleep(maid2)) {
                    PEER_SLEEP_GRACE.remove(maid2.getUUID());
                    SUPPRESS.add(maid2.getUUID());
                    try {
                        maid2.stopSleeping();
                    } finally {
                        SUPPRESS.remove(maid2.getUUID());
                    }
                }
                continue;
            }
            if (maid2.isHomeModeEnable() && !maid2.getPersistentData().getBoolean(GOING_TO_BED)) {
                MaidSleepHandler.maybeBindHomeBed(level, maid2);
            }
            if (!MaidSleepHandler.isSleepEligible(maid2)) {
                MaidSleepHandler.stopBedWalk(maid2);
                continue;
            }
            if (maid2.isHomeModeEnable()) {
                if (maid2.getPersistentData().getBoolean(GOING_TO_BED)) continue;
                if (MaidSleepHandler.recentlyAttempted(maid2)) continue;
                BlockPos bed = MaidSleepHandler.findNearbyBed(level, maid2);
                if (bed != null) {
                    if (MaidSleepHandler.putToSleep(maid2, bed)) continue;
                    MaidSleepHandler.enqueueRetry(maid2);
                    continue;
                }
                MaidSleepHandler.stopBedWalk(maid2);
                MaidSleepHandler.scheduleFallback(maid2, level);
                continue;
            }
            // Follow mode: sleep when a bed is available (or home is reached),
            // otherwise keep following; sleepy lines are flavor only.
            if (maid2.getPersistentData().getBoolean(GOING_TO_BED)) continue;
            BlockPos bed = MaidSleepHandler.findNearbyBed(level, maid2);
            if (bed != null) {
                if (MaidSleepHandler.putToSleep(maid2, bed)) continue;
                MaidSleepHandler.enqueueRetry(maid2);
                continue;
            }
            MaidSleepHandler.stopBedWalk(maid2);
            MaidSleepHandler.maybeSendSleepyPrompt(level, maid2);
        }
    }

    private static boolean isGuarding(EntityMaid maid) {
        return maid.getPersistentData().getBoolean("maidguard_active");
    }

    private static boolean isSleepEligible(EntityMaid maid) {
        if (!maid.isAlive() || !maid.canBrainMoving() || MaidSleepHandler.isGuarding(maid)) return false;
        return MaidSleepHandler.isSleepWindowNow(maid) || MaidSleepHandler.hasSameShiftSleepingPeer(maid);
    }

    /** True while this maid's own schedule/natural window allows sleep (no peer signal). */
    public static boolean isSleepWindowNow(EntityMaid maid) {
        if (maid == null || !(maid.level() instanceof ServerLevel level)) return false;
        if (maid.getScheduleDetail() == Activity.REST) return true;
        long time = level.getDayTime() % 24000L;
        return switch (maid.getSchedule()) {
            case DAY -> time >= FLEX_DAY_SLEEP_START && time < 24000L;
            case NIGHT -> time < FLEX_NIGHT_SLEEP_END;
            case ALL -> false;
        };
    }

    /** Same-shift maids notice a nearby peer already sleeping or walking to bed. */
    private static boolean hasSameShiftSleepingPeer(EntityMaid maid) {
        if (maid == null || !(maid.level() instanceof ServerLevel level)) return false;
        MaidSchedule shift = maid.getSchedule();
        double radiusSqr = PEER_SLEEP_RADIUS * PEER_SLEEP_RADIUS;
        for (EntityMaid other : level.getEntities(EntityMaid.TYPE, m -> m != maid && m.isAlive() && m.getSchedule() == shift
                && MaidSleepHandler.isPeerRestingInValidWindow(m))) {
            if (other.distanceToSqr(maid) <= radiusSqr) return true;
        }
        return false;
    }

    /** A peer counts for social sleep sync only while her own window or peer-grace is still valid. */
    private static boolean isPeerRestingInValidWindow(EntityMaid other) {
        if (!other.isSleeping() && !other.getPersistentData().getBoolean(GOING_TO_BED)) return false;
        if (MaidSleepHandler.isSleepWindowNow(other)) return true;
        Long until = PEER_SLEEP_GRACE.get(other.getUUID());
        return until != null && other.level().getGameTime() < until;
    }

    /** Keep a sleeper asleep during her sleep window, or briefly after peer-triggered dozing. */
    public static boolean shouldStayAsleep(EntityMaid maid) {
        if (maid == null || !((Boolean) MaidConfig.ENABLED.get()).booleanValue()
                || !((Boolean) MaidConfig.SLEEP_ENABLED.get()).booleanValue()) return false;
        if (!maid.isAlive() || MaidSleepHandler.isGuarding(maid)) return false;
        if (MaidSleepHandler.isSleepWindowNow(maid)) return true;
        if (maid.getPersistentData().getBoolean(GOING_TO_BED) && MaidSleepHandler.hasSameShiftSleepingPeer(maid)) return true;
        Long until = PEER_SLEEP_GRACE.get(maid.getUUID());
        return until != null && maid.level().getGameTime() < until && MaidSleepHandler.hasSameShiftSleepingPeer(maid);
    }

    /** True when a following maid is physically inside her own or another home-mode maid's home area. */
    public static boolean isInHomeAreaForSleep(EntityMaid maid) {
        if (maid == null || !(maid.level() instanceof ServerLevel level)) return false;
        if (maid.isHomeModeEnable()) return true;
        if (MaidHomeArea.isNearHomeArea(maid)) return true;
        for (EntityMaid other : level.getEntities(EntityMaid.TYPE, m -> m != maid && m.isHomeModeEnable())) {
            if (MaidHomeArea.isNearHomeArea(other, maid.blockPosition())) return true;
        }
        return false;
    }

    /** Home point used for bed search: own nearby home, else a nearby home-mode maid's home area. */
    private static BlockPos findHomeCenterForSleep(ServerLevel level, EntityMaid maid) {
        if (maid.isHomeModeEnable() || MaidHomeArea.isNearHomeArea(maid)) {
            BlockPos own = MaidSleepHandler.getHomePos(maid);
            if (own != null) return own;
        }
        BlockPos nearest = null;
        double best = Double.MAX_VALUE;
        for (EntityMaid other : level.getEntities(EntityMaid.TYPE, m -> m != maid && m.isHomeModeEnable())) {
            if (!MaidHomeArea.isNearHomeArea(other, maid.blockPosition())) continue;
            BlockPos home = MaidSleepHandler.getHomePos(other);
            if (home == null) continue;
            double dist = home.distSqr(maid.blockPosition());
            if (dist < best) {
                best = dist;
                nearest = home;
            }
        }
        return nearest;
    }

    public static boolean isHomeRestSleepBypass(EntityMaid maid) {
        return ((Boolean) MaidConfig.ENABLED.get()).booleanValue()
                && ((Boolean) MaidConfig.SLEEP_ENABLED.get()).booleanValue()
                && maid.isAlive()
                && MaidSleepHandler.isInHomeAreaForSleep(maid)
                && MaidSleepHandler.shouldStayAsleep(maid)
                && (maid.isSleeping() || maid.getPersistentData().getBoolean(GOING_TO_BED));
    }

    public static void resetForSummon(EntityMaid maid) {
        maid.getPersistentData().remove(GOING_TO_BED);
        maid.getPersistentData().remove("maidtweaks_swim_to_land");
        maid.getPersistentData().remove("maidtweaks_follow_sprint");
        maid.getPersistentData().remove(FALLBACK_ORIGINAL);
        BED_TARGETS.remove(maid.getUUID());
        NEXT_SLEEPY_PROMPT.remove(maid.getUUID());
        RETRIES.remove(maid.getUUID());
        FALLBACKS.remove(maid.getUUID());
        SLEEP_ATTEMPT.remove(maid.getUUID());
        PEER_SLEEP_GRACE.remove(maid.getUUID());
        try {
            Brain brain = maid.getBrain();
            brain.eraseMemory(MemoryModuleType.WALK_TARGET);
            brain.eraseMemory(MemoryModuleType.LOOK_TARGET);
            brain.eraseMemory(MemoryModuleType.PATH);
            brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
        } catch (Throwable ignored) {
        }
        try {
            maid.getNavigation().stop();
        } catch (Throwable ignored) {
        }
        maid.setSprinting(false);
        maid.setDeltaMovement(Vec3.ZERO);
        maid.fallDistance = 0.0f;
    }

    public static boolean isSleepingOrGoingToBed(EntityMaid maid) {
        if (!((Boolean) MaidConfig.ENABLED.get()).booleanValue()
                || !((Boolean) MaidConfig.SLEEP_ENABLED.get()).booleanValue()) return false;
        if (!maid.isAlive()) return false;
        return maid.isSleeping() || maid.getPersistentData().getBoolean(GOING_TO_BED);
    }

    /** Kept for binary compatibility with older compiled helpers. */
    @Deprecated
    public static boolean isSleepTimeAtHome(EntityMaid maid) {
        return MaidSleepHandler.isSleepingOrGoingToBed(maid);
    }

    public static BlockPos getHomePos(EntityMaid maid) {
        var sp = maid.getSchedulePos();
        BlockPos home = sp.getSleepPos();
        if (MaidSleepHandler.isUnsetPos(home)) home = sp.getWorkPos();
        if (MaidSleepHandler.isUnsetPos(home)) home = sp.getIdlePos();
        if (MaidSleepHandler.isUnsetPos(home) && maid.hasRestriction()) {
            BlockPos center = maid.getRestrictCenter();
            if (!MaidSleepHandler.isUnsetPos(center)) home = center;
        }
        return MaidSleepHandler.isUnsetPos(home) ? null : home;
    }

    private static boolean isUnsetPos(BlockPos pos) {
        return pos == null || BlockPos.ZERO.equals(pos);
    }

    private static boolean isMaidNearHome(EntityMaid maid, BlockPos home) {
        int radius = ((Integer)MaidConfig.SLEEP_PLAYER_RADIUS.get()).intValue();
        return maid.blockPosition().distSqr(home) <= (double)radius * (double)radius;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static boolean putToSleep(EntityMaid maid, BlockPos pos) {
        if (!MaidSleepHandler.isSleepEligible(maid)) return false;
        NEXT_SLEEPY_PROMPT.remove(maid.getUUID());
        if (!MaidSleepHandler.isSleepWindowNow(maid)) {
            PEER_SLEEP_GRACE.put(maid.getUUID(), maid.level().getGameTime() + PEER_SLEEP_GRACE_TICKS);
        } else {
            PEER_SLEEP_GRACE.remove(maid.getUUID());
        }
        MaidSleepHandler.assignOwnBed(maid, pos);
        double distSqr = maid.distanceToSqr((double)pos.getX() + 0.5, (double)pos.getY() + 0.8, (double)pos.getZ() + 0.5);
        if (distSqr > 9.0) {
            if (!MaidSleepHandler.isActivelyWalkingToBed(maid) && !MaidSleepHandler.hasBedWalkTarget(maid, pos)) {
                // GOING_TO_BED must be set before clearing follow memories, so no follow task can
                // re-assert an owner target between the clear and the bed target write.
                maid.getPersistentData().putBoolean(GOING_TO_BED, true);
                MaidFollowHandler.clearFollowIntent(maid);
                Brain brain = maid.getBrain();
                brain.eraseMemory(MemoryModuleType.WALK_TARGET);
                brain.eraseMemory(MemoryModuleType.PATH);
                brain.eraseMemory(MemoryModuleType.LOOK_TARGET);
                try {
                    maid.getNavigation().stop();
                } catch (Throwable ignored) {
                }
                BED_TARGETS.put(maid.getUUID(), pos);
                BehaviorUtils.setWalkAndLookTargetMemories((LivingEntity)maid, (BlockPos)pos, (float)((Double)MaidConfig.SLEEP_WALK_SPEED.get()).floatValue(), (int)1);
                MaidTweaksMod.LOGGER.info("[maidtweaks] maid {} walks to bed at {}", (Object)maid.getUUID(), (Object)pos);
            }
            return false;
        }
        SLEEP_ATTEMPT.put(maid.getUUID(), maid.level().getGameTime());
        if (!MaidSleepHandler.isSleepWindowNow(maid)) {
            PEER_SLEEP_GRACE.put(maid.getUUID(), maid.level().getGameTime() + PEER_SLEEP_GRACE_TICKS);
        } else {
            PEER_SLEEP_GRACE.remove(maid.getUUID());
        }
        maid.getPersistentData().remove(GOING_TO_BED);
        BED_TARGETS.remove(maid.getUUID());
        MaidSleepHandler.assignOwnBed(maid, pos);
        SUPPRESS.add(maid.getUUID());
        try {
            maid.getNavigation().stop();
            maid.startSleeping(pos);
            maid.setPos((double)pos.getX() + 0.5, (double)pos.getY() + 0.8, (double)pos.getZ() + 0.5);
            if (!maid.isSleeping()) {
                MaidTweaksMod.LOGGER.warn("[maidtweaks] maid {} could not sleep at {}", (Object)maid.getUUID(), (Object)pos);
                return false;
            }
            MaidTweaksMod.LOGGER.info("[maidtweaks] maid {} goes to sleep at {}", (Object)maid.getUUID(), (Object)pos);
        }
        finally {
            SUPPRESS.remove(maid.getUUID());
        }
        return true;
    }

    public static void markGuardWake(EntityMaid maid) {
        SLEEP_ATTEMPT.put(maid.getUUID(), maid.level().getGameTime());
        PEER_SLEEP_GRACE.remove(maid.getUUID());
    }

    private static void stopBedWalk(EntityMaid maid) {
        boolean going = maid.getPersistentData().getBoolean(GOING_TO_BED);
        PEER_SLEEP_GRACE.remove(maid.getUUID());
        maid.getPersistentData().remove(GOING_TO_BED);
        if (going) MaidTweaksMod.LOGGER.info("[maidtweaks] maid {} stopped walking to bed (state changed)", (Object)maid.getUUID());
        BED_TARGETS.remove(maid.getUUID());
        MaidSleepHandler.RETRIES.remove(maid.getUUID());
        if (!going) return;
        try {
            Brain brain = maid.getBrain();
            brain.eraseMemory(MemoryModuleType.WALK_TARGET);
            brain.eraseMemory(MemoryModuleType.PATH);
        }
        catch (Exception exception) {
            // empty catch block
        }
        maid.getNavigation().stop();
        MaidSleepHandler.restoreHomeRestriction(maid);
    }

    private static void restoreHomeRestriction(EntityMaid maid) {
        try {
            maid.getSchedulePos().restrictTo(maid);
        } catch (Exception ignored) {
        }
    }

    private static void giveUpWalkToBed(EntityMaid maid) {
        PEER_SLEEP_GRACE.remove(maid.getUUID());
        maid.getPersistentData().remove(GOING_TO_BED);
        BED_TARGETS.remove(maid.getUUID());
        try {
            Brain brain = maid.getBrain();
            brain.eraseMemory(MemoryModuleType.WALK_TARGET);
            brain.eraseMemory(MemoryModuleType.PATH);
        }
        catch (Exception exception) {
            // empty catch block
        }
        maid.getNavigation().stop();
        MaidSleepHandler.restoreHomeRestriction(maid);
        SLEEP_ATTEMPT.put(maid.getUUID(), maid.level().getGameTime());
        MaidTweaksMod.LOGGER.info("[maidtweaks] maid {} gave up walking to bed (unreachable?), back to idle", (Object)maid.getUUID());
    }

    private static boolean hasBedWalkTarget(EntityMaid maid, BlockPos pos) {
        return maid.getBrain().getMemory(MemoryModuleType.WALK_TARGET)
                .map(walkTarget -> walkTarget.getTarget() != null && pos.equals(walkTarget.getTarget().currentBlockPosition()))
                .orElse(false);
    }

    private static boolean isActivelyWalkingToBed(EntityMaid maid) {
        return maid.getPersistentData().getBoolean(GOING_TO_BED)
                && maid.getNavigation().getPath() != null
                && !maid.getNavigation().isDone();
    }

    /**
     * Bed routing uses TLM navigation, whose door behavior is not active in every
     * schedule/rest combination (notably a home-mode worker switching from farm
     * to sleep). Help only a maid already walking to her bed: briefly open nearby
     * doors/gates a player could open by hand, then restore them after she passes
     * or the walk is cancelled/times out. Iron/redstone-only doors stay closed.
     */
    private static void tickDoorAssists(MinecraftServer server) {
        long now = server.getTickCount();
        Iterator<Map.Entry<GlobalPos, DoorAssist>> iterator = DOOR_ASSISTS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<GlobalPos, DoorAssist> entry = iterator.next();
            GlobalPos globalPos = entry.getKey();
            ServerLevel level = server.getLevel(globalPos.dimension());
            if (level == null) {
                iterator.remove();
                continue;
            }
            EntityMaid owner = entry.getValue().maid().get();
            BlockPos pos = globalPos.pos();
            double distanceSqr = owner == null ? Double.MAX_VALUE : owner.distanceToSqr(Vec3.atCenterOf(pos));
            boolean stillComing = owner != null && owner.isAlive() && owner.level() == level && !owner.isSleeping()
                    && distanceSqr <= 9.0
                    && (!entry.getValue().bedWalk() || owner.getPersistentData().getBoolean(GOING_TO_BED));
            if (stillComing && now - entry.getValue().openedAt() < 200L) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof FenceGateBlock && state.getValue(FenceGateBlock.OPEN)
                    && !state.getValue(FenceGateBlock.POWERED)) {
                level.setBlock(pos, state.setValue(FenceGateBlock.OPEN, false), 10);
                level.gameEvent(owner, GameEvent.BLOCK_CLOSE, pos);
            } else if (state.getBlock() instanceof DoorBlock door && door.type().canOpenByHand()
                    && state.getValue(DoorBlock.OPEN) && !state.getValue(DoorBlock.POWERED)) {
                door.setOpen(owner, level, state, pos, false);
            }
            iterator.remove();
        }
        for (Map.Entry<UUID, BlockPos> target : BED_TARGETS.entrySet()) {
            EntityMaid maid = null;
            ServerLevel level = null;
            for (ServerLevel candidateLevel : server.getAllLevels()) {
                Entity entity = candidateLevel.getEntity(target.getKey());
                if (entity instanceof EntityMaid candidate) {
                    maid = candidate;
                    level = candidateLevel;
                    break;
                }
            }
            if (maid == null || !maid.isAlive() || maid.isSleeping()
                    || !maid.getPersistentData().getBoolean(GOING_TO_BED)) {
                continue;
            }
            BlockPos origin = maid.blockPosition();
            for (BlockPos mutable : BlockPos.betweenClosed(origin.offset(-3, -1, -3), origin.offset(3, 1, 3))) {
                BlockPos pos = mutable.immutable();
                if (maid.position().distanceToSqr(Vec3.atCenterOf(pos)) > 9.0) {
                    continue;
                }
                GlobalPos globalPos = GlobalPos.of(level.dimension(), pos);
                if (DOOR_ASSISTS.containsKey(globalPos)) {
                    continue;
                }
                BlockState state = level.getBlockState(pos);
                if (state.getBlock() instanceof FenceGateBlock && !state.getValue(FenceGateBlock.OPEN)
                        && !state.getValue(FenceGateBlock.POWERED)) {
                    level.setBlock(pos, state.setValue(FenceGateBlock.OPEN, true), 10);
                    level.gameEvent(maid, GameEvent.BLOCK_OPEN, pos);
                    DOOR_ASSISTS.put(globalPos, new DoorAssist(new WeakReference<EntityMaid>(maid), now, true));
                } else if (state.getBlock() instanceof DoorBlock door && door.type().canOpenByHand()
                        && !state.getValue(DoorBlock.OPEN) && !state.getValue(DoorBlock.POWERED)) {
                    door.setOpen(maid, level, state, pos, true);
                    DOOR_ASSISTS.put(globalPos, new DoorAssist(new WeakReference<EntityMaid>(maid), now, true));
                }
            }
        }
        // Awake maids returning to work can meet the same closed-gate blind spot as
        // the bedtime route. Only assist a maid who is actually walking (not idling
        // beside a door), only within player reach, and only hand-openable doors.
        for (ServerLevel level : server.getAllLevels()) {
            for (EntityMaid maid : level.getEntities(EntityMaid.TYPE, maid -> maid.isAlive() && !maid.isSleeping()
                    && !maid.getPersistentData().getBoolean(GOING_TO_BED)
                    && maid.getDeltaMovement().horizontalDistanceSqr() > 1.0E-4)) {
                BlockPos origin = maid.blockPosition();
                for (BlockPos mutable : BlockPos.betweenClosed(origin.offset(-3, -1, -3), origin.offset(3, 1, 3))) {
                    BlockPos pos = mutable.immutable();
                    if (maid.position().distanceToSqr(Vec3.atCenterOf(pos)) > 9.0) {
                        continue;
                    }
                    GlobalPos globalPos = GlobalPos.of(level.dimension(), pos);
                    if (DOOR_ASSISTS.containsKey(globalPos)) {
                        continue;
                    }
                    BlockState state = level.getBlockState(pos);
                    if (state.getBlock() instanceof FenceGateBlock && !state.getValue(FenceGateBlock.OPEN)
                            && !state.getValue(FenceGateBlock.POWERED)) {
                        level.setBlock(pos, state.setValue(FenceGateBlock.OPEN, true), 10);
                        level.gameEvent(maid, GameEvent.BLOCK_OPEN, pos);
                        DOOR_ASSISTS.put(globalPos, new DoorAssist(new WeakReference<EntityMaid>(maid), now, false));
                    } else if (state.getBlock() instanceof DoorBlock door && door.type().canOpenByHand()
                            && !state.getValue(DoorBlock.OPEN) && !state.getValue(DoorBlock.POWERED)) {
                        door.setOpen(maid, level, state, pos, true);
                        DOOR_ASSISTS.put(globalPos, new DoorAssist(new WeakReference<EntityMaid>(maid), now, false));
                    }
                }
            }
        }
    }

    private static boolean recentlyAttempted(EntityMaid maid) {
        Long last = SLEEP_ATTEMPT.get(maid.getUUID());
        return last != null && maid.level().getGameTime() - last < 100L;
    }

    private static BlockPos findNearbyBed(ServerLevel level, EntityMaid maid) {
        return MaidSleepHandler.findNearbyBed(level, maid, true);
    }

    private static BlockPos findNearbyBed(ServerLevel level, EntityMaid maid, boolean requireReachable) {
        PoiManager poi = level.getPoiManager();
        boolean homeMode = maid.isHomeModeEnable();
        BlockPos home = MaidSleepHandler.findHomeCenterForSleep(level, maid);
        boolean homeArea = home != null;
        BlockPos center0 = maid.blockPosition();
        if (homeArea && level.dimension().location().equals(maid.getSchedulePos().getDimension())) {
            center0 = home;
        }
        final BlockPos center = center0;
        int radius = (Integer)MaidConfig.BED_SEARCH_RADIUS.get();
        ArrayList<BlockPos> candidates = new ArrayList<BlockPos>();
        poi.getInRange(holder -> holder.is(PoiTypes.HOME), center, radius, PoiManager.Occupancy.ANY).forEach(record -> {
            BlockPos head = MaidSleepHandler.normalizeBed(level, record.getPos());
            if (head != null && !candidates.contains(head)) candidates.add(head);
        });
        poi.getInRange(holder -> {
            ResourceLocation key = BuiltInRegistries.POINT_OF_INTEREST_TYPE.getKey((PoiType)holder.value());
            return key != null && key.toString().equals(MAID_BED_ID);
        }, center, radius, PoiManager.Occupancy.ANY).forEach(record -> {
            BlockPos pos = record.getPos();
            BlockState state = level.getBlockState(pos);
            BlockPos head = null;
            if (MaidSleepHandler.isMaidBedHead(state)) {
                head = pos;
            } else {
                BlockPos other = MaidSleepHandler.normalizeDirectional(level, pos, state);
                if (other != null && MaidSleepHandler.isMaidBedHead(level.getBlockState(other))) {
                    head = other;
                }
            }
            if (head != null && !candidates.contains(head)) candidates.add(head);
        });
        if (candidates.isEmpty()) {
            BlockPos fallback = MaidSleepHandler.scanForAnyBed(level, center);
            if (fallback != null) candidates.add(fallback);
        }
        candidates.sort(Comparator.comparingDouble(pos -> pos.distSqr((Vec3i)center)));
        if (homeArea) {
            BlockPos ownBed = maid.getSchedulePos().getSleepPos();
            if (ownBed != null && candidates.remove(ownBed)) {
                candidates.add(0, ownBed);
            }
        }
        Set<BlockPos> ownedBeds = MaidSleepHandler.collectOwnedBeds(level, maid);
        boolean hadRestriction = maid.hasRestriction();
        BlockPos oldCenter = hadRestriction ? maid.getRestrictCenter() : null;
        float oldRadius = hadRestriction ? maid.getRestrictRadius() : 0.0f;
        BlockPos firstAvailable = null;
        for (BlockPos bed : candidates) {
            if (MaidSleepHandler.isBedOccupied(level, bed)) continue;
            if (MaidSleepHandler.isBedTargetedByOther(maid, bed)) continue;
            if (ownedBeds.contains(bed)) continue;
            // A nearby bed outranks follow mode: following maids in/near the home
            // area may walk to any available bed without the owner standing next to it.
            if (hadRestriction) {
                int pathRadius = Math.max(64, (int) Math.ceil(Math.sqrt(bed.distSqr(maid.blockPosition()))) + 8);
                maid.restrictTo(bed, pathRadius);
            }
            var path = maid.getNavigation().createPath(bed, 1);
            boolean reachable = path != null && path.canReach();
            if (!homeMode && hadRestriction && oldCenter != null) {
                // Follow mode keeps its normal restriction; only HOME mode walks under the temporary bed restriction.
                maid.restrictTo(oldCenter, Math.round(oldRadius));
            }
            if (reachable) {
                return bed;
            }
            if (firstAvailable == null) {
                // Keep looking for a bed that passes the strict reachability probe, but retain
                // this candidate as a fallback. The probe cannot model TLM's DOOR behaviour:
                // a closed fence gate is traversable because MaidInteractWithDoor opens it while
                // the maid follows her path. Returning null here left a sleepy home maid stranded
                // in a fenced field until a player opened the gate by hand. Give the real
                // navigation/Brain a chance to path and open the gate; genuinely unreachable
                // beds are still handled by the existing retry/give-up fallback.
                firstAvailable = bed;
            }
        }
        if (firstAvailable != null) {
            if (!homeMode && hadRestriction && oldCenter != null) {
                maid.restrictTo(oldCenter, Math.round(oldRadius));
            }
            if (requireReachable) {
                MaidTweaksMod.LOGGER.info("[maidtweaks] maid {} targets nearby bed {} despite unreachable path test (homeArea={}, center={})",
                        (Object)maid.getUUID(), (Object)firstAvailable, homeArea, center);
            }
            return firstAvailable;
        }
        if (hadRestriction && oldCenter != null) {
            maid.restrictTo(oldCenter, Math.round(oldRadius));
        }
        return null;
    }

    private static BlockPos scanForAnyBed(ServerLevel level, BlockPos center) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (int dy = -2; dy <= 2; ++dy) {
            for (int dx = -6; dx <= 6; ++dx) {
                for (int dz = -6; dz <= 6; ++dz) {
                    double dist;
                    BlockPos pos = center.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(pos);
                    if (!(state.getBlock() instanceof BedBlock) || state.getValue((Property)BedBlock.PART) != BedPart.HEAD || MaidSleepHandler.isBedOccupied(level, pos) || !((dist = pos.distSqr((Vec3i)center)) < bestDist)) continue;
                    bestDist = dist;
                    best = pos;
                }
            }
        }
        return best;
    }

    private static BlockPos nearest(PoiManager poi, BlockPos center, Predicate<Holder<PoiType>> type) {
        return poi.getInRange(type, center, ((Integer)MaidConfig.BED_SEARCH_RADIUS.get()).intValue(), PoiManager.Occupancy.ANY).map(PoiRecord::getPos).min(Comparator.comparingDouble(pos -> pos.distSqr((Vec3i)center))).orElse(null);
    }

    private static BlockPos normalizeBed(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof BedBlock)) {
            return null;
        }
        if (state.getValue((Property)BedBlock.PART) == BedPart.HEAD) {
            return pos;
        }
        BlockPos head = pos.relative((Direction)state.getValue((Property)BedBlock.FACING));
        BlockState headState = level.getBlockState(head);
        if (headState.getBlock() instanceof BedBlock && headState.getValue((Property)BedBlock.PART) == BedPart.HEAD) {
            return head;
        }
        return null;
    }

    private static BlockPos normalizeDirectional(ServerLevel level, BlockPos pos, BlockState state) {
        for (Property property : state.getProperties()) {
            Direction dir;
            if (!property.getName().equals("facing") || (dir = Direction.byName((String)state.getValue(property).toString())) == null) continue;
            return pos.relative(dir);
        }
        return null;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void reevaluate(EntityMaid maid) {
        if (!((Boolean)MaidConfig.ENABLED.get()).booleanValue() || !((Boolean)MaidConfig.SLEEP_ENABLED.get()).booleanValue()) {
            return;
        }
        if (SUPPRESS.contains(maid.getUUID())) {
            return;
        }
        Level level = maid.level();
        if (!(level instanceof ServerLevel)) {
            return;
        }
        ServerLevel level2 = (ServerLevel)level;
        if (maid.isSleeping()) {
            if (!MaidSleepHandler.shouldStayAsleep(maid)) {
                PEER_SLEEP_GRACE.remove(maid.getUUID());
                SUPPRESS.add(maid.getUUID());
                try {
                    maid.stopSleeping();
                } finally {
                    SUPPRESS.remove(maid.getUUID());
                }
            }
            return;
        }
        if (!MaidSleepHandler.isSleepEligible(maid)) {
            MaidSleepHandler.stopBedWalk(maid);
            return;
        }
        if (MaidSleepHandler.recentlyAttempted(maid)) {
            return;
        }
        BlockPos bed = MaidSleepHandler.findNearbyBed(level2, maid);
        if (bed != null) {
            if (!MaidSleepHandler.putToSleep(maid, bed)) {
                MaidSleepHandler.enqueueRetry(maid);
            }
        } else {
            MaidSleepHandler.stopBedWalk(maid);
            MaidSleepHandler.scheduleFallback(maid, level2);
        }
    }

    private static void enqueueRetry(EntityMaid maid) {
        RETRIES.put(maid.getUUID(), new Retry(new WeakReference<EntityMaid>(maid), maid.level().getGameTime() + (long)((Integer)MaidConfig.SLEEP_RETRY_INTERVAL.get()).intValue() * (long)((Integer)MaidConfig.SLEEP_MAX_RETRIES.get()).intValue(), 0));
    }

    private static void scheduleFallback(EntityMaid maid, ServerLevel level) {
        if (!maid.isHomeModeEnable()) return;
        if (!((Boolean)MaidConfig.NO_BED_FALLBACK.get()).booleanValue() || FALLBACKS.containsKey(maid.getUUID())) {
            return;
        }
        MaidSchedule original = maid.getSchedule();
        if (original == MaidSchedule.ALL) {
            return;
        }
        long now = level.getGameTime();
        FALLBACKS.put(maid.getUUID(), new Fallback(new WeakReference<EntityMaid>(maid), original, now + (long)((Integer)MaidConfig.NO_BED_FALLBACK_DELAY.get()).intValue(), false));
        maid.getPersistentData().putString(FALLBACK_ORIGINAL, original.name());
        MaidTweaksMod.LOGGER.info("[maidtweaks] maid {} has no bed; fallback timer started", (Object)maid.getUUID());
    }

    private static void tickFallbacks(MinecraftServer server) {
        Iterator<Map.Entry<UUID, Fallback>> it = FALLBACKS.entrySet().iterator();
        while (it.hasNext()) {
            Level level;
            Map.Entry<UUID, Fallback> entry = it.next();
            Fallback fallback = entry.getValue();
            EntityMaid maid = (EntityMaid)fallback.maid().get();
            if (maid == null || !maid.isAlive() || !((level = maid.level()) instanceof ServerLevel)) {
                it.remove();
                continue;
            }
            if (!MaidSleepHandler.isHomeIdleMaid(maid)) {
                MaidSleepHandler.stopBedWalk(maid);
                it.remove();
                continue;
            }
            ServerLevel level2 = (ServerLevel)level;
            long now = level2.getGameTime();
            if (fallback.switched() && !((Boolean)MaidConfig.NO_BED_FALLBACK.get()).booleanValue()) {
                maid.setSchedule(fallback.original());
                maid.getPersistentData().remove(FALLBACK_ORIGINAL);
                MaidTweaksMod.LOGGER.info("[maidtweaks] maid {} fallback disabled; restoring {} shift", (Object)maid.getUUID(), (Object)fallback.original().name());
                MaidSleepHandler.reevaluate(maid);
                it.remove();
                continue;
            }
            if (now % (long)((Integer)MaidConfig.NO_BED_RECHECK.get()).intValue() != 0L) continue;
            BlockPos bed = MaidSleepHandler.findNearbyBed(level2, maid);
            if (bed != null) {
                if (fallback.switched()) {
                    maid.setSchedule(fallback.original());
                    maid.getPersistentData().remove(FALLBACK_ORIGINAL);
                    MaidTweaksMod.LOGGER.info("[maidtweaks] maid {} found a bed; restoring {} shift", (Object)maid.getUUID(), (Object)fallback.original().name());
                    MaidSleepHandler.reevaluate(maid);
                } else if (!MaidSleepHandler.putToSleep(maid, bed)) {
                    MaidSleepHandler.enqueueRetry(maid);
                }
                it.remove();
                continue;
            }
            if (fallback.switched() || now < fallback.switchAt()) continue;
            MaidSchedule opposite = fallback.original() == MaidSchedule.DAY ? MaidSchedule.NIGHT : MaidSchedule.DAY;
            maid.setSchedule(opposite);
            entry.setValue(new Fallback(fallback.maid(), fallback.original(), fallback.switchAt(), true));
            MaidTweaksMod.LOGGER.info("[maidtweaks] maid {} has no bed; switched to {} shift until a bed exists", (Object)maid.getUUID(), (Object)opposite.name());
        }
    }

    private static void tickRetries(MinecraftServer server) {
        Iterator<Map.Entry<UUID, Retry>> it = RETRIES.entrySet().iterator();
        while (it.hasNext()) {
            boolean shouldSleep;
            Map.Entry<UUID, Retry> entry = it.next();
            Retry retry = entry.getValue();
            EntityMaid maid = (EntityMaid)retry.maid().get();
            if (maid == null || !maid.isAlive()) {
                it.remove();
                continue;
            }
            if (!MaidSleepHandler.isSleepEligible(maid)) {
                it.remove();
                MaidSleepHandler.stopBedWalk(maid);
                continue;
            }
            long now = maid.level().getGameTime();
            if (now >= retry.deadline() || retry.attempts() >= (Integer)MaidConfig.SLEEP_MAX_RETRIES.get()) {
                if (MaidSleepHandler.isActivelyWalkingToBed(maid)) {
                    entry.setValue(new Retry(retry.maid(), now + (long)((Integer)MaidConfig.SLEEP_RETRY_INTERVAL.get()).intValue() * (long)((Integer)MaidConfig.SLEEP_MAX_RETRIES.get()).intValue(), retry.attempts()));
                } else {
                    it.remove();
                    MaidSleepHandler.giveUpWalkToBed(maid);
                }
                continue;
            }
            if (now % (long)((Integer)MaidConfig.SLEEP_RETRY_INTERVAL.get()).intValue() != 0L) continue;
            shouldSleep = MaidSleepHandler.shouldStayAsleep(maid);
            if (!shouldSleep || maid.isSleeping()) {
                it.remove();
                MaidSleepHandler.stopBedWalk(maid);
                continue;
            }
            if (maid.getPersistentData().getBoolean(GOING_TO_BED)) {
                BlockPos target = BED_TARGETS.get(maid.getUUID());
                if (target != null && MaidSleepHandler.putToSleep(maid, target)) {
                    it.remove();
                    continue;
                }
                if (MaidSleepHandler.isActivelyWalkingToBed(maid)) {
                    long extended = now + (long)((Integer)MaidConfig.SLEEP_RETRY_INTERVAL.get()).intValue() * (long)((Integer)MaidConfig.SLEEP_MAX_RETRIES.get()).intValue();
                    entry.setValue(new Retry(retry.maid(), extended, retry.attempts()));
                } else {
                    entry.setValue(new Retry(retry.maid(), retry.deadline(), retry.attempts() + 1));
                }
                continue;
            }
            BlockPos bed = MaidSleepHandler.findNearbyBed((ServerLevel)maid.level(), maid);
            if (bed != null) {
                if (MaidSleepHandler.putToSleep(maid, bed)) {
                    it.remove();
                    continue;
                }
                if (MaidSleepHandler.isActivelyWalkingToBed(maid)) {
                    long extended = now + (long)((Integer)MaidConfig.SLEEP_RETRY_INTERVAL.get()).intValue() * (long)((Integer)MaidConfig.SLEEP_MAX_RETRIES.get()).intValue();
                    entry.setValue(new Retry(retry.maid(), extended, retry.attempts()));
                } else {
                    entry.setValue(new Retry(retry.maid(), retry.deadline(), retry.attempts() + 1));
                }
                continue;
            }
            entry.setValue(new Retry(retry.maid(), retry.deadline(), retry.attempts() + 1));
        }
    }

    private static boolean isHomeIdleMaid(EntityMaid maid) {
        if (!maid.isHomeModeEnable()) return false;
        if (maid.getTask() == null) return false;
        return "idle".equals(maid.getTask().getUid().getPath());
    }

    private static boolean needsHomeWorkAnchor(EntityMaid maid) {
        if (!maid.isHomeModeEnable() || maid.getTask() == null) return false;
        if ("idle".equals(maid.getTask().getUid().getPath())) return false;
        var sp = maid.getSchedulePos();
        return sp != null && !sp.isConfigured();
    }

    

    

    private static boolean isBedOccupied(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        for (Property<?> property : state.getProperties()) {
            if (!property.getName().equals("occupied")) continue;
            Comparable<?> value = state.getValue(property);
            return Boolean.TRUE.equals(value);
        }
        return false;
    }

    private static void assignOwnBed(EntityMaid maid, BlockPos bed) {
        boolean homeMode = maid.isHomeModeEnable();
        if (!homeMode && !MaidSleepHandler.isInHomeAreaForSleep(maid)) return;
        try {
            var schedulePos = maid.getSchedulePos();
            boolean auto = !schedulePos.isConfigured();
            schedulePos.setSleepPos(bed);
            if (auto) {
                schedulePos.setWorkPos(bed);
                schedulePos.setIdlePos(bed);
                schedulePos.setConfigured(true);
            }
            if (!homeMode && maid.level().dimension() != null) {
                schedulePos.setDimension(maid.level().dimension().location());
            }
        } catch (Throwable ignored) {
        }
    }

    private static void maybeBindHomeBed(ServerLevel level, EntityMaid maid) {
        try {
            // Bed binding is a convenience only for a home-mode escort that
            // has no profession. Never claim a working maid's unconfigured
            // schedule and never overwrite her farm/work/idle anchors with a
            // nearby bed: TaskNormalFarm and other TLM jobs search around the
            // scheduled work position. Doing so silently leaves her in
            // task=farm/work while standing still away from all crops.
            if (!MaidSleepHandler.isHomeIdleMaid(maid)) return;
            var schedulePos = maid.getSchedulePos();
            if (schedulePos == null || schedulePos.isConfigured()) return;
            BlockPos bed = MaidSleepHandler.findNearbyBed(level, maid, false);
            if (bed == null) return;
            // Nearby-bed search is broad (home radius). Binding an unrelated
            // bed across the base made it the work/idle/sleep anchor, so a
            // later assigned farm job searched around that remote bed and
            // stood still. Only claim a genuinely local bed while idle/unconfigured.
            if (bed.distSqr(maid.blockPosition()) > 64.0) return;
            MaidSleepHandler.assignOwnBed(maid, bed);
            MaidSleepHandler.restoreHomeRestriction(maid);
            MaidTweaksMod.LOGGER.info("[maidtweaks] maid {} bound home point to bed at {}", (Object)maid.getUUID(), (Object)bed);
        } catch (Throwable ignored) {
        }
    }

    private static void maybeSendSleepyPrompt(ServerLevel level, EntityMaid maid) {
        if (maid.isHomeModeEnable() || maid.isSleeping()
                || maid.getPersistentData().getBoolean(GOING_TO_BED)) return;
        UUID id = maid.getUUID();
        long now = level.getGameTime();
        Long next = NEXT_SLEEPY_PROMPT.get(id);
        if (next == null) {
            NEXT_SLEEPY_PROMPT.put(id, now + SLEEPY_PROMPT_FIRST_MIN
                    + maid.getRandom().nextInt(SLEEPY_PROMPT_FIRST_MAX - SLEEPY_PROMPT_FIRST_MIN + 1));
            return;
        }
        if (now < next) return;
        NEXT_SLEEPY_PROMPT.put(id, now + SLEEPY_PROMPT_MIN
                + maid.getRandom().nextInt(SLEEPY_PROMPT_MAX - SLEEPY_PROMPT_MIN + 1));
        LivingEntity owner = maid.getOwner();
        if (!(owner instanceof ServerPlayer player) || player.level() != level || player.isSpectator()) return;
        if (maid.distanceToSqr(player) > 64.0 * 64.0) return;
        int line = maid.getRandom().nextInt(SLEEPY_LINE_COUNT);
        Component message = Component.empty()
                .append(maid.getDisplayName())
                .append(Component.literal("："))
                .append(Component.translatable("maidtweaks.sleepy." + line))
                .withStyle(ChatFormatting.YELLOW);
        player.displayClientMessage(message, true);
    }

    private static Set<BlockPos> collectOwnedBeds(ServerLevel level, EntityMaid self) {
        Set<BlockPos> owned = null;
        for (EntityMaid other : level.getEntities(EntityMaid.TYPE, m -> m != self && m.isHomeModeEnable())) {
            var sp = other.getSchedulePos();
            if (sp == null || !sp.isConfigured()) continue;
            BlockPos bed = sp.getSleepPos();
            if (bed == null) continue;
            if (owned == null) owned = new HashSet<>();
            owned.add(bed);
        }
        return owned == null ? Set.of() : owned;
    }

    private static boolean isBedTargetedByOther(EntityMaid maid, BlockPos bed) {
        for (Map.Entry<UUID, BlockPos> entry : BED_TARGETS.entrySet()) {
            if (!entry.getKey().equals(maid.getUUID()) && entry.getValue().equals(bed)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isMaidBedHead(BlockState state) {
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (key == null || !key.toString().equals(MAID_BED_ID)) {
            return false;
        }
        for (Property property : state.getProperties()) {
            if (!property.getName().equals("part")) continue;
            return state.getValue(property).toString().equals("head");
        }
        return false;
    }

    private record Fallback(WeakReference<EntityMaid> maid, MaidSchedule original, long switchAt, boolean switched) {
    }

    private record Retry(WeakReference<EntityMaid> maid, long deadline, int attempts) {
    }
}
