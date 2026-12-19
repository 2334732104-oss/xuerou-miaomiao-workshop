package com.github.vini2003.linkart.api;

/** Internal bridge implemented on vanilla furnace minecarts by our mixin. */
public interface LinkartEmuMotor {
    int linkartemu$getFuelUnits();

    void linkartemu$setFuelUnits(int fuelUnits);
}
