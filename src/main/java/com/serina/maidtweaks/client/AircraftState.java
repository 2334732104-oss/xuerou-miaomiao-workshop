package com.serina.maidtweaks.client;

import com.serina.maidtweaks.ImmersiveAircraftCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

public final class AircraftState {
    private AircraftState() {
    }

    public static boolean isInImmersiveAircraft() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null) return false;
        Entity root = mc.player.getRootVehicle();
        return ImmersiveAircraftCompat.isImmersiveAircraft(root);
    }

    public static boolean isCockpitFirstPerson() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || mc.options == null) return false;
        return mc.options.getCameraType().isFirstPerson() && isInImmersiveAircraft();
    }
}
