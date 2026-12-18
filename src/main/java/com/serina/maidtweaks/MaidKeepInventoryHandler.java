package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.api.event.MaidAndItemTransformEvent;
import com.github.tartaricacid.touhoulittlemaid.api.event.MaidDeathEvent;
import com.github.tartaricacid.touhoulittlemaid.api.event.MaidTombstoneEvent;
import com.github.tartaricacid.touhoulittlemaid.entity.item.EntityTombstone;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.item.ItemFilm;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Maid death keep-inventory (default ON on the maidtweaks-maid-respawn branch).
 *
 * TLM's vanilla death moves the maid's belongings into a tombstone and strips
 * those fields from the maid film. We do not cancel death or stop the original
 * tombstone/film flow. Instead, purely through TLM's public events:
 *
 *  1. MaidDeathEvent (observe only, never cancel): take a snapshot of the
 *     living maid's NBT while inventory/equipment/backpack data are intact.
 *  2. MaidAndItemTransformEvent.ToItem (posted inside ItemFilm#maidToFilm):
 *     write the belongings back into the film's mutable MAID_INFO tag, so the
 *     film itself carries them. Both TLM's own altar/shrine revival and our
 *     right-click-bed revival read that same film data.
 *  3. MaidTombstoneEvent: remove the duplicated extracted stacks from the
 *     original tombstone, leaving the film (with everything inside) as the
 *     single copy. No duplication, nothing left behind to maintain.
 *
 * Setting maidKeepInventory.enabled=false restores 100% vanilla TLM behavior.
 */
@EventBusSubscriber(modid = MaidTweaksMod.MODID)
public final class MaidKeepInventoryHandler {
    /** Keys TLM empties/mutates during death; the film copy restores them with the maid. */
    private static final List<String> CARRIED_KEYS = List.of(
            "MaidBackpackType",
            "MaidInventory",
            "MaidBaubleInventory",
            "MaidHideInventory",
            "MaidTaskInventory",
            "MaidExperience",
            "ArmorItems",
            "HandItems",
            "MaidBackpackData");

    private static final Map<UUID, CompoundTag> DEATH_SNAPSHOTS = new ConcurrentHashMap<>();

    private MaidKeepInventoryHandler() {
    }

    private static boolean active() {
        return MaidConfig.ENABLED.get() && MaidConfig.MAID_KEEP_INVENTORY.get();
    }

    /** Observation only: let TLM death/tombstone/film logic run completely unchanged. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onMaidDeath(MaidDeathEvent event) {
        if (!active() || event.isCanceled()) return;
        EntityMaid maid = event.getMaid();
        if (maid.level().isClientSide()) return;
        try {
            CompoundTag snapshot = new CompoundTag();
            maid.saveWithoutId(snapshot);
            DEATH_SNAPSHOTS.put(maid.getUUID(), snapshot);
            // Defensive bound: death->film creation is synchronous, so entries
            // should only briefly exist; never grow without limit if an ownerless
            // maid dies without producing a tombstone/film.
            if (DEATH_SNAPSHOTS.size() > 256) {
                DEATH_SNAPSHOTS.clear();
                DEATH_SNAPSHOTS.put(maid.getUUID(), snapshot);
            }
        } catch (Throwable t) {
            MaidTweaksMod.LOGGER.warn("[maidtweaks] keepInventory snapshot failed for {}: {}", maid.getUUID(), t.toString());
        }
    }

    /** TLM posts this after sanitizing the film tag; the mutable tag is what gets stored in the film. */
    @SubscribeEvent
    public static void onMaidToFilm(MaidAndItemTransformEvent.ToItem event) {
        if (!active()) return;
        EntityMaid maid = event.getMaid();
        CompoundTag snapshot = DEATH_SNAPSHOTS.remove(maid.getUUID());
        // Keep the film and the soul ledger on one body: when the ledger has
        // the authoritative DEAD snapshot, embed exactly those fields.
        if (maid.level() instanceof ServerLevel serverLevel) {
            CompoundTag rec = MaidSoulArchive.get(serverLevel.getServer()).record(maid.getUUID());
            if (rec != null && rec.getInt("State") == MaidSoulArchive.STATE_DEAD) {
                CompoundTag authoritative = rec.getCompound("Snapshot");
                if (!authoritative.isEmpty()) snapshot = authoritative.copy();
            }
        }
        if (snapshot == null) return;
        try {
            CompoundTag filmData = event.getData();
            int carried = 0;
            for (String key : CARRIED_KEYS) {
                if (snapshot.contains(key)) {
                    Tag value = snapshot.get(key);
                    if (value != null) {
                        filmData.put(key, value.copy());
                        carried++;
                    }
                }
            }
            MaidTweaksMod.LOGGER.info("[maidtweaks] keepInventory embedded {} owned data group(s) into film for {}",
                    carried, maid.getUUID());
        } catch (Throwable t) {
            MaidTweaksMod.LOGGER.warn("[maidtweaks] keepInventory film embedding failed for {}: {}", maid.getUUID(), t.toString());
        }
    }

    /** Remove only the duplicate extracted copies TLM put in the tombstone; the film stays there. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMaidTombstone(MaidTombstoneEvent event) {
        if (!active() || event.isCanceled()) return;
        try {
            EntityTombstone tombstone = event.getTombstone();
            ItemStackHandler items = tombstone.getItems();
            int removed = 0;
            for (int i = 0; i < items.getSlots(); i++) {
                ItemStack stack = items.getStackInSlot(i);
                if (!stack.isEmpty() && !(stack.getItem() instanceof ItemFilm)) {
                    items.setStackInSlot(i, ItemStack.EMPTY);
                    removed++;
                }
            }
            if (removed > 0) {
                MaidTweaksMod.LOGGER.info("[maidtweaks] keepInventory left {} carried stack(s) inside film; removed duplicates from tombstone for {}",
                        removed, event.getMaid().getUUID());
            }
        } catch (Throwable t) {
            MaidTweaksMod.LOGGER.warn("[maidtweaks] keepInventory tombstone cleanup failed: {}", t.toString());
        }
    }
}
