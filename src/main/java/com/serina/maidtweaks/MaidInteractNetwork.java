package com.serina.maidtweaks;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Registers the direct maid-open payload so onboard right-click does not depend on vanilla interact events. */
@EventBusSubscriber(modid = MaidTweaksMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class MaidInteractNetwork {
    private MaidInteractNetwork() {
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(MaidOpenRequestPayload.TYPE, MaidOpenRequestPayload.STREAM_CODEC,
                MaidInteractNetwork::handleOpen);
    }

    private static void handleOpen(MaidOpenRequestPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (!(player instanceof ServerPlayer serverPlayer)) return;
            Entity entity = serverPlayer.level().getEntity(payload.entityId());
            if (!(entity instanceof EntityMaid maid)) return;
            MaidVehicleInteractHandler.openMaid(serverPlayer, maid, "network");
        });
    }
}