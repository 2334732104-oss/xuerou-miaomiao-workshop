package com.serina.maidtweaks.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.serina.maidtweaks.ImmersiveAircraftCompat;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Match the player VEHICLE attachment height (0.6) for maids riding official
 * Immersive Aircraft VehicleEntity instances. Chairs and other vehicles are
 * not affected.
 */
@Mixin(Entity.class)
public abstract class EntitySeatAttachmentMixin {
    @Inject(method = "getVehicleAttachmentPoint", at = @At("HEAD"), cancellable = true)
    private void maidtweaks$alignMaidAircraftSeat(Entity vehicle, CallbackInfoReturnable<Vec3> cir) {
        Entity self = (Entity) (Object) this;
        if (!(self instanceof EntityMaid) || !ImmersiveAircraftCompat.isImmersiveAircraft(vehicle)) return;
        cir.setReturnValue(new Vec3(0.0, 0.6, 0.0));
    }
}
