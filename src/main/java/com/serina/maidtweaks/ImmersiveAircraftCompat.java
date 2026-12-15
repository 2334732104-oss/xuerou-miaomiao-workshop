package com.serina.maidtweaks;

import net.minecraft.world.entity.Entity;

/**
 * Runtime bridge to Immersive Aircraft's official VehicleEntity class.
 * Reflexion is used only so the mod still compiles and loads when Immersive
 * Aircraft is not installed or when the Modrinth artifact is mapped with
 * intermediary names.
 */
public final class ImmersiveAircraftCompat {
    private static final String VEHICLE_CLASS = "immersive_aircraft.entity.VehicleEntity";
    private static boolean resolved;
    private static Class<?> vehicleClass;

    private ImmersiveAircraftCompat() {
    }

    public static boolean isImmersiveAircraft(Entity entity) {
        if (entity == null) return false;
        Class<?> cls = resolve();
        return cls != null && cls.isInstance(entity);
    }

    private static synchronized Class<?> resolve() {
        if (resolved) return vehicleClass;
        resolved = true;
        try {
            vehicleClass = Class.forName(VEHICLE_CLASS, false, ImmersiveAircraftCompat.class.getClassLoader());
        } catch (Throwable ignored) {
            vehicleClass = null;
        }
        return vehicleClass;
    }
}
