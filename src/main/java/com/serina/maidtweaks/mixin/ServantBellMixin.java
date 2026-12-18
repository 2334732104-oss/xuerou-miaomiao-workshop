package com.serina.maidtweaks.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.item.ItemServantBell;
import com.serina.maidtweaks.MaidConfig;
import com.serina.maidtweaks.MaidSoulArchive;
import com.serina.maidtweaks.MaidSoulArchiveEvents;
import com.serina.maidtweaks.MaidSummonUtil;
import com.serina.maidtweaks.MaidTweaksMod;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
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
        // Soul-archive recall: no world entity search and no forced chunk load.
        // Loaded source: fresh snapshot from our weak live index. Unloaded
        // source: persistent NBT archive. Destination is always the owner's
        // current level. Cross-dimension/unloaded are handled uniformly.
        MaidSoulArchive archive = MaidSoulArchive.get(player.server);
        // Death is final for the bell: a dead maid cannot answer. Do not fall
        // through to TLM's own bell search either; explain the next step once.
        if (archive.isRecordedDead(player.getUUID(), id)) {
            player.displayClientMessage(Component.translatable("maidtweaks.bell.maid_dead"), true);
            player.getCooldowns().addCooldown((Item) (Object) this, 10);
            MaidTweaksMod.LOGGER.info("[maidtweaks] bell refused: maid {} is DEAD; revival hint shown to owner", id);
            return true;
        }
        EntityMaid live = MaidSoulArchiveEvents.live(id);
        if (!MaidConfig.BELL_CROSS_DIMENSION.get() && live != null && live.level() != player.level()) {
            return false;
        }
        EntityMaid summoned = archive.recall(player, id, live);
        if (summoned == null) return false;
        level.playSound(null, player.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2.0f, 1.0f);
        player.getCooldowns().addCooldown((Item) (Object) this, 10);
        return true;
    }
}
