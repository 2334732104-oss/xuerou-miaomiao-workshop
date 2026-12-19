package com.github.vini2003.linkart.utility;

import com.github.vini2003.linkart.api.LinkableMinecart;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.item.ItemStack;

public final class CartUtils {
    private CartUtils() {
    }

    private static LinkableMinecart linkable(AbstractMinecart cart) {
        return (LinkableMinecart) (Object) cart;
    }

    public static void spawnChainParticles(AbstractMinecart entity) {
        if (entity.level() instanceof ServerLevel serverLevel) {
            ItemStack linkItem = linkable(entity).linkart$getLinkItem();
            if (!linkItem.isEmpty()) {
                serverLevel.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, linkItem),
                        entity.getX(), entity.getY() + 0.3D, entity.getZ(), 15, 0.2D, 0.2D, 0.2D, 0.2D);
            }
        }
    }

    public static void unlinkFromParent(AbstractMinecart entity) {
        if (entity == null) return;
        LinkableMinecart link = linkable(entity);
        AbstractMinecart following = link.linkart$getFollowing();
        if (following == null) return;

        linkable(following).linkart$setFollower(null);
        link.linkart$setFollowing(null);
        entity.setDeltaMovement(0.0D, 0.0D, 0.0D);

        ItemStack linkItem = link.linkart$getLinkItem();
        if (!linkItem.isEmpty()) {
            entity.spawnAtLocation(linkItem);
        }
        link.linkart$setLinkItem(ItemStack.EMPTY);
    }

    public static void linkTo(AbstractMinecart follower, AbstractMinecart leader, ItemStack linkingItem) {
        linkable(follower).linkart$setFollowing(leader);
        linkable(leader).linkart$setFollower(follower);

        if (!linkingItem.isEmpty()) {
            ItemStack linkStack = linkingItem.copy();
            linkStack.setCount(1);
            linkable(follower).linkart$setLinkItem(linkStack);
        }
        spawnChainParticles(follower);
    }
}
