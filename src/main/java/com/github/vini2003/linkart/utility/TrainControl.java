package com.github.vini2003.linkart.utility;

import com.github.vini2003.linkart.api.LinkartEmuControlled;
import com.github.vini2003.linkart.api.LinkartEmuMotor;
import com.github.vini2003.linkart.api.LinkableMinecart;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.MinecartFurnace;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Small native EMU controller for a Linkart-linked consist.
 *
 * Core only: W/S set one shared target speed for the entire train; up to four
 * fueled furnace minecarts contribute equally. Speed ceilings are 80..120 km/h.
 * No HUD, no custom item and no client networking: vanilla already sends the
 * passenger's forward impulse to ServerPlayer.zza.
 */
public final class TrainControl {
    /** Minecraft blocks are metres and one tick is 1/20 s: 1 block/tick = 72 km/h. */
    public static final double KMH_PER_BLOCK_PER_TICK = 72.0D;
    public static final double MIN_TOP_SPEED_KMH = 80.0D;
    public static final double MAX_TOP_SPEED_KMH = 120.0D;
    /** At most four powered carts contribute traction/speed. Extra carts remain controllable but add nothing. */
    public static final int MAX_CONTRIBUTING_MOTORS = 4;
    /**
     * Vanilla ordinary rail traction is half the powered-rail ceiling (furnace cart 4 blocks/s vs
     * powered regular cart 8 blocks/s: 14.4 vs 28.8 km/h). EMU ordinary-track tiers are therefore
     * half the 80/93.3/106.7/120 km/h charged-track ceilings: 40/46.7/53.3/60 km/h.
     */
    public static final double UNPOWERED_RAIL_SPEED_FACTOR = 0.5D;
    /** 120 km/h expressed in blocks per tick. */
    public static final double MAX_TARGET_SPEED = MAX_TOP_SPEED_KMH / KMH_PER_BLOCK_PER_TICK;
    /** Target-speed lever travel while W / S is held. Released keys keep the target. */
    public static final double TARGET_RISE_PER_TICK = 0.018D;
    public static final double TARGET_FALL_PER_TICK = 0.035D;
    /** Base tractive acceleration supplied by one fueled furnace cart, before consist mass sharing. */
    public static final double MOTOR_FORCE_PER_TICK = 0.028D;
    /** Service-brake deceleration, independent of motor fuel. */
    public static final double BRAKE_DECEL_PER_TICK = 0.028D;
    /** Automatic curve/slope safety governor; straight-line tiers are unaffected. */
    public static final double CURVE_SPEED_LIMIT = 0.20D;
    /** Followers may catch up slightly faster than the driven root through a bend, but never fly off. */
    public static final double FOLLOWER_CURVE_CATCHUP_LIMIT = 0.30D;
    private static final int CURVE_LOOKAHEAD = 48;
    private static final double EPS = 0.0005D;
    private static final int MAX_CONSIST = 4096;
    /** Gameplay drive-mass cap: a 100 m train should still accelerate like a short one. */
    private static final int MAX_DRIVE_MASS_CARTS = 8;

    /** Train roots that currently need motion service (includes ones coasting to a stand after driver leaves). */
    private static final Map<ServerLevel, Set<AbstractMinecart>> ACTIVE_ROOTS = new WeakHashMap<>();
    /** Recorded driven-root rail path per active train, used as feed-forward for every trailing cart. */
    private static final Map<ServerLevel, IdentityHashMap<AbstractMinecart, List<Vec3>>> TRAIN_PATHS = new WeakHashMap<>();

    private TrainControl() {
    }

    /**
     * Linear ceiling tiers for 1..4 effective motors: 80, 93.333.., 106.666.., 120 km/h.
     * Returns zero when no motor has fuel. Additional motors beyond four are deliberately ignored.
     */
    public static double topSpeedBlocksPerTick(int availableMotors) {
        if (availableMotors <= 0) return 0.0D;
        int effective = Math.min(availableMotors, MAX_CONTRIBUTING_MOTORS);
        double fraction = (double) (effective - 1) / (double) (MAX_CONTRIBUTING_MOTORS - 1);
        double kmh = MIN_TOP_SPEED_KMH + fraction * (MAX_TOP_SPEED_KMH - MIN_TOP_SPEED_KMH);
        return kmh / KMH_PER_BLOCK_PER_TICK;
    }

