package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Deterministic seat placement shared by every passenger on an AlekiShips
 * EmptyCompartmentEntity: players, maids and other living creatures (plus the
 * mod's cannon helper).
 *
 * Why this exists
 * ---------------
 * The dev 2.0.0 implementation of EmptyCompartmentEntity#positionRider mixed
 * the passenger's own world Y back into a local offset. For every non-player
 * that doubled the hull's world Y (maids used to fly above the deck; the old
 * mixin patched EntityMaid only, which left every other mob broken).
 *
 * After zeroing that for players the mod then applied an eye-clearance bump
 * computed from passenger.getEyePosition(), i.e. from the rider's position in
 * the PREVIOUS tick, compared with the compartment's Y in the CURRENT tick.
 * For a seated player that is a delayed feedback loop:
 *
 *   a(n) = max(0, 0.05 + (shipY(n) - shipY(n-1)) - a(n-1))    (player eye 1.62)
 *
 * At rest it settles into a period-2 oscillation a = 0 <-> 0.05 blocks: the
 * rider is pushed up 5 cm every other tick, a visible 10 Hz chatter that also
 * feeds every child passenger chain. While bobbing/accelerating it ratchets
 * and overshoots instead of relaxing.
 *
 * This implementation computes the seat offset directly from the CURRENT hull
 * and the passenger's own attachment geometry only. No previous position and
 * no world Y enters a local offset, so the result is time-invariant for a
 * given pose: zero periodic jitter at rest, constant offsets under motion.
 */
public final class ShipRiderStability {
    /** Base vertical seat offset used by the ship mod (y = compartmentY - 0.57 + localY). */
    public static final double SEAT_BASE_Y = 0.57D;
    /** Eye clearance above the compartment the original code aimed for. */
    public static final double SEAT_EYE_CLEARANCE = 1.1D;
    /** Rowboat seats sit 0.25 higher; non-pilot rowboat seats shift left. */
    public static final float ROWBOAT_SEAT_Y = 0.25F;
    public static final float ROWBOAT_PASSENGER_X = -0.25F;

    private ShipRiderStability() {
    }

    /**
     * Full replacement for EmptyCompartmentEntity#positionRider.
     *
     * @param compartment the compartment entity (target of the mixin)
     * @param passenger   the rider to position
     * @param moveFunction normally Entity::setPos
     */
    public static void positionRider(Entity compartment, Entity passenger, Entity.MoveFunction moveFunction) {
        float localX = 0.0F;
        float localZ = 0.0F;
        float localY;
        boolean player = passenger instanceof Player;
        boolean rowboat = AlekiShipsCompat.isRowboat(compartment.getRootVehicle());

        if (player) {
            // Players keep the ship mod's tuned player heights.
            localY = 0.0F;
            if (rowboat) {
                localY = ROWBOAT_SEAT_Y;
                if (!AlekiShipsCompat.isPilotVehiclePart(compartment)) {
                    localX = ROWBOAT_PASSENGER_X;
                }
            }
            // Direct, memory-less eye clearance. For a Sloop seat this yields
            // the same raised height the old code only reached every other
            // tick (constant localY = 0.05); rowboat seats already clear it.
            double candidateY = compartment.getY() - SEAT_BASE_Y + localY;
            double candidateEyeY = candidateY + passenger.getEyeHeight();
            double minimumEyeY = compartment.getY() + SEAT_EYE_CLEARANCE;
            if (candidateEyeY < minimumEyeY) {
                localY += (float) (minimumEyeY - candidateEyeY);
            }
        } else {
            // Local attachment offsets only: (riding position - compartment Y)
            // removes the world Y that the ship mod accidentally counted twice.
            Vec3 ridingPosition = compartment.getPassengerRidingPosition(passenger);
            Vec3 passengerAttachment = passenger.getVehicleAttachmentPoint(compartment);
            localY = (float) ((ridingPosition.y - compartment.getY()) + passengerAttachment.y);

            if (passenger.getBbHeight() <= 0.7F) {
                localY -= 0.2F;
            }
            if (AlekiShipsCompat.isCannon(passenger)) {
                localY += 0.15F;
            }
            if (passenger.getBbWidth() > 0.9F) {
                localX += 0.2F;
                if (rowboat) {
                    localX -= 0.6F;
                }
            }
        }

        Vec3 rotated = new Vec3(localX, localY - (float) SEAT_BASE_Y, localZ)
                .yRot(-compartment.getYRot() * ((float) Math.PI / 180.0F) - ((float) Math.PI / 2.0F));
        moveFunction.accept(passenger,
                compartment.getX() + rotated.x,
                compartment.getY() - SEAT_BASE_Y + localY,
                compartment.getZ() + rotated.z);
        // Client presentation: track how far the maid actually moved in the
        // compartment frame so a moving ship does not drive her walk cycle.
        if (compartment.level().isClientSide() && passenger instanceof EntityMaid maid) {
            ShipMaidAnimation.recordPositioned(maid, localX, localZ, compartment.level().getGameTime());
        }

        if (passenger instanceof LivingEntity living) {
            float hullYaw = compartment.getYRot();
            living.setYBodyRot(hullYaw);
            // Same clamp as EmptyCompartmentEntity#clampRotation: the rider may
            // look up to 105 degrees either side of the seat facing.
            float relative = Mth.wrapDegrees(living.getYRot() - hullYaw);
            float clamped = Mth.clamp(relative, -105.0F, 105.0F);
            living.yRotO += clamped - relative;
            living.setYRot(living.getYRot() + clamped - relative);
            living.setYHeadRot(living.getYRot());
            if (passenger instanceof ArmorStand armorStand) {
                armorStand.setYBodyRot(hullYaw);
                armorStand.setYRot(hullYaw);
                armorStand.setNoBasePlate(true);
            }
        } else if (AlekiShipsCompat.isCannon(passenger)) {
            passenger.setYRot(compartment.getYRot() - 180.0F);
            if (passenger.getXRot() > 5.0F) {
                passenger.setXRot(5.0F);
            }
        }
    }
}
