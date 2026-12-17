package com.serina.maidtweaks;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Optional reflection bridge to aleki's Nifty Ships (alekiships, MIT).
 * The ship mod is not a build dependency of Maid Tweaks, so all access is
 * isolated here and fails closed when the mod is absent or changes shape.
 *
 * Nifty Ships represents a ship as AbstractVehicle -> VehiclePart(s) ->
 * EmptyCompartmentEntity, and the actual living passenger rides the empty
 * compartment (not the ship entity). The pilot compartment rejects
 * non-players, while ordinary passenger compartments accept a single
 * LivingEntity through EmptyCompartmentEntity#canAddPassenger.
 */
public final class AlekiShipsCompat {
    private static final String SHIP_CLASS = "com.alekiponi.alekiships.common.entity.vehicle.AbstractVehicle";
    private static final String EMPTY_COMPARTMENT_CLASS =
            "com.alekiponi.alekiships.common.entity.compartment.EmptyCompartmentEntity";

    private static volatile boolean resolved;
    private static Class<?> shipClass;
    private static Class<?> emptyCompartmentClass;
    private static Method collectCompartmentsMethod;
    private static Method getPilotCompartmentMethod;
    private static Method canAddNonPlayersMethod;
    private static Method getDismountLocationMethod;

    private AlekiShipsCompat() {
    }

    public static boolean isAvailable() {
        return resolve();
    }

    public static boolean isShip(Entity entity) {
        if (entity == null || !resolve()) return false;
        return shipClass.isInstance(entity);
    }

    /**
     * Finds the nearest free non-pilot empty compartment of a ship. The pilot
     * seat is never returned because Nifty Ships rejects non-player pilots and
     * we must not take over a player's helm.
     */
    public static Entity findFreePassengerSeat(Entity ship, Vec3 near) {
        if (!isShip(ship) || near == null) return null;

        Entity pilot = null;
        try {
            if (getPilotCompartmentMethod != null) {
                Object value = getPilotCompartmentMethod.invoke(ship);
                if (value instanceof Entity e) pilot = e;
            }
        } catch (Throwable ignored) {
        }

        List<Entity> candidates = new ArrayList<>();
        try {
            Object result = collectCompartmentsMethod.invoke(ship);
            if (result instanceof List<?> list) {
                for (Object value : list) {
                    if (!(value instanceof Entity compartment)) continue;
                    if (!emptyCompartmentClass.isInstance(compartment)) continue;
                    if (compartment == pilot || compartment.isRemoved()) continue;
                    if (!compartment.getPassengers().isEmpty()) continue;
                    if (canAddNonPlayersMethod != null) {
                        Object allowed = canAddNonPlayersMethod.invoke(compartment);
                        if (allowed instanceof Boolean b && !b) continue;
                    }
                    candidates.add(compartment);
                }
            }
        } catch (Throwable ignored) {
            return null;
        }

        Entity best = null;
        double bestDist = Double.MAX_VALUE;
        for (Entity candidate : candidates) {
            double dist = candidate.position().distanceToSqr(near);
            if (dist < bestDist) {
                bestDist = dist;
                best = candidate;
            }
        }
        return best;
    }

    /** Safe dismount point calculated by the compartment/ship itself, if available. */
    public static Vec3 dismountLocation(Entity compartment, LivingEntity passenger) {
        if (compartment == null || passenger == null || getDismountLocationMethod == null) return null;
        try {
            Object value = getDismountLocationMethod.invoke(compartment, passenger);
            return value instanceof Vec3 v ? v : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static synchronized boolean resolve() {
        if (resolved) return shipClass != null;
        resolved = true;
        try {
            ClassLoader loader = AlekiShipsCompat.class.getClassLoader();
            shipClass = Class.forName(SHIP_CLASS, false, loader);
            emptyCompartmentClass = Class.forName(EMPTY_COMPARTMENT_CLASS, false, loader);
            collectCompartmentsMethod = shipClass.getMethod("collectCompartments");
            getPilotCompartmentMethod = shipClass.getMethod("getPilotCompartment");
            canAddNonPlayersMethod = emptyCompartmentClass.getMethod("canAddNonPlayers");
            getDismountLocationMethod = emptyCompartmentClass.getMethod(
                    "getDismountLocationForPassenger", LivingEntity.class);
        } catch (Throwable ignored) {
            shipClass = null;
            emptyCompartmentClass = null;
            collectCompartmentsMethod = null;
            getPilotCompartmentMethod = null;
            canAddNonPlayersMethod = null;
            getDismountLocationMethod = null;
        }
        return shipClass != null;
    }
}