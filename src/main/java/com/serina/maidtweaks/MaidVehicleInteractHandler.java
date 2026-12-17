package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Empty-main-hand right-click on an owned, awake maid opens her backpack GUI.
 *
 * Handles both interaction packets: EntityInteractSpecific (positioned click,
 * first packet from the client) and EntityInteract (plain entity interact).
 * This works for standing maids and maid passengers alike, and runs at HIGHEST
 * priority so item/other listeners cannot swallow the click. A one-tick guard
 * prevents the two interaction packets from opening the menu twice.
 */
@EventBusSubscriber(modid = "maidtweaks")
public final class MaidVehicleInteractHandler {
    private static final Map<UUID, Long> LAST_OPEN_TICK = new ConcurrentHashMap<>();

    private MaidVehicleInteractHandler() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (handle(event, event.getTarget())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.CONSUME);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (handle(event, event.getTarget())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.CONSUME);
        }
    }

    private static boolean handle(PlayerInteractEvent event, Entity target) {
        if (event.getLevel().isClientSide()) return false;
        if (event.getHand() != InteractionHand.MAIN_HAND) return false;
        if (!(target instanceof EntityMaid maid)) return false;
        Player player = event.getEntity();
        if (!player.getMainHandItem().isEmpty()) return false;
        if (!maid.isAlive() || maid.isSleeping()) return false;
        if (maid.getOwnerUUID() == null || !maid.getOwnerUUID().equals(player.getUUID())) return false;
        long now = player.level().getGameTime();
        Long last = LAST_OPEN_TICK.get(player.getUUID());
        boolean duplicate = last != null && now - last <= 1L;
        if (!duplicate) {
            LAST_OPEN_TICK.put(player.getUUID(), now);
            maid.openMaidGui(player);
        }
        // Both packets of the same click are consumed; only the first opens the GUI.
        return true;
    }
}