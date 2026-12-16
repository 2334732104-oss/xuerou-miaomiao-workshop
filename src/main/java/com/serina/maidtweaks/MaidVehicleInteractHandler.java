package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Right-click access to a maid backpack while the maid is riding a vehicle.
 * - Direct right-click on a maid passenger (empty main hand) opens her GUI.
 * - Right-click on the vehicle opens the nearest owned maid passenger GUI when:
 *   the player is already riding that vehicle, or sneaking (safe external access),
 *   or the vehicle has no free passenger seat. Normal right-click boarding of a
 *   non-full vehicle is left untouched.
 */
@EventBusSubscriber(modid = "maidtweaks")
public final class MaidVehicleInteractHandler {
    private MaidVehicleInteractHandler() {
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide()) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        Player player = event.getEntity();
        if (!player.getMainHandItem().isEmpty()) return;
        Entity target = event.getTarget();
        if (target == null) return;

        if (target instanceof EntityMaid maid) {
            if (maid.isPassenger() && isOwnedBy(maid, player) && !maid.isSleeping()
                    && maid.openMaidGui(player)) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.CONSUME);
            }
            return;
        }

        List<EntityMaid> maids = new ArrayList<>();
        for (Entity passenger : target.getIndirectPassengers()) {
            if (passenger instanceof EntityMaid maid) {
                maids.add(maid);
            }
        }
        if (maids.isEmpty()) return;

        boolean ridingSame = player.getVehicle() == target
                || (player.getRootVehicle() != null && player.getRootVehicle() == target);
        boolean sneaking = player.isShiftKeyDown();
        boolean full = isVehicleFull(target);
        if (!ridingSame && !sneaking && !full) return;

        EntityMaid best = null;
        double bestDist = Double.MAX_VALUE;
        for (EntityMaid maid : maids) {
            if (!isOwnedBy(maid, player) || maid.isSleeping()) continue;
            double dist = maid.distanceToSqr(player);
            if (dist < bestDist) {
                best = maid;
                bestDist = dist;
            }
        }
        if (best != null && best.openMaidGui(player)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.CONSUME);
        }
    }

    private static boolean isOwnedBy(EntityMaid maid, Player player) {
        return maid.getOwnerUUID() != null && maid.getOwnerUUID().equals(player.getUUID());
    }

    private static boolean isVehicleFull(Entity target) {
        try {
            Method method = target.getClass().getMethod("getPassengerSpace");
            Object value = method.invoke(target);
            if (value instanceof Integer space && space > 0) {
                return target.getPassengers().size() >= space;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }
}