package com.serina.maidtweaks.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * PZL.37 Los only allows the passenger in seat 0 (the cockpit) to control the
 * aircraft, while the bombardier seat has the open forward view. Keep seat 0
 * priority when a player is there, but for PZL.37 variants let any player
 * passenger control when seat 0 is empty or occupied by a non-player.
 * Other Civilian Aviation aircraft are intentionally left untouched.
 */
@Pseudo
@Mixin(targets = "immersive_aircraft.entity.VehicleEntity")
public abstract class CivilianAnyPlayerControlMixin {
    @Inject(method = "getControllingPassenger", at = @At("RETURN"), cancellable = true)
    private void maidtweaks$anyPlayerSeatControlling(CallbackInfoReturnable<LivingEntity> cir) {
        Entity self = (Entity) (Object) this;
        if (!self.getClass().getName().startsWith("net.velleagle.civilian_aviation.entity.Pzl37Los")) return;
        if (cir.getReturnValue() instanceof Player) return;
        for (Entity passenger : self.getPassengers()) {
            if (passenger instanceof Player player) {
                cir.setReturnValue(player);
                return;
            }
        }
    }
}
