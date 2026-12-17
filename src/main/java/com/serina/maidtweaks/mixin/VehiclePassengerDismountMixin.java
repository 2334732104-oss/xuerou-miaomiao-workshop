package com.serina.maidtweaks.mixin;

import com.serina.maidtweaks.MaidTweaksMod;
import java.util.List;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Immersive Aircraft's creative-mode break path (and lethal crash path) calls
 * discard() on the vehicle. Make sure all riders, including TLM maids, are
 * actually dismounted at a safe nearby position before the vehicle is removed.
 * Uses the mod's official VehicleEntity and vanilla dismount logic.
 */
@Pseudo
@Mixin(targets = "immersive_aircraft.entity.VehicleEntity")
public abstract class VehiclePassengerDismountMixin {
    @Shadow public abstract float getHealth();

    @Inject(method = "hurt", at = @At("HEAD"))
    private void maidtweaks$ejectBeforeCreativeBreak(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        if (self.level().isClientSide() || self.isRemoved()) return;
        if (!(source.getEntity() instanceof Player player) || !player.getAbilities().instabuild) return;
        if (self.isInvulnerableTo(source)) return;
        maidtweaks$dismountAll(self, "creative-break");
    }

    @Inject(method = "applyDamage", at = @At("HEAD"))
    private void maidtweaks$ejectBeforeLethalDamage(float amount, boolean force, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (self.level().isClientSide() || self.isRemoved()) return;
        if (this.getHealth() - amount <= 0.0f) {
            maidtweaks$dismountAll(self, "destroyed");
        }
    }

    @Unique
    private static void maidtweaks$dismountAll(Entity vehicle, String reason) {
        List<Entity> passengers = List.copyOf(vehicle.getPassengers());
        if (passengers.isEmpty()) return;
        for (Entity passenger : passengers) {
            Vec3 target = passenger.position();
            if (passenger instanceof LivingEntity living) {
                try {
                    target = vehicle.getDismountLocationForPassenger(living);
                } catch (Throwable ignored) {
                }
            }
            passenger.stopRiding();
            if (target != null) {
                passenger.teleportTo(target.x, target.y, target.z);
            }
            passenger.setDeltaMovement(Vec3.ZERO);
            passenger.fallDistance = 0.0F;
        }
        MaidTweaksMod.LOGGER.info("[maidtweaks] ejected {} passenger(s) before aircraft removal ({})",
                passengers.size(), reason);
    }
}
