package com.github.vini2003.linkart.api;

import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Capability-like view injected into every AbstractMinecart by our mixin. */
public interface LinkableMinecart {
    default @Nullable AbstractMinecart linkart$getFollowing() {
        throw new IllegalStateException("Implemented via mixin");
    }

    default void linkart$setFollowing(@Nullable AbstractMinecart following) {
        throw new IllegalStateException("Implemented via mixin");
    }

    default @Nullable AbstractMinecart linkart$getFollower() {
        throw new IllegalStateException("Implemented via mixin");
    }

    default void linkart$setFollower(@Nullable AbstractMinecart follower) {
        throw new IllegalStateException("Implemented via mixin");
    }

    default ItemStack linkart$getLinkItem() {
        throw new IllegalStateException("Implemented via mixin");
    }

    default void linkart$setLinkItem(ItemStack linkItem) {
        throw new IllegalStateException("Implemented via mixin");
    }
}
