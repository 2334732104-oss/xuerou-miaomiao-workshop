package com.serina.maidtweaks.mixin;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Buzzard's custom interact handler toggles the cabin door whenever the crosshair
 * hits the door, which prevents boarding from that side (very common when
 * swimming beside a floating Buzzard). Prefer normal right-click boarding when a
 * seat is free and the aircraft is healthy; keep sneak + right-click on the door
 * for toggling the door. Paint/dye/repair interactions are left untouched.
 */
@Pseudo
@Mixin(targets = "net.velleagle.ia_steampunked.entity.BuzzardEntity")
public abstract class BuzzardBoardFixMixin {
    @Shadow public abstract int getPassengerSpace();
    @Shadow public abstract boolean isDoorOpen();
    @Shadow public abstract void setDoorOpen(boolean open);
    @Shadow public abstract boolean isLookingAtDoor(Player player);

    @Inject(method = "interact", at = @At("HEAD"), cancellable = true)
    private void maidtweaks$boardFromDoorSide(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        Entity self = (Entity) (Object) this;
        if (self.hasPassenger(player) || player.isPassenger()) return;

        ItemStack stack = player.getItemInHand(hand);
        if (stack.getItem() instanceof DyeItem) return;
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (itemId != null && itemId.getPath().endsWith("paint_spray")) return;

        if (player.isSecondaryUseActive()) {
            if (this.isLookingAtDoor(player)) {
                if (!self.level().isClientSide) this.setDoorOpen(!this.isDoorOpen());
                cir.setReturnValue(InteractionResult.sidedSuccess(self.level().isClientSide));
            }
            return;
        }

        if (maidtweaks$buzzardHealth(self) < 1.0f) return;
        if (self.isEyeInFluid(FluidTags.WATER)) return;
        if (self.getPassengers().size() >= this.getPassengerSpace()) return;
        if (self.level().isClientSide) {
            cir.setReturnValue(InteractionResult.SUCCESS);
            return;
        }
        cir.setReturnValue(player.startRiding(self) ? InteractionResult.CONSUME : InteractionResult.PASS);
    }

    private static float maidtweaks$buzzardHealth(Entity self) {
        try {
            java.lang.reflect.Method method = self.getClass().getMethod("getHealth");
            Object value = method.invoke(self);
            return value instanceof Float ? ((Float) value).floatValue() : 1.0f;
        } catch (Throwable ignored) {
            return 1.0f;
        }
    }
}