    public static double topSpeedKmh(int availableMotors) {
        return topSpeedBlocksPerTick(availableMotors) * KMH_PER_BLOCK_PER_TICK;
    }

    private static LinkableMinecart link(AbstractMinecart cart) {
        return (LinkableMinecart) (Object) cart;
    }

    private static LinkartEmuControlled controlled(AbstractMinecart cart) {
        return (LinkartEmuControlled) (Object) cart;
    }

    private static AbstractMinecart findRoot(AbstractMinecart start) {
        AbstractMinecart cursor = start;
        for (int i = 0; i < MAX_CONSIST; i++) {
            AbstractMinecart next = link(cursor).linkart$getFollowing();
            if (next == null) return cursor;
            cursor = next;
        }
        return start;
    }

    private static List<AbstractMinecart> collectTrain(AbstractMinecart root) {
        List<AbstractMinecart> carts = new ArrayList<>();
        Set<AbstractMinecart> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        AbstractMinecart cursor = root;
        while (cursor != null && carts.size() < MAX_CONSIST && seen.add(cursor)) {
            carts.add(cursor);
            cursor = link(cursor).linkart$getFollower();
        }
        return carts;
    }

    /**
     * A linked consist containing at least one vanilla furnace minecart.
     * Standalone furnace carts keep their vanilla right-click behavior.
     */
    public static boolean isManagedTrain(AbstractMinecart cart) {
        if (!(cart.level() instanceof ServerLevel)) return false;
        List<AbstractMinecart> carts = collectTrain(findRoot(cart));
        if (carts.size() < 2) return false;
        for (AbstractMinecart member : carts) {
            if (member instanceof MinecartFurnace) return true;
        }
        return false;
    }

    /** Used by the furnace mixin to neutralize vanilla autonomous push/fuel burn inside a linked train. */
    public static boolean isManagedMotor(AbstractMinecart cart) {
        return cart instanceof MinecartFurnace && isManagedTrain(cart);
    }

    /**
     * Per-cart rail clamp. Every member, not only the driven root, is governed for curves using its own
     * position and velocity. On straight rail this is the 120 km/h hardware envelope; near a turn it is
     * the low curve limit, preventing a trailing car from carrying excess catch-up velocity off the rail.
     */
    public static double emuSpeedLimit(AbstractMinecart cart) {
        if (!isManagedTrain(cart)) return -1.0D;
        Vec3 velocity = cart.getDeltaMovement();
        double actual = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
        double governed = curveGovernedCeiling(cart, velocity, actual, MAX_TARGET_SPEED);
        if (governed < MAX_TARGET_SPEED && link(cart).linkart$getFollowing() != null) {
            return Math.min(MAX_TARGET_SPEED, FOLLOWER_CURVE_CATCHUP_LIMIT);
        }
        return governed;
    }

    private static double horizontalSpeed(AbstractMinecart cart) {
        Vec3 velocity = cart.getDeltaMovement();
        return Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
    }

    private static Vec3 axisDirection(ServerPlayer driver) {
        Vec3 look = driver.getLookAngle();
        if (Math.abs(look.x) >= Math.abs(look.z)) {
            return new Vec3(look.x >= 0.0D ? 1.0D : -1.0D, 0.0D, 0.0D);
        }
        return new Vec3(0.0D, 0.0D, look.z >= 0.0D ? 1.0D : -1.0D);
    }

