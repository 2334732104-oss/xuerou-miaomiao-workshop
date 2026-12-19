package com.serina.voxyflightview;

import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Smoothly scales ground chunk loading with flight altitude.
 * Below 120 blocks: full view/simulation distance for low-altitude combat.
 * 120 -> 183 (Photon cumulus base): mild reduction.
 * 183 -> 663 (Photon cirrus layer): aggressive reduction down to view
 * distance 2 and simulation distance 1.
 */
@EventBusSubscriber(modid = "voxyflightview")
public final class AltitudeServerOptimizer {
    private static MinecraftServer lastServer;
    private static int originalView = -1;
    private static int originalSimulation = -1;
    private static int appliedView = -1;
    private static int appliedSimulation = -1;

    private AltitudeServerOptimizer() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server != lastServer) {
            lastServer = server;
            originalView = -1;
            originalSimulation = -1;
            appliedView = -1;
            appliedSimulation = -1;
        }
        if (server.getTickCount() % 20 != 0) return;

        AltitudeOptimizerConfig.Config cfg = AltitudeOptimizerConfig.get();
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        if (!cfg.enabled || players.isEmpty()) {
            restore(server, cfg.enabled ? "no players" : "disabled");
            return;
        }
        ServerPlayer player = players.get(0);
        boolean airborne = !cfg.requireAirborne
                || player.isPassenger()
                || player.getAbilities().flying
                || !player.onGround();
        double y = player.getY();

        if (originalView < 0) {
            originalView = server.getPlayerList().getViewDistance();
            originalSimulation = server.getPlayerList().getSimulationDistance();
            appliedView = originalView;
            appliedSimulation = originalSimulation;
        }

        int targetView = originalView;
        int targetSimulation = originalSimulation;
        if (airborne && y > cfg.startAltitudeY) {
            int mildView = Math.min(cfg.mildServerViewDistance, originalView);
            int mildSimulation = Math.min(cfg.mildServerSimulationDistance, originalSimulation);
            if (y < cfg.cloudBaseY) {
                double t = AltitudeOptimizerConfig.segmentFactor(y, cfg.startAltitudeY, cfg.cloudBaseY);
                targetView = AltitudeOptimizerConfig.lerpInt(originalView, mildView, t);
                targetSimulation = AltitudeOptimizerConfig.lerpInt(originalSimulation, mildSimulation, t);
            } else {
                double t = AltitudeOptimizerConfig.segmentFactor(y, cfg.cloudBaseY, cfg.fullAltitudeY);
                targetView = AltitudeOptimizerConfig.lerpInt(mildView, Math.min(cfg.minServerViewDistance, originalView), t);
                targetSimulation = AltitudeOptimizerConfig.lerpInt(mildSimulation, Math.min(cfg.minServerSimulationDistance, originalSimulation), t);
            }
        }

        if (airborne && y > cfg.startAltitudeY && cfg.preserveFlightChunkLoading) {
            // Terrain loading for the flight horizon stays at the original view distance;
            // simulation distance may still shrink to keep entity/AI cost low at altitude.
            targetView = originalView;
        }

        boolean changed = false;
        if (targetView != appliedView) {
            server.getPlayerList().setViewDistance(targetView);
            appliedView = targetView;
            changed = true;
        }
        if (targetSimulation != appliedSimulation) {
            server.getPlayerList().setSimulationDistance(targetSimulation);
            appliedSimulation = targetSimulation;
            changed = true;
        }
        if (changed) {
            VoxyFlightViewMod.LOGGER.info("[voxyflightview] altitude optimizer: Y={} -> server view={}, simulation={}",
                    Math.round(y), targetView, targetSimulation);
        }
    }

    private static void restore(MinecraftServer server, String reason) {
        if (originalView < 0) return;
        server.getPlayerList().setViewDistance(originalView);
        server.getPlayerList().setSimulationDistance(originalSimulation);
        VoxyFlightViewMod.LOGGER.info("[voxyflightview] altitude optimizer restored ({}): view={}, simulation={}",
                reason, originalView, originalSimulation);
        originalView = -1;
        originalSimulation = -1;
        appliedView = -1;
        appliedSimulation = -1;
    }
}
