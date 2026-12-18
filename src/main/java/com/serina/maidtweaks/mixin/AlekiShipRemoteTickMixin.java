package com.serina.maidtweaks.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps a client that does not own the ship from running a second, divergent
 * physics simulation while it is presenting the hull from server snapshots.
 *
 * Not affected:
 *  - the local pilot's predicting client (isControlledByLocalInstance true);
 *  - dedicated / integrated server logic;
 *  - an idle Sloop whose local pilot is still seated: Sloop's idle hand-over
 *    relies on its tickControlBoat still polling the pilot input, so that
 *    method keeps running there (its control body is already skipped by the
 *    ship mod itself); only wind/float extrapolation and hull movement stop.
 */
@Pseudo
@Mixin(targets = "com.alekiponi.alekiships.common.entity.vehicle.AbstractAlekiBoatEntity")
public abstract class AlekiShipRemoteTickMixin {
    @Unique
    private boolean maidtweaks$remotePresentation() {
        Entity self = (Entity) (Object) this;
        return self.level().isClientSide() && !self.isControlledByLocalInstance();
    }

    @Unique
    private boolean maidtweaks$localPilotSeated() {
        Entity self = (Entity) (Object) this;
        return self.getControllingPassenger() instanceof Player player && player.isLocalPlayer();
    }

    @Inject(method = "tickFloatBoat", at = @At("HEAD"), cancellable = true)
    private void maidtweaks$skipRemoteFloat(CallbackInfo ci) {
        if (maidtweaks$remotePresentation()) ci.cancel();
    }

    @Inject(method = "tickWindInput", at = @At("HEAD"), cancellable = true)
    private void maidtweaks$skipRemoteWind(CallbackInfo ci) {
        if (maidtweaks$remotePresentation()) ci.cancel();
    }

    @Inject(method = "tickControlBoat", at = @At("HEAD"), cancellable = true)
    private void maidtweaks$skipRemoteControls(CallbackInfo ci) {
        if (maidtweaks$remotePresentation() && !maidtweaks$localPilotSeated()) ci.cancel();
    }
}