    /**
     * Vanilla rails are one-block curves and cannot safely carry a linked consist at 80..120 km/h.
     * Look along the current straight up to the service-braking horizon and govern to a safe speed
     * before curves or gradient transitions. This is a physical safety limit, not the W/S setpoint.
     */
    private static double curveGovernedCeiling(AbstractMinecart root, Vec3 velocity, double actual, double tierLimit) {
        BlockState currentState = root.level().getBlockState(root.blockPosition());
        if (currentState.getBlock() instanceof BaseRailBlock) {
            RailShape shape = currentState.getValue(((BaseRailBlock) currentState.getBlock()).getShapeProperty());
            if (shape != RailShape.NORTH_SOUTH && shape != RailShape.EAST_WEST) {
                return Math.min(tierLimit, CURVE_SPEED_LIMIT);
            }
        }
        if (actual < 0.03D) return tierLimit;
        int dx = 0;
        int dz = 0;
        if (Math.abs(velocity.x) >= Math.abs(velocity.z)) {
            dx = velocity.x >= 0.0D ? 1 : -1;
        } else {
            dz = velocity.z >= 0.0D ? 1 : -1;
        }
        if (dx == 0 && dz == 0) return tierLimit;
        BlockPos origin = root.blockPosition();
        for (int k = 1; k <= CURVE_LOOKAHEAD; k++) {
            BlockPos ahead = origin.offset(dx * k, 0, dz * k);
            BlockState state = root.level().getBlockState(ahead);
            if (!(state.getBlock() instanceof BaseRailBlock)) break;
            RailShape shape = state.getValue(((BaseRailBlock) state.getBlock()).getShapeProperty());
            if (shape != RailShape.NORTH_SOUTH && shape != RailShape.EAST_WEST) {
                return Math.min(tierLimit, CURVE_SPEED_LIMIT);
            }
        }
        return tierLimit;
    }

    /** Server-side, after normal entity movement for this level tick. */
    public static void onLevelTick(ServerLevel level) {
        Map<AbstractMinecart, Integer> inputs = new IdentityHashMap<>();
        Map<AbstractMinecart, ServerPlayer> primeDriver = new IdentityHashMap<>();

        for (ServerPlayer player : level.players()) {
            if (!(player.getVehicle() instanceof AbstractMinecart riding)) continue;
            AbstractMinecart root = findRoot(riding);
            if (!isManagedTrain(root)) continue;

            // W produces positive forward impulse; S produces negative impulse on the server-visible vanilla input.
            float impulse = player.zza;
            int flags = inputs.getOrDefault(root, 0);
            if (impulse > 0.05F) flags |= 1;
            if (impulse < -0.05F) flags |= 2;
            inputs.put(root, flags);
            primeDriver.putIfAbsent(root, player);
        }

        Set<AbstractMinecart> active = ACTIVE_ROOTS.computeIfAbsent(level, ignored -> Collections.newSetFromMap(new IdentityHashMap<>()));
        Set<AbstractMinecart> toService = Collections.newSetFromMap(new IdentityHashMap<>());
        toService.addAll(active);
        toService.addAll(inputs.keySet());
        Set<AbstractMinecart> nextActive = Collections.newSetFromMap(new IdentityHashMap<>());

        for (AbstractMinecart root : toService) {
            if (root.isRemoved() || root.level() != level) continue;
            int flags = inputs.getOrDefault(root, 0);
            boolean hasDriver = inputs.containsKey(root);
            boolean forwardHeld = (flags & 1) != 0;
            boolean brakeHeld = (flags & 2) != 0;
            // Safety: without a driver in any coupled cart the target returns to zero and service brakes stop the train.
            if (!hasDriver) brakeHeld = true;

            boolean movingAfter = service(root, hasDriver, forwardHeld, brakeHeld, primeDriver.get(root));
            if (hasDriver || movingAfter) {
                nextActive.add(root);
                followRecordedPath(level, root, collectTrain(root));
            } else {
                TRAIN_PATHS.getOrDefault(level, new IdentityHashMap<>()).remove(root);
            }
        }
        active.clear();
        active.addAll(nextActive);
    }

