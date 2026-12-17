package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModList;

/**
 * Mixed home-area check:
 *  - within 32 blocks of the maid's bound bed/home point, OR
 *  - inside the Civillis (civil) home area associated with that home point:
 *    either a town center AABB covering home, or the same high-civilization
 *    zone as home.
 */
public final class MaidHomeArea {
    public static final int BED_HOME_RADIUS = 32;
    private static final AtomicBoolean LOGGED_CIVIL = new AtomicBoolean(false);

    private MaidHomeArea() {
    }

    public static boolean isWithinHomeArea(EntityMaid maid, BlockPos pos) {
        if (!maid.isHomeModeEnable()) return false;
        return isNearHomeArea(maid, pos);
    }

    public static boolean isNearHomeArea(EntityMaid maid) {
        return isNearHomeArea(maid, maid.blockPosition());
    }

    public static boolean isNearHomeArea(EntityMaid maid, BlockPos pos) {
        if (!(maid.level() instanceof ServerLevel level)) return false;
        BlockPos home = MaidSleepHandler.getHomePos(maid);
        if (home == null) return false;
        ResourceLocation homeDim = maid.getSchedulePos() != null ? maid.getSchedulePos().getDimension() : null;
        if (homeDim != null && !homeDim.equals(level.dimension().location())) return false;
        if (home.distSqr(pos) <= BED_HOME_RADIUS * BED_HOME_RADIUS) return true;
        if (ModList.get().isLoaded("civil")) {
            if (LOGGED_CIVIL.compareAndSet(false, true)) {
                MaidTweaksMod.LOGGER.info("[maidtweaks] Civilis mixed home area active (bed radius {} + town center/civilized zone)", BED_HOME_RADIUS);
            }
            return CivilHomeCompat.isInCivilHomeArea(level, home, pos);
        }
        return false;
    }
}
