package com.serina.maidtweaks;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Altitude-based chunk loading / LOD precision scaling.
 * File: config/maidtweaks/altitude-optimization.json
 *
 * Photon v1.4 uses CLOUDS_SCALE = 10 in cloud space and SEA_LEVEL = 63,
 * so actual Minecraft cloud heights are:
 *   cumulus base:       63 + 1200 / 10 = 183, top ~303
 *   altocumulus base:   63 + 3200 / 10 = 383, top ~431
 *   cirrus (top layer): 63 + 6000 / 10 = 663, shell ~588..738
 *
 * Stages:
 *   <= startAltitudeY (120): full quality for low-altitude ground combat
 *   start -> cloudBaseY (183, cumulus base): mild scaling
 *   cloudBaseY -> fullAltitudeY (663, cirrus): aggressive scaling,
 *       background ingestion/workers paused
 *   >= fullAltitudeY: minimum chunk/LOD activity, safe flight minimums only
 */
public final class AltitudeOptimizerConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Config cached;

    private AltitudeOptimizerConfig() {
    }

    public static synchronized Config get() {
        if (cached != null) return cached;
        Path path = FMLPaths.CONFIGDIR.get().resolve("maidtweaks").resolve("altitude-optimization.json");
        Config config = null;
        try {
            if (Files.exists(path)) {
                config = GSON.fromJson(Files.readString(path, StandardCharsets.UTF_8), Config.class);
            } else {
                config = new Config();
                Files.createDirectories(path.getParent());
                Files.writeString(path, GSON.toJson(config), StandardCharsets.UTF_8);
            }
        } catch (Throwable ignored) {
            config = new Config();
        }
        if (config == null) config = new Config();
        config.sanitize();
        cached = config;
        return config;
    }

    public static double segmentFactor(double y, double from, double to) {
        if (y <= from) return 0.0;
        if (y >= to) return 1.0;
        return (y - from) / (to - from);
    }

    public static int lerpInt(int from, int to, double t) {
        return (int) Math.round(from + (to - from) * t);
    }

    public static float lerpFloat(float from, float to, double t) {
        return (float) (from + (to - from) * t);
    }

    public static final class Config {
        public boolean enabled = true;
        /** Only scale while airborne (aircraft, elytra, creative flight, falling). */
        public boolean requireAirborne = true;
        /** Below this Y nothing changes (low-altitude strafing / maid combat). */
        public int startAltitudeY = 120;
        /** Photon cumulus cloud base; from here scaling is aggressive and background work pauses. */
        public int cloudBaseY = 183;
        /** Photon cirrus layer; from here loading is reduced to flight-safe minimums. */
        public int fullAltitudeY = 663;

        public int mildServerViewDistance = 11;
        public int minServerViewDistance = 2;
        public int mildServerSimulationDistance = 4;
        public int minServerSimulationDistance = 1;

        public int mildVoxySectionRenderDistance = 4;
        public int minVoxySectionRenderDistance = 1;
        public float mildVoxySubDivisionSize = 112.0f;
        public float maxVoxySubDivisionSize = 256.0f;

        /** Pause Voxy/VSS ingestion, server LOD transfer and trim Voxy workers above cloud base. */
        public boolean pauseBackgroundWorkAtCloudBase = false;

        /**
         * Flight horizon mode: keep terrain chunk loading and far Voxy LOD alive at
         * cloud/base altitude instead of shrinking view distance and pausing ingestion.
         * LOD precision is still coarsened via maxVoxySubDivisionSize, so distant
         * terrain is cheap to draw while the horizon stays filled.
         */
        public boolean preserveFlightChunkLoading = true;

        /** Voxy section render distance target while airborne above startAltitudeY (1 section = 32 chunks). */
        public int flightVoxySectionRenderDistance = 10;

        private static int clamp(int v, int lo, int hi) {
            return Math.max(lo, Math.min(hi, v));
        }

        private static float clamp(float v, float lo, float hi) {
            return Math.max(lo, Math.min(hi, v));
        }

        private void sanitize() {
            startAltitudeY = Math.max(0, startAltitudeY);
            cloudBaseY = Math.max(startAltitudeY + 1, cloudBaseY);
            fullAltitudeY = Math.max(cloudBaseY + 1, fullAltitudeY);

            mildServerViewDistance = clamp(mildServerViewDistance, 2, 32);
            minServerViewDistance = clamp(minServerViewDistance, 2, mildServerViewDistance);
            mildServerSimulationDistance = clamp(mildServerSimulationDistance, 1, 32);
            minServerSimulationDistance = clamp(minServerSimulationDistance, 1, mildServerSimulationDistance);

            mildVoxySectionRenderDistance = clamp(mildVoxySectionRenderDistance, 1, 64);
            minVoxySectionRenderDistance = clamp(minVoxySectionRenderDistance, 1, mildVoxySectionRenderDistance);
            mildVoxySubDivisionSize = clamp(mildVoxySubDivisionSize, 28.0f, 256.0f);
            maxVoxySubDivisionSize = clamp(maxVoxySubDivisionSize, mildVoxySubDivisionSize, 256.0f);
        flightVoxySectionRenderDistance = clamp(flightVoxySectionRenderDistance, 1, 64);
        }
    }
}
