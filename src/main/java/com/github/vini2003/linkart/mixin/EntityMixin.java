package com.github.vini2003.linkart.mixin;

import com.github.vini2003.linkart.api.LinkableMinecart;
import com.github.vini2003.linkart.utility.CartUtils;
import com.github.vini2003.linkart.utility.CollisionUtils;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "remove", at = @At("HEAD"))
    private void linkart$removeLink(Entity.RemovalReason reason, CallbackInfo callbackInformation) {
        if ((Object) this instanceof AbstractMinecart minecart && !minecart.level().isClientSide && reason.shouldDestroy()) {
            CartUtils.unlinkFromParent(minecart);
            AbstractMinecart follower = ((LinkableMinecart) (Object) minecart).linkart$getFollower();
            if (follower != null) CartUtils.unlinkFromParent(follower);
        }
    }

    @Inject(method = "collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;", at = @At("HEAD"), cancellable = true)
    private void linkart$onRecalculateVelocity(Vec3 movement, CallbackInfoReturnable<Vec3> cir) {
        if ((Object) this instanceof AbstractMinecart minecart) {
            for (Entity entity : minecart.level().getEntities(minecart, minecart.getBoundingBox().expandTowards(movement))) {
                if (!CollisionUtils.shouldCollide(minecart, entity)
                        && minecart.level().getBlockState(minecart.blockPosition()).getBlock() instanceof BaseRailBlock) {
                    cir.setReturnValue(movement);
                    return;
                }
            }
        }
    }
}
