package com.serina.maidtweaks.mixin;

import com.serina.maidtweaks.ShipHullLerpAccess;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Restores client-side interpolation for aleki's Nifty Ships hulls.
 *
 * The ship mod ships a boat-style tickLerp() consumer, but AbstractVehicle
 * inherits Entity#lerpTo, which teleports immediately. As a result every
 * network position update snapped the hull on clients that do not predict it
 * (passengers, onlookers, and the server-authoritative idle/idle-timeout
 * path), dragging every rider along in 20 Hz steps.
 *
 * Only entities whose class implements ShipHullLerpAccess are touched; every
 * other entity keeps vanilla lerpTo behaviour.
 */
@Mixin(Entity.class)
public abstract class EntityShipHullNetworkMixin {
    @Inject(method = "lerpTo", at = @At("HEAD"), cancellable = true)
    private void maidtweaks$deferHullLerp(double x, double y, double z, float yRot, float xRot, int steps,
            CallbackInfo ci) {
        if ((Object) this instanceof ShipHullLerpAccess access) {
            access.maidtweaks$setHullLerpTarget(x, y, z, yRot, xRot, steps);
            ci.cancel();
        }
    }

    @Inject(method = "lerpTargetX", at = @At("HEAD"), cancellable = true)
    private void maidtweaks$hullLerpTargetX(CallbackInfoReturnable<Double> cir) {
        if ((Object) this instanceof ShipHullLerpAccess access) {
            cir.setReturnValue(access.maidtweaks$getHullLerpSteps() > 0
                    ? access.maidtweaks$getHullLerpX() : ((Entity) (Object) this).getX());
        }
    }

    @Inject(method = "lerpTargetY", at = @At("HEAD"), cancellable = true)
    private void maidtweaks$hullLerpTargetY(CallbackInfoReturnable<Double> cir) {
        if ((Object) this instanceof ShipHullLerpAccess access) {
            cir.setReturnValue(access.maidtweaks$getHullLerpSteps() > 0
                    ? access.maidtweaks$getHullLerpY() : ((Entity) (Object) this).getY());
        }
    }

    @Inject(method = "lerpTargetZ", at = @At("HEAD"), cancellable = true)
    private void maidtweaks$hullLerpTargetZ(CallbackInfoReturnable<Double> cir) {
        if ((Object) this instanceof ShipHullLerpAccess access) {
            cir.setReturnValue(access.maidtweaks$getHullLerpSteps() > 0
                    ? access.maidtweaks$getHullLerpZ() : ((Entity) (Object) this).getZ());
        }
    }

    @Inject(method = "lerpTargetYRot", at = @At("HEAD"), cancellable = true)
    private void maidtweaks$hullLerpTargetYRot(CallbackInfoReturnable<Float> cir) {
        if ((Object) this instanceof ShipHullLerpAccess access) {
            cir.setReturnValue(access.maidtweaks$getHullLerpSteps() > 0
                    ? access.maidtweaks$getHullLerpYRot() : ((Entity) (Object) this).getYRot());
        }
    }

    @Inject(method = "lerpTargetXRot", at = @At("HEAD"), cancellable = true)
    private void maidtweaks$hullLerpTargetXRot(CallbackInfoReturnable<Float> cir) {
        if ((Object) this instanceof ShipHullLerpAccess access) {
            cir.setReturnValue(access.maidtweaks$getHullLerpSteps() > 0
                    ? access.maidtweaks$getHullLerpXRot() : ((Entity) (Object) this).getXRot());
        }
    }

    /**
     * A hull that is being presented from server snapshots must not also be
     * moved by the client's own physics/wind pass; two masters produce the
     * classic snap-back stutter. Locally predicted hulls (the local pilot's
     * client) are never affected. Other entities are untouched.
     */
    @Inject(method = "move", at = @At("HEAD"), cancellable = true)
    private void maidtweaks$freezeRemotelyPresentedHull(MoverType type, Vec3 movement, CallbackInfo ci) {
        if (!((Object) this instanceof ShipHullLerpAccess)) return;
        Entity self = (Entity) (Object) this;
        if (self.level().isClientSide() && !self.isControlledByLocalInstance()) {
            ci.cancel();
        }
    }
}
