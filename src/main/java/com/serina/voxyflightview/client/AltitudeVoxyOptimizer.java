package com.serina.voxyflightview.client;

import com.serina.voxyflightview.AltitudeOptimizerConfig;
import com.serina.voxyflightview.VoxyFlightViewMod;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Smoothly trades Voxy LOD distance and LOD subdivision detail for performance
 * as flight altitude increases, restoring full quality on descent. Above the
 * cloud base it also pauses optional LOD ingestion / worker activity.
 */
@EventBusSubscriber(modid = "voxyflightview", value = Dist.CLIENT)
public final class AltitudeVoxyOptimizer {
    private static int ticks;
    private static boolean voxyUnavailable;
    private static Field voxyConfigField;
    private static Field subDivisionField;
    private static Field sectionDistanceField;
    private static Object voxyConfig;
    private static float baseSubDivision = Float.NaN;
    private static int baseSectionDistance = -1;
    private static int appliedSectionDistance = -1;
    private static float appliedSubDivision = Float.NaN;

    private AltitudeVoxyOptimizer() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null || mc.player == null) {
            appliedSectionDistance = -1;
            appliedSubDivision = Float.NaN;
            BackgroundWorkPauser.setPaused(false);
            return;
        }
        if (++ticks % 20 != 0) return;

        AltitudeOptimizerConfig.Config cfg = AltitudeOptimizerConfig.get();
        boolean airborne = !cfg.requireAirborne
                || mc.player.isPassenger()
                || mc.player.getAbilities().flying
                || !mc.player.onGround();
        double y = mc.player.getY();
        boolean active = cfg.enabled && airborne;

        boolean pauseBackground = cfg.enabled && cfg.pauseBackgroundWorkAtCloudBase
                && !cfg.preserveFlightChunkLoading && active && y >= cfg.cloudBaseY;
        BackgroundWorkPauser.setPaused(pauseBackground);

        float targetSub = baseSubDivision;
        int targetSection = baseSectionDistance;
        try {
            if (voxyConfig == null) {
                Class<?> configClass = Class.forName("me.cortex.voxy.client.config.VoxyConfig");
                voxyConfigField = configClass.getField("CONFIG");
                subDivisionField = configClass.getField("subDivisionSize");
                sectionDistanceField = configClass.getField("sectionRenderDistance");
                voxyConfig = voxyConfigField.get(null);
                baseSubDivision = subDivisionField.getFloat(voxyConfig);
                baseSectionDistance = sectionDistanceField.getInt(voxyConfig);
                appliedSubDivision = Float.NaN;
                appliedSectionDistance = -1;
            }

            boolean changed = false;
            if (!active || y <= cfg.startAltitudeY) {
                targetSub = baseSubDivision;
                targetSection = baseSectionDistance;
            } else if (y < cfg.cloudBaseY) {
                double t = AltitudeOptimizerConfig.segmentFactor(y, cfg.startAltitudeY, cfg.cloudBaseY);
                int mildSection = Math.min(cfg.mildVoxySectionRenderDistance, baseSectionDistance);
                targetSection = AltitudeOptimizerConfig.lerpInt(baseSectionDistance, mildSection, t);
                targetSub = AltitudeOptimizerConfig.lerpFloat(baseSubDivision,
                        Math.max(baseSubDivision, cfg.mildVoxySubDivisionSize), t);
            } else {
                double t = AltitudeOptimizerConfig.segmentFactor(y, cfg.cloudBaseY, cfg.fullAltitudeY);
                int mildSection = Math.min(cfg.mildVoxySectionRenderDistance, baseSectionDistance);
                int minSection = Math.min(cfg.minVoxySectionRenderDistance, baseSectionDistance);
                targetSection = AltitudeOptimizerConfig.lerpInt(mildSection, minSection, t);
                float mildSub = Math.max(baseSubDivision, cfg.mildVoxySubDivisionSize);
                float maxSub = Math.max(mildSub, cfg.maxVoxySubDivisionSize);
                targetSub = AltitudeOptimizerConfig.lerpFloat(mildSub, maxSub, t);
            }

            if (active && y > cfg.startAltitudeY && cfg.preserveFlightChunkLoading) {
            // Keep a far, coarse horizon: boost Voxy section distance instead of cutting it to 1-3,
            // while the subdivision interpolation above still coarsens silhouette/LOD precision.
            targetSection = Math.max(baseSectionDistance, cfg.flightVoxySectionRenderDistance);
        }

        if (Float.isNaN(appliedSubDivision) || Math.abs(targetSub - appliedSubDivision) >= 0.5f) {
                subDivisionField.setFloat(voxyConfig, targetSub);
                appliedSubDivision = targetSub;
                changed = true;
            }

            if (!voxyUnavailable) {
                Class<?> api = Class.forName("me.cortex.voxy.client.core.IGetVoxyRenderSystem");
                if (api.isInstance(mc.levelRenderer)) {
                    Method getter = api.getMethod("getVoxyRenderSystem");
                    Object renderer = getter.invoke(mc.levelRenderer);
                    if (renderer != null && targetSection != appliedSectionDistance) {
                        Method setter = renderer.getClass().getMethod("setRenderDistance", int.class);
                        setter.invoke(renderer, targetSection);
                        appliedSectionDistance = targetSection;
                        changed = true;
                    }
                }
            }

            if (changed) {
                VoxyFlightViewMod.LOGGER.info("[voxyflightview] altitude optimizer: Y={} -> Voxy distance={}, subdivision={}",
                        Math.round(y), targetSection, String.format("%.1f", targetSub));
            }
        } catch (ClassNotFoundException e) {
            voxyUnavailable = true;
        } catch (Throwable ignored) {
        }
    }
}
