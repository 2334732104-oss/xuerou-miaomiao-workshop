package com.serina.maidtweaks.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Undo only Immersive Aircraft's +/-105 (or +/-85 for a local pilot) yaw clamp
 * in copyEntityData. positionRider's vehicle yaw following is left intact so
 * the first-person cockpit camera remains stable.
 */
@Pseudo
@Mixin(targets = "immersive_aircraft.entity.VehicleEntity")
public abstract class VehicleSeatRotationMixin {
    @Unique private float maidtweaks$copyYRot;
    @Unique private float maidtweaks$copyYRotO;

    @Inject(method = "copyEntityData", at = @At("HEAD"))
    private void maidtweaks$saveCopyRotation(Entity entity, CallbackInfo ci) {
        this.maidtweaks$copyYRot = entity.getYRot();
        this.maidtweaks$copyYRotO = entity.yRotO;
    }

    @Inject(method = "copyEntityData", at = @At("RETURN"))
    private void maidtweaks$restoreCopyRotation(Entity entity, CallbackInfo ci) {
        entity.setYRot(this.maidtweaks$copyYRot);
        entity.yRotO = this.maidtweaks$copyYRotO;
        entity.setYHeadRot(this.maidtweaks$copyYRot);
    }
}
