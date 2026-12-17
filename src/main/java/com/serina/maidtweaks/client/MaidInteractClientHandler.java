package com.serina.maidtweaks.client;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.serina.maidtweaks.MaidOpenRequestPayload;
import com.serina.maidtweaks.MaidTweaksMod;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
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
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * Empty-main-hand right-click on an owned maid sends a direct maid-open request
 * to the server. This covers standing maids as well as maids seated beside the
 * player in an aircraft, where the vanilla use key is suppressed or the cockpit
 * camera differs from the player's eye position. Only a raw right-button press
 * is consumed, and only when an owned, awake maid is under the crosshair or
 * directly ahead within normal hand reach.
 */
@EventBusSubscriber(modid = MaidTweaksMod.MODID, value = Dist.CLIENT)
public final class MaidInteractClientHandler {
    private MaidInteractClientHandler() {
    }

    private record MaidPick(EntityMaid maid, String via) {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMouseButtonPre(InputEvent.MouseButton.Pre event) {
        if (event.getButton() != 1 || event.getAction() != 1) return; // GLFW right button press
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || mc.level == null || mc.gameMode == null) return;
        if (mc.screen != null || !mc.player.getMainHandItem().isEmpty() || mc.player.isSpectator()) return;
        MaidPick pick = pickOwnedMaid(mc);
        if (pick == null || pick.maid == null) return;
        PacketDistributor.sendToServer(new MaidOpenRequestPayload(pick.maid.getId()));
        MaidTweaksMod.LOGGER.info("[maidtweaks] client maid right-click send id={} via={} riding={}",
                pick.maid.getId(), pick.via, mc.player.isPassenger());
        event.setCanceled(true);
    }

    private static MaidPick pickOwnedMaid(Minecraft mc) {
        if (mc.hitResult instanceof EntityHitResult ehr && ehr.getEntity() instanceof EntityMaid direct) {
            if (isOwnedAwakeMaid(mc, direct)) return new MaidPick(direct, "direct");
        }
        double reach = 3.0;
        try {
            reach = Math.max(3.0, mc.player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE));
        } catch (Throwable ignored) {
        }
        Vec3 start;
        Vec3 look;
        try {
            Camera camera = mc.gameRenderer.getMainCamera();
            start = camera.getPosition();
            Vector3f forward = camera.getLookVector();
            look = new Vec3(forward.x, forward.y, forward.z);
            if (look.lengthSqr() < 1.0e-6) {
                start = mc.player.getEyePosition(1.0f);
                look = mc.player.getViewVector(1.0f);
            }
        } catch (Throwable ignored) {
            start = mc.player.getEyePosition(1.0f);
            look = mc.player.getViewVector(1.0f);
        }
        look = look.normalize();
        Vec3 end = start.add(look.scale(reach));
        BlockHitResult blockHit = mc.level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, mc.player));
        if (blockHit.getType() == HitResult.Type.BLOCK) {
            end = blockHit.getLocation();
        }
        // Use the camera ray and cover the whole segment, so detached cockpit
        // cameras and seated maids with offset hitboxes are still found.
        AABB search = new AABB(start, end).inflate(1.0);
        double reachSqr = reach * reach;
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(mc.player, start, end, search,
                entity -> entity instanceof EntityMaid maid && isOwnedAwakeMaid(mc, maid), reachSqr);
        if (hit != null && hit.getEntity() instanceof EntityMaid maid) {
            return new MaidPick(maid, "camera-ray");
        }
        if (!mc.player.isPassenger()) return null;
        // Seated fallback: the visible maid model can be larger than/offset from
        // her interaction hitbox. Pick an owned awake maid who is within normal
        // hand reach from the player and roughly under the camera crosshair.
        List<EntityMaid> candidates = mc.level.getEntitiesOfClass(EntityMaid.class,
                new AABB(start, end).inflate(4.0), maid -> isOwnedAwakeMaid(mc, maid));
        EntityMaid best = null;
        double bestScore = -Double.MAX_VALUE;
        for (EntityMaid candidate : candidates) {
            if (!mc.player.canInteractWithEntity(candidate.getBoundingBox(), 1.0)) continue;
            Vec3 to = candidate.getBoundingBox().getCenter().subtract(start);
            double dist = to.length();
            if (dist < 1.0e-4) continue;
            double dot = to.scale(1.0 / dist).dot(look);
            if (dot < 0.65) continue;
            boolean sameVehicle = mc.player.getRootVehicle() == candidate.getRootVehicle();
            double score = dot + (sameVehicle ? 0.25 : 0.0) - Math.min(dist, 6.0) * 0.01;
            if (score > bestScore) {
                bestScore = score;
                best = candidate;
            }
        }
        return best != null ? new MaidPick(best, "seated-fallback") : null;
    }

    private static boolean isOwnedAwakeMaid(Minecraft mc, EntityMaid maid) {
        return mc.player != null && maid.isAlive() && !maid.isSleeping()
                && maid.getOwnerUUID() != null && maid.getOwnerUUID().equals(mc.player.getUUID());
    }
}
