package com.serina.maidtweaks.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Nifty Ships 2.0.0-dev EmptyCompartmentEntity#positionRider mixes a world-space
 * riding Y with a local one for non-player passengers, which sends TLM maids
 * far above the ship. Players are already special-cased by the ship mod.
 * Reposition only EntityMaid passengers after the original call, preserving the
 * ship's own local spacing and rotation handling.
 */
@Pseudo
@Mixin(targets = "com.alekiponi.alekiships.common.entity.compartment.EmptyCompartmentEntity")
public abstract class AlekiShipSeatPositionMixin {
    @Inject(method = "positionRider", at = @At("RETURN"))
    private void maidtweaks$fixShipMaidSeatHeight(Entity passenger, Entity.MoveFunction moveFunction, CallbackInfo ci) {
        if (!(passenger instanceof EntityMaid maid)) return;
        Entity compartment = (Entity) (Object) this;
        Vec3 ridingPos = compartment.getPassengerRidingPosition(maid);
        Vec3 maidAttachment = maid.getVehicleAttachmentPoint(compartment);
        float localX = 0.0F;
        float localZ = 0.0F;
        float localY = (float) ((compartment.isRemoved() ? 0.01 : ridingPos.y - compartment.getY())
                + maidAttachment.y);
        if (maid.getBbHeight() <= 0.7F) localY -= 0.2F;
        if (maid.getBbWidth() > 0.9F) localX += 0.2F;
        Vec3 local = new Vec3(localX, localY - 0.57F, localZ)
                .yRot(-compartment.getYRot() * ((float) Math.PI / 180F) - ((float) Math.PI / 2F));
        maid.setPos(compartment.getX() + local.x,
                compartment.getY() - 0.57 + localY,
                compartment.getZ() + local.z);
    }
}