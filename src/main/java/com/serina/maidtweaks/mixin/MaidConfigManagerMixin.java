package com.serina.maidtweaks.mixin;

import com.serina.maidtweaks.MaidConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = {"com.github.tartaricacid.touhoulittlemaid.entity.passive.MaidConfigManager"})
public abstract class MaidConfigManagerMixin {
    @Inject(method = {"isActiveClimbing"}, at = {@At("HEAD")}, cancellable = true)
    private void maidtweaks$disableActiveClimbing(CallbackInfoReturnable<Boolean> cir) {
        if (((Boolean) MaidConfig.ENABLED.get()).booleanValue()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = {"setActiveClimbing"}, at = {@At("HEAD")}, cancellable = true)
    private void maidtweaks$preventActiveClimbingEnable(boolean activeClimbing, CallbackInfo ci) {
        if (((Boolean) MaidConfig.ENABLED.get()).booleanValue()) {
            ci.cancel();
        }
    }
}
