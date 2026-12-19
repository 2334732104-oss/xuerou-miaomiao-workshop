package com.serina.maidtweaks.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.serina.maidtweaks.MaidConfig;
import com.serina.maidtweaks.MaidHomeArea;
import com.serina.maidtweaks.MaidSleepHandler;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.OneShot;
import net.minecraft.world.entity.ai.behavior.declarative.BehaviorBuilder;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Replaces TLM's small 0.3 / 5x3 RandomStroll with the villager 0.4 / 10x7
 * LandRandomPos search. Home-mode targets are constrained to the home area so
 * the maid never starts toward an invalid point and has her target erased
 * halfway (the old walk-to-boundary-and-turn-back behavior).
 */
@Mixin(targets = {"com.github.tartaricacid.touhoulittlemaid.entity.ai.brain.MaidBrain"})
public abstract class MaidBrainStrollMixin {
    @Redirect(
            method = "getLookAndRandomWalk",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/ai/behavior/RandomStroll;stroll(FII)Lnet/minecraft/world/entity/ai/behavior/BehaviorControl;"),
            require = 0
    )
    private static BehaviorControl<PathfinderMob> maidtweaks$villagerRandomStroll(float speed, int xzDistance, int yDistance) {
        // Idle/random-stroll replacement only. Match MaidIdleRoamHandler:
        // previous 0.40 reduced by 10% to 0.36; follow/player speeds untouched.
        return MaidBrainStrollMixin.maidtweaks$boundedStroll(MaidConfig.ROAM_WALK_SPEED.get().floatValue(), 10, 7);
    }

    private static OneShot<PathfinderMob> maidtweaks$boundedStroll(float speed, int xzDistance, int yDistance) {
        return BehaviorBuilder.create(context -> context.group(context.absent(MemoryModuleType.WALK_TARGET))
                .apply(context, walkTarget -> (level, mob, gameTime) -> {
                    if (mob instanceof EntityMaid maid && (MaidSleepHandler.isHomeRestSleepBypass(maid) || MaidSleepHandler.isSleepingOrGoingToBed(maid))) {
                        return false;
                    }
                    Vec3 target = MaidBrainStrollMixin.maidtweaks$pickStrollTarget(mob, xzDistance, yDistance);
                    Optional<WalkTarget> walk = target == null
                            ? Optional.empty()
                            : Optional.of(new WalkTarget(target, speed, 0));
                    walkTarget.setOrErase(walk);
                    return true;
                }));
    }

    private static Vec3 maidtweaks$pickStrollTarget(PathfinderMob mob, int xzDistance, int yDistance) {
        if (mob instanceof EntityMaid maid && maid.isHomeModeEnable()) {
            BlockPos center = maid.hasRestriction() ? maid.getRestrictCenter() : null;
            double radius = Math.max(6.0, (double) maid.getRestrictRadius() - 2.0);
            double radiusSqr = radius * radius;
            for (int attempt = 0; attempt < 16; ++attempt) {
                Vec3 candidate = LandRandomPos.getPos(mob, xzDistance, yDistance);
                if (candidate == null) continue;
                BlockPos pos = BlockPos.containing(candidate);
                if (!maid.isWithinRestriction(pos)) continue;
                if (!MaidHomeArea.isWithinHomeArea(maid, pos)) continue;
                if (center != null && center.distSqr(pos) > radiusSqr) continue;
                return candidate;
            }
            return null;
        }
        return LandRandomPos.getPos(mob, xzDistance, yDistance);
    }
}
