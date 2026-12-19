package com.github.vini2003.linkart.utility;

import com.github.vini2003.linkart.api.LinkableMinecart;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.item.ItemStack;

/** A player's first right-click selection, waiting for the second cart. */
public record CartOperation(Type type, AbstractMinecart selected) {
    private static LinkableMinecart linkable(AbstractMinecart cart) {
        return (LinkableMinecart) (Object) cart;
    }

    public enum Type {
        LINKING {
            @Override
            public InteractionResult perform(AbstractMinecart second, CartOperation operation, ItemStack linkingItem) {
                AbstractMinecart first = operation.selected();
                LinkableMinecart secondLink = linkable(second);
                if (linkable(first).linkart$getFollower() == second) return InteractionResult.PASS;
                if (secondLink.linkart$getFollowing() != null) return InteractionResult.PASS;
                if (Math.abs(second.distanceTo(first) - 1.0F) > LinkartConfig.PATHFINDING_DISTANCE) {
                    return InteractionResult.PASS;
                }

                // Linking a cart which already has followers under another leader would create a cycle.
                if (secondLink.linkart$getFollower() != null && secondLink.linkart$getFollowing() == null) {
                    AbstractMinecart cursor = second;
                    while (cursor != null) {
                        if (cursor == first) return InteractionResult.PASS;
                        cursor = linkable(cursor).linkart$getFollower();
                    }
                }

                // First selection is the leading cart; second selection becomes its follower.
                CartUtils.linkTo(second, first, linkingItem);
                return InteractionResult.SUCCESS;
            }
        },
        UNLINKING {
            @Override
            public InteractionResult perform(AbstractMinecart second, CartOperation operation, ItemStack linkingItem) {
                if (linkable(operation.selected()).linkart$getFollower() != second) return InteractionResult.PASS;
                CartUtils.unlinkFromParent(second);
                return InteractionResult.SUCCESS;
            }
        };

        public abstract InteractionResult perform(AbstractMinecart second, CartOperation operation, ItemStack linkingItem);
    }
}
