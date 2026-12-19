package com.github.vini2003.linkart.mixin;

import com.github.vini2003.linkart.api.LinkableMinecart;
import com.github.vini2003.linkart.api.LinkartEmuControlled;
import com.github.vini2003.linkart.utility.CartUtils;
import com.github.vini2003.linkart.utility.CollisionUtils;
import com.github.vini2003.linkart.utility.LinkartConfig;
import com.github.vini2003.linkart.utility.TrainControl;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/**
 * Native NeoForge port of Linkart Refabricated's minecart mixin (MIT).
 * Adds persistent chain relationships and the towing constraint.
 */
@Mixin(AbstractMinecart.class)
public abstract class AbstractMinecartMixin extends Entity implements LinkableMinecart, LinkartEmuControlled {
    @Unique private static final double LINKART_SAFE_SPEEDUP_THRESHOLD = 0.4D;
    @Unique private static final double LINKART_SMOOTH_SPEEDUP_AMOUNT = 0.2D;
    @Unique private static final double LINKART_SAFE_SPEEDUP_DIFFERENCE = 0.02D;

    @Unique private double linkart$lastMovementLength = 0.0D;
    @Unique private @Nullable AbstractMinecart linkart$following;
    @Unique private @Nullable AbstractMinecart linkart$follower;
    @Unique private @Nullable UUID linkart$followingUUID;
    @Unique private @Nullable UUID linkart$followerUUID;
    @Unique private ItemStack linkart$itemStack = ItemStack.EMPTY;
    @Unique private double linkartemu$targetSpeed = 0.0D;

    protected AbstractMinecartMixin(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Unique
    private double linkart$limitMovementLength(double targetMovementLength) {
        double cartLastMovementLength = this.linkart$lastMovementLength;
        boolean isLeading = linkart$getFollowing() == null && linkart$getFollower() != null;
        if (!isLeading) return targetMovementLength;
        if (targetMovementLength <= LINKART_SAFE_SPEEDUP_THRESHOLD) return targetMovementLength;

        AbstractMinecart cursor = linkart$getFollower();
        while (cursor != null) {
            double followerLastMovementLength = ((AbstractMinecartMixin) (Object) cursor).linkart$lastMovementLength;
            if (Math.abs(followerLastMovementLength - cartLastMovementLength) > LINKART_SAFE_SPEEDUP_DIFFERENCE) {
                return cartLastMovementLength;
            }
            cursor = ((LinkableMinecart) (Object) cursor).linkart$getFollower();
        }
        return Math.min(Math.max(
                cartLastMovementLength + LINKART_SMOOTH_SPEEDUP_AMOUNT,
                LINKART_SAFE_SPEEDUP_THRESHOLD), targetMovementLength);
    }

    // NeoForge 1.21.1 factors the final clamped rail move into moveMinecartOnRail(BlockPos).
    @ModifyArg(method = "moveMinecartOnRail", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/vehicle/AbstractMinecart;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V",
            ordinal = 0))
    private Vec3 linkart$modifiedMovement(Vec3 movement) {
        if (TrainControl.isManagedTrain((AbstractMinecart) (Object) this)) {
            this.linkart$lastMovementLength = movement.length();
            return movement;
        }
        if (this.linkart$lastMovementLength < movement.length()) {
            double targetMovementLength = movement.length();
            if (targetMovementLength != 0.0D) {
                movement = movement.scale(linkart$limitMovementLength(targetMovementLength) / targetMovementLength);
            }
        }
        this.linkart$lastMovementLength = movement.length();
        return movement;
    }

