package com.serina.voxyflightview.client;

import com.serina.voxyflightview.VoxyFlightViewMod;
import java.lang.reflect.Field;

/**
 * Pauses optional terrain/LOD background work while flying above the cloud
 * layer. Everything here is purely data preparation / background IO; none of it
 * is required for flight physics, rendering the aircraft or receiving chunks
 * around the aircraft. All values are restored on descent.
 */
public final class BackgroundWorkPauser {
    private static boolean paused;
    private static boolean pausedVoxy;
    private static boolean pausedVss;

    private static Object voxyConfig;
    private static Field voxyIngest;
    private static Field voxyServiceThreads;
    private static Field voxyUseServerLod;
    private static Boolean originalVoxyIngest;
    private static Integer originalVoxyServiceThreads;
    private static Boolean originalVoxyUseServerLod;

    private static Object vssConfig;
    private static Field vssLocalIngest;
    private static Field vssXaeroBridge;
    private static Field vssReceiveServerLods;
    private static Boolean originalVssLocalIngest;
    private static Boolean originalVssXaeroBridge;
    private static Boolean originalVssReceiveServerLods;

    private BackgroundWorkPauser() {
    }

    public static void setPaused(boolean pause) {
        if (pause == paused) return;
        if (pause) {
            pauseAll();
            paused = true;
            if (pausedVoxy || pausedVss) {
                VoxyFlightViewMod.LOGGER.info("[voxyflightview] altitude optimizer: paused background work (Voxy ingest/server-LOD, Voxy workers -> 1, VSS local ingest/Xaero bridge/server-LOD)");
            }
        } else {
            resumeAll();
            paused = false;
            if (pausedVoxy || pausedVss) {
                VoxyFlightViewMod.LOGGER.info("[voxyflightview] altitude optimizer: resumed background work");
            }
        }
    }

    private static void pauseAll() {
        pausedVoxy = false;
        pausedVss = false;
        try {
            if (voxyConfig == null) {
                Class<?> c = Class.forName("me.cortex.voxy.client.config.VoxyConfig");
                voxyConfig = c.getField("CONFIG").get(null);
                voxyIngest = c.getField("ingestEnabled");
                voxyServiceThreads = c.getField("serviceThreads");
                voxyUseServerLod = c.getField("useServerLod");
            }
            if (originalVoxyIngest == null) {
                originalVoxyIngest = voxyIngest.getBoolean(voxyConfig);
                originalVoxyServiceThreads = voxyServiceThreads.getInt(voxyConfig);
                originalVoxyUseServerLod = voxyUseServerLod.getBoolean(voxyConfig);
            }
            voxyIngest.setBoolean(voxyConfig, false);
            voxyUseServerLod.setBoolean(voxyConfig, false);
            voxyServiceThreads.setInt(voxyConfig, 1);
            updateVoxyWorkerThreads();
            pausedVoxy = true;
        } catch (Throwable ignored) {
        }
        try {
            if (vssConfig == null) {
                Class<?> c = Class.forName("dev.xantha.vss.config.VSSClientConfig");
                vssConfig = c.getField("CONFIG").get(null);
                vssLocalIngest = c.getField("enableLocalChunkIngestion");
                vssXaeroBridge = c.getField("enableXaeroMapBridge");
                vssReceiveServerLods = c.getField("receiveServerLods");
            }
            if (vssConfig != null) {
                if (originalVssLocalIngest == null) {
                    originalVssLocalIngest = vssLocalIngest.getBoolean(vssConfig);
                    originalVssXaeroBridge = vssXaeroBridge.getBoolean(vssConfig);
                    originalVssReceiveServerLods = vssReceiveServerLods.getBoolean(vssConfig);
                }
                vssLocalIngest.setBoolean(vssConfig, false);
                vssXaeroBridge.setBoolean(vssConfig, false);
                vssReceiveServerLods.setBoolean(vssConfig, false);
                pausedVss = true;
            }
        } catch (Throwable ignored) {
        }
    }

    private static void resumeAll() {
        try {
            if (pausedVoxy && voxyConfig != null) {
                if (originalVoxyIngest != null) voxyIngest.setBoolean(voxyConfig, originalVoxyIngest);
                if (originalVoxyUseServerLod != null) voxyUseServerLod.setBoolean(voxyConfig, originalVoxyUseServerLod);
                if (originalVoxyServiceThreads != null) voxyServiceThreads.setInt(voxyConfig, originalVoxyServiceThreads);
                updateVoxyWorkerThreads();
            }
        } catch (Throwable ignored) {
        }
        try {
            if (pausedVss && vssConfig != null) {
                if (originalVssLocalIngest != null) vssLocalIngest.setBoolean(vssConfig, originalVssLocalIngest);
                if (originalVssXaeroBridge != null) vssXaeroBridge.setBoolean(vssConfig, originalVssXaeroBridge);
                if (originalVssReceiveServerLods != null) vssReceiveServerLods.setBoolean(vssConfig, originalVssReceiveServerLods);
            }
        } catch (Throwable ignored) {
        }
        pausedVoxy = false;
        pausedVss = false;
    }

    private static void updateVoxyWorkerThreads() {
        try {
            Class<?> common = Class.forName("me.cortex.voxy.commonImpl.VoxyCommon");
            Object instance = common.getMethod("getInstance").invoke(null);
            if (instance != null) {
                instance.getClass().getMethod("updateDedicatedThreads").invoke(instance);
            }
        } catch (Throwable ignored) {
        }
    }
}
