package com.serina.maidtweaks.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.serina.maidtweaks.MaidConfig;
import com.serina.maidtweaks.MaidTweaksMod;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityMaid.class)
public abstract class EntityMaidTeleportMixin {
    @Inject(method = {"teleportToOwner"}, at = {@At("HEAD")}, cancellable = true)
    private void maidtweaks$blockCrossDimensionAutoTeleport(LivingEntity owner, CallbackInfoReturnable<Boolean> cir) {
        if (!((Boolean) MaidConfig.ENABLED.get()).booleanValue()) return;
        if (owner == null) return;
        EntityMaid maid = (EntityMaid) (Object) this;
        if (owner.level() != maid.level()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = {"teleportToOwner"}, at = {@At("RETURN")}, cancellable = true)
    private void maidtweaks$directFallbackWhenTeleportFails(LivingEntity owner, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) return;
        if (!((Boolean) MaidConfig.ENABLED.get()).booleanValue()) return;
        if (owner == null) return;
        EntityMaid maid = (EntityMaid) (Object) this;
        if (owner.level() != maid.level() || maid.isHomeModeEnable() || !maid.isAlive() || !maid.canBrainMoving()) return;
        if (owner.isSpectator() || owner.isDeadOrDying()) return;
        double distSqr = maid.distanceToSqr(owner);
        maid.stopRiding();
        maid.teleportTo(owner.getX(), owner.getY(), owner.getZ());
        maid.getNavigation().stop();
        cir.setReturnValue(true);
        MaidTweaksMod.LOGGER.info("[maidtweaks] direct follow teleport {} after teleportToOwner failed (dist={})",
                maid.getUUID(), String.format("%.1f", Math.sqrt(distSqr)));
    }
}
