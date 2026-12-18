package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-only relative-deck motion tracker for the maid walk animation.
 *
 * Vanilla LivingEntity derives walkAnimation from world-space displacement
 * (getX()-xo, getZ()-zo). A maid standing on a moving ship therefore appears
 * to run on the spot ("moonwalk") even though she is stationary on the deck.
 *
 * Every tick the seat layer positions a maid on a ship, we record her
 * compartment-local horizontal coordinates. The displacement between two
 * consecutive local samples is her real motion relative to the deck:
 *  - standing still on a travelling/turning ship -> 0;
 *  - actually walking across the deck -> nonzero, legs animate normally.
 *
 * The LivingEntity#updateWalkAnimation hook feeds only this relative distance
 * into the vanilla WalkAnimationState for ship-riding maids on the client.
 */
public final class ShipMaidAnimation {
    private static final float MIN_VISIBLE_STEP = 1.0E-4F;
    private static final Map<UUID, Sample> CLIENT_SAMPLES = new ConcurrentHashMap<>();

    private ShipMaidAnimation() {
    }

    private static final class Sample {
        final double localX;
        final double localZ;
        final long gameTime;
        final float speed;

        Sample(double localX, double localZ, long gameTime, float speed) {
            this.localX = localX;
            this.localZ = localZ;
            this.gameTime = gameTime;
            this.speed = speed;
        }
    }

    /**
     * Called right after the seat layer has set the maid's world position.
     *
     * @param localX   compartment-local X of the seat/anchor for this tick
     * @param localZ   compartment-local Z of the seat/anchor for this tick
     * @param gameTime client level game time of this positioning
     */
    public static void recordPositioned(EntityMaid maid, double localX, double localZ, long gameTime) {
        UUID id = maid.getUUID();
        Sample previous = CLIENT_SAMPLES.get(id);
        float speed = 0.0F;
        if (previous != null && gameTime - previous.gameTime == 1L) {
            double dx = localX - previous.localX;
            double dz = localZ - previous.localZ;
            double moved = Math.sqrt(dx * dx + dz * dz);
            if (moved > MIN_VISIBLE_STEP) {
                speed = (float) moved;
            }
        }
        CLIENT_SAMPLES.put(id, new Sample(localX, localZ, gameTime, speed));
    }

    /** Relative horizontal distance covered during the last positioning tick. */
    public static float relativeSpeed(EntityMaid maid) {
        Sample sample = CLIENT_SAMPLES.get(maid.getUUID());
        return sample == null ? 0.0F : sample.speed;
    }

    public static boolean hasSample(EntityMaid maid) {
        return CLIENT_SAMPLES.containsKey(maid.getUUID());
    }

    public static void clear(EntityMaid maid) {
        CLIENT_SAMPLES.remove(maid.getUUID());
    }
}
