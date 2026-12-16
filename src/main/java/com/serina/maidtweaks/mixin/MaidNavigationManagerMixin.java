package com.serina.maidtweaks.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.MaidNavigationManager;
import com.serina.maidtweaks.MaidSwimFollowHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * While dog-landing mode is active, keep TLM on the basic ground navigation
 * (MaidPathNavigation, canFloat=false) and suppress its amphibious water mode.
 * This matches vanilla Wolf: water malus 0 + ground navigation + jumpInFluid
 * (+0.3 Y when jumping in liquid) gets the dog cleanly onto the bank.
 */
@Mixin(value = MaidNavigationManager.class)
public abstract class MaidNavigationManagerMixin {
    @Shadow
    private EntityMaid maid;

    @Inject(method = {"tick"}, at = {@At("HEAD")}, cancellable = true)
    private void maidtweaks$dogLandingGroundNav(CallbackInfo ci) {
        if (this.maid != null && MaidSwimFollowHandler.isDogLanding(this.maid)) {
            this.maid.getSwimManager().setWantToSwim(false);
            this.maid.getSwimManager().setReadyToLand(false);
            ci.cancel();
        }
    }
}