package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Right-click a maid passenger directly (after turning the camera while in a
 * seat) to open her backpack GUI.
 *
 * Right-clicking the vehicle itself is intentionally left to the original mod:
 * aircraft storage is opened with E, and in-flight vehicle right-click keeps
 * its original behavior. No empty-hand / sneak / seat-count conditions are
 * applied to the direct maid-passenger interaction.
 */
@EventBusSubscriber(modid = "maidtweaks")
public final class MaidVehicleInteractHandler {
    private MaidVehicleInteractHandler() {
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide()) return;
        Player player = event.getEntity();
        Entity target = event.getTarget();
        if (!(target instanceof EntityMaid maid)) return;
        if (!maid.isPassenger() || maid.isSleeping()) return;
        if (maid.openMaidGui(player)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.CONSUME);
        }
    }
}