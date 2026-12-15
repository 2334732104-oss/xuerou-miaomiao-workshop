package com.serina.maidtweaks.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.MaidSwimManager;
import com.serina.maidtweaks.MaidConfig;
import net.minecraft.world.entity.Pose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = MaidSwimManager.class)
public abstract class MaidSwimManagerMixin {
    @Shadow
    private EntityMaid maid;

    @Inject(method = {"updatePose"}, at = {@At(value = "HEAD")}, cancellable = true)
    private void maidtweaks$stablePose(CallbackInfo ci) {
        if (!((Boolean) MaidConfig.STABILIZE_SWIM_STATE.get()).booleanValue()) return;
        if (this.maid.isSleeping() || this.maid.isPassenger() || this.maid.isMaidInSittingPose()) return;

        // Let TLM's navigation manager decide wantToSwim (it clears it when landing),
        // and only show the swim pose while the maid is really in water and off the ground.
        boolean wet = this.maid.isInWater() || this.maid.isUnderWater();
        boolean shouldSwim = this.maid.getSwimManager().wantToSwim() && wet && !this.maid.onGround();

        if (this.maid.isSwimming() != shouldSwim) {
            this.maid.setSwimming(shouldSwim);
        }
        if (shouldSwim) {
            if (this.maid.getPose() != Pose.SWIMMING) {
                this.maid.setPose(Pose.SWIMMING);
            }
        } else if (this.maid.getPose() != Pose.STANDING) {
            this.maid.setPose(Pose.STANDING);
        }
        ci.cancel();
    }
}
