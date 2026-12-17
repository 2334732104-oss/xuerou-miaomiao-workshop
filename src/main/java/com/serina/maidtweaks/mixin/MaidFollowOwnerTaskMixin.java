package com.serina.maidtweaks.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.serina.maidtweaks.MaidConfig;
import com.serina.maidtweaks.MaidFollowHandler;
import com.serina.maidtweaks.MaidSleepHandler;
import com.serina.maidtweaks.MaidSwimFollowHandler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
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
 * Safe-follow behavior with walk / jog / run gaits, bed-time pausing, swim
 * follow and cat-like persistence. While the owner is stationary the maid does
 * not get pulled back; stale owner targets are cleared so idle roaming works.
 */
@Mixin(targets = "com.github.tartaricacid.touhoulittlemaid.entity.ai.brain.task.MaidFollowOwnerTask")
public abstract class MaidFollowOwnerTaskMixin {
    @Inject(method = "checkExtraStartConditions", at = @At("HEAD"), cancellable = true)
    private void maidtweaks$pauseFollowForBedCheck(ServerLevel level, EntityMaid maid, CallbackInfoReturnable<Boolean> cir) {
        if (maid.getPersistentData().getBoolean("maidtweaks_going_to_bed")
                || maid.isSleeping()
                || MaidSleepHandler.isSleepingOrGoingToBed(maid)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "start", at = @At("HEAD"), cancellable = true)
    private void maidtweaks$jogFollow(ServerLevel level, EntityMaid maid, long gameTime, CallbackInfo ci) {
        if (maid.getPersistentData().getBoolean("maidtweaks_going_to_bed")
                || maid.isSleeping()
                || MaidSleepHandler.isSleepingOrGoingToBed(maid)) {
            maid.setSprinting(false);
            maid.getPersistentData().remove("maidtweaks_follow_sprint");
            ci.cancel();
            return;
        }
        LivingEntity owner = maid.getOwner();
        if (owner == null || owner.level() != level || !maid.canBrainMoving() || maid.isHomeModeEnable()
                || owner.isSpectator() || owner.isDeadOrDying()) {
            return;
        }
        if (!MaidConfig.FOLLOW_WALK_ENABLED.get()) return;
        if (maid.getTarget() != null || maid.getPersistentData().getBoolean("maidguard_active")) return;
        double distSqr = maid.distanceToSqr((Entity) owner);
        double recall = MaidFollowHandler.recallRadiusBlocks(owner);
        boolean ownerMoving = MaidFollowHandler.isOwnerLeaving(owner);
        boolean maidWet = maid.isInWater() || maid.isUnderWater();
        if (distSqr > recall * recall && (ownerMoving || maidWet)) {
            MaidFollowHandler.tryTeleport(maid, owner);
            ci.cancel();
            return;
        }
        if (maid.isInWater() && !owner.isInWater() && MaidConfig.SWIM_FOLLOW_TO_LAND.get()) {
            boolean shoreActive = maid.getPersistentData().getBoolean("maidtweaks_swim_to_land");
            if (!shoreActive && MaidSwimFollowHandler.shouldWaterIdle(maid, owner)) {
                ci.cancel();
                return;
            }
            maid.setSprinting(false);
            maid.getPersistentData().remove("maidtweaks_follow_sprint");
            MaidSwimFollowHandler.ensureSwimTarget(level, maid, owner);
            ci.cancel();
            return;
        }
        boolean ownerFollowActive = MaidFollowHandler.isOwnerLeaving(owner);
        if (!ownerFollowActive) {
            MaidFollowHandler.handleOwnerIdle(maid, owner, distSqr);
            ci.cancel();
            return;
        }        double startDistance = MaidConfig.FOLLOW_START_DISTANCE.get();
        if (distSqr <= startDistance * startDistance) {
            ci.cancel();
            return;
        }
        MaidFollowHandler.markFollowTriggered(maid);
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
            BehaviorUtils.setWalkAndLookTargetMemories((LivingEntity) maid, (Entity) owner,
                    (float) speed, MaidConfig.FOLLOW_STOP_DISTANCE.get());
        }
        ci.cancel();
    }
}