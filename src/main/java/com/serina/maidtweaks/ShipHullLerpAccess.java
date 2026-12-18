package com.serina.maidtweaks;

/**
 * Duck interface implemented by the optional AlekiShips hull mixin.
 *
 * AbstractVehicle already declares vanilla-boat style lerp fields and a
 * tickLerp() consumer, but it never overrides lerpTo(): server position
 * packets therefore snapped the hull instead of feeding the lerp state.
 * The Entity mixin routes lerpTo()/lerpTarget*() here for hulls only, and the
 * AbstractVehicle mixin stores the target in the ship's existing fields.
 */
public interface ShipHullLerpAccess {
    void maidtweaks$setHullLerpTarget(double x, double y, double z, float yRot, float xRot, int steps);

    void maidtweaks$clearHullLerp();

    int maidtweaks$getHullLerpSteps();

    double maidtweaks$getHullLerpX();

    double maidtweaks$getHullLerpY();

    double maidtweaks$getHullLerpZ();

    float maidtweaks$getHullLerpYRot();

    float maidtweaks$getHullLerpXRot();

    /** Current synced angular delta; the boat tick adds it to yRot after tickLerp(). */
    float maidtweaks$getDeltaRotation();
}
