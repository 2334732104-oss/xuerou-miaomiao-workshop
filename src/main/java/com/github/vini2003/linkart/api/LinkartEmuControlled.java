package com.github.vini2003.linkart.api;

/** Per-cart persisted target speed; meaningful on the current train leader. */
public interface LinkartEmuControlled {
    double linkartemu$getTargetSpeed();

    void linkartemu$setTargetSpeed(double targetSpeed);
}
