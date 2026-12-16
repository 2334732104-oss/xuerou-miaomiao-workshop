package com.serina.maidtweaks.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Immersive Aircraft's default dismount location when the aircraft is over
 * water is the top centre of its main hitbox. That drops the rider inside the
 * model / collision box, causing clipping and collision push-back. Keep the
 * normal side placement on land, and use the side offset at the water surface
 * when the aircraft is floating.
 */
@Pseudo
@Mixin(targets = "immersive_aircraft.entity.VehicleEntity")
public abstract class AircraftWaterDismountMixin {
    @Shadow
    protected abstract Vec3 getDismountOffset(double vehicleWidth, double passengerWidth);

    @Inject(method = "getDismountLocationForPassenger", at = @At("RETURN"), cancellable = true)
    private void maidtweaks$safeWaterDismount(LivingEntity passenger, CallbackInfoReturnable<Vec3> cir) {
        Entity self = (Entity) (Object) this;
        Vec3 result = cir.getReturnValue();
        if (result == null || (!self.isInWater() && !passenger.isInWater())) return;
        boolean topCentre = Math.abs(result.x - self.getX()) < 0.01
                && Math.abs(result.z - self.getZ()) < 0.01
                && Math.abs(result.y - self.getBoundingBox().maxY) < 0.01;
        if (!topCentre) return;
        Vec3 offset = this.getDismountOffset(
                (double) self.getBbWidth() * Mth.SQRT_OF_TWO,
                (double) passenger.getBbWidth() * Mth.SQRT_OF_TWO);
        double ox = self.getX() + offset.x;
        double oz = self.getZ() + offset.z;
        int surface = self.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Mth.floor(ox), Mth.floor(oz));
        double oy = Math.max((double) surface, self.getY() + 0.1);
        cir.setReturnValue(new Vec3(ox, oy, oz));
    }
}
