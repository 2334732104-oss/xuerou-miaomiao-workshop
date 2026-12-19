package com.github.vini2003.linkart.utility;

import com.github.vini2003.linkart.api.LinkableMinecart;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;

public final class CollisionUtils {
    private CollisionUtils() {
    }

    private static LinkableMinecart linkable(AbstractMinecart cart) {
        return (LinkableMinecart) (Object) cart;
    }

    public static boolean shouldCollide(Entity source, Entity target) {
        if (!(source instanceof AbstractMinecart start)) return true;
        AbstractMinecart check = start;
        int depth = 0;
        do {
            if (check == target) return false;
            check = linkable(check).linkart$getFollower();
            depth++;
        } while (check != null && depth < LinkartConfig.COLLISION_DEPTH);

        check = start;
        depth = 0;
        while (check != target) {
            AbstractMinecart next = linkable(check).linkart$getFollowing();
            depth++;
            if (next == null || depth >= LinkartConfig.COLLISION_DEPTH) return true;
            check = next;
        }
        return false;
    }
}
