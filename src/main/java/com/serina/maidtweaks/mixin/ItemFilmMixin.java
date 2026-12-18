package com.serina.maidtweaks.mixin;

import com.github.tartaricacid.touhoulittlemaid.item.ItemFilm;
import com.serina.maidtweaks.MaidRevivalGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Preflight before TLM's shrine / film-bed revival consumes a film. */
@Mixin(ItemFilm.class)
public abstract class ItemFilmMixin {
    @Inject(method = "filmToMaid", at = @At("HEAD"), cancellable = true)
    private static void maidtweaks$preflightFilmRevival(ItemStack film, Level worldIn, BlockPos pos, Player player, CallbackInfo ci) {
        if (!MaidRevivalGuard.allowFilmRevival(film, worldIn, player)) {
            ci.cancel();
        }
    }
}
