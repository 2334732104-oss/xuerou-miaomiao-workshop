package com.serina.maidtweaks.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.serina.maidtweaks.MaidHomeArea;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Extend the maid's home restriction check to the mixed home area:
 * 32 blocks around the bed/home point, or Civillis home range.
 */
@Mixin(EntityMaid.class)
public abstract class EntityMaidRestrictionMixin {
    @Inject(method = "isWithinRestriction(Lnet/minecraft/core/BlockPos;)Z", at = @At("RETURN"), cancellable = true)
    private void maidtweaks$mixedHomeArea(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) return;
        EntityMaid self = (EntityMaid) (Object) this;
        if (MaidHomeArea.isWithinHomeArea(self, pos)) {
            cir.setReturnValue(true);
        }
    }
}
