package com.serina.maidtweaks.mixin;

import com.serina.maidtweaks.ShipHullLerpAccess;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hull side of the unified rider stability layer (client presentation only).
 *
 * Uses the ship mod's own lerp fields, so tickLerp stays the single consumer.
 * The interpolation is the exponential low-pass already intended by the ship
 * mod (each tick closes 1/steps of the remaining gap toward the newest server
 * target). We deliberately do not stack a second order filter on top of the
 * authoritative position: that would only add lag / sticky feeling.
 *
 * Rotation detail: AbstractAlekiBoatEntity.tick writes
 *     setYRot(getYRot() + getDeltaRotation())
 * after tickLerp(). On a remotely presented client that would add the synced
 * angular delta a second time. For those clients tickLerp pre-compensates the
 * yaw by -deltaRotation, so the final yaw written later in the same tick is
 * exactly the interpolated value. While remotely presented, wind/float
 * physics and the control delta are not applied on the client, so the delta
 * read here is the same value that the late write uses.
 */
@Pseudo
@Mixin(targets = "com.alekiponi.alekiships.common.entity.vehicle.AbstractVehicle")
public abstract class AlekiShipHullStabilityMixin implements ShipHullLerpAccess {
    @Shadow protected int lerpSteps;
    @Shadow protected double lerpX;
    @Shadow protected double lerpY;
    @Shadow protected double lerpZ;
    @Shadow protected double lerpYRot;
    @Shadow protected double lerpXRot;

    @Shadow public abstract float getDeltaRotation();

    @Override
    public void maidtweaks$setHullLerpTarget(double x, double y, double z, float yRot, float xRot, int steps) {
        this.lerpX = x;
        this.lerpY = y;
        this.lerpZ = z;
        this.lerpYRot = yRot;
        this.lerpXRot = xRot;
        this.lerpSteps = Math.max(1, steps);
    }

    @Override
    public void maidtweaks$clearHullLerp() {
        this.lerpSteps = 0;
        this.lerpX = 0.0D;
        this.lerpY = 0.0D;
        this.lerpZ = 0.0D;
        this.lerpYRot = 0.0D;
        this.lerpXRot = 0.0D;
    }

    @Override
    public int maidtweaks$getHullLerpSteps() {
        return this.lerpSteps;
    }

    @Override
    public double maidtweaks$getHullLerpX() {
        return this.lerpX;
    }

    @Override
    public double maidtweaks$getHullLerpY() {
        return this.lerpY;
    }

    @Override
    public double maidtweaks$getHullLerpZ() {
        return this.lerpZ;
    }

    @Override
    public float maidtweaks$getHullLerpYRot() {
        return (float) this.lerpYRot;
    }

    @Override
    public float maidtweaks$getHullLerpXRot() {
        return (float) this.lerpXRot;
    }

    @Override
    public float maidtweaks$getDeltaRotation() {
        return this.getDeltaRotation();
    }

    /**
     * Replaces the inherited tickLerp body on the client. Server behaviour is
     * left to the original implementation.
     */
    @Inject(method = "tickLerp", at = @At("HEAD"), cancellable = true)
    private void maidtweaks$stableTickLerp(CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (!self.level().isClientSide()) return;
        ci.cancel();

        if (self.isControlledByLocalInstance()) {
            // Local prediction took over again: drop every residual target so
            // a later idle-timeout hand-over can never replay stale values.
            this.maidtweaks$clearHullLerp();
            self.syncPacketPositionCodec(self.getX(), self.getY(), self.getZ());
            return;
        }

        if (this.lerpSteps > 0) {
            int steps = this.lerpSteps;
            double nx = self.getX() + (this.lerpX - self.getX()) / (double) steps;
            double ny = self.getY() + (this.lerpY - self.getY()) / (double) steps;
            double nz = self.getZ() + (this.lerpZ - self.getZ()) / (double) steps;
            float dyaw = Mth.wrapDegrees((float) this.lerpYRot - self.getYRot());
            float interpolatedYaw = self.getYRot() + dyaw / (float) steps;
            float pitch = self.getXRot() + ((float) this.lerpXRot - self.getXRot()) / (float) steps;
            --this.lerpSteps;

            // Pre-compensate the unconditional "+ deltaRotation" write that
            // follows in AbstractAlekiBoatEntity.tick for remotely presented hulls.
            self.setYRot(interpolatedYaw - this.getDeltaRotation());
            self.setXRot(pitch);
            self.setPos(nx, ny, nz);
        }
    }
}
