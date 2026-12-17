package com.serina.maidtweaks.mixin;

import com.serina.maidtweaks.client.ResourcePackLock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Options.class)
public abstract class OptionsResourcePackMixin {
    @Inject(method = "save", at = @At("HEAD"))
    private void maidtweaks$lockResourcePacksBeforeSave(CallbackInfo ci) {
        try {
            ResourcePackLock.ensureBeforeSave(Minecraft.getInstance());
        } catch (Throwable ignored) {
        }
    }
}
