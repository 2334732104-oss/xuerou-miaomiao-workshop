package com.serina.maidtweaks.client;

import com.serina.maidtweaks.MaidTweaksMod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = "maidtweaks", value = Dist.CLIENT)
public final class ShaderCompat {
    private static int ticks;
    private static volatile boolean shaderPackInUse;
    private static boolean logged;

    static {
        ShaderCompat.refresh();
    }

    private ShaderCompat() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (++ticks % 20 != 0) return;
        ShaderCompat.refresh();
    }

    public static boolean isShaderPackInUse() {
        return shaderPackInUse;
    }

    private static void refresh() {
        boolean inUse;
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object instance = api.getMethod("getInstance").invoke(null);
            inUse = Boolean.TRUE.equals(api.getMethod("isShaderPackInUse").invoke(instance));
        } catch (Throwable ignored) {
            inUse = false;
        }
        if (!logged || inUse != shaderPackInUse) {
            logged = true;
            MaidTweaksMod.LOGGER.info("[maidtweaks] shader pack in use: {}", inUse);
        }
        shaderPackInUse = inUse;
    }
}
