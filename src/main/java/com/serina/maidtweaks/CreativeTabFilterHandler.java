package com.serina.maidtweaks;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

/**
 * Hide selected addon items from all creative tabs and the creative search tab.
 * The items stay registered and their recipes are untouched; only the creative
 * inventory entries are removed.
 */
@EventBusSubscriber(modid = "maidtweaks", bus = EventBusSubscriber.Bus.MOD)
public final class CreativeTabFilterHandler {
    private static final Set<ResourceLocation> HIDDEN = Set.of(
            ResourceLocation.fromNamespaceAndPath("more_engines", "sport_biplane"),
            ResourceLocation.fromNamespaceAndPath("more_engines", "commercial_hopper")
    );
    private static final Set<ResourceLocation> LOGGED = new HashSet<>();

    private CreativeTabFilterHandler() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event) {
        Set<Item> removedItems = new HashSet<>();
        hideFrom(event, event.getParentEntries(), removedItems);
        hideFrom(event, event.getSearchEntries(), removedItems);
    }

    private static void hideFrom(BuildCreativeModeTabContentsEvent event, Iterable<ItemStack> entries, Set<Item> removedItems) {
        List<ItemStack> targets = new ArrayList<>();
        for (ItemStack stack : entries) {
            if (stack.isEmpty()) continue;
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (id != null && HIDDEN.contains(id)) {
                targets.add(stack);
                removedItems.add(stack.getItem());
            }
        }
        for (ItemStack stack : targets) {
            try {
                event.remove(stack, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
            } catch (Throwable ignored) {
                try {
                    event.remove(stack, CreativeModeTab.TabVisibility.PARENT_TAB_ONLY);
                } catch (Throwable ignored2) {
                }
            }
        }
        for (Item item : removedItems) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            if (id != null && LOGGED.add(id)) {
                MaidTweaksMod.LOGGER.info("[maidtweaks] hid creative-tab entry {}", id);
            }
        }
    }
}
