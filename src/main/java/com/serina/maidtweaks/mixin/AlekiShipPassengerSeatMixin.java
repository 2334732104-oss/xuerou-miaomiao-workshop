package com.serina.maidtweaks.mixin;

import com.serina.maidtweaks.ShipRiderStability;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Unified passenger seat layer for aleki's Nifty Ships 2.0.0-dev.
 *
 * Replaces EmptyCompartmentEntity#positionRider for ALL passengers with the
 * deterministic geometry in ShipRiderStability (previously only EntityMaid
 * was patched after the fact). This removes the world-Y doubling for every
 * non-player rider and the tick-to-tick eye-clearance feedback for players.
 * Rotation clamping semantics of the original method are preserved.
 */
@Pseudo
@Mixin(targets = "com.alekiponi.alekiships.common.entity.compartment.EmptyCompartmentEntity")
public abstract class AlekiShipPassengerSeatMixin {
    @Inject(method = "positionRider", at = @At("HEAD"), cancellable = true)
    private void maidtweaks$deterministicSeat(Entity passenger, Entity.MoveFunction moveFunction, CallbackInfo ci) {
        Entity compartment = (Entity) (Object) this;
        ci.cancel();
        ShipRiderStability.positionRider(compartment, passenger, moveFunction);
    }
}