    @WrapOperation(method = "moveMinecartOnRail", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;clamp(DDD)D"))
    private double linkart$skipVelocityClamping(double value, double min, double max, Operation<Double> original) {
        AbstractMinecart self = (AbstractMinecart) (Object) this;
        double emuLimit = TrainControl.emuSpeedLimit(self);
        if (emuLimit > 0.0D) return Mth.clamp(value, -emuLimit, emuLimit);
        if (linkart$getFollowing() != null) {
            AbstractMinecart following = linkart$getFollowing();
            while (((LinkableMinecart) (Object) following).linkart$getFollowing() != null) {
                following = ((LinkableMinecart) (Object) following).linkart$getFollowing();
            }
            double parentMaxSpeed = ((MinecartAccessor) (Object) following).linkart$getMaxSpeed();
            return Mth.clamp(value, -parentMaxSpeed, parentMaxSpeed);
        }
        return original.call(value, min, max);
    }

    /**
     * Vanilla multiplies a ridden cart's rail displacement by 0.75. A native EMU must behave the same whichever
     * coupled seat the driver chooses, so managed consists always use the normal 1.0 displacement factor.
     */
    @Redirect(method = "moveMinecartOnRail", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/vehicle/AbstractMinecart;isVehicle()Z"))
    private boolean linkartemu$uniformMovedSpeed(AbstractMinecart cart) {
        if (TrainControl.isManagedTrain(cart)) return false;
        return cart.isVehicle();
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void linkart$tick(CallbackInfo ci) {
        if (this.level().isClientSide) return;
        AbstractMinecart self = (AbstractMinecart) (Object) this;
        AbstractMinecart following = linkart$getFollowing();
        if (following == null) return;

        Vec3 pos = this.position();
        Vec3 parentPos = following.position();
        double dist = Math.max(pos.distanceTo(parentPos) - LinkartConfig.DISTANCE, 0.0D);
        // Vector from the follower toward its leader; positive pull closes the gap.
        Vec3 pull = parentPos.subtract(pos).scale(LinkartConfig.VELOCITY_MULTIPLIER);

        Vec3 velocity = this.getDeltaMovement();
        Vec3 parentVelocity = following.getDeltaMovement();
        boolean differentDirection = velocity.length() > 0.15D
                && parentVelocity.length() > 0.005D
                && velocity.normalize().distanceToSqr(parentVelocity.normalize()) > 1.42D
                && pos.distanceTo(parentPos) > 0.5D;

        if (differentDirection) {
            dist += LinkartConfig.DISTANCE;
            pull = velocity;
        }

        pull = pull.normalize().scale(dist);
        if (dist <= 1.0D) {
            this.setDeltaMovement(pull.scale(0.8D + 0.2D * Math.abs(dist)));
        } else if (dist <= LinkartConfig.PATHFINDING_DISTANCE) {
            this.setDeltaMovement(pull);
        } else {
            CartUtils.unlinkFromParent(self);
        }
    }

    @Inject(method = "push(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private void linkart$onPushAway(Entity entity, CallbackInfo ci) {
        if (!CollisionUtils.shouldCollide((Entity) (Object) this, entity)) ci.cancel();
    }

    @Inject(method = "addAdditionalSaveData", at = @At("RETURN"))
    private void linkart$addAdditionalSaveData(CompoundTag compoundTag, CallbackInfo ci) {
        if (linkart$followingUUID != null) compoundTag.putUUID("LK-Following", linkart$followingUUID);
        if (linkart$followerUUID != null) compoundTag.putUUID("LK-Follower", linkart$followerUUID);
        ItemStack item = linkart$getLinkItem();
        if (!item.isEmpty()) {
            compoundTag.put("LK-ItemStack", item.save(this.level().registryAccess()));
        }
        if (linkartemu$targetSpeed > 0.0D) {
            compoundTag.putDouble("LK-EmuTargetSpeed", linkartemu$targetSpeed);
        }
    }

    @Inject(method = "readAdditionalSaveData", at = @At("RETURN"))
    private void linkart$readAdditionalSaveData(CompoundTag compoundTag, CallbackInfo ci) {
        if (compoundTag.hasUUID("LK-Following")) linkart$followingUUID = compoundTag.getUUID("LK-Following");
        if (compoundTag.hasUUID("LK-Follower")) linkart$followerUUID = compoundTag.getUUID("LK-Follower");
        if (compoundTag.contains("LK-ItemStack", Tag.TAG_COMPOUND)) {
            linkart$setLinkItem(ItemStack.parse(this.level().registryAccess(), compoundTag.getCompound("LK-ItemStack"))
                    .orElse(ItemStack.EMPTY));
        }
        if (compoundTag.contains("LK-EmuTargetSpeed", Tag.TAG_DOUBLE)) {
            linkartemu$setTargetSpeed(Math.max(0.0D, Math.min(TrainControl.MAX_TARGET_SPEED,
                    compoundTag.getDouble("LK-EmuTargetSpeed"))));
        }
    }

    @Override
    public @Nullable AbstractMinecart linkart$getFollowing() {
        if (linkart$following == null && linkart$followingUUID != null && this.level() instanceof ServerLevel serverLevel) {
            Entity entity = serverLevel.getEntity(linkart$followingUUID);
            if (entity instanceof AbstractMinecart minecart) linkart$following = minecart;
        }
        return linkart$following;
    }

    @Override
    public void linkart$setFollowing(@Nullable AbstractMinecart following) {
        this.linkart$following = following;
        this.linkart$followingUUID = following != null ? following.getUUID() : null;
    }

    @Override
    public @Nullable AbstractMinecart linkart$getFollower() {
        if (linkart$follower == null && linkart$followerUUID != null && this.level() instanceof ServerLevel serverLevel) {
            Entity entity = serverLevel.getEntity(linkart$followerUUID);
            if (entity instanceof AbstractMinecart minecart) linkart$follower = minecart;
        }
        return linkart$follower;
    }

    @Override
    public void linkart$setFollower(@Nullable AbstractMinecart follower) {
        this.linkart$follower = follower;
        this.linkart$followerUUID = follower != null ? follower.getUUID() : null;
    }

    @Override
    public ItemStack linkart$getLinkItem() {
        return linkart$itemStack;
    }

    @Override
    public void linkart$setLinkItem(ItemStack linkItem) {
        this.linkart$itemStack = linkItem == null ? ItemStack.EMPTY : linkItem;
    }

    @Override
    public double linkartemu$getTargetSpeed() {
        return this.linkartemu$targetSpeed;
    }

    @Override
    public void linkartemu$setTargetSpeed(double targetSpeed) {
        this.linkartemu$targetSpeed = targetSpeed;
    }
}
