package com.serina.maidtweaks.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.ai.navigation.MaidNodeEvaluator;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.serina.maidtweaks.MaidConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Pathfinding safety for maids:
 *  - fences/walls/closed gates are not treated as walkable floors
 *  - nodes whose floor is more than cliffDepth blocks below get a high path cost
 *  - deep water is avoided unless the owner or the maid is already in water
 *  - climbable blocks are left alone (active climbing is handled separately)
 *
 * DAMAGE_OTHER (not BLOCKED) is used on purpose for hazards: in narrow spaces
 * the pathfinder may still squeeze past while preferring to keep distance.
 */
@Mixin(MaidNodeEvaluator.class)
public abstract class MaidNodeEvaluatorMixin {
    @Inject(method = "getMaidBlockPathTypeRaw", at = @At("RETURN"), cancellable = true)
    private void maidguard$avoidDrops(PathfindingContext context, int x, int y, int z,
                                      CallbackInfoReturnable<PathType> cir) {
        boolean ownerInWater = false;
        boolean maidInWater = false;
        Mob mob = ((NodeEvaluatorAccessor) (Object) this).maidguard$getMob();
        if (mob instanceof EntityMaid maid) {
            LivingEntity owner = maid.getOwner();
            ownerInWater = owner != null && owner.isInWater();
            maidInWater = maid.isInWater() || maid.isUnderWater();
        }

        PathType type = cir.getReturnValue();
        if (context.getBlockState(new BlockPos(x, y, z)).is(BlockTags.CLIMBABLE)) {
            return;
        }
        if ((type == PathType.WALKABLE || type == PathType.OPEN)
                && isForbiddenFloor(context.getBlockState(new BlockPos(x, y - 1, z)))) {
            cir.setReturnValue(PathType.BLOCKED);
            return;
        }
        if (type == PathType.WATER) {
            if (((Boolean) MaidConfig.AVOID_DEEP_WATER.get()).booleanValue() && !ownerInWater && !maidInWater) {
                // Follow-mode maids may jump into water and swim across rivers or
                // gaps narrower than the unified 32-block follow range.
                if (mob instanceof EntityMaid followMaid && !followMaid.isHomeModeEnable()
                        && followMaid.getOwner() != null
                        && followMaid.getOwner().level() == followMaid.level()) {
                    double followMax = ((Number) MaidConfig.FOLLOW_WALK_DISTANCE.get()).doubleValue();
                    if (followMaid.distanceToSqr(followMaid.getOwner()) <= followMax * followMax) {
                        return;
                    }
                }
                cir.setReturnValue(PathType.DAMAGE_OTHER);
            }
            return;
        }
        if (!MaidConfig.AVOID_CLIFFS.get() && !MaidConfig.AVOID_DEEP_WATER.get()) {
            return;
        }
        if (type != PathType.WALKABLE && type != PathType.OPEN) {
            return;
        }

        boolean deepWater = false;
        boolean floorFound = false;
        for (int d = 1; d <= MaidConfig.CLIFF_DEPTH.get(); d++) {
            BlockPos pos = new BlockPos(x, y - d, z);
            BlockState state = context.getBlockState(pos);
            if (state.getFluidState().is(FluidTags.WATER)) {
                deepWater = true;
                continue;
            }
            if (state.blocksMotion()) {
                floorFound = true;
                break;
            }
        }
        if ((!floorFound && MaidConfig.AVOID_CLIFFS.get())
                || (deepWater && !ownerInWater && !maidInWater && MaidConfig.AVOID_DEEP_WATER.get())) {
            cir.setReturnValue(PathType.DAMAGE_OTHER);
        }
    }

    private static boolean isForbiddenFloor(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof FenceBlock || block instanceof WallBlock) {
            return true;
        }
        return block instanceof FenceGateBlock && !state.getValue(FenceGateBlock.OPEN);
    }
}
