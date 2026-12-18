package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Companion riding for aleki's Nifty Ships.
 *
 * Safety-first boarding for maids:
 * - while the owner is aboard a ship, maids are never deliberately path-found
 *   toward a moving seat at the deck edge (this caused falls into water);
 * - a following, rideable maid boards directly when she is close, already on
 *   the ship's footprint, or has fallen into water near the ship;
 * - while a passenger she has navigation/walk targets cleared so TLM cannot
 *   slide/moonwalk on the deck;
 * - after the owner leaves the ship she is dismounted to a safe location.
 *
 * The ship mod stays optional (reflection bridge in AlekiShipsCompat).
 */
@EventBusSubscriber(modid = MaidTweaksMod.MODID)
public final class MaidShipHandler {
    private static final int CHECK_INTERVAL_TICKS = 5;
    private static final int OWNER_AWAY_GRACE_TICKS = 20;
    private static final double BOARD_RADIUS = 12.0;
    private static final double RESCUE_RADIUS = 24.0;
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
            // Clear TLM drive-by-wire while aboard: no path/walk target on deck.
            lockPassenger(maid);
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

        double seatDist2 = maid.distanceToSqr(seat);
        boolean onShipFootprint = isInsideShipFootprint(maid, ownerRoot);
        boolean inWaterNearShip = maid.isInWater()
                && maid.distanceToSqr(ownerRoot) <= RESCUE_RADIUS * RESCUE_RADIUS;

        // Never send her on a long walk toward a moving deck-edge seat.
        // Board directly when close, already on the ship's footprint, or when
        // rescuing her from water beside the ship.
        if (seatDist2 <= BOARD_RADIUS * BOARD_RADIUS || onShipFootprint || inWaterNearShip) {
            String reason = onShipFootprint ? "on-ship-footprint"
                    : inWaterNearShip ? "water-rescue" : "near-seat";
            boolean boarded = maid.startRiding(seat, true);
            if (boarded) {
                lockPassenger(maid);
                if (inWaterNearShip) {
                    maid.fallDistance = 0.0F;
                }
                MaidTweaksMod.LOGGER.info("[maidtweaks] ship board maid={} seat={} ship={} dist={} reason={}",
                        id, seat.getId(), ownerRoot.getId(),
                        String.format("%.1f", Math.sqrt(seatDist2)), reason);
            }
        }
    }

    /** True when the entity is within the ship's horizontal bounds and near its vertical span (deck/walk area). */
    private static boolean isInsideShipFootprint(Entity entity, Entity ship) {
        AABB box = ship.getBoundingBox();
        double margin = 0.75;
        return entity.getX() >= box.minX - margin && entity.getX() <= box.maxX + margin
                && entity.getZ() >= box.minZ - margin && entity.getZ() <= box.maxZ + margin
                && entity.getY() >= box.minY - 0.5 && entity.getY() <= box.maxY + 1.5;
    }

    /** Stops TLM navigation/walk tasks while a passenger on a moving ship (server side). */
    private static void lockPassenger(EntityMaid maid) {
        try {
            if (!maid.getNavigation().isDone()) {
                maid.getNavigation().stop();
            }
            maid.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            maid.getBrain().eraseMemory(MemoryModuleType.PATH);
        } catch (Throwable ignored) {
        }
        maid.setSprinting(false);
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
