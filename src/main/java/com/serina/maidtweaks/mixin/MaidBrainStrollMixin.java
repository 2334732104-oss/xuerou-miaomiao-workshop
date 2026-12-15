package com.serina.maidtweaks.mixin;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.RandomStroll;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * TLM already uses vanilla RandomStroll for idle/work look-and-random-walk, but
 * with a small 0.3 speed / 5x3 radius, which keeps maids loitering around their
 * bed. Redirect that call to the same parameters villagers use: 0.4 speed and a
 * 10x7 LandRandomPos search. Home restriction and night sleep are still handled
 * by TLM/MaidSleepHandler.
 */
@Mixin(targets = {"com.github.tartaricacid.touhoulittlemaid.entity.ai.brain.MaidBrain"})
public abstract class MaidBrainStrollMixin {
    @Redirect(
            method = "getLookAndRandomWalk",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/ai/behavior/RandomStroll;stroll(FII)Lnet/minecraft/world/entity/ai/behavior/BehaviorControl;"),
            require = 0
    )
    private static BehaviorControl<PathfinderMob> maidtweaks$villagerRandomStroll(float speed, int xzDistance, int yDistance) {
        return RandomStroll.stroll(0.4f, 10, 7);
    }
}
