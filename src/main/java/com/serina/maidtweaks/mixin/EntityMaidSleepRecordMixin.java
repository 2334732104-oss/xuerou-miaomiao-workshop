package com.serina.maidtweaks.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.serina.maidtweaks.MaidBedRespawnHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Captures the bed position whenever a TLM maid really enters a bed, whether
 * through TLM's own MaidBedTask or this mod's flexible sleep handler.
 */
@Mixin(EntityMaid.class)
public abstract class EntityMaidSleepRecordMixin {
    @Inject(method = "startSleeping", at = @At("RETURN"))
    private void maidtweaks$rememberSleepingBed(BlockPos pos, CallbackInfo ci) {
        EntityMaid self = (EntityMaid) (Object) this;
        if (self.level() instanceof ServerLevel serverLevel && self.isSleeping()) {
            MaidBedRespawnHandler.rememberSleepingBed(self, serverLevel, pos);
        }
    }
}
