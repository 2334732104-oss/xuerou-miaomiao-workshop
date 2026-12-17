package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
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
 * Handles both vanilla interaction events plus a direct client payload for
 * maids seated in aircraft (where vehicle input/camera normally suppresses the
 * vanilla entity click). Server-side validation checks ownership, awake state,
 * empty main hand, and normal hand reach.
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
        return openMaid(event.getEntity(), maid, "entity-event");
    }

    /** Shared validation + open path, also called from the client request payload. */
    public static boolean openMaid(Player player, EntityMaid maid, String source) {
        if (!canOpen(player, maid)) {
            if ("network".equals(source)) {
                MaidTweaksMod.LOGGER.info("[maidtweaks] maid gui request rejected source={} maidId={} emptyHand={} alive={} sleeping={} owned={} inReach={}",
                        source, maid.getId(), player.getMainHandItem().isEmpty(), maid.isAlive(), maid.isSleeping(),
                        maid.getOwnerUUID() != null && maid.getOwnerUUID().equals(player.getUUID()),
                        player.canInteractWithEntity(maid.getBoundingBox(), 1.0));
            }
            return false;
        }
        long now = player.level().getGameTime();
        UUID playerId = player.getUUID();
        Long last = LAST_OPEN_TICK.get(playerId);
        if (last != null && now - last <= 1L) return true;
        LAST_OPEN_TICK.put(playerId, now);
        boolean opened = maid.openMaidGui(player);
        MaidTweaksMod.LOGGER.info("[maidtweaks] maid gui open source={} maidId={} playerRiding={} opened={}",
                source, maid.getId(), player.isPassenger(), opened);
        return true;
    }

    private static boolean canOpen(Player player, EntityMaid maid) {
        if (player == null || maid == null) return false;
        if (player.isSpectator()) return false;
        if (!player.getMainHandItem().isEmpty()) return false;
        if (!maid.isAlive() || maid.isSleeping()) return false;
        if (maid.getOwnerUUID() == null || !maid.getOwnerUUID().equals(player.getUUID())) return false;
        // Same reach check vanilla uses for entity interaction (interaction range + 1 block margin).
        return player.canInteractWithEntity(maid.getBoundingBox(), 1.0);
    }
}
