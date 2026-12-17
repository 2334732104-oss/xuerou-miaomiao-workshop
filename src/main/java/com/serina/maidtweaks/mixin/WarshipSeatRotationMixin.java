package com.serina.maidtweaks.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "immersive_aircraft.entity.WarshipEntity")
public abstract class WarshipSeatRotationMixin {
    @Unique private float maidtweaks$gunnerYRot;
    @Unique private float maidtweaks$gunnerYRotO;
    @Unique private float maidtweaks$gunnerXRot;
    @Unique private float maidtweaks$gunnerXRotO;

    @Inject(method = "copyEntityData", at = @At("HEAD"))
    private void maidtweaks$saveGunnerRotation(Entity entity, CallbackInfo ci) {
        this.maidtweaks$gunnerYRot = entity.getYRot();
        this.maidtweaks$gunnerYRotO = entity.yRotO;
        this.maidtweaks$gunnerXRot = entity.getXRot();
        this.maidtweaks$gunnerXRotO = entity.xRotO;
    }

    @Inject(method = "copyEntityData", at = @At("RETURN"))
    private void maidtweaks$restoreGunnerRotation(Entity entity, CallbackInfo ci) {
        entity.setYRot(this.maidtweaks$gunnerYRot);
        entity.yRotO = this.maidtweaks$gunnerYRotO;
        entity.setYHeadRot(this.maidtweaks$gunnerYRot);
        entity.setXRot(this.maidtweaks$gunnerXRot);
        entity.xRotO = this.maidtweaks$gunnerXRotO;
    }
}
