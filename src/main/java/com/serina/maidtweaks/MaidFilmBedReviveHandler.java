package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.item.ItemFilm;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Maid Tweaks: simple home-bed revival using TLM's own film item.
 *
 * Design goal: leave TLM's death / tombstone / film generation and its altar /
 * shrine revival completely untouched. The only new convenience is:
 *
 *   hold a dead maid's film -> right-click a bed -> she is back beside it.
 *
 * No altar, no shrine, no lapis, no health sacrifice, no ritual construction.
 * The film is consumed through TLM's own {@link ItemFilm#filmToMaid} path, so
 * its data sanitization and {@code MaidAndItemTransformEvent.ToMaid} hooks stay
 * exactly as the original mod defines them. We only choose a safe stand-up
 * position around the clicked bed and center the revived maid there.
 */
@EventBusSubscriber(modid = MaidTweaksMod.MODID)
public final class MaidFilmBedReviveHandler {
    private static final String TLM_MAID_BED_ID = "touhou_little_maid:maid_bed";
    private static final int REVIVE_INVULNERABLE_TICKS = 40;

    private MaidFilmBedReviveHandler() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!MaidConfig.ENABLED.get() || !MaidConfig.MAID_BED_REVIVE_ENABLED.get()) return;
        if (event.isCanceled()) return;
        Player player = event.getEntity();
        if (player.isSpectator()) return;
        ItemStack film = player.getItemInHand(event.getHand());
        if (!(film.getItem() instanceof ItemFilm)) return;

        Level level = event.getLevel();
        BlockPos clicked = event.getPos();
        BedAnchor bed = resolveBed(level, clicked);
        if (bed == null) return;

        // This click is a film revival, never a sleep attempt or block use.
        event.setUseBlock(TriState.FALSE);
        event.setUseItem(TriState.FALSE);
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        if (!(level instanceof ServerLevel serverLevel)) return;

        Optional<Vec3> standOpt = findSafeStand(serverLevel, bed, player.getYRot());
        if (standOpt.isEmpty()) {
            player.displayClientMessage(
                    net.minecraft.network.chat.Component.translatable("maidtweaks.bed_revive.no_space"), true);
            return;
        }
        Vec3 stand = standOpt.get();
        float yaw = yawFacingAwayFromBed(bed.headPos, stand, bed.facing);

        // TLM's original filmToMaid expects integer block coordinates for its
        // spawn call. Snapshot nearby maids, call the original API, then move
        // only the freshly created maid onto the exact safe bed-side position.
        BlockPos anchor = BlockPos.containing(stand.x, stand.y, stand.z);
        AABB search = new AABB(anchor).inflate(8.0D, 6.0D, 8.0D);
        Set<Integer> before = new HashSet<>();
        for (EntityMaid existing : serverLevel.getEntitiesOfClass(EntityMaid.class, search, e -> true)) {
            before.add(existing.getId());
        }

        ItemStack held = player.getItemInHand(event.getHand());
        ItemFilm.filmToMaid(held, serverLevel, anchor, player);

        EntityMaid revived = null;
        for (EntityMaid candidate : serverLevel.getEntitiesOfClass(EntityMaid.class, search, e -> true)) {
            if (!before.contains(candidate.getId())) {
                revived = candidate;
                break;
            }
        }
        if (revived == null) {
            // Invalid/no-data film: TLM original already handled its message.
            return;
        }

        // Reposition the entity TLM just created: centered on the safe spot,
        // facing away from the bed, at rest, standing, with a short spawn guard.
        revived.moveTo(stand.x, stand.y, stand.z, yaw, 0.0F);
        revived.setYHeadRot(yaw);
        revived.setYBodyRot(yaw);
        revived.setXRot(0.0F);
        revived.setPose(Pose.STANDING);
        revived.setDeltaMovement(Vec3.ZERO);
        revived.fallDistance = 0.0F;
        revived.invulnerableTime = REVIVE_INVULNERABLE_TICKS;

        player.displayClientMessage(
                net.minecraft.network.chat.Component.translatable("maidtweaks.bed_revived", revived.getDisplayName()),
                true);
        MaidTweaksMod.LOGGER.info("[maidtweaks] bed revive player={} maid={} bedHead={} dim={} pos=({}, {}, {})",
                player.getUUID(), revived.getUUID(), bed.headPos, serverLevel.dimension().location(),
                String.format(java.util.Locale.ROOT, "%.3f", stand.x),
                String.format(java.util.Locale.ROOT, "%.3f", stand.y),
                String.format(java.util.Locale.ROOT, "%.3f", stand.z));
    }

    private record BedAnchor(BlockPos headPos, Direction facing) {
    }

    /**
     * Supports vanilla/colored beds and BlockBed subclasses, TLM's own maid
     * bed (not a BedBlock subclass), and other beds exposing the standard
     * part/facing properties.
     */
    private static BedAnchor resolveBed(Level level, BlockPos clicked) {
        BlockState state = level.getBlockState(clicked);
        var key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        boolean maidBed = key != null && TLM_MAID_BED_ID.equals(key.toString());
        boolean bedBlock = state.getBlock() instanceof BedBlock;
        if (!bedBlock && !maidBed) return null;

        Property<?> part = findProperty(state, "part");
        Property<?> facingProp = findProperty(state, "facing");
        if (part == null || facingProp == null) return null;
        Direction facing = Direction.byName(state.getValue(facingProp).toString());
        if (facing == null || !facing.getAxis().isHorizontal()) return null;
        String partName = state.getValue(part).toString();
        if ("head".equals(partName)) {
            return new BedAnchor(clicked, facing);
        }
        if (!"foot".equals(partName)) return null;
        BlockPos head = clicked.relative(facing);
        if (!level.getBlockState(head).is(state.getBlock())) return null;
        return new BedAnchor(head, facing);
    }

    private static Optional<Vec3> findSafeStand(ServerLevel level, BedAnchor bed, float playerYaw) {
        // Player-sized clearance is also safe for a maid. Vanilla resolves the
        // exact same way as player bed respawn / getting out of bed.
        Optional<Vec3> stand = BedBlock.findStandUpPosition(EntityType.PLAYER, level, bed.headPos, bed.facing, playerYaw);
        if (stand.isPresent()) return stand;
        // Some non-vanilla maid beds are not BedBlocks: still try the generic
        // bed stand-up offsets against their head position and facing.
        stand = BedBlock.findStandUpPosition(EntityType.PLAYER, level, bed.headPos, bed.facing, 0.0F);
        return stand;
    }

    private static float yawFacingAwayFromBed(BlockPos headPos, Vec3 stand, Direction facing) {
        Vec3 away = Vec3.atBottomCenterOf(headPos).subtract(stand);
        if (away.horizontalDistanceSqr() < 1.0E-6D) {
            return facing.getOpposite().toYRot();
        }
        away = away.normalize();
        return (float) Mth.wrapDegrees(Math.atan2(away.z, away.x) * 180.0D / Math.PI - 90.0D);
    }

    private static Property<?> findProperty(BlockState state, String name) {
        for (Property<?> p : state.getProperties()) {
            if (p.getName().equals(name)) return p;
        }
        return null;
    }
}
