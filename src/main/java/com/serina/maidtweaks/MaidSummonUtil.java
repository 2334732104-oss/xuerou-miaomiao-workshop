package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.world.data.MaidWorldData;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;

/**
 * TLM overrides EntityMaid#changeDimension with an implementation that only
 * random-teleports within the current level and returns null. Cross-dimension
 * summoning therefore has to move the entity manually by NBT transfer, and the
 * arrival path must clear all stale brain/navigation/bed state so the maid does
 * not walk back to her old home.
 */
public final class MaidSummonUtil {
    private MaidSummonUtil() {
    }

    public static EntityMaid transfer(EntityMaid maid, ServerPlayer player) {
        ServerLevel targetLevel = player.serverLevel();
        if (maid.level() == targetLevel) return maid;
        try {
            if (maid.isPassenger()) maid.stopRiding();
            CompoundTag tag = new CompoundTag();
            maid.saveWithoutId(tag);
            tag.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(maid.getType()).toString());
            tag.putUUID("UUID", maid.getUUID());
            Optional<Entity> created = EntityType.create(tag, targetLevel);
            if (created.isEmpty() || !(created.get() instanceof EntityMaid copy)) return null;
            copy.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
            if (!targetLevel.addFreshEntity(copy)) {
                copy.discard();
                return null;
            }
            maid.discard();
            try {
                MaidWorldData data = MaidWorldData.get(targetLevel);
                if (data != null) data.removeInfo(maid);
            } catch (Throwable ignored) {
            }
            return copy;
        } catch (Throwable t) {
            MaidTweaksMod.LOGGER.warn("[maidtweaks] maid transfer failed", t);
            return null;
        }
    }

    public static boolean summonMaid(EntityMaid target, ServerPlayer player) {
        if (target.isSleeping()) target.stopSleeping();
        if (target.isPassenger()) target.stopRiding();
        EntityMaid summoned = target;
        if (target.level() != player.level()) {
            summoned = MaidSummonUtil.transfer(target, player);
            if (summoned == null) return false;
        }
        double x = player.getX() + (double) (player.getRandom().nextInt(3) - 1);
        double z = player.getZ() + (double) (player.getRandom().nextInt(3) - 1);
        summoned.teleportTo(x, player.getY(), z);
        summoned.setDeltaMovement(Vec3.ZERO);
        summoned.fallDistance = 0.0f;
        MaidSummonUtil.arrive(summoned, player);
        summoned.setTarget(null);
        return true;
    }

    public static void arrive(EntityMaid maid, ServerPlayer player) {
        try {
            if (maid.isPassenger()) maid.stopRiding();
            MaidSleepHandler.resetForSummon(maid);
            maid.setTarget(null);
            maid.setDeltaMovement(Vec3.ZERO);
            maid.fallDistance = 0.0f;
            maid.setHomeModeEnable(false);
            maid.getSchedulePos().clear(maid);
            maid.getSchedulePos().setWorkPos(player.blockPosition());
            maid.getSchedulePos().setIdlePos(player.blockPosition());
            maid.getSchedulePos().setSleepPos(player.blockPosition());
            maid.getSchedulePos().setDimension(player.level().dimension().location());
            maid.getSchedulePos().setConfigured(false);
            maid.clearRestriction();
        } catch (Throwable t) {
            MaidTweaksMod.LOGGER.warn("[maidtweaks] could not reset maid state after summon", t);
        }
    }
}