    /** @return whether the root may still be moving after this service step. */
    private static boolean service(AbstractMinecart root, boolean hasDriver, boolean forwardHeld, boolean brakeHeld,
                                   ServerPlayer directionDriver) {
        List<AbstractMinecart> carts = collectTrain(root);
        List<LinkartEmuMotor> contributingMotors = new ArrayList<>();
        for (AbstractMinecart cart : carts) {
            if (cart instanceof MinecartFurnace furnace && (Object) cart instanceof LinkartEmuMotor motor) {
                if (contributingMotors.size() >= MAX_CONTRIBUTING_MOTORS) break;
                // Empty motors try their directly adjacent linked chest minecart(s) before this tick's roster is fixed.
                // Motors beyond the first four eligible units are never serviced here: no extra thrust, no chest draw.
                if (motor.linkartemu$getFuelUnits() <= 0) {
                    FuelSharing.tryRefuelAdjacent(furnace, motor);
                }
                if (motor.linkartemu$getFuelUnits() > 0) contributingMotors.add(motor);
            }
        }
        int effectiveMotors = contributingMotors.size();
        double tierLimit = topSpeedBlocksPerTick(effectiveMotors);
        LinkartEmuControlled state = controlled(root);
        double target = Math.min(state.linkartemu$getTargetSpeed(), tierLimit);

        if (hasDriver && !brakeHeld && forwardHeld) {
            target = Math.min(tierLimit, target + TARGET_RISE_PER_TICK);
        } else if (!hasDriver || brakeHeld) {
            target = Math.max(0.0D, target - TARGET_FALL_PER_TICK);
        }
        if (!hasDriver) target = 0.0D;
        // A motor running dry reduces the tier immediately; holding W can never exceed the current ceiling.
        target = Math.min(target, tierLimit);
        state.linkartemu$setTargetSpeed(target);

        Vec3 velocity = root.getDeltaMovement();
        double actual = horizontalSpeed(root);
        Vec3 direction;
        if (actual > 0.003D) {
            direction = new Vec3(velocity.x / actual, 0.0D, velocity.z / actual);
        } else if (directionDriver != null) {
            direction = axisDirection(directionDriver);
        } else {
            direction = null;
        }

        BlockState rootRail = root.level().getBlockState(root.blockPosition());
        boolean onChargedRail = rootRail.getBlock() instanceof PoweredRailBlock
                && rootRail.getValue(PoweredRailBlock.POWERED);
        double trackTierLimit = onChargedRail ? tierLimit : tierLimit * UNPOWERED_RAIL_SPEED_FACTOR;
        double motionCeiling = curveGovernedCeiling(root, velocity, actual, trackTierLimit);
        double tractionTarget = Math.min(target, motionCeiling);
        boolean tractionActive = tractionTarget > actual + EPS && !contributingMotors.isEmpty() && direction != null;
        double newSpeed = actual;
        if (direction != null) {
            // Vanilla applies friction before our Post event. A furnace leader additionally multiplies by 0.98.
            // Compensate that known loss so occupied/unoccupied passenger seats accelerate alike; the commanded
            // velocity is still capped at target, and hard-capped at this train's current motor-count tier.
            // Followers keep their original vanilla friction. Only the driven root needs compensation here,
            // because its next commanded velocity is chosen by this controller.
            double baseRetention = root.isVehicle() ? 0.997D : 0.96D;
            double frictionRetention = root instanceof MinecartFurnace ? 0.98D * baseRetention : baseRetention;
            double difference = tractionTarget - actual;
            if (difference > EPS) {
                if (!contributingMotors.isEmpty()) {
                    // Up to four equal motors share the whole train's mass. A fifth powered cart adds neither
                    // tractive force nor a higher ceiling; it stays linked, steerable and fuel is untouched.
                    double driveMass = Math.min(MAX_DRIVE_MASS_CARTS, Math.max(1, carts.size()));
                    double maxAccel = MOTOR_FORCE_PER_TICK * (double) effectiveMotors / driveMass;
                    double netStep = Math.min(maxAccel, difference);
                    newSpeed = Math.min(tractionTarget, (actual + netStep) / frictionRetention);
                } else {
                    newSpeed = actual; // No fueled motor can produce traction; the train coasts naturally.
                }
            } else if (difference < -EPS) {
                newSpeed = Math.max(tractionTarget, actual - BRAKE_DECEL_PER_TICK);
            }
            // Powered rails may assist acceleration, but never past the motor tier or local curve safety ceiling.
            newSpeed = Math.min(newSpeed, motionCeiling);

            if (newSpeed < 0.00001D) {
                root.setDeltaMovement(0.0D, velocity.y, 0.0D);
                newSpeed = 0.0D;
            } else {
                root.setDeltaMovement(direction.x * newSpeed, velocity.y, direction.z * newSpeed);
            }
        }

        if (tractionActive) {
            // Only the up-to-four contributing motors burn fuel; every contributor burns equally.
            for (LinkartEmuMotor motor : contributingMotors) {
                motor.linkartemu$setFuelUnits(Math.max(0, motor.linkartemu$getFuelUnits() - 1));
            }
        }
        return newSpeed > 0.0005D;
    }

