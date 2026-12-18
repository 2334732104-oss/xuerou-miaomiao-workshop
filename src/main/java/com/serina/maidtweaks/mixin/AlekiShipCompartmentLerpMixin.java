package com.serina.maidtweaks.mixin;

import com.serina.maidtweaks.AlekiShipsCompat;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A compartment that rides a ship VehiclePart is positioned from that part
 * every tick by VehiclePart#positionRider. Its own network lerp state is
 * therefore dead weight that can still move it between tickLerp and the
 * authoritative placement. Stop that lerp and wipe its residual target.
 */
@Pseudo
@Mixin(targets = "com.alekiponi.alekiships.common.entity.compartment.AbstractCompartmentEntity")
public abstract class AlekiShipCompartmentLerpMixin {
    @Shadow protected int lerpSteps;
    @Shadow protected double lerpX;
    @Shadow protected double lerpY;
    @Shadow protected double lerpZ;
    @Shadow protected double lerpYRot;
    @Shadow protected double lerpXRot;

    @Unique
    private boolean maidtweaks$ridesShipPart() {
        Entity self = (Entity) (Object) this;
        return self.isPassenger() && AlekiShipsCompat.isVehiclePart(self.getVehicle());
    }

    @Inject(method = "tickLerp", at = @At("HEAD"), cancellable = true)
    private void maidtweaks$skipChainedLerp(CallbackInfo ci) {
        if (!maidtweaks$ridesShipPart()) return;
        ci.cancel();
        this.lerpSteps = 0;
        this.lerpX = 0.0D;
        this.lerpY = 0.0D;
        this.lerpZ = 0.0D;
        this.lerpYRot = 0.0D;
        this.lerpXRot = 0.0D;
    }
}
