package com.serina.maidtweaks.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.serina.maidtweaks.AlekiShipsCompat;
import com.serina.maidtweaks.ShipMaidAnimation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Stops the TLM maid from "moonwalking" while she rides a moving ship.
 *
 * TLM's Bedrock and Gecko maid renderers both read vanilla
 * LivingEntity.walkAnimation, which is normally updated from world-space
 * movement. We replace that single input for ship-riding maids on the client
 * with their displacement relative to the deck (see ShipMaidAnimation). The
 * vanilla WalkAnimationState smoothing/decay is kept unchanged so a maid
 * really walking on deck still animates and a standing maid settles smoothly
 * to a stop instead of snapping her legs.
 */
@Mixin(LivingEntity.class)
public abstract class EntityMaidShipAnimationMixin {
    @Inject(method = "updateWalkAnimation", at = @At("HEAD"), cancellable = true)
    private void maidtweaks$deckRelativeWalkAnimation(float movementDistance, CallbackInfo ci) {
        if (!((Object) this instanceof EntityMaid maid)) return;
        Entity self = (Entity) (Object) this;
        if (!self.level().isClientSide()) return;

        Entity root = self.getRootVehicle();
        if (root != self && AlekiShipsCompat.isShip(root)) {
            float relative = ShipMaidAnimation.relativeSpeed(maid);
            float target = Math.min(relative * 4.0F, 1.0F);
            ((LivingEntity) (Object) this).walkAnimation.update(target, 0.4F);
            ci.cancel();
        } else if (ShipMaidAnimation.hasSample(maid)) {
            ShipMaidAnimation.clear(maid);
        }
    }
}
