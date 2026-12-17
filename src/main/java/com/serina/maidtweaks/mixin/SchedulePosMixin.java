package com.serina.maidtweaks.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.SchedulePos;
import com.serina.maidtweaks.MaidSleepHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SchedulePos.class)
public abstract class SchedulePosMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void maidtweaks$skipHomeRestrictionWhileWalkingToBed(EntityMaid maid, CallbackInfo ci) {
        if (maid.getPersistentData().getBoolean("maidtweaks_going_to_bed")
                || maid.getPersistentData().getBoolean("maidtweaks_swim_to_land")
                || MaidSleepHandler.isHomeRestSleepBypass(maid)) {
            ci.cancel();
        }
    }
}