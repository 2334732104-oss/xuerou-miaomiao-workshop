package com.serina.maidtweaks.mixin;

import com.serina.maidtweaks.MaidTweaksMod;
import java.util.Collections;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Civilian Aviation's RenderType.eyes light cones/flares do not render
 * correctly under Iris/Photon (dark domes or giant white balls). The user
 * requested deleting the abnormal glowing cone effects entirely, so return an
 * empty light definition list: the aircraft model and lamp textures remain,
 * but LightRenderer draws no cone, flare or emissive overlay.
 */
@Pseudo
@Mixin(targets = {"net.velleagle.civilian_aviation.client.light.LightDefinitions"})
public abstract class CivilianAviationLightMixin {
    private static boolean maidtweaks$loggedDisabled;

    @Inject(method = "get", at = @At("HEAD"), cancellable = true, require = 0)
    private static void maidtweaks$disableBrokenLightEffects(ResourceLocation modelId, CallbackInfoReturnable<List<?>> cir) {
        if (!maidtweaks$loggedDisabled) {
            maidtweaks$loggedDisabled = true;
            MaidTweaksMod.LOGGER.info("[maidtweaks] Civilian Aviation dynamic light effects disabled to remove broken cones/flares");
        }
        cir.setReturnValue(Collections.emptyList());
    }
}
