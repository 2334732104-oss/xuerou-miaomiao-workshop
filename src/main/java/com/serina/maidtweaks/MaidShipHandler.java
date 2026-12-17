package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Companion riding for aleki's Nifty Ships.
 *
 * A Nifty Ships passenger sits in an EmptyCompartmentEntity nested under a
 * VehiclePart, so vanilla/TLM "board the owner's vehicle" logic cannot target
 * the ship directly. This handler mirrors the aircraft behaviour:
 * - when the owner is aboard a ship and a following, rideable maid is close to
 *   a free non-pilot compartment, seat her there;
 * - while nearby but not yet in reach, let her walk toward the free seat;
 * - when the owner has left the ship, dismount her safely instead of carrying
 *   her away or leaving her stuck inside the hull.
 *
 * Passenger maids are intentionally ignored by MaidFollowHandler because
 * EntityMaid#canBrainMoving() is false while riding; sleep/bed logic is likewise
 * skipped while aboard. The ship mod stays optional (reflection bridge).
 */
@EventBusSubscriber(modid = MaidTweaksMod.MODID)
public final class MaidShipHandler {
    private static final int CHECK_INTERVAL_TICKS = 5;
    private static final int OWNER_AWAY_GRACE_TICKS = 20;
    private static final double BOARD_RADIUS = 7.0;
    private static final double WALK_TO_SHIP_RADIUS = 16.0;
    private static final Map<UUID, Integer> OWNER_AWAY_TICKS = new ConcurrentHashMap<>();

    private MaidShipHandler() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!MaidConfig.ENABLED.get()) return;
        if (!AlekiShipsCompat.isAvailable()) return;
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_INTERVAL_TICKS != 0) return;
        for (ServerLevel level : server.getAllLevels()) {
            for (EntityMaid maid : level.getEntities(EntityMaid.TYPE, m -> true)) {
                handleMaid(maid, level);
            }
        }
    }

    private static void handleMaid(EntityMaid maid, ServerLevel level) {
        UUID id = maid.getUUID();
        LivingEntity owner = maid.getOwner();
        if (owner == null || owner.level() != level || owner.isSpectator() || owner.isDeadOrDying()) {
            OWNER_AWAY_TICKS.remove(id);
            return;
        }

        Entity ownerRoot = owner.getRootVehicle();
        boolean ownerOnShip = AlekiShipsCompat.isShip(ownerRoot);
        Entity maidRoot = maid.getRootVehicle();
        boolean maidOnShip = AlekiShipsCompat.isShip(maidRoot);

        if (maidOnShip) {
            if (ownerOnShip && maidRoot == ownerRoot) {
                OWNER_AWAY_TICKS.remove(id);
                return;
            }
            int away = OWNER_AWAY_TICKS.getOrDefault(id, 0) + CHECK_INTERVAL_TICKS;
            OWNER_AWAY_TICKS.put(id, away);
            if (away >= OWNER_AWAY_GRACE_TICKS) {
                dismountFromShip(maid, maidRoot, "owner-not-on-ship");
                OWNER_AWAY_TICKS.remove(id);
            }
            return;
        }

        OWNER_AWAY_TICKS.remove(id);
        if (!ownerOnShip) return;
        if (maid.isPassenger()) return;
        if (!maid.isAlive() || maid.isSleeping() || !maid.canBrainMoving() || maid.isHomeModeEnable()) return;
        if (!maid.isRideable()) return;
        if (MaidSleepHandler.isSleepingOrGoingToBed(maid)) return;
        if (maid.getTarget() != null || maid.getPersistentData().getBoolean("maidguard_active")) return;

        Entity seat = AlekiShipsCompat.findFreePassengerSeat(ownerRoot, maid.position());
        if (seat == null) return;

        if (maid.distanceToSqr(seat) <= BOARD_RADIUS * BOARD_RADIUS) {
            boolean boarded = maid.startRiding(seat, true);
            if (boarded) {
                MaidTweaksMod.LOGGER.info("[maidtweaks] ship board maid={} seat={} ship={} dist={}",
                        id, seat.getId(), ownerRoot.getId(),
                        String.format("%.1f", Math.sqrt(maid.distanceToSqr(seat))));
            }
            return;
        }

        if (maid.distanceToSqr(ownerRoot) <= WALK_TO_SHIP_RADIUS * WALK_TO_SHIP_RADIUS) {
            try {
                BehaviorUtils.setWalkAndLookTargetMemories(maid, seat,
                        MaidConfig.FOLLOW_WALK_SPEED.get().floatValue(), 1);
            } catch (Throwable ignored) {
            }
        }
    }

    private static void dismountFromShip(EntityMaid maid, Entity ship, String reason) {
        Entity compartment = maid.getVehicle();
        Vec3 target = AlekiShipsCompat.dismountLocation(compartment, maid);
        if (target == null) {
            try {
                target = ship.getDismountLocationForPassenger(maid);
            } catch (Throwable ignored) {
            }
        }

        maid.stopRiding();
        if (maid.isPassenger()) {
            Entity remaining = maid.getVehicle();
            if (remaining != null) remaining.ejectPassengers();
        }
        if (target != null) {
            maid.teleportTo(target.x, target.y, target.z);
        }
        maid.setDeltaMovement(Vec3.ZERO);
        maid.fallDistance = 0.0F;
        try {
            maid.getNavigation().stop();
            maid.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            maid.getBrain().eraseMemory(MemoryModuleType.PATH);
        } catch (Throwable ignored) {
        }
        MaidTweaksMod.LOGGER.info("[maidtweaks] ship dismount maid={} ship={} reason={} target={}",
                maid.getUUID(), ship.getId(), reason, target);
    }
}