package com.serina.maidtweaks.mixin;

import com.serina.maidtweaks.MaidTweaksMod;
import com.serina.maidtweaks.client.AircraftState;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import org.lwjgl.opengl.GL20;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Photon's c20_motion_blur shader is patched to multiply its blur strength by
 * the uniform "maidtweaks_motion_blur_scale". We set that uniform right after
 * each Iris program is bound: 0 while sitting in an Immersive Aircraft in first
 * person, 1 otherwise. Only the motion-blur program has this uniform, so other
 * programs are unaffected.
 */
@Pseudo
@Mixin(targets = {"net.irisshaders.iris.gl.program.Program"})
public abstract class IrisProgramMixin {
    private static final Map<Object, Integer> maidtweaks$uniformLocations =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static Method maidtweaks$getProgramIdMethod;
    private static boolean maidtweaks$uniformBindLogged;
    private static float maidtweaks$lastScale = Float.NaN;

    @Inject(method = "use", at = @At("TAIL"), require = 0)
    private void maidtweaks$applyAircraftMotionBlurScale(CallbackInfo ci) {
        try {
            Integer cached = maidtweaks$uniformLocations.get(this);
            if (cached == null) {
                if (maidtweaks$getProgramIdMethod == null) {
                    Class<?> programClass = Class.forName("net.irisshaders.iris.gl.program.Program");
                    maidtweaks$getProgramIdMethod = programClass.getMethod("getProgramId");
                }
                int programId = (Integer) maidtweaks$getProgramIdMethod.invoke(this);
                cached = GL20.glGetUniformLocation(programId, "maidtweaks_motion_blur_scale");
                maidtweaks$uniformLocations.put(this, cached);
                if (cached >= 0 && !maidtweaks$uniformBindLogged) {
                    maidtweaks$uniformBindLogged = true;
                    MaidTweaksMod.LOGGER.info("[maidtweaks] Photon motion blur control bound (programId={})", programId);
                }
            }
            if (cached >= 0) {
                float scale = AircraftState.isCockpitFirstPerson() ? 0.0f : 1.0f;
                GL20.glUniform1f(cached, scale);
                if (Float.isNaN(maidtweaks$lastScale) || maidtweaks$lastScale != scale) {
                    maidtweaks$lastScale = scale;
                    MaidTweaksMod.LOGGER.info("[maidtweaks] aircraft cockpit motion blur {}",
                            scale == 0.0f ? "disabled" : "enabled");
                }
            }
        } catch (Throwable ignored) {
        }
    }
}
