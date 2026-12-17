package com.serina.maidtweaks.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.serina.maidtweaks.MaidConfig;
import com.serina.maidtweaks.MaidSleepHandler;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Preserve legitimate maid walk targets:
 * - when following, never erase the owner target because of home restriction;
 * - during home REST, never erase the bed target (sleep has priority);
 * - while idling, allow random-stroll targets inside restriction + margin.
 */
@Mixin(targets = "com.github.tartaricacid.touhoulittlemaid.entity.ai.brain.task.MaidAwaitTask")
public abstract class MaidAwaitTaskMixin {
    @Inject(method = "start", at = @At("HEAD"), cancellable = true)
    private void maidtweaks$allowRoamOrFollowTarget(ServerLevel level, EntityMaid maid, long gameTime, CallbackInfo ci) {
        if (maid.getPersistentData().getBoolean("maidtweaks_going_to_bed")
                || maid.getPersistentData().getBoolean("maidtweaks_swim_to_land")
                || MaidSleepHandler.isHomeRestSleepBypass(maid)) {
            ci.cancel();
            return;
        }
        Optional<WalkTarget> walkTarget = maid.getBrain().getMemory(MemoryModuleType.WALK_TARGET);
        if (walkTarget.isEmpty()) return;
        WalkTarget target = walkTarget.get();
        if (!maid.isHomeModeEnable()
                && maid.getOwner() != null
                && maid.getOwner().level() == maid.level()
                && target.getTarget() instanceof EntityTracker tracker
                && tracker.getEntity() == maid.getOwner()) {
            ci.cancel();
            return;
        }
        int margin = MaidConfig.IDLE_BOUNDARY_MARGIN.get();
        if (margin <= 0 || maid.getTask() == null || !maid.getTask().enableLookAndRandomWalk(maid)) {
            return;
        }
        BlockPos targetPos = target.getTarget().currentBlockPosition();
        BlockPos center = maid.hasRestriction() ? maid.getRestrictCenter() : maid.blockPosition();
        double allowed = maid.getRestrictRadius() + (float) margin;
        if (center.distSqr(targetPos) <= allowed * allowed) {
            ci.cancel();
        }
    }
}