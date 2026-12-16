package com.serina.maidtweaks.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.item.ItemServantBell;
import com.serina.maidtweaks.MaidConfig;
import com.serina.maidtweaks.MaidSummonUtil;
import com.serina.maidtweaks.ServantBellSummonQueue;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Servant bell: summon the bound maid from anywhere, across all loaded levels,
 * and queue a forced chunk load when the maid's chunk is not loaded. Cross-
 * dimension transfer and post-summon state reset are handled by MaidSummonUtil.
 *
 * Mixin rule: do not declare non-private static helper methods in a mixin class;
 * they are treated as mixin methods and rejected by the transformer.
 */
@Mixin(ItemServantBell.class)
public abstract class ServantBellMixin {
    @Shadow
    private UUID getMaidUuid(ItemStack stack) {
        throw new AssertionError();
    }

    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void maidtweaks$use(Level level, Player player, InteractionHand hand,
                                CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        if (!MaidConfig.BELL_ENABLED.get() || !MaidConfig.BELL_INSTANT.get()) return;
        ItemStack stack = player.getItemInHand(hand);
        if (this.trySummon(serverPlayer, stack, level)) {
            cir.setReturnValue(InteractionResultHolder.success(stack));
        }
    }

    @Inject(method = "releaseUsing", at = @At("HEAD"), cancellable = true)
    private void maidtweaks$releaseUsing(ItemStack stack, Level level, LivingEntity user, int timeLeft, CallbackInfo ci) {
        if (!(user instanceof ServerPlayer player)) return;
        if (!MaidConfig.BELL_ENABLED.get()) return;
        if (this.trySummon(player, stack, level)) {
            ci.cancel();
        }
    }

    private boolean trySummon(ServerPlayer player, ItemStack stack, Level level) {
        if (!MaidConfig.BELL_ENABLED.get()) return false;
        UUID id = this.getMaidUuid(stack);
        if (id == null) return false;
        EntityMaid target = null;
        for (ServerLevel serverLevel : player.server.getAllLevels()) {
            List<? extends EntityMaid> found = serverLevel.getEntities(EntityMaid.TYPE,
                    maid -> id.equals(maid.getUUID()) && player.getUUID().equals(maid.getOwnerUUID()));
            if (!found.isEmpty()) {
                target = found.get(0);
                break;
            }
        }
        if (target == null) {
            if (!MaidConfig.BELL_LOAD_UNLOADED_CHUNK.get()) return false;
            return ServantBellSummonQueue.enqueue(player, id);
        }
        if (target.level() != player.level() && !MaidConfig.BELL_CROSS_DIMENSION.get()) {
            return false;
        }
        if (!MaidSummonUtil.summonMaid(target, player)) return false;
        level.playSound(null, player.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2.0f, 1.0f);
        player.getCooldowns().addCooldown((Item) (Object) this, 10);
        return true;
    }
}