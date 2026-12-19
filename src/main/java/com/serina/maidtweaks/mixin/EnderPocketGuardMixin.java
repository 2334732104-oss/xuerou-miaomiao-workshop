package com.serina.maidtweaks.mixin;

import com.serina.maidtweaks.MaidConfig;
import java.util.Collections;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Soft compatibility gate: MaidSpell is optional, default deny its remote Ender Pocket UI/features. */
@Mixin(targets = "com.github.yimeng261.maidspell.item.bauble.enderPocket.EnderPocketService")
public abstract class EnderPocketGuardMixin {
    @Inject(method = "getPlayerEnderPocketMaids", at = @At("HEAD"), cancellable = true, require = 0)
    private static void maidtweaks$disableList(ServerPlayer player, CallbackInfoReturnable<java.util.List<?>> cir) {
        if (!MaidConfig.ENDER_POCKET_ENABLED.get()) cir.setReturnValue(Collections.emptyList());
    }

    @Inject(method = "openMaidInventory", at = @At("HEAD"), cancellable = true, require = 0)
    private static void maidtweaks$disableOpen(ServerPlayer player, ResourceKey<Level> dimension, int entityId,
                                                 CallbackInfoReturnable<Boolean> cir) {
        if (!MaidConfig.ENDER_POCKET_ENABLED.get()) cir.setReturnValue(false);
    }
}
