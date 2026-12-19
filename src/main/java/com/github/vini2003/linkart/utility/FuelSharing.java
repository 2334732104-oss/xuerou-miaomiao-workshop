package com.github.vini2003.linkart.utility;

import com.github.vini2003.linkart.api.LinkartEmuMotor;
import com.github.vini2003.linkart.api.LinkableMinecart;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.MinecartChest;
import net.minecraft.world.entity.vehicle.MinecartFurnace;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Refuels an EMU motor only from immediately adjacent linked chest minecarts.
 *
 * Burn duration comes from the live NeoForge/vanilla furnace fuel registry so datapack and
 * modded fuels work. Flammable wooden building materials are explicitly rejected even
 * though a vanilla furnace would accept several of them as low-grade fuel.
 */
public final class FuelSharing {
    private static final int VANILLA_FURNACE_CAPACITY = 32000;
    private static final List<TagKey<Item>> FLAMMABLE_BUILDING_MATERIALS = List.of(
            ItemTags.LOGS, ItemTags.PLANKS, ItemTags.WOODEN_STAIRS, ItemTags.WOODEN_SLABS,
            ItemTags.WOODEN_FENCES, ItemTags.FENCE_GATES, ItemTags.WOODEN_DOORS,
            ItemTags.WOODEN_TRAPDOORS, ItemTags.WOODEN_BUTTONS, ItemTags.WOODEN_PRESSURE_PLATES,
            ItemTags.SIGNS, ItemTags.HANGING_SIGNS, ItemTags.BAMBOO_BLOCKS,
            ItemTags.WOOL, ItemTags.WOOL_CARPETS, ItemTags.BANNERS, ItemTags.SAPLINGS
    );

    private FuelSharing() {
    }

    /** @return registered burn ticks, or zero when not a real furnace fuel or when forbidden as a flammable building material. */
    public static int acceptedBurnTime(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        // Null recipe type asks for the ordinary furnace fuel value (official data map + modded extensions).
        int burnTime = stack.getBurnTime(null);
        if (burnTime <= 0) return 0;
        for (TagKey<Item> denied : FLAMMABLE_BUILDING_MATERIALS) {
            if (stack.is(denied)) return 0;
        }
        // Boats/chest boats are wooden transport items rather than fuel stock; keep them out as well.
        if (stack.is(ItemTags.BOATS) || stack.is(ItemTags.CHEST_BOATS)) return 0;
        // Modded wooden building blocks (cabinets, baskets, framed wood, etc.) are normally axe-mineable.
        // Exclude those placeable building/decor blocks even when a mod registers them as furnace fuel.
        if (stack.getItem() instanceof BlockItem blockItem
                && blockItem.getBlock().defaultBlockState().is(BlockTags.MINEABLE_WITH_AXE)) return 0;
        return burnTime;
    }

    /**
     * A motor can pull only from its direct neighbours in the Linkart chain: the cart it follows
     * and the cart following it. Returns the accepted burn time loaded into the internal furnace
     * buffer, or zero when no adjacent chest supplied valid fuel this tick.
     */
    public static int tryRefuelAdjacent(MinecartFurnace furnace, LinkartEmuMotor motor) {
        if (!(furnace.level() instanceof net.minecraft.server.level.ServerLevel)) return 0;
        if (motor.linkartemu$getFuelUnits() > 0) return 0;
        // Direct Linkart links. Only chest minecarts qualify; other furnace carts are never cannibalized.
        LinkableMinecart links = (LinkableMinecart) (Object) furnace;
        AbstractMinecart following = links.linkart$getFollowing();
        AbstractMinecart follower = links.linkart$getFollower();
        int burn = takeFromChest(following);
        if (burn <= 0) burn = takeFromChest(follower);
        if (burn > 0) {
            motor.linkartemu$setFuelUnits(Math.min(VANILLA_FURNACE_CAPACITY, burn));
        }
        return burn;
    }

    private static int takeFromChest(AbstractMinecart neighbour) {
        if (!(neighbour instanceof MinecartChest chest)) return 0;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            ItemStack stack = chest.getItem(slot);
            int burn = acceptedBurnTime(stack);
            if (burn <= 0) continue;

            ItemStack remainder = stack.hasCraftingRemainingItem()
                    ? stack.getCraftingRemainingItem().copy()
                    : ItemStack.EMPTY;
            // Remove exactly one fuel item. The burner receives its full registered burn time.
            stack.shrink(1);
            chest.setChanged();
            if (!remainder.isEmpty()) putBack(chest, remainder);
            return burn;
        }
        return 0;
    }

    private static void putBack(MinecartChest chest, ItemStack remainder) {
        // Prefer topping up an existing compatible stack, then an empty slot; overflow drops safely beside the chest cart.
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            ItemStack existing = chest.getItem(slot);
            if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, remainder)
                    && existing.getCount() + remainder.getCount() <= existing.getMaxStackSize()) {
                existing.grow(remainder.getCount());
                chest.setChanged();
                return;
            }
        }
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            if (chest.getItem(slot).isEmpty()) {
                chest.setItem(slot, remainder.copy());
                chest.setChanged();
                return;
            }
        }
        Containers.dropItemStack(chest.level(), chest.getX(), chest.getY() + 0.5D, chest.getZ(), remainder.copy());
    }
}
