package com.serina.maidtweaks.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.ai.brain.task.MaidClearSleepTask;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.serina.maidtweaks.MaidSleepHandler;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * TLM wakes a sleeping maid whenever her brain activity is not REST.
 * Flexible dusk sleep / peer-triggered sleep happens while the brain is IDLE,
 * so keep her asleep as long as MaidSleepHandler says the sleep window is valid.
 */
@Mixin(MaidClearSleepTask.class)
public abstract class MaidClearSleepTaskMixin {
    @Inject(method = "start", at = @At("HEAD"), cancellable = true)
    private void maidtweaks$keepFlexibleSleep(ServerLevel level, EntityMaid maid, long gameTime, CallbackInfo ci) {
        if (MaidSleepHandler.shouldStayAsleep(maid)) {
            ci.cancel();
        }
    }
}