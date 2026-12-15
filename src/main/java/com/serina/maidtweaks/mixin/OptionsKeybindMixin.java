package com.serina.maidtweaks.mixin;

import com.serina.maidtweaks.client.MaidKeybindGuard;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Options.class)
public abstract class OptionsKeybindMixin {
    @Inject(method = {"save"}, at = {@At("HEAD")})
    private void maidtweaks$captureUserEditsBeforeSave(CallbackInfo ci) {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null || mc.options == null) return;
            // When leaving the Key Binds / Controls screen, the player's changes are
            // authoritative: capture them as the new golden baseline instead of reverting.
            if (MaidKeybindGuard.isEditingKeybinds(mc)) {
                MaidKeybindGuard.capture(mc, true);
            } else if (!MaidKeybindGuard.isGuardDisabled()) {
                // Non-user option saves must not let a mod silently overwrite bindings.
                MaidKeybindGuard.apply(mc, false);
            }
        } catch (Throwable ignored) {
        }
    }
}
