package com.serina.maidtweaks.client;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.serina.maidtweaks.MaidTweaksMod;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;

/**
 * Empty-main-hand right-click on an owned maid while the vanilla use key is
 * suppressed (for example while controlling a vehicle with busy hands) still
 * sends the maid interaction packet. The server-side handler opens her GUI.
 * Only the raw right-button press is consumed, and only when the crosshair is
 * actually on an owned, awake maid within interaction range.
 */
@EventBusSubscriber(modid = MaidTweaksMod.MODID, value = Dist.CLIENT)
public final class MaidInteractClientHandler {
    private MaidInteractClientHandler() {
    }

    @SubscribeEvent
    public static void onMouseButtonPre(InputEvent.MouseButton.Pre event) {
        if (event.getButton() != 1 || event.getAction() != 1) return; // GLFW right button press
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || mc.level == null || mc.gameMode == null) return;
        if (mc.screen != null || !mc.player.getMainHandItem().isEmpty() || mc.player.isSpectator()) return;
        EntityMaid maid = pickOwnedMaid(mc);
        if (maid == null || mc.getConnection() == null) return;
        mc.getConnection().send(ServerboundInteractPacket.createInteractionPacket(
                maid, mc.player.isShiftKeyDown(), InteractionHand.MAIN_HAND));
        event.setCanceled(true);
    }

    private static EntityMaid pickOwnedMaid(Minecraft mc) {
        if (mc.hitResult instanceof EntityHitResult ehr && ehr.getEntity() instanceof EntityMaid direct) {
            if (isOwnedAwakeMaid(mc, direct)) return direct;
        }
        double reach = 3.0;
        try {
            reach = Math.max(3.0, mc.player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE));
        } catch (Throwable ignored) {
        }
        Vec3 start = mc.player.getEyePosition(1.0f);
        Vec3 look = mc.player.getViewVector(1.0f);
        Vec3 end = start.add(look.scale(reach));
        BlockHitResult blockHit = mc.level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, mc.player));
        if (blockHit.getType() == HitResult.Type.BLOCK) {
            end = blockHit.getLocation();
        }
        AABB search = mc.player.getBoundingBox().expandTowards(end.subtract(start)).inflate(1.0);
        double reachSqr = reach * reach;
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(mc.player, start, end, search,
                entity -> entity instanceof EntityMaid maid && isOwnedAwakeMaid(mc, maid), reachSqr);
        return hit != null && hit.getEntity() instanceof EntityMaid maid ? maid : null;
    }

    private static boolean isOwnedAwakeMaid(Minecraft mc, EntityMaid maid) {
        return mc.player != null && maid.isAlive() && !maid.isSleeping()
                && maid.getOwnerUUID() != null && maid.getOwnerUUID().equals(mc.player.getUUID());
    }
}