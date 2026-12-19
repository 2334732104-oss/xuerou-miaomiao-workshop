package com.github.vini2003.linkart;

import com.github.vini2003.linkart.api.LinkableMinecart;
import com.github.vini2003.linkart.utility.CartOperation;
import com.github.vini2003.linkart.utility.CartUtils;
import com.github.vini2003.linkart.utility.TrainControl;
import com.mojang.logging.LogUtils;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Mod(Linkart.MOD_ID)
public class Linkart {
    public static final String MOD_ID = "linkart";
    public static final Logger LOGGER = LogUtils.getLogger();
    public static final TagKey<Item> LINKERS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "linkers"));

    /** First-click selection per player. Server and client each keep only their own local state. */
    private static final Map<UUID, CartOperation> PENDING = new HashMap<>();

    public Linkart(IEventBus modEventBus) {
        NeoForge.EVENT_BUS.addListener(Linkart::onEntityInteract);
        NeoForge.EVENT_BUS.addListener(Linkart::onLevelTick);
        LOGGER.info("Linkart native NeoForge port initialized");
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            TrainControl.onLevelTick(serverLevel);
        }
    }

    private static LinkableMinecart linkable(AbstractMinecart cart) {
        return (LinkableMinecart) (Object) cart;
    }

    private static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof AbstractMinecart clicked)) return;
        Player player = event.getEntity();
        ItemStack stack = player.getItemInHand(event.getHand());
        if (!stack.is(LINKERS)) return;

        // With a linker item, a minecart must never fall through to vanilla riding/mount behavior.
        event.setCanceled(true);
        UUID playerId = player.getUUID();
        CartOperation pending = PENDING.get(playerId);
        InteractionResult result;

        if (pending != null) {
            PENDING.remove(playerId);
            AbstractMinecart first = pending.selected();
            if (first != null && first != clicked && clicked.isAlive() && first.isAlive()) {
                result = pending.type().perform(clicked, pending, stack);
                if (result.consumesAction() && !player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
            } else {
                result = InteractionResult.PASS;
            }
            finishOperation(clicked, result);
        } else if (linkable(clicked).linkart$getFollower() != null) {
            PENDING.put(playerId, new CartOperation(CartOperation.Type.UNLINKING, clicked));
            result = InteractionResult.SUCCESS;
            finishOperation(clicked, result);
        } else {
            PENDING.put(playerId, new CartOperation(CartOperation.Type.LINKING, clicked));
            result = InteractionResult.SUCCESS;
            finishOperation(clicked, result);
        }
        event.setCancellationResult(result);
    }

    private static void finishOperation(AbstractMinecart minecart, InteractionResult result) {
        if (!(minecart.level() instanceof ServerLevel serverLevel)) return;
        if (result.consumesAction()) {
            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    minecart.getX(), minecart.getY() + 0.2D, minecart.getZ(), 10, 0.5D, 0.5D, 0.5D, 0.5D);
        } else {
            serverLevel.sendParticles(ParticleTypes.ANGRY_VILLAGER,
                    minecart.getX(), minecart.getY() + 0.2D, minecart.getZ(), 10, 0.5D, 0.5D, 0.5D, 0.5D);
        }
    }
}
