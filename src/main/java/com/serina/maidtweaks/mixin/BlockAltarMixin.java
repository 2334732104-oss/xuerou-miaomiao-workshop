package com.serina.maidtweaks.mixin;

import com.github.tartaricacid.touhoulittlemaid.block.BlockAltar;
import com.github.tartaricacid.touhoulittlemaid.crafting.AltarRecipe;
import com.github.tartaricacid.touhoulittlemaid.data.PowerAttachment;
import com.github.tartaricacid.touhoulittlemaid.item.ItemFilm;
import com.github.tartaricacid.touhoulittlemaid.tileentity.TileEntityAltar;
import com.serina.maidtweaks.MaidRevivalGuard;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * TLM's altar does not go through ItemFilm#filmToMaid: it creates EntityMaid
 * directly. Guard at the pre-consumption completion entry so a duplicate or
 * stale film is refused BEFORE power/altar stored items are removed.
 */
@Mixin(BlockAltar.class)
public abstract class BlockAltarMixin {
    @Inject(method = "spawnResultEntity", at = @At("HEAD"), cancellable = true)
    private void maidtweaks$preflightAltarFilm(Level world, Player playerIn, PowerAttachment power,
                                               ResourceLocation altarId, AltarRecipe altarRecipe,
                                               List<ItemStack> inventory, TileEntityAltar altar, CallbackInfo ci) {
        if (inventory == null) return;
        for (ItemStack stack : inventory) {
            if (stack != null && !stack.isEmpty() && stack.getItem() instanceof ItemFilm
                    && !MaidRevivalGuard.allowFilmRevival(stack, world, playerIn)) {
                ci.cancel();
                return;
            }
        }
    }
}
