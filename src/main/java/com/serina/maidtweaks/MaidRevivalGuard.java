package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.init.InitDataComponent;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/**
 * Single-authority preflight for film revival when a soul-ledger record
 * exists. Legacy films with no archived maid still pass through 100% vanilla.
 */
public final class MaidRevivalGuard {
    public static final String MSG_ALREADY_ALIVE = "maidtweaks.film.revive_already_alive";
    public static final String MSG_STALE = "maidtweaks.film.revive_stale";

    private MaidRevivalGuard() {
    }

    /**
     * @return true to let the original TLM revival continue; false means the
     * film must not be consumed and the original caller should abort.
     */
    public static boolean allowFilmRevival(ItemStack film, Level level, Player player) {
        if (!MaidConfig.ENABLED.get() || !(level instanceof ServerLevel serverLevel)) return true;
        CustomData component = film.get(InitDataComponent.MAID_INFO);
        if (component == null) return true;
        CompoundTag data = component.copyTag();
        if (!data.hasUUID("UUID")) return true;
        UUID maidId = data.getUUID("UUID");
        MinecraftServer server = serverLevel.getServer();
        if (server == null) return true;
        CompoundTag rec = MaidSoulArchive.get(server).record(maidId);
        if (rec == null) return true; // ledger not installed for her / legacy film: vanilla is authority
        UUID owner = rec.getUUID("Owner");
        if (player != null && !player.getUUID().equals(owner)) {
            // Original TLM handles ownership for its own paths; do not leak archive info to strangers.
            return true;
        }
        int state = rec.getInt("State");
        if (state == MaidSoulArchive.STATE_ACTIVE) {
            refuse(player, maidId, MSG_ALREADY_ALIVE, "already_alive");
            return false;
        }
        if (state == MaidSoulArchive.STATE_DEAD) {
            long filmGen = data.getCompound("NeoForgeData").getLong(MaidSoulArchive.KEY_GEN);
            long authGen = rec.getLong("Gen");
            if (filmGen <= 0L || filmGen < authGen) {
                refuse(player, maidId, MSG_STALE, "stale_film_gen=" + filmGen + " authority=" + authGen);
                return false;
            }
        }
        return true;
    }

    private static void refuse(Player player, UUID maidId, String translationKey, String reason) {
        if (player != null) {
            player.displayClientMessage(Component.translatable(translationKey), true);
        }
        MaidTweaksMod.LOGGER.info("[maidtweaks] film revival refused: maid={} reason={}", maidId, reason);
    }
}
