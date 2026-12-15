package com.serina.maidtweaks.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.serina.maidtweaks.MaidConfig;
import com.serina.maidtweaks.MaidFollowHandler;
import com.serina.maidtweaks.MaidSleepHandler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.behavior.PositionTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Safe-follow behavior with walk / jog / run gaits, bed-time pausing and the
 * long-distance teleport gate. TLM still owns the task itself; this mixin only
 * adjusts movement whenever the owner moves or is far away.
 */
@Mixin(targets = "com.github.tartaricacid.touhoulittlemaid.entity.ai.brain.task.MaidFollowOwnerTask")
public abstract class MaidFollowOwnerTaskMixin {
    @Inject(method = "checkExtraStartConditions", at = @At("HEAD"), cancellable = true)
    private void maidtweaks$pauseFollowForBedCheck(ServerLevel level, EntityMaid maid, CallbackInfoReturnable<Boolean> cir) {
        if (maid.getPersistentData().getBoolean("maidtweaks_going_to_bed")
                || maid.isSleeping()
                || MaidSleepHandler.isSleepTimeAtHome(maid)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "start", at = @At("HEAD"), cancellable = true)
    private void maidtweaks$jogFollow(ServerLevel level, EntityMaid maid, long gameTime, CallbackInfo ci) {
        if (maid.getPersistentData().getBoolean("maidtweaks_going_to_bed")
                || maid.isSleeping()
                || MaidSleepHandler.isSleepTimeAtHome(maid)) {
            maid.setSprinting(false);
            maid.getPersistentData().remove("maidtweaks_follow_sprint");
            ci.cancel();
            return;
        }
        if (!MaidConfig.FOLLOW_WALK_ENABLED.get()) {
            return;
        }
        LivingEntity owner = maid.getOwner();
        if (owner == null || owner.level() != level || !maid.canBrainMoving() || maid.isHomeModeEnable()
                || owner.isSpectator() || owner.isDeadOrDying()) {
            return;
        }
        if (maid.getTarget() != null || maid.getPersistentData().getBoolean("maidguard_active")) {
            return;
        }
        double distSqr = maid.distanceToSqr(owner);
        double max = MaidConfig.FOLLOW_WALK_DISTANCE.get();
        if (distSqr > max * max) {
            MaidFollowHandler.tryTeleport(maid, owner);
            ci.cancel();
            return;
        }
        if (MaidConfig.SWIM_FOLLOW_TO_LAND.get() && maid.isInWater() && !owner.isInWater()
                && distSqr <= 32.0 * 32.0) {
            maid.setSprinting(false);
            maid.getPersistentData().remove("maidtweaks_follow_sprint");
            BehaviorUtils.setWalkAndLookTargetMemories(maid, owner,
                    MaidConfig.FOLLOW_WALK_SPEED.get().floatValue(),
                    MaidConfig.FOLLOW_STOP_DISTANCE.get());
            ci.cancel();
            return;
        }
        boolean ownerMoving = owner.getDeltaMovement().horizontalDistanceSqr() > 0.0025
                || owner.walkAnimation.speed() > 0.04;
        double startDistance = MaidConfig.FOLLOW_START_DISTANCE.get();
        if (!ownerMoving && distSqr <= startDistance * startDistance) {
            return;
        }
        double jogDistance = MaidConfig.FOLLOW_JOG_DISTANCE.get();
        double runDistance = MaidConfig.FOLLOW_RUN_ANIMATION_DISTANCE.get();
        boolean jogging = distSqr > jogDistance * jogDistance;
        boolean running = jogging && distSqr > runDistance * runDistance && MaidConfig.FOLLOW_SPRINT.get();
        double speed = jogging ? MaidConfig.FOLLOW_JOG_SPEED.get() : MaidConfig.FOLLOW_WALK_SPEED.get();
        if (running) {
            maid.setSprinting(true);
            maid.getPersistentData().putBoolean("maidtweaks_follow_sprint", true);
        } else {
            maid.setSprinting(false);
            maid.getPersistentData().remove("maidtweaks_follow_sprint");
        }
        boolean alreadyTrackingOwner = maid.getBrain().getMemory(MemoryModuleType.WALK_TARGET)
                .map(walkTarget -> {
                    PositionTracker tracker = walkTarget.getTarget();
                    return tracker instanceof EntityTracker entityTracker && entityTracker.getEntity() == owner;
                })
                .orElse(false);
        if (!alreadyTrackingOwner) {
            BehaviorUtils.setWalkAndLookTargetMemories(maid, owner,
                    (float) speed, MaidConfig.FOLLOW_STOP_DISTANCE.get());
        }
        ci.cancel();
    }
}
