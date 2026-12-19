package com.github.vini2003.linkart.mixin;

import net.minecraft.world.entity.vehicle.AbstractMinecart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractMinecart.class)
public interface MinecartAccessor {
    @Invoker("getMaxSpeed")
    double linkart$getMaxSpeed();
}