    /**
     * Scale-independent follower motion. The root samples its real rail trajectory; every trailing cart
     * is placed at its fixed arc-length offset along that recorded path and receives the matching tangent
     * velocity. This is feed-forward rather than a local catch-up spring, so error cannot accumulate with
     * train length and no car needs excess curve speed. Arbitrary linked cart types can be positioned this way.
     */
    private static void followRecordedPath(ServerLevel level, AbstractMinecart root, List<AbstractMinecart> carts) {
        IdentityHashMap<AbstractMinecart, List<Vec3>> paths = TRAIN_PATHS.computeIfAbsent(level, ignored -> new IdentityHashMap<>());
        List<Vec3> history = paths.get(root);
        if (history == null) {
            history = new ArrayList<>();
            // collectTrain is root, follower1, follower2...; history runs oldest(tail) -> newest(root).
            for (AbstractMinecart cart : carts) history.add(cart.position());
            Collections.reverse(history);
            paths.put(root, history);
        }
        Vec3 rootPos = root.position();
        if (history.get(history.size() - 1).distanceToSqr(rootPos) > 1.0E-10D) history.add(rootPos);

        double spacing = LinkartConfig.DISTANCE;
        double needed = Math.max(0.0D, (carts.size() - 1) * spacing) + 1.0D;
        double accumulated = 0.0D;
        int keepFrom = 0;
        for (int i = history.size() - 2; i >= 0; i--) {
            accumulated += history.get(i).distanceTo(history.get(i + 1));
            if (accumulated >= needed) {
                keepFrom = i;
                break;
            }
        }
        if (keepFrom > 0) history.subList(0, keepFrom).clear();

        Vec3 rootVelocity = root.getDeltaMovement();
        double drivenSpeed = Math.sqrt(rootVelocity.x * rootVelocity.x + rootVelocity.z * rootVelocity.z);
        for (int index = 1; index < carts.size(); index++) {
            AbstractMinecart follower = carts.get(index);
            double distance = index * spacing;
            Vec3 position = sampleBehind(history, distance);
            Vec3 forwardAhead = sampleBehind(history, Math.max(0.0D, distance - 0.05D));
            Vec3 forwardBehind = sampleBehind(history, distance + 0.05D);
            Vec3 tangent = forwardAhead.subtract(forwardBehind);
            if (tangent.lengthSqr() > 1.0E-12D) tangent = tangent.normalize();
            follower.setPos(position.x, position.y, position.z);
            follower.setDeltaMovement(tangent.x * drivenSpeed, 0.0D, tangent.z * drivenSpeed);
        }
    }

    private static Vec3 sampleBehind(List<Vec3> history, double distance) {
        if (history.isEmpty()) return Vec3.ZERO;
        Vec3 newer = history.get(history.size() - 1);
        double remaining = distance;
        for (int i = history.size() - 2; i >= 0; i--) {
            Vec3 older = history.get(i);
            double segment = newer.distanceTo(older);
            if (segment > 1.0E-9D) {
                if (remaining <= segment) return newer.lerp(older, remaining / segment);
                remaining -= segment;
            }
            newer = older;
        }
        return newer;
    }
}
